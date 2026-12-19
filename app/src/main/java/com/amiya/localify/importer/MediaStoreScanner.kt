package com.amiya.localify.importer

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.amiya.localify.domain.repository.SongRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.Instant.ofEpochSecond

/**
 * Scans the device's MediaStore for audio files and imports new songs
 * into Room through the existing SongRepository — reusing the same
 * AudioMetadataExtractor for embedded artwork enrichment.
 *
 * Does NOT hard-delete songs missing from MediaStore. A scan is authoritative for
 * MediaStore-sourced songs, so rows whose file is gone are flagged missing (hidden, not
 * deleted, so history and playlists survive) and rows whose tags changed are refreshed.
 * Songs imported through the folder picker are untouched — they live behind a SAF tree
 * URI that a MediaStore walk cannot see.
 *
 * [scan] reports progress through an optional callback so the UI can show a real
 * "N of M" counter instead of a frozen zero; the row-mapping logic is isolated in
 * [MediaStoreSongRow.toEntity] so it stays unit-testable.
 */
class MediaStoreScanner(
    private val context: Context,
    private val repository: SongRepository,
    private val metadataExtractor: AudioMetadataExtractor = AudioMetadataExtractor
) {

    sealed class ScanState {
        object Idle : ScanState()
        /**
         * [found] is the number of MediaStore rows the scan will consider; [processed] counts
         * how many of them have been handled so far. Both are needed: a device scan only knows
         * its total after the cursor walk, so the UI shows a determinate bar once [found] > 0
         * and an indeterminate one before that.
         */
        data class Scanning(val found: Int, val processed: Int = 0) : ScanState()
        data class Completed(val result: ScanResult) : ScanState()
        /**
         * [permissionIssue] is an explicit signal so the UI never has to infer a
         * permission failure by string-matching [error] (which breaks once the
         * message is localized).
         */
        data class Failed(val error: String, val permissionIssue: Boolean = false) : ScanState()
    }

    data class ScanResult(
        val discovered: Int,
        val added: Int,
        val duplicates: Int,
        val failed: Int,
        /** Songs whose file the scan could not find any more; they are now hidden. */
        val missing: Int = 0,
        /** Songs whose tags changed on disk and were updated in the library. */
        val updated: Int = 0,
        val failures: List<String> = emptyList()
    )

    /**
     * Performs a full scan: queries MediaStore, deduplicates, enriches artwork, inserts.
     * Returns a [ScanResult] summary. Throws if permission denied.
     *
     * [onProgress] receives `(processed, total)` so the UI can show a real determinate
     * progress bar. Without it the banner sat at "0 of 0" for the entire scan because
     * nothing ever reported the discovered count.
     *
     * Runs on [Dispatchers.IO]: this is heavy blocking I/O (MediaStore cursor walk,
     * MediaMetadataRetriever per track, JPEG encode, per-track DB writes) and must
     * never run on the main thread. Callers may invoke this from any dispatcher.
     */
    suspend fun scan(onProgress: ((processed: Int, total: Int) -> Unit)? = null): ScanResult =
        withContext(Dispatchers.IO) {
        val rows = queryMediaStore()

        // Library snapshot taken BEFORE the loop: the plan compares what the library had
        // against what this walk found. Rows already flagged missing are included so a
        // file that came back can be un-hidden.
        val libraryRows = repository.getAllSync()
        val scannedUris = rows.mapTo(HashSet()) { it.contentUri }

        var added = 0
        var duplicates = 0
        var updated = 0
        var failed = 0
        val failures = mutableListOf<String>()
        onProgress?.invoke(0, rows.size)

        for ((index, row) in rows.withIndex()) {
            onProgress?.invoke(index, rows.size)
            try {
                val existing = repository.findByUri(row.contentUri)
                if (existing != null) {
                    duplicates++
                    refreshIfChanged(existing.id, existing.title, existing.artist,
                        existing.album, existing.albumArtist, existing.durationMs, row)?.let {
                        if (it) updated++
                    }
                    // Self-heal: artwork written by older builds lived in cacheDir
                    // and may have been purged, leaving a dangling file:// URI.
                    // Re-extract it instead of leaving the banner permanently gone.
                    if (metadataExtractor.isArtworkMissing(existing.artworkUri)) {
                        try {
                            val meta = metadataExtractor.extract(context, Uri.parse(row.contentUri))
                            if (meta.artworkUri != null) {
                                repository.updateArtwork(existing.id, meta.artworkUri)
                            }
                        } catch (_: Exception) {
                            // artwork re-extraction is best-effort; never fail the scan for it
                        }
                    }
                    continue
                }
                val entity = row.toEntity()
                // Enrich artwork via existing extractor (reads embedded art from content Uri)
                val meta = metadataExtractor.extract(context, Uri.parse(row.contentUri))
                val enriched = entity.copy(artworkUri = meta.artworkUri)

                // Second dedupe pass on content identity, not just URI form: the same file
                // imported through the folder picker has a SAF tree URI, while MediaStore
                // reports it as content://media/... — the strings never match, so a URI-only
                // check duplicated every folder-imported song on "Scan Device".
                val sameContent = repository.findByContent(
                    title = enriched.title,
                    artist = enriched.artist,
                    durationMs = enriched.durationMs
                )
                if (sameContent != null) {
                    duplicates++
                    // Reuse the artwork we just extracted if the existing row has none —
                    // the same track reached us through a path that did decode the tags.
                    if (sameContent.artworkUri == null && enriched.artworkUri != null) {
                        repository.updateArtwork(sameContent.id, enriched.artworkUri)
                    }
                    continue
                }

                repository.insert(enriched.toDomain())
                added++
            } catch (e: SecurityException) {
                failed++
                failures.add("Permission: ${row.title ?: row.contentUri}")
            } catch (e: Exception) {
                failed++
                failures.add("${row.title ?: "Unknown"}: ${e.message ?: "Scan error"}")
            }
        }

        // Reconcile AFTER the walk: anything this scan was responsible for and did not
        // find is hidden, and anything previously hidden that showed up again is restored.
        val (missing, restored) = reconcile(libraryRows, scannedUris)

        ScanResult(
            discovered = rows.size,
            added = added,
            duplicates = duplicates,
            failed = failed,
            missing = missing,
            updated = updated + restored,
            failures = failures
        )
    }

    /**
     * Re-read one song's tags and update the stored row when they changed.
     *
     * Returns null when the row was not comparable (the stored title is what the
     * metadata read produces anyway), true when an update was written, false otherwise.
     * Any failure is swallowed: a re-tag must never fail a scan.
     */
    private suspend fun refreshIfChanged(
        id: Long,
        storedTitle: String,
        storedArtist: String,
        storedAlbum: String?,
        storedAlbumArtist: String?,
        storedDurationMs: Long,
        row: MediaStoreSongRow
    ): Boolean? {
        return try {
            val fresh = row.toEntity()
            val changed = ScanReconciliation.metadataChanged(
                existing = ScanReconciliation.MetadataSnapshot(
                    title = storedTitle,
                    artist = storedArtist,
                    album = storedAlbum,
                    albumArtist = storedAlbumArtist,
                    durationMs = storedDurationMs
                ),
                fresh = ScanReconciliation.MetadataSnapshot(
                    title = fresh.title,
                    artist = fresh.artist,
                    album = fresh.album,
                    albumArtist = fresh.albumArtist,
                    durationMs = fresh.durationMs
                )
            )
            if (!changed) return false
            repository.updateMetadata(
                id = id,
                title = fresh.title,
                artist = fresh.artist,
                album = fresh.album,
                albumArtist = fresh.albumArtist,
                durationMs = fresh.durationMs,
                mimeType = fresh.mimeType
            )
            true
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Apply [ScanReconciliation.planForDeviceScan] to the library.
     *
     * Returns (hidden, restored) counts for the scan summary.
     */
    private suspend fun reconcile(
        libraryRows: List<com.amiya.localify.domain.model.Song>,
        scannedUris: Set<String>
    ): Pair<Int, Int> {
        val plan = ScanReconciliation.planForDeviceScan(
            libraryRows = libraryRows.map {
                ScanReconciliation.LibraryRow(
                    id = it.id,
                    title = it.title,
                    localUri = it.localUri,
                    sourceType = it.sourceType,
                    isMissing = it.isMissing
                )
            },
            scannedUris = scannedUris
        )
        if (plan.isEmpty()) return 0 to 0

        val toHide = plan.filterIsInstance<ScanReconciliation.Action.MarkMissing>().map { it.songId }
        val toRestore = plan.filterIsInstance<ScanReconciliation.Action.Restore>()
        try {
            val hidden = repository.markMissing(toHide)
            toRestore.forEach { repository.clearMissing(it.songId) }
            return hidden to toRestore.size
        } catch (_: Exception) {
            // Reconciliation is housekeeping: never fail a scan that already imported.
            return 0 to 0
        }
    }

    /**
     * Query MediaStore for audio files. Returns raw rows without opening file content.
     * Requires READ_MEDIA_AUDIO (API 33+) or READ_EXTERNAL_STORAGE (older, usually granted).
     * Throws SecurityException if permission denied.
     */
    private fun queryMediaStore(): List<MediaStoreSongRow> {
        val resolver = context.contentResolver
        // MediaStore.Audio.Media contains the canonical EXTERNAL_CONTENT_URI
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE
        )

        // IS_MUSIC alone does not keep voice notes out: on Android 16 WhatsApp voice notes
        // are still flagged as music, and a scan listed them as songs. Duration and path
        // rules are therefore applied explicitly — the same rules the folder scan uses.
        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }
        val selection = StringBuilder(
            "${MediaStore.Audio.Media.DURATION} >= ?" +
                " AND ${MediaStore.Audio.Media.SIZE} > 0" +
                " AND ${MediaStore.Audio.Media.IS_MUSIC} != 0"
        )
        val selectionArgs = mutableListOf(AudioFileFilter.MIN_MUSIC_DURATION_MS.toString())
        for (token in AudioFileFilter.EXCLUDED_PATH_TOKENS) {
            // The IS NULL guard matters: NOT LIKE against NULL evaluates to NULL, which
            // would silently drop every row whose path column is unavailable.
            selection.append(" AND ($pathColumn IS NULL OR $pathColumn NOT LIKE ?)")
            selectionArgs += "%$token%"
        }

        return try {
            val cursor = resolver.query(
                uri, projection, selection.toString(), selectionArgs.toTypedArray(), null
            ) ?: return emptyList()
            cursor.use { c ->
                val rows = mutableListOf<MediaStoreSongRow>()
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumArtistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ARTIST)
                val durationIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateAddedIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (c.moveToNext()) {
                    val id = c.getLong(idIdx)
                    // Defence in depth: the selection already filters these out, but a
                    // provider that ignores selection arguments must not smuggle a clip in.
                    val rowDurationMs = c.getLong(durationIdx)
                    if (AudioFileFilter.isTooShortForMusic(rowDurationMs)) continue
                    val contentUri = "content://media/external/audio/media/$id"
                    val dateAddedSec = c.getLong(dateAddedIdx)
                    val dateAdded = if (dateAddedSec > 0) ofEpochSecond(dateAddedSec) else Instant.now()
                    rows.add(MediaStoreSongRow(
                        mediaStoreId = id,
                        contentUri = contentUri,
                        title = c.getString(titleIdx)?.takeIf { it.isNotBlank() },
                        artist = c.getString(artistIdx)?.takeIf { it.isNotBlank() },
                        album = c.getString(albumIdx)?.takeIf { it.isNotBlank() },
                        albumArtist = c.getString(albumArtistIdx)?.takeIf { it.isNotBlank() },
                        durationMs = rowDurationMs,
                        mimeType = c.getString(mimeIdx),
                        dateAdded = dateAdded,
                        sizeBytes = c.getLong(sizeIdx)
                    ))
                }
                rows
            }
        } catch (e: SecurityException) {
            throw e
        }
    }

    companion object {
        /**
         * Checks if MediaStore audio permission is available for scanning.
         * Returns true if scan can proceed.
         */
        fun hasPermission(context: Context): Boolean {
            return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                // Android 8-12 (API 26-32): MediaStore audio is gated behind
                // READ_EXTERNAL_STORAGE. Claiming "true" here was the bug that made
                // the device scan fail with SecurityException on those versions.
                context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        }

        /**
         * The permission string that must be requested on this OS version.
         * READ_MEDIA_AUDIO on API 33+, READ_EXTERNAL_STORAGE below.
         */
        fun requiredPermission(): String =
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                android.Manifest.permission.READ_MEDIA_AUDIO
            } else {
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            }
    }
}
