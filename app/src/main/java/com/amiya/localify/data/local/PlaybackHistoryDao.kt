package com.amiya.localify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * DAO for PlaybackHistoryEntity.
 */
@Dao
interface PlaybackHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(history: PlaybackHistoryEntity): Long

    @Query("DELETE FROM playback_history WHERE id = :id")
    suspend fun delete(id: Long): Int

    /**
     * Retention. Called after each insert so the table cannot grow without bound;
     * nothing else pruned it and every play appended a row forever.
     */
    @Query("DELETE FROM playback_history WHERE playedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: java.time.Instant): Int
}