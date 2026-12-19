package com.amiya.localify.domain.playlist

/**
 * Pure ordering decision logic for songs within a playlist.
 *
 * Android-free so it can be unit-tested on the JVM. The repository applies the
 * resulting plan atomically via a single Room @Transaction reorder operation,
 * guaranteeing that positions are never observed in an intermediate state.
 *
 * Positions are normalized to a contiguous 0..n-1 sequence on every apply,
 * so duplicate-position safety and determinism follow directly from the
 * reassignment contract.
 */
data class MovePlan(
    /** Stable ordering of song ids after the move has been applied. */
    val newOrder: List<Long>,
    /** True if [songId] was a member and was actually moved. */
    val moved: Boolean
)

object PlaylistOrdering {

    /**
     * Plan a "move up" for [songId] within the playlist whose current order is [currentOrder].
     * If the song is not present, or is already at the first position, returns a no-op plan
     * with `moved = false` and [newOrder] equal to [currentOrder].
     */
    fun planMoveUp(currentOrder: List<Long>, songId: Long): MovePlan {
        val idx = currentOrder.indexOf(songId)
        if (idx <= 0) return MovePlan(currentOrder, moved = false)
        val next = currentOrder.toMutableList()
        next.removeAt(idx)
        next.add(idx - 1, songId)
        return MovePlan(next, moved = true)
    }

    /**
     * Plan a "move down" for [songId] within the playlist whose current order is [currentOrder].
     * If the song is not present, or is already at the last position, returns a no-op plan.
     */
    fun planMoveDown(currentOrder: List<Long>, songId: Long): MovePlan {
        val idx = currentOrder.indexOf(songId)
        if (idx == -1 || idx >= currentOrder.size - 1) return MovePlan(currentOrder, moved = false)
        val next = currentOrder.toMutableList()
        next.removeAt(idx)
        next.add(idx + 1, songId)
        return MovePlan(next, moved = true)
    }

    /**
     * Plan a move from a given index to a given index. Both indices must be in bounds
     * and distinct, or this is a no-op (caller should reject these at the boundary).
     */
    fun planMoveByIndex(currentOrder: List<Long>, fromIndex: Int, toIndex: Int): MovePlan {
        if (fromIndex == toIndex) return MovePlan(currentOrder, moved = false)
        if (fromIndex !in currentOrder.indices || toIndex !in currentOrder.indices) {
            return MovePlan(currentOrder, moved = false)
        }
        val next = currentOrder.toMutableList()
        val moved = next.removeAt(fromIndex)
        next.add(toIndex, moved)
        return MovePlan(next, moved = true)
    }
}
