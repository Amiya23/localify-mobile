package com.amiya.localify.player

import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

/**
 * Player abstraction — UI interacts with this, not Media3 directly.
 */
interface MusicPlayer {

    /** Current playback state (isPlaying, position, duration, shuffle, repeat, error) */
    val playbackState: StateFlow<PlaybackState>

    /** Current queue as domain Songs */
    val queue: StateFlow<List<Song>>

    /** Current index in queue, -1 if none */
    val currentIndex: StateFlow<Int>

    /** Current track — null if queue empty */
    val currentSong: StateFlow<Song?>

    /** Sleep timer state (countdown or "pause at end of track") */
    val sleepTimerState: StateFlow<SleepTimerState>

    // Controls
    suspend fun play()
    suspend fun pause()
    suspend fun togglePlayPause()
    suspend fun seekTo(positionMs: Long)
    suspend fun next()
    suspend fun previous()
    suspend fun setShuffle(enabled: Boolean)
    suspend fun setRepeatMode(repeatMode: Int)

    // Sleep timer
    fun startSleepTimer(minutes: Int)
    fun sleepTimerPauseAtEndOfTrack()
    fun cancelSleepTimer()

    // Queue
    suspend fun setQueue(songs: List<Song>, startIndex: Int = 0)
    suspend fun playSong(song: Song, queue: List<Song> = emptyList())
    suspend fun playAll(songs: List<Song>, startIndex: Int = 0)
    suspend fun addToQueue(song: Song)

    /** Insert [song] directly after the current track, so it plays next. */
    suspend fun insertNext(song: Song)

    suspend fun removeFromQueue(index: Int)

    /** Put [song] back at [index] (clamped to the queue). Used to undo [removeFromQueue]. */
    suspend fun insertAt(index: Int, song: Song)
    suspend fun clearQueue()

    suspend fun moveQueueItem(fromIndex: Int, toIndex: Int)
}

/**
 * Playback state exposed to UI — no Media3 types.
 */
data class PlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedPositionMs: Long = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = REPEAT_OFF,
    val error: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0) currentPositionMs.toFloat() / durationMs else 0f

    companion object {
        const val REPEAT_OFF = 0
        const val REPEAT_ONE = 1
        const val REPEAT_ALL = 2
    }
}
