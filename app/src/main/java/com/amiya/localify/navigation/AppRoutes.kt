package com.amiya.localify.navigation

/**
 * Navigation routes for the app.
 * Uses string routes with named arguments for type-safe navigation.
 */
object AppRoutes {

    // Primary tabs (bottom navigation)
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY_BASE = "library"
    // Optional query argument so Home/Search can deep-link to a specific Library tab.
    const val LIBRARY = "library?tab={tab}"

    // Secondary destinations
    const val NOW_PLAYING = "now_playing"
    const val QUEUE = "queue"
    const val FAVORITES = "favorites"
    const val PLAYLIST_DETAIL = "playlist_detail/{playlistId}"
    const val ADD_SONGS = "add_songs/{playlistId}"
    const val ARTIST_DETAIL = "artist_detail/{artistName}"
    const val ALBUM_DETAIL = "album_detail/{albumName}"

    // Helper functions for routes with arguments
    fun nowPlaying(songId: Long) = "now_playing/$songId"
    fun playlistDetail(playlistId: Long) = "playlist_detail/$playlistId"
    fun addSongs(playlistId: Long) = "add_songs/$playlistId"

    /** Concrete Library route for a tab; [tab] is a [com.amiya.localify.ui.library.LibraryTab].arg. */
    fun library(tab: String = "all") = "$LIBRARY_BASE?tab=$tab"

    /**
     * The bottom-navigation base route for [route], or null when it is not a tab.
     * Ignores the Library query argument: the Navigation destination reports the route
     * pattern ("library?tab={tab}"), while callers may hold a concrete URL
     * ("library?tab=artists"). Both resolve to [LIBRARY_BASE].
     */
    fun tabBaseRoute(route: String?): String? {
        val base = route?.substringBefore("?") ?: return null
        return if (base == HOME || base == SEARCH || base == LIBRARY_BASE) base else null
    }

    /** True when [route] is a bottom-navigation destination, ignoring the Library query argument. */
    fun isTabRoute(route: String?): Boolean = tabBaseRoute(route) != null

    /** Artist/album routes are keyed by NAME (the library has no id table for them). */
    fun artistDetail(artistName: String) = "artist_detail/${android.net.Uri.encode(artistName)}"
    fun albumDetail(albumName: String) = "album_detail/${android.net.Uri.encode(albumName)}"
}
