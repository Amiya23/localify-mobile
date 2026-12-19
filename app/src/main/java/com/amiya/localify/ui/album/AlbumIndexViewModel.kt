package com.amiya.localify.ui.album

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.domain.model.AlbumSummary
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Every album that has at least one visible song, grouped by album name. */
class AlbumIndexViewModel(application: Application) : AndroidViewModel(application) {

    val albums: StateFlow<List<AlbumSummary>> =
        application.localifyApp.songRepository.getAlbumSummaries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
