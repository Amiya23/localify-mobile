package com.amiya.localify.importer

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Remembers which imported folders the user has explicitly deleted the auto-generated playlist
 * for, so a rescan does not resurrect it.
 *
 * This is the "respect manual deletion" rule. A tombstone is written when the user deletes a
 * playlist that has a [com.amiya.localify.data.local.PlaylistEntity.sourceFolderUri], and it is
 * consulted before creating a folder playlist.
 *
 * DataStore preferences rather than a Room table: this is a tiny set of strings, it never needs
 * to be queried relationally, and keeping it out of Room means no schema change and no
 * migration for a purely local UI preference.
 */
/**
 * A damaged file loses the tombstones (a deleted folder playlist may come back on rescan),
 * which is far better than the app dying on the next scan.
 */
private val Context.folderPlaylistDataStore by preferencesDataStore(
    name = "folder_playlists",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class FolderPlaylistTombstones(private val context: Context) {

    companion object {
        private val KEY_DISMISSED = stringSetPreferencesKey("dismissed_folder_uris")
    }

    /** Folder tree URIs whose auto-generated playlist the user deleted. */
    suspend fun getDismissed(): Set<String> =
        context.folderPlaylistDataStore.data.map { it[KEY_DISMISSED] ?: emptySet() }.first()

    /**
     * Mark [folderUri] as dismissed.
     *
     * DataStore's string-set value must be copied: mutating the returned set in place is not
     * observed as a change and silently loses the write.
     */
    suspend fun dismiss(folderUri: String) {
        if (folderUri.isBlank()) return
        context.folderPlaylistDataStore.edit { prefs ->
            val current = prefs[KEY_DISMISSED] ?: emptySet()
            prefs[KEY_DISMISSED] = current.toMutableSet().apply { add(folderUri) }
        }
    }
}
