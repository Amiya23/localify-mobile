package com.amiya.localify.ui.playlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Song
import com.amiya.localify.domain.playlist.PlaylistMembership
import com.amiya.localify.domain.repository.AddSongsResult
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the "Add songs to playlist" flow (Phase 5C).
 *
 * Loads all library songs, tracks which are already members of the target playlist,
 * and resolves the final add set using [PlaylistMembership] so duplicates and
 * already-present songs are never re-added. Actual persistence is delegated to
 * [com.amiya.localify.domain.repository.PlaylistRepository.addSongs], which appends
 * after the current max position and never duplicates SongEntity records.
 */
class AddSongsViewModel(
    application: Application,
    private val playlistId: Long
) : AndroidViewModel(application) {

    private val app = application.localifyApp
    private val songRepo = app.songRepository
    private val playlistRepo = app.playlistRepository

    /** Display name of the target playlist. */
    val playlistName: StateFlow<String?> = playlistRepo.getById(playlistId)
        .map { it?.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** All songs available in the library. */
    val allSongs: StateFlow<List<Song>> = songRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Ids of songs already in this playlist — shown distinguished and not re-addable. */
    val existingSongIds: StateFlow<Set<Long>> = playlistRepo.getSongs(playlistId)
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _selected = MutableStateFlow<Set<Long>>(emptySet())
    val selected: StateFlow<Set<Long>> = _selected

    /** True once at least one non-existing song is selected. */
    val canAdd: StateFlow<Boolean> = _selected
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /**
     * Toggle selection of a song. Selecting an already-member song is a no-op because
     * the UI disables those rows; this guard keeps membership invariants intact.
     */
    fun toggleSelection(songId: Long, isInPlaylist: Boolean) {
        if (isInPlaylist) return
        val cur = _selected.value.toMutableSet()
        if (cur.contains(songId)) cur.remove(songId) else cur.add(songId)
        _selected.value = cur
    }

    fun clearSelection() {
        _selected.value = emptySet()
    }

    /** Select every library song not already in the playlist, in library order. */
    fun selectAll() {
        val selectable = allSongs.value
            .filter { it.id !in existingSongIds.value }
            .map { it.id }
        _selected.value = LinkedHashSet(selectable)
    }

    /** Toggle select-all / deselect-all. If all selectable are selected, clears; otherwise selects all. */
    fun toggleSelectAll() {
        val selectable = allSongs.value
            .filter { it.id !in existingSongIds.value }
            .map { it.id }
            .toSet()
        if (selectable.isNotEmpty() && _selected.value.size == selectable.size) {
            clearSelection()
        } else {
            selectAll()
        }
    }

    /**
     * Commit: resolve the final add set via [PlaylistMembership] (defensive dedup against
     * currently-known existing members), then persist through the repository. Existing
     * songs keep their positions; new songs are appended. SongEntity records are reused,
     * never duplicated or deleted.
     */
    fun addSongs(onResult: (AddSongsResult) -> Unit = {}) {
        val currentExisting = existingSongIds.value
        val plan = PlaylistMembership.planAdditions(currentExisting, _selected.value.toList())
        viewModelScope.launch {
            val result = playlistRepo.addSongs(playlistId, plan.toAdd)
            onResult(result)
        }
    }
}
