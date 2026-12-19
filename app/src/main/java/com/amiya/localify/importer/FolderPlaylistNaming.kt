package com.amiya.localify.importer

/**
 * Pure (Android-free) naming and decision logic for auto-generated folder playlists.
 *
 * Kept free of android.* so it is fully unit-testable on the JVM: the SAF document id is passed
 * in as a plain string, extracted by the caller via DocumentsContract.getTreeDocumentId.
 */
object FolderPlaylistNaming {

    /** Shown when a folder's name cannot be derived (e.g. the storage root). */
    const val FALLBACK_NAME = "Music"

    /**
     * Derive a playlist name from a SAF document id.
     *
     * Document ids look like `primary:Music/Chill Mix`, `home:Documents/Albums/2019`, or just
     * `primary:` for a storage root. The playlist takes the LAST path segment, because that is
     * the folder the user actually picked.
     */
    fun playlistNameFor(documentId: String?): String {
        if (documentId.isNullOrBlank()) return FALLBACK_NAME

        // Strip the volume prefix ("primary:", "home:", "1B0F-3A2E:"). Only the first colon is
        // the volume separator; a colon inside a folder name must survive.
        val withoutVolume = documentId.substringAfter(':', missingDelimiterValue = documentId)
        val path = withoutVolume.trim('/')

        val last = path.substringAfterLast('/', missingDelimiterValue = path).trim()
        if (last.isNotEmpty()) return last

        // Root of a volume: "primary:" → no folder name at all.
        return FALLBACK_NAME
    }

    /** What the scan should do with a folder's playlist. */
    sealed class Action {
        /** A playlist for this folder exists — add the folder's songs to it. */
        data class Append(val playlistId: Long) : Action()

        /** No playlist yet — create one with this name, then add the folder's songs. */
        data class Create(val name: String) : Action()

        /**
         * The user deleted this folder's playlist on purpose. Do not recreate it.
         * This is the "respect manual deletion" rule.
         */
        data object SkipDismissed : Action()
    }

    /**
     * Decide what to do for [folderUri].
     *
     * Order matters: an existing playlist always wins over a tombstone. If the user deletes the
     * playlist and later re-imports the folder we skip, but if a playlist with that folder still
     * exists (e.g. the tombstone is stale) we keep filling it rather than creating a second one.
     */
    fun decide(
        folderUri: String,
        documentId: String?,
        existingPlaylistIdForFolder: Long?,
        dismissedFolders: Set<String>
    ): Action = when {
        existingPlaylistIdForFolder != null -> Action.Append(existingPlaylistIdForFolder)
        folderUri in dismissedFolders -> Action.SkipDismissed
        else -> Action.Create(playlistNameFor(documentId))
    }
}
