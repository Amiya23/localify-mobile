package com.amiya.localify.importer

/**
 * Pure (Android-free) decision logic for folder rescan imports (Phase 6.1).
 *
 * Semantics:
 *  - New file          → import metadata/reference (original URI preserved).
 *  - Existing URI      → skip (already in library).
 *  - Metadata changed  → not detected (SongEntity stores no size/mtime), so existing
 *                        files are always skipped rather than updated.
 *  - Non-audio files   → ignored (see SUPPORTED_EXTENSIONS).
 *  - Duplicate URI within one scan batch → first occurrence wins.
 *
 * The scan is idempotent: re-planning with an existing-set that contains the
 * previously imported URIs yields an empty import list.
 */
object FolderScanDecisions {

    /**
     * Audio extensions accepted from a scanned folder. Previously MP3-only, which
     * silently ignored every FLAC/M4A/OGG/WAV file a user had in their folder.
     */
    val SUPPORTED_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "flac", "ogg", "oga", "opus", "wav", "wave", "mp4", "3gp", "m4b"
    )

    data class Entry(val uriString: String, val fileName: String?)

    data class Plan(
        /** URIs to import, in discovery order, deduplicated. */
        val toImport: List<String>,
        /** Files whose URI is already in the library. */
        val skippedExisting: Int,
        /** Files without a supported audio extension. */
        val skippedNonAudio: Int,
        /** Duplicate URIs within the batch collapsed to first occurrence. */
        val collapsedDuplicates: Int,
        /**
         * Every supported audio URI discovered in the folder, deduplicated — newly discovered
         * AND already in the library. This is what a folder playlist is built from: the playlist
         * must mirror the folder's contents, not this run's import delta.
         */
        val audioUris: List<String> = emptyList()
    ) {
        val addedCount: Int get() = toImport.size
        val isEmpty: Boolean get() = toImport.isEmpty()
    }

    /** True when [fileName] has a supported audio extension (case-insensitive). */
    fun isSupportedAudio(fileName: String?): Boolean =
        fileName != null &&
            fileName.contains('.') &&
            fileName.substringAfterLast('.', "").lowercase() in SUPPORTED_EXTENSIONS

    /**
     * Decide which discovered files to import. [existingUris] are the localUri
     * strings already present in SongEntity.
     */
    fun plan(entries: List<Entry>, existingUris: Set<String>): Plan {
        val toImport = mutableListOf<String>()
        val audioUris = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        var skippedExisting = 0
        var skippedNonAudio = 0
        var collapsed = 0

        for (e in entries) {
            if (!isSupportedAudio(e.fileName)) {
                skippedNonAudio++
                continue
            }
            if (!seen.add(e.uriString)) {
                collapsed++
                continue
            }
            // Audio in the folder regardless of whether the library already has it.
            audioUris.add(e.uriString)
            if (e.uriString in existingUris) {
                skippedExisting++
                continue
            }
            toImport.add(e.uriString)
        }

        return Plan(
            toImport = toImport,
            skippedExisting = skippedExisting,
            skippedNonAudio = skippedNonAudio,
            collapsedDuplicates = collapsed,
            audioUris = audioUris
        )
    }

    /**
     * Map a folder's audio URIs to the song ids that will populate its playlist.
     *
     * Order follows [audioUris] (discovery order) and duplicates are collapsed. A URI with no
     * matching id is dropped: the file is in the folder but not in the library, which means the
     * import failed for it (e.g. unreadable metadata), so there is nothing to reference.
     *
     * The id map MUST come from a library read taken AFTER the import finished. Using a snapshot
     * from before the import silently yields an empty list on a folder's first scan — the exact
     * case the folder playlist exists for.
     */
    fun resolveSongIds(audioUris: List<String>, idByUri: Map<String, Long>): List<Long> =
        audioUris.mapNotNull { idByUri[it] }.distinct()
}
