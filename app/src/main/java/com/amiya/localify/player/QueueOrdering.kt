package com.amiya.localify.player

import kotlin.math.roundToInt

/**
 * Pure queue-order decisions, kept out of [Media3MusicPlayer] so the rules can be
 * tested without ExoPlayer and without a device.
 *
 * The queue is a plain list of [com.amiya.localify.domain.model.Song] that mirrors
 * ExoPlayer's media-item timeline. Every helper here works on list indices; the
 * caller is responsible for applying the same change to the player.
 */
object QueueOrdering {

    /**
     * Where "Play next" inserts a song.
     *
     * With nothing playing there is no "after the current track", so the song goes to
     * the front (it is about to be played). Otherwise it lands immediately after the
     * current index, which is what makes it the next track even with repeat/shuffle off.
     */
    fun nextInsertionIndex(currentIndex: Int, queueSize: Int): Int = when {
        queueSize <= 0 -> 0
        currentIndex !in 0 until queueSize -> 0
        else -> currentIndex + 1
    }

    /**
     * Index a dragged row should land on.
     *
     * @param fromIndex row being dragged.
     * @param offsetPx how far the finger travelled since the long-press, plus any
     *   distance the list was auto-scrolled by (both move the row under the finger).
     * @param stepPx one row plus the gap after it.
     * @param firstIndex lowest allowed index — the first row after the current track,
     *   so a drag can never move the playing row or push a row above it.
     * @param lastIndex highest allowed index.
     */
    fun dragTargetIndex(
        fromIndex: Int,
        offsetPx: Float,
        stepPx: Float,
        firstIndex: Int,
        lastIndex: Int
    ): Int {
        if (fromIndex !in firstIndex..lastIndex || stepPx <= 0f) return fromIndex
        val steps = (offsetPx / stepPx).roundToInt()
        return (fromIndex + steps).coerceIn(firstIndex, lastIndex)
    }

    /** [list] with the item at [from] moved to [to]; returns it unchanged when invalid. */
    fun <T> moved(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        return list.toMutableList().also { it.add(to, it.removeAt(from)) }
    }
}
