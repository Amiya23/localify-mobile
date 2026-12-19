package com.amiya.localify.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Ordering rules behind "Play next" and queue drag reorder.
 *
 * Context: the queue used to expose only move up/down in the row menu. Play next and
 * drag both write into the same list that mirrors ExoPlayer's timeline, so an off-by-one
 * here either skips a track or moves the song that is currently playing.
 */
class QueueOrderingTest {

    @Test
    fun playNext_insertsAfterCurrent() {
        assertEquals(3, QueueOrdering.nextInsertionIndex(currentIndex = 2, queueSize = 5))
    }

    @Test
    fun playNext_atLastTrack_appends() {
        assertEquals(5, QueueOrdering.nextInsertionIndex(currentIndex = 4, queueSize = 5))
    }

    @Test
    fun playNext_withNothingPlaying_startsAtFront() {
        assertEquals(0, QueueOrdering.nextInsertionIndex(currentIndex = -1, queueSize = 5))
    }

    @Test
    fun playNext_onEmptyQueue_returnsZero() {
        assertEquals(0, QueueOrdering.nextInsertionIndex(currentIndex = -1, queueSize = 0))
    }

    @Test
    fun playNext_withStaleIndex_fallsBackToFront() {
        assertEquals(0, QueueOrdering.nextInsertionIndex(currentIndex = 99, queueSize = 5))
    }

    @Test
    fun dragDown_landsOnRowUnderFinger() {
        assertEquals(
            4,
            QueueOrdering.dragTargetIndex(
                fromIndex = 2, offsetPx = 2.4f * 100f, stepPx = 100f,
                firstIndex = 1, lastIndex = 6
            )
        )
    }

    @Test
    fun dragUp_cannotCrossThePlayingRow() {
        assertEquals(
            1,
            QueueOrdering.dragTargetIndex(
                fromIndex = 3, offsetPx = -5f * 100f, stepPx = 100f,
                firstIndex = 1, lastIndex = 6
            )
        )
    }

    @Test
    fun dragBeyondLastRow_clampsToEnd() {
        assertEquals(
            6,
            QueueOrdering.dragTargetIndex(
                fromIndex = 5, offsetPx = 30f * 100f, stepPx = 100f,
                firstIndex = 1, lastIndex = 6
            )
        )
    }

    @Test
    fun dragWithoutMovement_staysPut() {
        assertEquals(
            3,
            QueueOrdering.dragTargetIndex(
                fromIndex = 3, offsetPx = 30f, stepPx = 100f,
                firstIndex = 1, lastIndex = 6
            )
        )
    }

    @Test
    fun dragBeforeLayoutIsMeasured_isIgnored() {
        assertEquals(
            2,
            QueueOrdering.dragTargetIndex(
                fromIndex = 2, offsetPx = 500f, stepPx = 0f,
                firstIndex = 0, lastIndex = 6
            )
        )
    }

    @Test
    fun move_keepsDuplicatesAndOrder() {
        val list = listOf("a", "b", "a", "c")
        assertEquals(listOf("a", "a", "b", "c"), QueueOrdering.moved(list, from = 1, to = 2))
        assertEquals(listOf("a", "a", "b", "c"), QueueOrdering.moved(list, from = 2, to = 0))
    }

    @Test
    fun move_withInvalidIndexes_returnsTheSameList() {
        val list = listOf("a", "b")
        assertSame(list, QueueOrdering.moved(list, from = 0, to = 0))
        assertSame(list, QueueOrdering.moved(list, from = -1, to = 1))
        assertSame(list, QueueOrdering.moved(list, from = 0, to = 5))
    }
}
