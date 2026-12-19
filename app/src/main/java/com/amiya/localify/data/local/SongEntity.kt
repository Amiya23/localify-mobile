package com.amiya.localify.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "songs",
    indices = [Index(value = ["localUri"], unique = false)]
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val dateAdded: Instant = Instant.now(),
    val lastPlayed: Instant?,
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    /**
     * True when the last scan could not find this song's file any more.
     *
     * The row is kept (not deleted) on purpose: favorites, play counts, history and
     * playlist memberships are attached to it, and a file that comes back — a remounted
     * SD card, a restored backup, a re-granted folder — must heal itself instead of
     * reappearing as a brand new entry with no history.
     *
     * Library queries filter these rows out, so a deleted file disappears from the UI
     * immediately without destroying user data.
     */
    val isMissing: Boolean = false
) {
    fun toDomain(): com.amiya.localify.domain.model.Song = com.amiya.localify.domain.model.Song(
        id = id, title = title, artist = artist, album = album, albumArtist = albumArtist,
        durationMs = durationMs, localUri = localUri, artworkUri = artworkUri,
        mimeType = mimeType, sourceType = sourceType, sourceReference = sourceReference,
        dateAdded = dateAdded, lastPlayed = lastPlayed, playCount = playCount,
        isFavorite = isFavorite, isMissing = isMissing
    )
}
