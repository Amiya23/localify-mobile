package com.amiya.localify.ui.library

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.data.local.SongEntity
import com.amiya.localify.importer.AudioFileFilter
import com.amiya.localify.importer.AudioMetadataExtractor
import com.amiya.localify.importer.FolderPlaylistNaming
import com.amiya.localify.importer.FolderPlaylistTombstones
import com.amiya.localify.importer.FolderScanDecisions
import com.amiya.localify.importer.FolderScanner
import com.amiya.localify.importer.LocalAudioImporter
import com.amiya.localify.importer.MusicFolderStore
import com.amiya.localify.importer.ScanReconciliation
import com.amiya.localify.localifyApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.amiya.localify.R

/**
 * Drives recursive music-folder rescan (Phase 6.1).
 *
 * Flow: user authorizes a folder once via SAF OpenDocumentTree → the tree URI is
 * persisted (MusicFolderStore) and rescannable after restart → each scan walks the
 * tree read-only (FolderScanner), decides new-vs-existing purely in memory
 * (FolderScanDecisions), and imports new files through the existing zero-copy
 * LocalAudioImporter (original URI referenced, metadata extracted, no audio copied).
 *
 * The scan is idempotent: already-imported URIs are skipped; missing files are
 * never deleted.
 */
class FolderScanViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val importer by lazy { LocalAudioImporter(app, app.localifyApp.songRepository) }
    private val folderStore by lazy { MusicFolderStore(app) }
    private val scanner by lazy { FolderScanner(app) }
    private val tombstones by lazy { FolderPlaylistTombstones(app) }

    sealed class FolderScanState {
        data object Idle : FolderScanState()
        data class Running(val progress: LocalAudioImporter.ImportProgress) : FolderScanState()
        data class Completed(
            val result: LocalAudioImporter.ImportResult,
            val manual: Boolean
        ) : FolderScanState()

        data class Failed(val error: String) : FolderScanState()
    }

    private val _state = MutableStateFlow<FolderScanState>(FolderScanState.Idle)
    val state: StateFlow<FolderScanState> = _state.asStateFlow()

    private val _needsAuthorization = MutableStateFlow(false)
    /** True when a scan was requested but no folder has been authorized yet. */
    val needsAuthorization: StateFlow<Boolean> = _needsAuthorization.asStateFlow()

    /**
     * Guards against overlapping scans. Must NOT be derived from [FolderScanState.Running]:
     * a background rescan deliberately never publishes Running (it would flash the import
     * banner on every Library open), yet it still has to block a second scan from starting.
     */
    private var scanInFlight = false

    /** Manual "Scan for new music" action from the Library menu. */
    fun requestScan() {
        // If a background rescan is already walking this same folder, the request is effectively
        // already being served — it is the same scan, just without the progress banner.
        if (scanInFlight) return
        viewModelScope.launch {
            val folder = folderStore.getFolderUri()
            if (folder == null) {
                _needsAuthorization.value = true
                return@launch
            }
            // A stored URI is not proof of access: the grant can be revoked (cleared data,
            // restored backup). Ask for the folder again instead of scanning nothing.
            val treeUri = Uri.parse(folder)
            if (folderAccessAvailable(treeUri)) {
                runScan(treeUri, manual = true)
            } else {
                _needsAuthorization.value = true
            }
        }
    }

    /** Lightweight rescan when the Library is opened — only when authorized + idle. */
    fun rescanIfAuthorized() {
        if (scanInFlight) return
        viewModelScope.launch {
            val folder = folderStore.getFolderUri() ?: return@launch
            val treeUri = Uri.parse(folder)
            if (!folderAccessAvailable(treeUri)) {
                // Every song from this folder is unplayable until the grant comes back. Say so
                // once per Library visit rather than reporting a successful scan of 0 files.
                _state.value = FolderScanState.Failed(app.getString(R.string.folder_access_expired))
                return@launch
            }
            runScan(treeUri, manual = false)
        }
    }

    /**
     * True when [treeUri] can still be read.
     *
     * The persisted grant is checked first because it is cheap. When it is absent the folder
     * may still be usable for this session (providers that reject persistable grants), so probe
     * the provider before deciding access was lost.
     */
    private suspend fun folderAccessAvailable(treeUri: Uri): Boolean {
        if (app.contentResolver.persistedUriPermissions.any {
                it.isReadPermission && it.uri == treeUri
            }
        ) {
            return true
        }
        return withContext(Dispatchers.IO) {
            try {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri, DocumentsContract.getTreeDocumentId(treeUri)
                )
                app.contentResolver.query(
                    childrenUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                    null, null, null
                )?.use { it.moveToFirst() }
                true
            } catch (_: SecurityException) {
                false
            } catch (_: Exception) {
                // Unknown failure (provider quirks): do not nag about permissions.
                true
            }
        }
    }

    /** Consume the authorization request after the UI has launched the tree picker. */
    fun consumeAuthorizationRequest() {
        _needsAuthorization.value = false
    }

    /**
     * Result of OpenDocumentTree. Persists a read grant for the tree and the URI
     * itself, then starts the first scan of the newly authorized folder.
     */
    fun onFolderAuthorized(treeUri: Uri?) {
        _needsAuthorization.value = false
        if (treeUri == null) return
        viewModelScope.launch {
            try {
                app.contentResolver.takePersistableUriPermission(
                    treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Provider may not offer persistable grants — folder works for this session.
            }
            folderStore.setFolderUri(treeUri.toString())
            runScan(treeUri, manual = true)
        }
    }

    fun reset() {
        if (!scanInFlight) _state.value = FolderScanState.Idle
    }

    private suspend fun runScan(folderUri: Uri, manual: Boolean) {
        if (scanInFlight) return
        scanInFlight = true
        // Only a user-initiated scan owns the progress banner. A background rescan fires on every
        // Library open; emitting Running there would flash "Importing music" each time even when
        // the folder holds nothing new.
        fun reportProgress(progress: LocalAudioImporter.ImportProgress) {
            if (manual) _state.value = FolderScanState.Running(progress)
        }
        reportProgress(LocalAudioImporter.ImportProgress(0, 0, 0, 0, 0))
        try {
            // 1. Read-only recursive discovery (original URIs, no content reads). Recordings
            //    inside the folder are dropped before planning: the extension check alone
            //    would accept a WhatsApp voice note that happens to sit in /Music.
            val entries = withContext(Dispatchers.IO) { scanner.discoverFiles(folderUri) }
                .filterNot { AudioFileFilter.isExcludedPath(it.uriString) }
            // 2. Load the library once, then derive both the existing-URI set and the
            //    URI→id map from it. Reading the whole songs table twice per scan (this runs
            //    on every Library open) would be pure waste.
            val librarySongs = withContext(Dispatchers.IO) {
                app.localifyApp.database.songDao().getAllSync()
            }
            val existingUris = librarySongs.mapTo(HashSet()) { it.localUri }
            // 3. Pure new-vs-existing decision against the current library.
            val plan = FolderScanDecisions.plan(entries, existingUris)
            // 3b. Files that vanished from this folder are hidden (not deleted) so the
            //     library stops listing songs that cannot play. Skipped entirely when
            //     discovery returned nothing: a revoked SAF grant looks identical to
            //     "every file was deleted", and hiding the whole folder would be wrong.
            val discoveredUris = entries.mapTo(HashSet()) { it.uriString }
            reconcileFolder(folderUri, librarySongs, discoveredUris, entries.isNotEmpty())
            // 4. Zero-copy import of new files only, through the existing importer.
            val result = if (plan.toImport.isEmpty()) {
                // Nothing new: total counts only audio files considered (new + already present).
                LocalAudioImporter.ImportResult(
                    total = plan.toImport.size + plan.skippedExisting,
                    added = 0, duplicates = plan.skippedExisting, failed = 0,
                    failures = emptyList()
                )
            } else {
                importer.importUris(plan.toImport.map { Uri.parse(it) }) { progress ->
                    reportProgress(progress)
                }
            }
            // 4b. Re-read the library AFTER importing. The list loaded in step 2 was taken
            //     before any file was imported, so newly added songs are missing from it and
            //     resolving folder URIs against it would build an empty playlist on the very
            //     first scan — exactly the case the feature exists for.
            val songsForPlaylist = if (plan.toImport.isEmpty()) {
                librarySongs
            } else {
                withContext(Dispatchers.IO) { app.localifyApp.database.songDao().getAllSync() }
            }
            // 5. Make the folder itself a playlist, holding every audio file in it — not just
            //    the ones imported on this run. Runs even when nothing was imported, so a
            //    rescan of an already-imported folder still fills in the playlist.
            syncFolderPlaylist(folderUri, plan, songsForPlaylist)
            _state.value = FolderScanState.Completed(result, manual)
        } catch (e: Exception) {
            _state.value = FolderScanState.Failed(e.message ?: getApplication<Application>().getString(R.string.folder_scan_failed))
        } finally {
            scanInFlight = false
        }
    }

    /**
     * Hide songs that were imported from [folderUri] but no longer exist in it, and
     * un-hide ones that came back.
     *
     * Scoped by the tree URI prefix: this scan walked one folder, so songs from anywhere
     * else must not be touched. [granted] is false when discovery found nothing at all,
     * which is also what a revoked permission looks like — in that case nothing is
     * planned, because hiding a whole library over an expired grant would be far worse
     * than missing a deletion.
     */
    private suspend fun reconcileFolder(
        folderUri: Uri,
        librarySongs: List<SongEntity>,
        discoveredUris: Set<String>,
        granted: Boolean
    ) {
        try {
            val treePrefix = folderUri.toString()
            val rows = librarySongs.map {
                ScanReconciliation.LibraryRow(
                    id = it.id,
                    title = it.title,
                    localUri = it.localUri,
                    sourceType = it.sourceType,
                    isMissing = it.isMissing,
                    artist = it.artist,
                    album = it.album,
                    albumArtist = it.albumArtist,
                    durationMs = it.durationMs,
                    mimeType = it.mimeType
                )
            }

            // Tags are only re-read for songs that are still present and were already in
            // the library — a file the user re-tagged should show its new title without
            // being removed and re-added (which would lose its play count).
            val freshMetadata = if (!granted) {
                emptyMap()
            } else {
                withContext(Dispatchers.IO) {
                    rows.filter { it.localUri in discoveredUris && !it.isMissing }
                        .mapNotNull { row ->
                            try {
                                val meta = AudioMetadataExtractor.extract(app, Uri.parse(row.localUri))
                                row.localUri to ScanReconciliation.FreshMetadata(
                                    title = meta.title,
                                    artist = meta.artist,
                                    album = meta.album,
                                    albumArtist = meta.albumArtist,
                                    durationMs = meta.durationMs,
                                    mimeType = meta.mimeType
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                        .toMap()
                }
            }

            val plan = ScanReconciliation.planForFolderScan(
                libraryRows = rows,
                discoveredUris = discoveredUris,
                treePrefix = treePrefix,
                granted = granted,
                freshMetadata = freshMetadata
            )
            if (plan.isEmpty()) return

            val repo = app.localifyApp.songRepository
            repo.markMissing(plan.filterIsInstance<ScanReconciliation.Action.MarkMissing>().map { it.songId })
            plan.filterIsInstance<ScanReconciliation.Action.Restore>().forEach {
                repo.clearMissing(it.songId)
            }
            plan.filterIsInstance<ScanReconciliation.Action.RefreshMetadata>().forEach { action ->
                repo.updateMetadata(
                    id = action.songId,
                    title = action.title,
                    artist = action.artist,
                    album = action.album,
                    albumArtist = action.albumArtist,
                    durationMs = action.durationMs,
                    mimeType = action.mimeType
                )
            }
        } catch (_: Exception) {
            // Housekeeping only: a scan that imported successfully must not fail here.
        }
    }

    /**
     * Ensure the imported folder has exactly one playlist containing every audio file in it.
     *
     * Song identity is resolved by localUri, so a song that was already in the library from an
     * earlier import is included too — the playlist reflects the folder's contents, not this
     * run's delta.
     *
     * Honors manual deletion: if the user deleted the auto-generated playlist, a tombstone is
     * consulted and the playlist is not recreated.
     *
     * Best-effort by design. A playlist problem must never turn a successful import into a
     * failure, so everything is caught and only the import result is surfaced.
     */
    private suspend fun syncFolderPlaylist(
        folderUri: Uri,
        plan: FolderScanDecisions.Plan,
        librarySongs: List<SongEntity>
    ) {
        try {
            val folderKey = folderUri.toString()
            val playlistRepo = app.localifyApp.playlistRepository
            val dismissed = tombstones.getDismissed()

            val existingId = playlistRepo.getBySourceFolderSync(folderKey)?.id
            val action = FolderPlaylistNaming.decide(
                folderUri = folderKey,
                documentId = safeTreeDocumentId(folderUri),
                existingPlaylistIdForFolder = existingId,
                dismissedFolders = dismissed
            )
            if (action is FolderPlaylistNaming.Action.SkipDismissed) return

            // Resolve every audio URI in this folder to a song id using the list already loaded
            // for the scan. Songs present in the folder but absent from the library are skipped;
            // they were never imported (e.g. a failed metadata read).
            val idByUri = librarySongs.associate { it.localUri to it.id }
            val folderSongIds = FolderScanDecisions.resolveSongIds(plan.audioUris, idByUri)

            // Nothing playable resolved. Do NOT create an empty playlist: this happens when the
            // folder holds no audio, when every file failed to import, and — importantly — when
            // the SAF grant was revoked so discovery returned nothing. Creating a named-but-empty
            // playlist in those cases is worse than doing nothing.
            if (folderSongIds.isEmpty()) return

            val playlistId = when (action) {
                is FolderPlaylistNaming.Action.Append -> action.playlistId
                is FolderPlaylistNaming.Action.Create -> {
                    val created = playlistRepo.createForFolder(action.name, folderKey)
                    created.getOrElse { return }
                }
                FolderPlaylistNaming.Action.SkipDismissed -> return
            }

            if (folderSongIds.isNotEmpty()) {
                playlistRepo.addSongsBulk(playlistId, folderSongIds, idByUri.values.toSet())
            }
        } catch (_: Exception) {
            // A folder playlist is a convenience; the import itself already succeeded.
        }
    }

    /** SAF tree document id, or null when the URI is not a tree URI. */
    private fun safeTreeDocumentId(treeUri: Uri): String? = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (_: Exception) {
        null
    }
}
