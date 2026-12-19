package com.amiya.localify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * DAO for PlaylistSongEntity.
 */
@Dao
interface PlaylistSongDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlistSong: PlaylistSongEntity): Long

    /**
     * Batch insert that never overwrites an existing membership row.
     *
     * REPLACE would, on a (playlistId, songId) conflict, delete the old row and insert a
     * new one — silently moving the song to a new position. Bulk folder syncs must not
     * reorder a playlist the user has curated, so they use this instead.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(playlistSongs: List<PlaylistSongEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(playlistSong: PlaylistSongEntity): Long

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position")
    fun getByPlaylistId(playlistId: Long): Flow<List<PlaylistSongEntity>>

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position")
    suspend fun getByPlaylistIdSync(playlistId: Long): List<PlaylistSongEntity>

    @Query("SELECT s.* FROM songs s INNER JOIN playlist_songs ps ON s.id = ps.songId WHERE ps.playlistId = :playlistId AND s.isMissing = 0 ORDER BY ps.position")
    fun getSongsByPlaylistId(playlistId: Long): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s INNER JOIN playlist_songs ps ON s.id = ps.songId WHERE ps.playlistId = :playlistId AND s.isMissing = 0 ORDER BY ps.position")
    suspend fun getSongsByPlaylistIdSync(playlistId: Long): List<SongEntity>

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun exists(playlistId: Long, songId: Long): Int

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSong(playlistId: Long, songId: Long): Int

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylist(playlistId: Long): Int

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updatePosition(playlistId: Long, songId: Long, position: Int): Int

    @Query("SELECT MAX(position) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int?

    /** Song ids already in the playlist — lets a bulk add skip per-row existence checks. */
    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getSongIdsSync(playlistId: Long): List<Long>

    /**
     * Atomically reassign positions to a contiguous 0..n-1 sequence within a playlist
     * according to [orderedSongIds]. Wrapped in [Transaction] so the position field is
     * never observed in an intermediate state, guaranteeing no duplicate positions
     * and deterministic ordering across reads.
     *
     * Returns true if every id in [orderedSongIds] is actually a member of the playlist
     * and was reassigned; false otherwise (in which case the playlist is left untouched).
     */
    @Transaction
    suspend fun reorderWithinPlaylist(playlistId: Long, orderedSongIds: List<Long>): Boolean {
        // Validate the plan matches the actual membership of the playlist. This guards
        // against a partial plan that would otherwise leave one row's position unchanged
        // and create a gap or duplicate.
        val current = getByPlaylistIdSync(playlistId)
        val currentIds = current.map { it.songId }.toSet()
        if (orderedSongIds.toSet() != currentIds) return false
        if (orderedSongIds.size != currentIds.size) return false
        // Single contiguous rewrite 0..n-1. The whole body runs inside a Room transaction,
        // so external readers either see the pre-call or post-call state; positions are
        // never observed in an intermediate state.
        orderedSongIds.forEachIndexed { idx, sid ->
            updatePosition(playlistId, sid, idx)
        }
        return true
    }
}
