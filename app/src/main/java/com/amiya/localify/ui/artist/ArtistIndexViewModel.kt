package com.amiya.localify.ui.artist

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.ArtistSummary
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Every artist that has at least one visible song, grouped by artist name. */
class ArtistIndexViewModel(application: Application) : AndroidViewModel(application) {

    val artists: StateFlow<List<ArtistSummary>> =
        application.localifyApp.songRepository.getArtistSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
