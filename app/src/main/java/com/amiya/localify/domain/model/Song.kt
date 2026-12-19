package com.amiya.localify.domain.model

import java.time.Instant

/**
 * Domain model for a Song.
 */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String?,
    val albumArtist: String?,
    val durationMs: Long,
    val localUri: String,
    val artworkUri: String?,
    val mimeType: String?,
    val sourceType: String,
    val sourceReference: String?,
    val dateAdded: Instant,
    val lastPlayed: Instant?,
    val playCount: Int,
    val isFavorite: Boolean,
    /**
     * The file backing this song was not found by the last scan. Such songs are hidden
     * from every library listing but keep their history and playlist membership, so they
     * come back intact if the file reappears.
     */
    val isMissing: Boolean = false
) {
    val formattedDuration: String
        get() {
            val minutes = durationMs / 60000
            val seconds = (durationMs % 60000) / 1000
            return "%d:%02d".format(minutes, seconds)
        }
}
