package com.amiya.localify.domain.model

import java.time.Instant

/**
 * Domain model for a Playlist.
 *
 * [sourceFolderUri] is non-null only for playlists auto-created from an imported folder; it is
 * the SAF tree URI that identifies the folder. Null means a hand-made playlist.
 */
data class Playlist(
    val id: Long,
    val name: String,
    val description: String?,
    val artworkUri: String?,
    val dateCreated: Instant,
    val dateModified: Instant,
    val sourceFolderUri: String? = null
)
