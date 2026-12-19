package com.amiya.localify.ui.search

import com.amiya.localify.domain.model.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SearchGroupingTest {

    private fun playlist(id: Long, name: String, description: String? = null) = Playlist(
        id = id,
        name = name,
        description = description,
        artworkUri = null,
        dateCreated = Instant.EPOCH,
        dateModified = Instant.EPOCH
    )

    @Test
    fun sanitizeQuery_stripsControlCharactersAndWhitespace() {
        assertEquals("lofi beats", SearchGrouping.sanitizeQuery("  lofi\nbeats\t "))
        assertNull(SearchGrouping.sanitizeQuery(" \n\t "))
    }

    @Test
    fun addRecent_putsNewestFirstAndDeduplicatesIgnoringCase() {
        val existing = listOf("Rock", "jazz")
        val updated = SearchGrouping.addRecent(existing, "rock")
        assertEquals(listOf("rock", "jazz"), updated)
    }

    @Test
    fun addRecent_capsAtTen() {
        val existing = (1..10).map { "query$it" }
        val updated = SearchGrouping.addRecent(existing, "new")
        assertEquals(SearchGrouping.MAX_RECENT_SEARCHES, updated.size)
        assertEquals("new", updated.first())
        assertEquals("query9", updated.last())
    }

    @Test
    fun addRecent_ignoresBlankQuery() {
        val existing = listOf("rock")
        assertEquals(existing, SearchGrouping.addRecent(existing, "   "))
    }

    @Test
    fun filterPlaylists_matchesNameAndDescriptionCaseInsensitively() {
        val playlists = listOf(
            playlist(1, "Morning Drive"),
            playlist(2, "Focus", "Deep work instrumentals"),
            playlist(3, "Party")
        )
        assertEquals(listOf(1L), SearchGrouping.filterPlaylists(playlists, "morning").map { it.id })
        assertEquals(listOf(2L), SearchGrouping.filterPlaylists(playlists, "INSTRUMENTAL").map { it.id })
        assertEquals(emptyList<Long>(), SearchGrouping.filterPlaylists(playlists, "  ").map { it.id })
    }

    @Test
    fun searchResults_isForMatchesOnlyTheTrimmedSnapshotQuery() {
        val results = SearchResults(query = "rock")
        assertTrue(results.isFor("rock"))
        assertTrue(results.isFor("  rock  "))
        assertFalse(results.isFor("rocky"))
        // The initial empty snapshot must never look like a finished search.
        assertFalse(SearchResults().isFor("rock"))
    }
}
