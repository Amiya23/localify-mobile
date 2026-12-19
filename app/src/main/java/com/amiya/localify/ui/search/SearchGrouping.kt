package com.amiya.localify.ui.search

import com.amiya.localify.domain.model.Playlist

/**
 * Pure search helpers. Kept free of Android types so the rules can be unit-tested
 * without a device: playlist matching, recent-query sanitizing and the recency list.
 */
object SearchGrouping {

    const val MAX_RECENT_SEARCHES = 10

    /** Playlists have no DAO search query; filter the already-loaded list instead. */
    fun filterPlaylists(playlists: List<Playlist>, query: String): List<Playlist> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return playlists.filter { playlist ->
            playlist.name.contains(q, ignoreCase = true) ||
                playlist.description?.contains(q, ignoreCase = true) == true
        }
    }

    /**
     * Clean a query before it is shown as a chip or written to DataStore.
     * Control characters (including newlines) would corrupt the newline-delimited
     * storage format and make an unreadable chip, so they are dropped rather than
     * escaped. Returns null when nothing usable remains.
     */
    fun sanitizeQuery(raw: String): String? =
        raw
            // Replace rather than delete: "lofi\nbeats" is two words, not "lofibeats".
            .map { if (it.isISOControl()) ' ' else it }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotEmpty() }

    /**
     * Newest-first recent list, de-duplicated case-insensitively, capped at [max].
     * Re-searching an old query moves it to the front instead of adding a duplicate.
     */
    fun addRecent(
        existing: List<String>,
        raw: String,
        max: Int = MAX_RECENT_SEARCHES
    ): List<String> {
        val query = sanitizeQuery(raw) ?: return existing
        val withoutDuplicate = existing.filterNot { it.equals(query, ignoreCase = true) }
        return (listOf(query) + withoutDuplicate).take(max)
    }
}
