package com.amiya.localify.player

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.R
import com.amiya.localify.domain.model.Song
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * ViewModel that owns playback. Hosted at Activity scope so it survives navigation.
 * Bridges MusicPlayer (Media3) ↔ Repository (favorites, history).
 */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application.localifyApp
    private val repo = app.songRepository
    val player: Media3MusicPlayer = PlayerHolder.get(application)

    val playbackState: StateFlow<PlaybackState> = player.playbackState
    val queue: StateFlow<List<Song>> = player.queue
    val currentIndex: StateFlow<Int> = player.currentIndex
    val currentSong: StateFlow<Song?> = player.currentSong
    val sleepTimerState: StateFlow<SleepTimerState> = player.sleepTimerState

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Last queue action, for the transient confirmation pill. */
    val queueNotice: StateFlow<QueueNotice?> = player.queueNotice

    /** Clear the pill once it has been shown; the player only holds the latest one. */
    fun dismissQueueNotice() { player.clearQueueNotice() }

    /**
     * Play [song]. The queue is always the full list the user is browsing, so
     * auto-advance, shuffle and repeat-all have something to act on.
     *
     * If the caller passes no queue (or a one-song queue that does not actually
     * contain the full context), fall back to the whole library instead of
     * `listOf(song)` — a one-song queue made the track loop forever and left
     * shuffle/repeat with nothing to do.
     */
    fun playSong(song: Song, queue: List<Song> = emptyList()) {
        viewModelScope.launch {
            try {
                val q = when {
                    queue.size > 1 -> queue
                    else -> {
                        // Fetch the full library; fall back to whatever we were given.
                        val all = try { repo.getAll().first() } catch (_: Exception) { emptyList() }
                        if (all.isNotEmpty()) all else if (queue.isNotEmpty()) queue else listOf(song)
                    }
                }
                // No history call here: Media3MusicPlayer records on every media item
                // transition, so a manual start and an automatic advance are handled by
                // one code path instead of two that can drift apart.
                player.playSong(song, q)
            } catch (e: Exception) { _error.value = playbackError(e) }
        }
    }

    fun playAll(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            try {
                player.playAll(songs, startIndex)
            } catch (e: Exception) { _error.value = playbackError(e) }
        }
    }

    fun togglePlayPause() { viewModelScope.launch { player.togglePlayPause() } }
    fun play() { viewModelScope.launch { player.play() } }
    fun pause() { viewModelScope.launch { player.pause() } }
    fun next() { viewModelScope.launch { player.next() } }
    fun previous() { viewModelScope.launch { player.previous() } }
    fun seekTo(ms: Long) { viewModelScope.launch { player.seekTo(ms) } }
    fun shuffle(enabled: Boolean) { viewModelScope.launch { player.setShuffle(enabled) } }
    fun cycleRepeat() {
        viewModelScope.launch {
            val next = when (player.playbackState.value.repeatMode) {
                PlaybackState.REPEAT_OFF -> PlaybackState.REPEAT_ALL
                PlaybackState.REPEAT_ALL -> PlaybackState.REPEAT_ONE
                else -> PlaybackState.REPEAT_OFF
            }
            player.setRepeatMode(next)
        }
    }
    fun removeFromQueue(index: Int) { viewModelScope.launch { player.removeFromQueue(index) } }
    fun insertIntoQueue(index: Int, song: Song) { viewModelScope.launch { player.insertAt(index, song) } }
    fun moveQueueItem(from: Int, to: Int) { viewModelScope.launch { player.moveQueueItem(from, to) } }
    fun clearQueue() { viewModelScope.launch { player.clearQueue() } }
    fun addToQueue(song: Song) { viewModelScope.launch { player.addToQueue(song) } }

    /** Insert [song] right after the current track. Starts playback when idle. */
    fun playNext(song: Song) { viewModelScope.launch { player.insertNext(song) } }

    // — Sleep timer —

    /** Pause after [minutes]. 0 cancels. */
    fun startSleepTimer(minutes: Int) { player.startSleepTimer(minutes) }
    fun sleepTimerPauseAtEndOfTrack() { player.sleepTimerPauseAtEndOfTrack() }
    fun cancelSleepTimer() { player.cancelSleepTimer() }

    fun toggleFavorite(song: Song) {
        // Derive desired state from the live player song, not the stale compose snapshot,
        // so rapid double-taps toggle correctly.
        val live = player.currentSong.value
        val newFavorite = if (live != null && live.id == song.id) !live.isFavorite else !song.isFavorite
        // 1) Immediate in-memory flip for instant UI feedback (no DB wait)
        player.setFavoriteImmediate(song.id, newFavorite)
        viewModelScope.launch {
            try { repo.setFavorite(song.id, newFavorite) }
            catch (_: Exception) {
                // Revert optimistic update on failure
                player.setFavoriteImmediate(song.id, !newFavorite)
                _error.value = getApplication<Application>()
                    .getString(R.string.favorite_update_failed)
            }
        }
    }

    fun dismissError() { _error.value = null }

    /**
     * Clear a playback error reported by the player itself (as opposed to a ViewModel
     * exception in [_error]). Needed because [PlaybackState.error] lives on the player's
     * state flow, so only the player can reset it.
     */
    fun dismissPlaybackError() { player.clearError() }

    /** Build a user-facing playback error message from a platform exception. */
    private fun playbackError(e: Exception): String {
        val app = getApplication<Application>()
        return app.getString(R.string.playback_failed, e.message ?: app.getString(R.string.err_unknown))
    }

    override fun onCleared() {
        // Do NOT release player — it is shared with service and survives ViewModel
        super.onCleared()
    }
}
