package com.amiya.localify.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the playback additions: sleep timer state and the
 * previous/restart threshold.
 *
 * The ExoPlayer-dependent behaviour (audio focus, becoming-noisy, wake lock) can
 * only be verified on a device — these tests cover the decisions we make around
 * it, which is where the bugs were.
 */
class PlaybackSessionTest {

    // ---- Sleep timer state ----

    @Test
    fun sleepTimerState_inactiveByDefault() {
        val state = SleepTimerState()
        assertFalse(state.isActive)
        assertNull(state.formattedRemaining)
    }

    @Test
    fun sleepTimerState_formatsCountdownAsMinutesSeconds() {
        val state = SleepTimerState(isActive = true, remainingMs = 24 * 60_000L + 13_000L)
        assertEquals("24:13", state.formattedRemaining)
    }

    @Test
    fun sleepTimerState_padsSecondsBelowTen() {
        val state = SleepTimerState(isActive = true, remainingMs = 5 * 60_000L + 7_000L)
        assertEquals("5:07", state.formattedRemaining)
    }

    @Test
    fun sleepTimerState_clampsNegativeRemainingToZero() {
        // The tick loop can overshoot the deadline by a few ms before it breaks out.
        val state = SleepTimerState(isActive = true, remainingMs = -250L)
        assertEquals("0:00", state.formattedRemaining)
    }

    @Test
    fun sleepTimerState_endOfTrackModeHasNoCountdown() {
        // "Pause at end of track" has no known deadline, so the UI must not
        // render a countdown for it.
        val state = SleepTimerState(isActive = true, pauseAtEndOfTrack = true)
        assertNull(state.formattedRemaining)
        assertTrue(state.isActive)
    }

    // ---- previous() restart threshold ----

    @Test
    fun previousThreshold_isThreeSeconds() {
        assertEquals(3_000L, Media3MusicPlayer.PREVIOUS_RESTART_THRESHOLD_MS)
    }

    @Test
    fun persistInterval_isFiveSeconds() {
        // Long enough not to hammer DataStore from the 500ms position poll,
        // short enough that a crash loses at most a few seconds of position.
        assertEquals(5_000L, Media3MusicPlayer.PERSIST_INTERVAL_MS)
    }

    @Test
    fun persistInterval_isSlowerThanPositionPoll() {
        // Guards the throttle: if someone lowers PERSIST_INTERVAL_MS below the poll
        // interval the throttle stops doing anything.
        assertTrue(Media3MusicPlayer.PERSIST_INTERVAL_MS > 500L)
    }
}
