package com.amiya.localify.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that stops play history from double-counting.
 *
 * The regression this guards: a track that ends on its own advances inside ExoPlayer with
 * no ViewModel involved, so recording from `next()` missed every automatic advance. History
 * is now recorded on every media item transition, and this gate keeps the transition fired
 * during session restore from counting as a fresh play.
 */
class PlayHistoryGateTest {

    @Test
    fun firstPlayIsRecorded() {
        assertTrue(PlayHistoryGate().shouldRecord(1L))
    }

    @Test
    fun sameSongIsNotRecordedTwice() {
        val gate = PlayHistoryGate()
        assertTrue(gate.shouldRecord(1L))
        assertFalse(gate.shouldRecord(1L))
        assertFalse(gate.shouldRecord(1L))
    }

    @Test
    fun eachNewSongIsRecorded() {
        val gate = PlayHistoryGate()
        assertTrue(gate.shouldRecord(1L))
        assertTrue(gate.shouldRecord(2L))
        assertTrue(gate.shouldRecord(3L))
    }

    /** Skipping back to an earlier track is a real play, not a duplicate. */
    @Test
    fun returningToAPreviousSongIsRecorded() {
        val gate = PlayHistoryGate()
        assertTrue(gate.shouldRecord(1L))
        assertTrue(gate.shouldRecord(2L))
        assertTrue(gate.shouldRecord(1L))
    }

    /**
     * Restore rebuilds the queue and re-selects the song that was already playing. That
     * transition must not count, or the play count grows every time the app starts.
     */
    @Test
    fun restoreAnchorIsNotRecorded() {
        val gate = PlayHistoryGate()
        gate.markAlreadyPlayed(42L)
        assertFalse(gate.shouldRecord(42L))
    }

    @Test
    fun recordingStillWorksAfterRestore() {
        val gate = PlayHistoryGate()
        gate.markAlreadyPlayed(42L)
        assertFalse(gate.shouldRecord(42L))
        assertTrue(gate.shouldRecord(43L))
        assertTrue(gate.shouldRecord(42L))
    }
}
