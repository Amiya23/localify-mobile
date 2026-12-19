package com.amiya.localify.domain.repository

import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for playlists — Phase 5 expanded for CRUD, membership, ordering.
 */
interface PlaylistRepository {

    // --- Base CRUD (existing) ---
    suspend fun insert(playlist: Playlist): Long
    fun getById(id: Long): Flow<Playlist?>
    fun getAll(): Flow<List<Playlist>>
    suspend fun update(id: Long, name: String, description: String?, artworkUri: String?, dateModified: java.time.Instant): Int
    suspend fun delete(id: Long): Int

    // --- Phase 5 additions ---
    suspend fun getByIdSync(id: Long): Playlist?

    /**
     * Create a new playlist. Validates name (blank rejected, trimmed, max 100).
     * Returns Result with new id or failure reason.
     */
    suspend fun create(name: String, description: String? = null): Result<Long>

    /** Rename an existing playlist. Validates newName same rules as create. */
    suspend fun rename(id: Long, newName: String): Result<Unit>

    /** Ordered songs in playlist. */
    fun getSongs(playlistId: Long): Flow<List<Song>>
    suspend fun getSongsSync(playlistId: Long): List<Song>

    /** Add one or more songs. Skips duplicates (same playlistId+songId). Preserves order by appending. */
    suspend fun addSongs(playlistId: Long, songIds: List<Long>): AddSongsResult

    /**
     * Bulk add for whole-folder syncs. Same semantics as [addSongs] but constant-query: reads
     * existing membership once, then batch-inserts. Use this when the list may be large
     * (hundreds of folder tracks), not for small user selections.
     *
     * [knownSongIds] lets a caller that already loaded the library pass its id set in, avoiding
     * a redundant full read of the songs table. Null means "look it up".
     */
    suspend fun addSongsBulk(
        playlistId: Long,
        songIds: List<Long>,
        knownSongIds: Set<Long>? = null
    ): AddSongsResult
    suspend fun addSong(playlistId: Long, songId: Long): AddSongsResult = addSongs(playlistId, listOf(songId))

    /** Remove a song from playlist only — does not delete SongEntity or file. */
    suspend fun removeSong(playlistId: Long, songId: Long): Boolean

    suspend fun moveUp(playlistId: Long, songId: Long): Boolean
    suspend fun moveDown(playlistId: Long, songId: Long): Boolean

    // --- Folder-generated playlists ---

    /**
     * The auto-generated playlist for [folderUri], or null if it never existed or the user
     * deleted it.
     */
    suspend fun getBySourceFolderSync(folderUri: String): Playlist?

    /**
     * Create a playlist owned by [folderUri]. Name is validated and sanitized like a manual
     * playlist, so an odd folder name cannot produce a blank or over-long title.
     */
    suspend fun createForFolder(
        name: String,
        folderUri: String,
        description: String? = null
    ): Result<Long>
}

data class AddSongsResult(
    val added: Int,
    val skippedDuplicate: Int,
    val skippedMissing: Int = 0
)
