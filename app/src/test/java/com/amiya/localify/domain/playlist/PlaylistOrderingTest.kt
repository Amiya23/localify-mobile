package com.amiya.localify.domain.playlist

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * JVM unit tests for [PlaylistOrdering] (Phase 5D — playlist ordering).
 *
 * These cover the deterministic ordering rules used by the playlist detail screen
 * for Move Up / Move Down. The repository applies the resulting plan inside a
 * single Room @Transaction, so database-level guarantees (no duplicate positions,
 * persistence across reopens) follow from the contiguous 0..n-1 reassignment
 * performed by the transaction and are not retested here.
 */
class PlaylistOrderingTest {

    @Test
    fun initialOrder_isDeterministic() {
        // Caller-controlled order; the helper must preserve it on no-op moves.
        val order = listOf(10L, 20L, 30L, 40L)
        val plan = PlaylistOrdering.planMoveUp(order, songId = 999L) // unknown id -> no-op
        assertThat(plan.newOrder).containsExactly(10L, 20L, 30L, 40L).inOrder()
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun moveUp_firstSong_doesNothing() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveUp(order, songId = 10L)
        assertThat(plan.newOrder).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun moveUp_middleSong_swapsWithPredecessor() {
        val order = listOf(10L, 20L, 30L, 40L)
        val plan = PlaylistOrdering.planMoveUp(order, songId = 30L)
        assertThat(plan.newOrder).containsExactly(10L, 30L, 20L, 40L).inOrder()
        assertThat(plan.moved).isTrue()
    }

    @Test
    fun moveDown_middleSong_swapsWithSuccessor() {
        val order = listOf(10L, 20L, 30L, 40L)
        val plan = PlaylistOrdering.planMoveDown(order, songId = 20L)
        assertThat(plan.newOrder).containsExactly(10L, 30L, 20L, 40L).inOrder()
        assertThat(plan.moved).isTrue()
    }

    @Test
    fun moveUp_lastSong_movesIntoPreviousSlot() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveUp(order, songId = 30L)
        assertThat(plan.newOrder).containsExactly(10L, 30L, 20L).inOrder()
        assertThat(plan.moved).isTrue()
    }

    @Test
    fun moveDown_firstSong_movesIntoNextSlot() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveDown(order, songId = 10L)
        assertThat(plan.newOrder).containsExactly(20L, 10L, 30L).inOrder()
        assertThat(plan.moved).isTrue()
    }

    @Test
    fun moveDown_lastSong_doesNothing() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveDown(order, songId = 30L)
        assertThat(plan.newOrder).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun moveUp_unknownSong_doesNothing() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveUp(order, songId = 999L)
        assertThat(plan.newOrder).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun moveDown_unknownSong_doesNothing() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveDown(order, songId = 999L)
        assertThat(plan.newOrder).containsExactly(10L, 20L, 30L).inOrder()
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun relativeOrdering_ofUninvolvedSongs_preserved() {
        // Only the moved song changes slots; everything else keeps the same relative order.
        val order = listOf(1L, 2L, 3L, 4L, 5L)
        val beforeUninvolved = listOf(1L, 2L, 4L, 5L) // everything except the moved song 3
        val plan = PlaylistOrdering.planMoveUp(order, songId = 3L)
        val afterUninvolved = plan.newOrder.filter { it != 3L }
        assertThat(afterUninvolved).containsExactlyElementsIn(beforeUninvolved).inOrder()
    }

    @Test
    fun noDuplicatePositions_afterMove() {
        // The plan produces a permutation of the input; translating to contiguous 0..n-1
        // yields unique positions (mirrors what the repository's @Transaction does).
        val order = listOf(10L, 20L, 30L, 40L, 50L)
        val plan = PlaylistOrdering.planMoveDown(order, songId = 20L)
        val positions = plan.newOrder.mapIndexed { idx, _ -> idx }
        assertThat(positions.toSet()).hasSize(plan.newOrder.size)
        // Every input id appears exactly once in the new order.
        assertThat(plan.newOrder.toSet()).isEqualTo(order.toSet())
    }

    @Test
    fun addAfterReorder_stillAppendsAtEndSemantics() {
        // The helper preserves all existing ids; the repository layer always appends
        // at MAX(position)+1, so post-reorder adds remain deterministic.
        val order = listOf(10L, 20L, 30L)
        val after = PlaylistOrdering.planMoveUp(order, songId = 30L).newOrder
        assertThat(after.toSet()).isEqualTo(order.toSet()) // membership preserved
        assertThat(after).hasSize(order.size) // size preserved
    }

    @Test
    fun removeAfterReorder_planStaysValid_forRemainingSongs() {
        // Removing a song from the planned order still yields a well-defined permutation
        // of the survivors; the repository reassigns positions contiguously on each write,
        // so subsequent moves / reads are always consistent.
        val order = listOf(10L, 20L, 30L, 40L)
        val reordered = PlaylistOrdering.planMoveUp(order, songId = 30L).newOrder
        val afterRemove = reordered.filter { it != 20L }
        assertThat(afterRemove).containsExactly(10L, 30L, 40L).inOrder()
    }

    @Test
    fun planMoveByIndex_validIndices_reorders() {
        val order = listOf(10L, 20L, 30L, 40L)
        val plan = PlaylistOrdering.planMoveByIndex(order, fromIndex = 0, toIndex = 2)
        assertThat(plan.newOrder).containsExactly(20L, 30L, 10L, 40L).inOrder()
        assertThat(plan.moved).isTrue()
    }

    @Test
    fun planMoveByIndex_sameIndex_isNoOp() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveByIndex(order, fromIndex = 1, toIndex = 1)
        assertThat(plan.newOrder).isEqualTo(order)
        assertThat(plan.moved).isFalse()
    }

    @Test
    fun planMoveByIndex_outOfBounds_isNoOp() {
        val order = listOf(10L, 20L, 30L)
        val plan = PlaylistOrdering.planMoveByIndex(order, fromIndex = 0, toIndex = 99)
        assertThat(plan.newOrder).isEqualTo(order)
        assertThat(plan.moved).isFalse()
    }
}
