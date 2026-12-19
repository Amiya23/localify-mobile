package com.amiya.localify.ui.import

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amiya.localify.importer.LocalAudioImporter
import com.amiya.localify.localifyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the zero-copy SAF "Add Music" importer. Imported songs reference the
 * ORIGINAL content URI; no audio bytes are ever copied or moved.
 */
class LocalImportViewModel(application: Application) : AndroidViewModel(application) {

    private val importer: LocalAudioImporter by lazy {
        LocalAudioImporter(application, application.localifyApp.songRepository)
    }

    private val _state = MutableStateFlow<LocalAudioImporter.ImportState>(LocalAudioImporter.ImportState.Idle)
    val state: StateFlow<LocalAudioImporter.ImportState> = _state.asStateFlow()

    fun importUris(uris: List<Uri>) {
        if (_state.value is LocalAudioImporter.ImportState.Running) return
        viewModelScope.launch {
            _state.value = LocalAudioImporter.ImportState.Running(
                LocalAudioImporter.ImportProgress(uris.size, 0, 0, 0, 0)
            )
            val result = importer.importUris(uris) { progress ->
                _state.value = LocalAudioImporter.ImportState.Running(progress)
            }
            _state.value = LocalAudioImporter.ImportState.Completed(result)
        }
    }

    fun reset() {
        if (_state.value !is LocalAudioImporter.ImportState.Running) {
            _state.value = LocalAudioImporter.ImportState.Idle
        }
    }
}
