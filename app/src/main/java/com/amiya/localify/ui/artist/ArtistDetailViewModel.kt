package com.amiya.localify.ui.artist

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
 * Songs by a single artist. Keyed by artist NAME because the library has no
 * artist table — artist is a plain String column on SongEntity.
 */
class ArtistDetailViewModel(
    application: Application,
    private val artist: String
) : AndroidViewModel(application) {

    val songs: StateFlow<List<Song>> =
        application.localifyApp.songRepository.getByArtist(artist)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

/** Factory that injects the artist name into [ArtistDetailViewModel]. */
@Suppress("UNCHECKED_CAST")
fun artistDetailViewModelFactory(
    application: Application,
    artist: String
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ArtistDetailViewModel(application, artist) as T
}
