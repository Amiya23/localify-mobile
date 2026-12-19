package com.amiya.localify.importer

/**
 * Pure decisions for reconciling the library against what a scan actually found.
 *
 * Extracted from the scanners so the rules can be unit-tested without a device: the
 * surrounding code only walks cursors and writes rows, the judgement lives here.
 */
object ScanReconciliation {

    /**
     * What should happen to one existing library row after a scan.
     */
    sealed class Action {
        /**
         * The file is gone. Hide the row but keep its history, favorites and playlist
         * membership, so a file that comes back (remounted SD card, restored backup)
         * heals instead of reappearing as a new song with no play count.
         */
        data class MarkMissing(val songId: Long, val title: String) : Action()

        /**
         * The file is still there but its tags changed. Refresh the descriptive fields.
         * [reason] is only used for logging.
         */
        data class RefreshMetadata(
            val songId: Long,
            val title: String,
            val artist: String,
            val album: String?,
            val albumArtist: String?,
            val durationMs: Long,
            val mimeType: String?
        ) : Action()

        /**
         * The file is back after being flagged missing. Un-hide it; the tags are left
         * alone because they are already the ones the user saw before.
         */
        data class Restore(val songId: Long, val title: String) : Action()
    }

    /**
     * Plan for a full device (MediaStore) scan.
     *
     * Only rows that this scan is authoritative for are considered: songs imported
     * through the folder picker live behind a SAF tree URI and are invisible to a
     * MediaStore walk, so flagging them missing would wipe a folder library the user
     * never asked to touch. [scannedSourceTypes] names the source types the scan covers.
     *
     * A row counts as present when its own URI was seen. Rows imported through another
     * path that merely describe the same audio file are left alone: the same track can
     * legitimately exist under both a SAF and a MediaStore URI.
     */
    fun planForDeviceScan(
        libraryRows: List<LibraryRow>,
        scannedUris: Set<String>,
        scannedSourceTypes: Set<String> = setOf("media_store")
    ): List<Action> {
        val actions = mutableListOf<Action>()
        for (row in libraryRows) {
            if (row.sourceType !in scannedSourceTypes) continue
            val present = row.localUri in scannedUris
            when {
                present && row.isMissing -> actions += Action.Restore(row.id, row.title)
                !present && !row.isMissing -> actions += Action.MarkMissing(row.id, row.title)
                else -> Unit
            }
        }
        return actions
    }

    /**
     * Plan for a folder (SAF) rescan.
     *
     * Only rows belonging to [treePrefix] are in scope — the scan walks one folder, so
     * it must never touch songs from elsewhere. [discoveredUris] is what the walk found
     * *including* files that were already in the library, which is what makes
     * "still present" distinguishable from "deleted from the folder".
     *
     * [granted] is false when the SAF permission was revoked or the tree could not be
     * read. Discovery then returns nothing, which would look exactly like "every file
     * was deleted" — so nothing is planned at all. Hiding a whole library because a
     * permission expired is far worse than missing a deletion.
     *
     * [freshMetadata] maps a URI to the tags read for it during this scan. Rows present
     * with changed tags produce [Action.RefreshMetadata]; absent URIs are simply not in
     * the map, so they cannot be refreshed by accident.
     */
    fun planForFolderScan(
        libraryRows: List<LibraryRow>,
        discoveredUris: Set<String>,
        treePrefix: String,
        granted: Boolean = true,
        freshMetadata: Map<String, FreshMetadata> = emptyMap()
    ): List<Action> {
        if (!granted) return emptyList()
        val actions = mutableListOf<Action>()
        for (row in libraryRows) {
            if (!row.localUri.startsWith(treePrefix)) continue
            val present = row.localUri in discoveredUris
            when {
                present && row.isMissing -> actions += Action.Restore(row.id, row.title)
                !present && !row.isMissing -> actions += Action.MarkMissing(row.id, row.title)
                present -> {
                    val fresh = freshMetadata[row.localUri] ?: continue
                    if (metadataChanged(row.snapshot(), fresh.snapshot)) {
                        actions += Action.RefreshMetadata(
                            songId = row.id,
                            title = fresh.title,
                            artist = fresh.artist,
                            album = fresh.album,
                            albumArtist = fresh.albumArtist,
                            durationMs = fresh.durationMs,
                            mimeType = fresh.mimeType
                        )
                    }
                }
                else -> Unit
            }
        }
        return actions
    }

    /**
     * True when the freshly read tags differ from the stored ones in a way the user can
     * see. Compared case-sensitively: a re-tagged file that changes only capitalisation
     * is still a change worth showing.
     *
     * Duration is compared with [durationToleranceMs] because re-encoding the same audio
     * can shift it by a few milliseconds without the track being different.
     */
    fun metadataChanged(
        existing: MetadataSnapshot,
        fresh: MetadataSnapshot,
        durationToleranceMs: Long = 1_000L
    ): Boolean {
        if (existing.title != fresh.title) return true
        if (existing.artist != fresh.artist) return true
        if (existing.album != fresh.album) return true
        if (existing.albumArtist != fresh.albumArtist) return true
        if (kotlin.math.abs(existing.durationMs - fresh.durationMs) > durationToleranceMs) return true
        return false
    }

    /** Minimal view of a stored song, so this file stays free of Room and Android types. */
    data class LibraryRow(
        val id: Long,
        val title: String,
        val localUri: String,
        val sourceType: String,
        val isMissing: Boolean,
        val artist: String = "",
        val album: String? = null,
        val albumArtist: String? = null,
        val durationMs: Long = 0L,
        val mimeType: String? = null
    ) {
        /** The tag fields a refresh is allowed to overwrite. */
        fun snapshot(): MetadataSnapshot = MetadataSnapshot(
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            durationMs = durationMs
        )
    }

    /** The tag fields that a refresh may overwrite. */
    data class MetadataSnapshot(
        val title: String,
        val artist: String,
        val album: String?,
        val albumArtist: String?,
        val durationMs: Long
    )

    /** Tags read from a file during this scan, plus the fields a refresh writes. */
    data class FreshMetadata(
        val title: String,
        val artist: String,
        val album: String?,
        val albumArtist: String?,
        val durationMs: Long,
        val mimeType: String? = null
    ) {
        val snapshot: MetadataSnapshot
            get() = MetadataSnapshot(title, artist, album, albumArtist, durationMs)
    }
}
