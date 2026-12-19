package com.amiya.localify.importer

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Persists the user-authorized music folder tree URI (Phase 6.1) so the folder
 * can be rescanned after app restart. DataStore preferences — no Room schema
 * change. Only the URI/reference is stored; never audio content.
 */
/** A damaged file means "no folder authorized" and a rescan prompt, not a crash. */
private val Context.musicFolderDataStore by preferencesDataStore(
    name = "music_folder",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class MusicFolderStore(private val context: Context) {

    companion object {
        private val KEY_FOLDER_URI = stringPreferencesKey("music_folder_uri")
    }

    /** Reactive folder URI (null when no folder has been authorized). */
    val folderUriFlow: Flow<String?> = context.musicFolderDataStore.data.map { it[KEY_FOLDER_URI] }

    suspend fun getFolderUri(): String? = folderUriFlow.first()

    suspend fun setFolderUri(uri: String?) {
        context.musicFolderDataStore.edit { prefs ->
            if (uri == null) prefs.remove(KEY_FOLDER_URI) else prefs[KEY_FOLDER_URI] = uri
        }
    }
}
