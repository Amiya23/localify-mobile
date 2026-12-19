package com.amiya.localify.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.Song
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = application.localifyApp.songRepository
    private val playlistRepo = application.localifyApp.playlistRepository

    val recentlyAdded: StateFlow<List<Song>> =
        repo.getRecentlyAdded(10).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<Song>> =
        repo.getRecentlyPlayed(10).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * One shared subscription to favorites: the rail is capped at 10, but the Quick
     * Access tile must still show the real total. Deriving both from this StateFlow
     * keeps Room observing the table only once.
     */
    private val favoriteSongs: StateFlow<List<Song>> =
        repo.getFavorites()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Capped like the other rails: a long favorites list must not become a huge carousel. */
    val favorites: StateFlow<List<Song>> =
        favoriteSongs.map { it.take(10) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** True total, used by the Liked Songs Quick Access tile. */
    val favoriteCount: StateFlow<Int> =
        favoriteSongs.map { it.size }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val playlists: StateFlow<List<Playlist>> =
        playlistRepo.getAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
