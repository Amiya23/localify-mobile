package com.amiya.localify.ui.search

import com.amiya.localify.domain.model.AlbumSummary
import com.amiya.localify.domain.model.ArtistSummary
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.Song

/**
 * One snapshot of everything Search can match, split into the sections the UI renders.
 *
 * [query] is the trimmed query this snapshot was produced for. The ViewModel debounces
 * by 300 ms, so the last emitted snapshot is briefly stale while the user keeps typing;
 * the UI uses [isFor] to tell "still searching" apart from a genuinely empty result.
 */
data class SearchResults(
    val query: String = "",
    val songs: List<Song> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val playlists: List<Playlist> = emptyList()
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()

    fun isFor(query: String): Boolean = this.query == query.trim()
}
