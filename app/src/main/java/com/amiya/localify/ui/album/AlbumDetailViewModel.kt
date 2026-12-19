package com.amiya.localify.ui.album

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.Song
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Songs on a single album. Keyed by album NAME — the library stores album as a
 * plain String column, there is no album table.
 */
class AlbumDetailViewModel(
    application: Application,
    private val album: String
) : AndroidViewModel(application) {

    val songs: StateFlow<List<Song>> =
        application.localifyApp.songRepository.getByAlbum(album)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

/** Factory that injects the album name into [AlbumDetailViewModel]. */
@Suppress("UNCHECKED_CAST")
fun albumDetailViewModelFactory(
    application: Application,
    album: String
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        AlbumDetailViewModel(application, album) as T
}
