package com.amiya.localify.player

/**
 * Decides whether a track change counts as a play.
 *
 * Recording play history from the player (rather than from each ViewModel's `next()`) was
 * needed because a track that ends on its own advances inside ExoPlayer with no ViewModel
 * involved, so Recently Played missed every automatic advance. The player now records on
 * every media item transition, and this is the rule that keeps that from double-counting.
 *
 * Pure and free of Android types so the rule can be tested without a device.
 */
internal class PlayHistoryGate {

    private var lastSongId: Long? = null

    /**
     * True when [songId] is a new play.
     *
     * Returns false for a repeat of the same song. That covers the transition fired while
     * restoring a saved session: rebuilding the queue re-selects the song that was already
     * playing, and counting it would inflate play counts on every app launch.
     *
     * A different song always counts, including going back to an earlier track — that is a
     * real play.
     */
    fun shouldRecord(songId: Long): Boolean {
        if (lastSongId == songId) return false
        lastSongId = songId
        return true
    }

    /**
     * Mark [songId] as already played without recording it. Used when restoring a session,
     * so the anchor track is not counted as a fresh play when its transition arrives.
     */
    fun markAlreadyPlayed(songId: Long) {
        lastSongId = songId
    }
}
