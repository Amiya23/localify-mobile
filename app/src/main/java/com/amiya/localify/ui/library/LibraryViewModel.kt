package com.amiya.localify.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.Song
import com.amiya.localify.domain.repository.AddSongsResult
import com.amiya.localify.importer.FolderPlaylistTombstones
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySort { DATE_ADDED, TITLE, ARTIST }

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = application.localifyApp.songRepository
    private val playlistRepo = application.localifyApp.playlistRepository
    private val tombstones = FolderPlaylistTombstones(application)

    private val _sort = MutableStateFlow(LibrarySort.DATE_ADDED)
    val sort: StateFlow<LibrarySort> = _sort

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    /**
     * Last song removed through [delete], kept only long enough for the snackbar to offer
     * Undo. Null means there is nothing to restore.
     */
    private val _lastDeleted = MutableStateFlow<Song?>(null)
    val lastDeleted: StateFlow<Song?> = _lastDeleted

    val songs: StateFlow<List<Song>> = combine(repo.getAll(), _sort, _query) { list, sort, q ->
        var filtered = if (q.isBlank()) list else list.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                (it.album?.contains(q, ignoreCase = true) == true)
        }
        filtered = when (sort) {
            LibrarySort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySort.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            LibrarySort.DATE_ADDED -> filtered.sortedByDescending { it.dateAdded }
        }
        filtered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Playlists exposed directly from Room, ordered by dateModified DESC
    val playlists: StateFlow<List<Playlist>> = playlistRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Only used for the Liked Songs card count; the full list lives on FavoritesScreen. */
    val favorites: StateFlow<List<Song>> = repo.getFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSort(s: LibrarySort) { _sort.value = s }
    fun setQuery(q: String) { _query.value = q }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch { repo.setFavorite(song.id, !song.isFavorite) }
    }

    /**
     * Delete a song from the library, keeping a copy so the action can be undone.
     *
     * Deletion used to be immediate and irreversible: a stray tap on the row menu wiped
     * the song, its favorite flag and every playlist membership (the FK cascades).
     * The UI now confirms first and offers Undo, so this returns the removed song for the
     * snackbar to hand back to [restore].
     */
    fun delete(song: Song) {
        viewModelScope.launch {
            try {
                repo.delete(song.id)
                _lastDeleted.value = song
            } catch (_: Exception) {
                _lastDeleted.value = null
            }
        }
    }

    /** Re-insert a song removed by [delete], keeping its id so playlist rows still match. */
    fun restore(song: Song) {
        viewModelScope.launch {
            try {
                repo.insert(song)
                _lastDeleted.value = null
            } catch (_: Exception) {
                // Nothing sensible to do: the row is already gone from the list.
            }
        }
    }

    fun clearLastDeleted() { _lastDeleted.value = null }

    /**
     * Add [song] to the playlist [playlistId] (used by the row "Add to playlist" action).
     * [onResult] lets the screen confirm it: the add used to be silent, and a duplicate was
     * skipped without a word, so the user could not tell either outcome from a missed tap.
     */
    fun addSongToPlaylist(playlistId: Long, song: Song, onResult: (AddSongsResult) -> Unit = {}) {
        viewModelScope.launch { onResult(playlistRepo.addSong(playlistId, song.id)) }
    }

    // --- Playlists CRUD forwarded for Library playlists section ---
    fun createPlaylist(name: String, onResult: (Result<Long>) -> Unit = {}) {
        viewModelScope.launch {
            val r = playlistRepo.create(name)
            onResult(r)
        }
    }

    fun renamePlaylist(id: Long, newName: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val r = playlistRepo.rename(id, newName)
            onResult(r)
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            // Read the playlist BEFORE deleting it: if it came from an imported folder, record a
            // tombstone so a later rescan of that folder does not resurrect it. This is what
            // makes "respect manual deletion" work.
            val folderUri = playlistRepo.getByIdSync(id)?.sourceFolderUri
            playlistRepo.delete(id)
            if (folderUri != null) {
                tombstones.dismiss(folderUri)
            }
        }
    }
}
