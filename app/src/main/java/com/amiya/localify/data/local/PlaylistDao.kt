package com.amiya.localify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for PlaylistEntity.
 */
@Dao
interface PlaylistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun getById(id: Long): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getByIdSync(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists ORDER BY dateModified DESC")
    fun getAll(): Flow<List<PlaylistEntity>>

    /**
     * Find the auto-generated playlist for a folder, if it still exists.
     *
     * Returns null after the user deletes it — which is exactly how a manual deletion is
     * detected on the next rescan (see FolderPlaylistTombstones).
     */
    @Query("SELECT * FROM playlists WHERE sourceFolderUri = :folderUri LIMIT 1")
    suspend fun getBySourceFolderSync(folderUri: String): PlaylistEntity?

    @Query("UPDATE playlists SET name = :name, description = :description, artworkUri = :artworkUri, dateModified = :dateModified WHERE id = :id")
    suspend fun update(id: Long, name: String, description: String?, artworkUri: String?, dateModified: java.time.Instant): Int

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long): Int
}