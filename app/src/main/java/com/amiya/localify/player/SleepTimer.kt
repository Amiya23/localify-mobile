package com.amiya.localify.player

import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Sleep timer with two modes, matching how people actually fall asleep to music:
 *
 *  - [start] a fixed duration (15/30/45/60 min): pause when it elapses.
 *  - [pauseAtEndOfTrack]: finish the current song, then pause. Used when the
 *    remaining time is unknown or the user wants the album to end cleanly.
 *
 * State is exposed as a StateFlow so the UI can show a live countdown. The timer
 * only pauses playback — it never releases the player, so the notification stays
 * and the user can resume by pressing play.
 */
class SleepTimer(
    private val scope: CoroutineScope,
    private val playerProvider: () -> Player?
) {

    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var timerJob: Job? = null

    /** Pause after [minutes] from now. Passing 0 or a negative value cancels. */
    fun start(minutes: Int) {
        cancel()
        if (minutes <= 0) return
        val durationMs = minutes * 60_000L
        val endAt = System.currentTimeMillis() + durationMs
        _state.value = SleepTimerState(
            isActive = true,
            endsAtEpochMs = endAt,
            remainingMs = durationMs,
            pauseAtEndOfTrack = false
        )
        timerJob = scope.launch {
            // Tick every second so the countdown in the UI is smooth, and pause
            // exactly when the deadline passes rather than up to a minute late.
            while (true) {
                val remaining = endAt - System.currentTimeMillis()
                if (remaining <= 0) break
                _state.value = _state.value.copy(remainingMs = remaining)
                delay(1_000L.coerceAtMost(remaining))
            }
            playerProvider()?.pause()
            _state.value = SleepTimerState()
        }
    }

    /** Pause when the current track finishes. */
    fun pauseAtEndOfTrack() {
        cancel()
        _state.value = SleepTimerState(isActive = true, pauseAtEndOfTrack = true)
    }

    /**
     * Called from the player's media-item transition listener. Pauses if the user
     * chose "pause at end of track"; harmless otherwise.
     */
    fun onTrackTransition() {
        if (!_state.value.pauseAtEndOfTrack) return
        playerProvider()?.pause()
        _state.value = SleepTimerState()
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _state.value = SleepTimerState()
    }
}

/**
 * @param remainingMs only meaningful in fixed-duration mode; it counts down to 0.
 * @param endsAtEpochMs wall-clock deadline, useful for "pauses at 23:40" labels.
 */
data class SleepTimerState(
    val isActive: Boolean = false,
    val endsAtEpochMs: Long = 0L,
    val remainingMs: Long = 0L,
    val pauseAtEndOfTrack: Boolean = false
) {
    /** "24:13" style countdown, or null when not counting down. */
    val formattedRemaining: String?
        get() {
            if (!isActive || pauseAtEndOfTrack) return null
            val totalSeconds = (remainingMs / 1000).coerceAtLeast(0)
            return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
        }
}
