package com.amiya.localify.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.localifyApp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = application.localifyApp.songRepository
    private val playlistRepo = application.localifyApp.playlistRepository
    private val recentStore = RecentSearchStore(application)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val recentSearches: StateFlow<List<String>> = recentStore.queries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * One combined result set instead of four independent lists: the UI can then decide
     * "no results" once, and no section can briefly disagree with another.
     *
     * The 300 ms debounce is preserved from the songs-only implementation. The playlist
     * list is already in memory (no DAO query) and is filtered by [SearchGrouping].
     */
    val results: StateFlow<SearchResults> = _query
        .debounce(300)
        .flatMapLatest { raw ->
            val query = raw.trim()
            if (query.isEmpty()) {
                flowOf(SearchResults(query = query))
            } else {
                combine(
                    repo.search(query),
                    repo.searchArtistSummaries(query),
                    repo.searchAlbumSummaries(query),
                    playlistRepo.getAll()
                ) { songs, artists, albums, playlists ->
                    SearchResults(
                        query = query,
                        songs = songs,
                        artists = artists,
                        albums = albums,
                        playlists = SearchGrouping.filterPlaylists(playlists, query)
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    fun setQuery(q: String) { _query.value = q }

    /** IME Search or opening a result: remember the query. */
    fun commitQuery() {
        val q = _query.value
        viewModelScope.launch { recentStore.add(q) }
    }

    fun removeRecent(query: String) {
        viewModelScope.launch { recentStore.remove(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { recentStore.clear() }
    }
}
