package com.amiya.localify.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bottom navigation decides two things from the back stack: which tab stays highlighted
 * while a detail screen is on top, and whether the current screen is a tab root.
 *
 * Both used to depend on `destination.route == tabRoute`, which is false for the Library
 * destination ("library?tab={tab}") and for every detail screen.
 */
class TabRouteTest {

    @Test
    fun tabBaseRoute_matchesPrimaryTabs() {
        assertEquals(AppRoutes.HOME, AppRoutes.tabBaseRoute(AppRoutes.HOME))
        assertEquals(AppRoutes.SEARCH, AppRoutes.tabBaseRoute(AppRoutes.SEARCH))
        assertEquals(AppRoutes.LIBRARY_BASE, AppRoutes.tabBaseRoute(AppRoutes.LIBRARY_BASE))
    }

    @Test
    fun tabBaseRoute_ignoresLibraryQueryArgument() {
        // The Navigation destination reports the pattern; callers hold a concrete URL.
        assertEquals(AppRoutes.LIBRARY_BASE, AppRoutes.tabBaseRoute(AppRoutes.LIBRARY))
        assertEquals(AppRoutes.LIBRARY_BASE, AppRoutes.tabBaseRoute("library?tab=artists"))
    }

    @Test
    fun tabBaseRoute_isNullForDetailScreens() {
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.PLAYLIST_DETAIL))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.ALBUM_DETAIL))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.ARTIST_DETAIL))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.FAVORITES))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.ADD_SONGS))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.NOW_PLAYING))
        assertNull(AppRoutes.tabBaseRoute(AppRoutes.QUEUE))
        assertNull(AppRoutes.tabBaseRoute(null))
    }

    @Test
    fun isTabRoute_agreesWithTabBaseRoute() {
        assertTrue(AppRoutes.isTabRoute("library?tab=artists"))
        assertFalse(AppRoutes.isTabRoute(AppRoutes.PLAYLIST_DETAIL))
    }

    @Test
    fun backStackWalk_findsNearestTabUnderDetailScreen() {
        // A real back stack: Home -> Library(artists) -> Playlist detail.
        val stack = listOf(AppRoutes.HOME, "library?tab=artists", AppRoutes.PLAYLIST_DETAIL)
        val nearestTab = stack.asReversed()
            .firstOrNull { AppRoutes.tabBaseRoute(it) != null }
        assertEquals(AppRoutes.LIBRARY_BASE, AppRoutes.tabBaseRoute(nearestTab))
        // And the top entry is not a tab, so tapping the lit tab must pop, not navigate.
        assertFalse(AppRoutes.isTabRoute(stack.last()))
    }

    @Test
    fun backStackWalk_deepDetailStillFindsTab() {
        // Library -> Artist -> Album: two detail screens, still Library's tab.
        val stack = listOf(AppRoutes.HOME, AppRoutes.LIBRARY_BASE, AppRoutes.ARTIST_DETAIL, AppRoutes.ALBUM_DETAIL)
        val nearestTab = stack.asReversed()
            .firstOrNull { AppRoutes.tabBaseRoute(it) != null }
        assertEquals(AppRoutes.LIBRARY_BASE, AppRoutes.tabBaseRoute(nearestTab))
    }
}
