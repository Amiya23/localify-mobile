package com.amiya.localify.ui.favorites

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Song
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FavoritesViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = application.localifyApp.songRepository

    /**
     * Songs just unfavorited in this screen. Room broadcasts the update, but removing the
     * row from the local list first makes the heart tap feel instant instead of waiting for
     * the database flow to round-trip. The set only ever holds ids the user just removed here.
     */
    private val optimisticRemoved = MutableStateFlow<Set<Long>>(emptySet())

    /**
     * Once Room confirms a row is gone, its optimistic mark is dropped. Keeping the mark
     * forever would also hide the song if the user favorited it again from another screen
     * while this ViewModel was still alive.
     */
    private val favoritesFromDb = repo.getFavorites().onEach { list ->
        val present = list.mapTo(HashSet()) { it.id }
        optimisticRemoved.update { it.intersect(present) }
    }

    val songs: StateFlow<List<Song>> = combine(favoritesFromDb, optimisticRemoved) { list, removed ->
        if (removed.isEmpty()) list else list.filterNot { it.id in removed }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** In this screen every row is favorite, so a heart tap always means "remove". */
    fun removeFromFavorites(song: Song) {
        optimisticRemoved.update { it + song.id }
        viewModelScope.launch {
            try {
                repo.setFavorite(song.id, false)
            } catch (_: Exception) {
                // Put the row back: the DB never accepted the change.
                optimisticRemoved.update { it - song.id }
            }
        }
    }
}
