package com.amiya.localify.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * A playlist.
 *
 * [sourceFolderUri] is null for every playlist the user created by hand. It is set only for
 * playlists generated from an imported folder, and holds the SAF tree URI of that folder so a
 * rescan can find the same playlist again instead of creating a duplicate.
 *
 * Deliberately NOT a unique index. `@Insert(onConflict = REPLACE)` on a unique conflict deletes
 * the old row first, and playlist_songs cascades on playlistId — that would silently wipe every
 * membership in the playlist. Uniqueness is enforced by lookup-then-insert in
 * PlaylistRepositoryImpl.createForFolder instead.
 */
@Entity(
    tableName = "playlists",
    indices = [Index("sourceFolderUri")]
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String?,
    val artworkUri: String?,
    val dateCreated: Instant = Instant.now(),
    val dateModified: Instant = Instant.now(),
    val sourceFolderUri: String? = null
)
