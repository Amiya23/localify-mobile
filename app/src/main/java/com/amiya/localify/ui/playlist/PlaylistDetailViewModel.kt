package com.amiya.localify.ui.playlist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.Song
import com.amiya.localify.importer.FolderPlaylistTombstones
import com.amiya.localify.importer.PlaylistExport
import com.amiya.localify.localifyApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.amiya.localify.R

class PlaylistDetailViewModel(
    application: Application,
    private val playlistId: Long
) : AndroidViewModel(application) {

    private val app = application.localifyApp
    private val playlistRepo = app.playlistRepository

    val playlist: StateFlow<Playlist?> =
        playlistRepo.getById(playlistId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val songs: StateFlow<List<Song>> =
        playlistRepo.getSongs(playlistId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Transient confirmation for an export ("Exported 250 songs"). */
    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status


    private val tombstones = FolderPlaylistTombstones(application)

    fun rename(newName: String) {
        viewModelScope.launch {
            val r = playlistRepo.rename(playlistId, newName)
            if (r.isFailure) {
                _error.value = r.exceptionOrNull()?.message
                    ?: getApplication<Application>().getString(R.string.err_unknown)
            }
        }
    }

    /**
     * Same rules as deleting from the Library list: a playlist that came from an imported
     * folder gets a tombstone, so the next rescan of that folder does not bring it back.
     */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val folderUri = playlistRepo.getByIdSync(playlistId)?.sourceFolderUri
            playlistRepo.delete(playlistId)
            if (folderUri != null) tombstones.dismiss(folderUri)
            onDeleted()
        }
    }

    fun removeSong(songId: Long) {
        viewModelScope.launch {
            playlistRepo.removeSong(playlistId, songId)
        }
    }

    fun moveUp(songId: Long) {
        viewModelScope.launch {
            val ok = playlistRepo.moveUp(playlistId, songId)
            if (!ok) _error.value = getApplication<Application>().getString(R.string.cannot_move_up)
        }
    }

    fun moveDown(songId: Long) {
        viewModelScope.launch {
            val ok = playlistRepo.moveDown(playlistId, songId)
            if (!ok) _error.value = getApplication<Application>().getString(R.string.cannot_move_down)
        }
    }


    // Shared player holder — single ExoPlayer instance, application-scoped.
    // Do NOT create a new PlayerViewModel(getApplication()) per invocation:
    // that leaks a ViewModel + viewModelScope + history Job per click (unbounded).
    //
    // History is recorded by the player itself on every media item transition, so this
    // ViewModel must not record again: two recorders meant a playlist play could be
    // written twice, once per owner.
    private val player by lazy { com.amiya.localify.player.PlayerHolder.get(getApplication()) }

    /**
     * Start playback of the playlist from index 0 in persisted order. No-op if the
     * playlist is empty. Uses the shared PlayerHolder player (application singleton)
     * so MediaSession/notification, queue and lifecycle are reused unchanged.
     */
    fun playAll() {
        val list = songs.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            player.setQueue(list, 0)
        }
    }

    /**
     * Start playback from the song at [index] in the current persisted order.
     * No-op if the playlist is empty or [index] is out of bounds.
     */
    fun playFromIndex(index: Int) {
        val list = songs.value
        if (list.isEmpty()) return
        if (index !in list.indices) return
        viewModelScope.launch {
            player.setQueue(list, index)
        }
    }

    /**
     * Play the playlist in a freshly shuffled in-memory order. The persisted
     * PlaylistSongEntity.position is never modified — only the playback queue sent
     * to the existing player is shuffled.
     */
    fun shufflePlaylist() {
        val list = songs.value
        if (list.isEmpty()) return
        val shuffled = list.toMutableList().also { it.shuffle() }
        viewModelScope.launch {
            player.setQueue(shuffled, 0)
        }
    }

    override fun onCleared() {
        super.onCleared()
    }

    fun dismissError() { _error.value = null }

    /**
     * Write the playlist as an M3U file to [uri], which the caller obtained from
     * `ActivityResultContracts.CreateDocument`.
     *
     * Runs on IO: a 250-song playlist is a small file, but the SAF write can still touch
     * slow storage, and it must never run on the main thread.
     */
    fun exportM3u(uri: android.net.Uri, onResult: (Result<Int>) -> Unit) {
        val list = songs.value
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = try {
                val text = PlaylistExport.buildM3u(list.map { song ->
                    PlaylistExport.Entry(
                        title = song.title,
                        artist = song.artist,
                        durationMs = song.durationMs,
                        localUri = song.localUri
                    )
                })
                withContext(Dispatchers.IO) {
                    val stream = app.contentResolver.openOutputStream(uri)
                        ?: throw java.io.IOException("Could not open the chosen file")
                    stream.bufferedWriter().use { it.write(text) }
                }
                Result.success(list.size)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            result.onSuccess { count ->
                _status.value = app.getString(R.string.playlist_exported, count)
            }.onFailure { e ->
                _error.value = app.getString(
                    R.string.playlist_export_failed,
                    e.message ?: app.getString(R.string.err_unknown)
                )
            }
            onResult(result)
        }
    }

    fun dismissStatus() { _status.value = null }
}

