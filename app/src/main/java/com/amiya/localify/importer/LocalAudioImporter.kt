package com.amiya.localify.importer

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.amiya.localify.data.repository.SongRepositoryImpl
import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Handles import of local audio files selected via SAF picker.
 * - Persists URI permission so files remain playable after restart
 * - Reads metadata via AudioMetadataExtractor
 * - Deduplicates by localUri (content Uri string)
 * - Runs on IO dispatcher; never blocks main thread
 */
class LocalAudioImporter(
    private val context: Context,
    private val songRepository: SongRepositoryImpl
) {

    data class ImportProgress(
        val total: Int,
        val processed: Int,
        val added: Int,
        val duplicates: Int,
        val failed: Int
    )

    data class ImportResult(
        val total: Int,
        val added: Int,
        val duplicates: Int,
        val failed: Int,
        val failures: List<String> = emptyList()
    )

    sealed class ImportState {
        data object Idle : ImportState()
        data class Running(val progress: ImportProgress) : ImportState()
        data class Completed(val result: ImportResult) : ImportState()
    }

    /**
     * Import a list of content Uris. Returns ImportResult.
     * Optionally reports progress via onProgress callback.
     */
    suspend fun importUris(
        uris: List<Uri>,
        onProgress: ((ImportProgress) -> Unit)? = null
    ): ImportResult = withContext(Dispatchers.IO) {
        var added = 0
        var duplicates = 0
        var failed = 0
        val failures = mutableListOf<String>()
        val total = uris.size

        fun emit(processed: Int) {
            onProgress?.invoke(ImportProgress(total, processed, added, duplicates, failed))
        }

        uris.forEachIndexed { index, uri ->
            try {
                val uriString = uri.toString()

                // Persist the grant before the duplicate check: a library restored from a
                // backup keeps the song rows but not the URI grants, so re-selecting an
                // already imported file is exactly what has to repair access to it.
                persistPermission(uri)

                // Duplicate check — but self-heal missing artwork instead of
                // silently skipping (artwork may have been purged from the old
                // cache dir, leaving a dangling file:// URI).
                val existing = songRepository.findByUri(uriString)
                if (existing != null) {
                    duplicates++
                    if (AudioMetadataExtractor.isArtworkMissing(existing.artworkUri)) {
                        try {
                            val meta = AudioMetadataExtractor.extract(context, uri)
                            if (meta.artworkUri != null) {
                                songRepository.updateArtwork(existing.id, meta.artworkUri)
                            }
                        } catch (_: Exception) {}
                    }
                    emit(index + 1)
                    return@forEachIndexed
                }

                // Extract metadata
                val meta = AudioMetadataExtractor.extract(context, uri)

                val song = Song(
                    id = 0,
                    title = meta.title,
                    artist = meta.artist,
                    album = meta.album,
                    albumArtist = meta.albumArtist,
                    durationMs = meta.durationMs,
                    localUri = uriString,
                    artworkUri = meta.artworkUri,
                    mimeType = meta.mimeType,
                    sourceType = "local",
                    sourceReference = null,
                    dateAdded = Instant.now(),
                    lastPlayed = null,
                    playCount = 0,
                    isFavorite = false
                )
                songRepository.insert(song)
                added++
            } catch (e: Exception) {
                failed++
                failures.add("${uri}: ${e.message ?: e::class.simpleName}")
            }
            emit(index + 1)
        }

        ImportResult(total, added, duplicates, failed, failures)
    }

    private fun persistPermission(uri: Uri) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            // Not all providers support persistable permissions — file remains playable for session
        } catch (_: Exception) {}
    }
}
