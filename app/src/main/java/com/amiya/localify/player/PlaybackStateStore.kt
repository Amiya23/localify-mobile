package com.amiya.localify.player

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Persists the playback session (queue, index, position, shuffle, repeat) so the
 * app can resume where the user left off after a process death or app restart.
 *
 * Only song ids and scalar playback state are stored — never audio, artwork or
 * file paths. The queue is rehydrated from Room on restore, which means a deleted
 * song simply disappears from the restored queue instead of breaking it.
 */
/**
 * A write torn by process death leaves the proto unparsable, and the resulting
 * CorruptionException thrown from a launched coroutine kills the process. Resume state is
 * only a convenience, so a damaged file is replaced with empty preferences instead.
 */
private val Context.playbackStateDataStore by preferencesDataStore(
    name = "playback_state",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class SavedSession(
    val songIds: List<Long>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int
) {
    val isEmpty: Boolean get() = songIds.isEmpty()
}

class PlaybackStateStore(private val context: Context) {

    private companion object {
        val KEY_SONG_IDS = stringPreferencesKey("queue_song_ids")
        val KEY_INDEX = intPreferencesKey("queue_index")
        val KEY_POSITION = longPreferencesKey("position_ms")
        val KEY_SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val KEY_REPEAT = intPreferencesKey("repeat_mode")
        const val SEPARATOR = ","
    }

    /** Read the last saved session, or null when nothing has been saved yet. */
    suspend fun load(): SavedSession? {
        val prefs = context.playbackStateDataStore.data.first()
        val raw = prefs[KEY_SONG_IDS] ?: return null
        if (raw.isBlank()) return null
        val ids = raw.split(SEPARATOR).mapNotNull { it.trim().toLongOrNull() }
        if (ids.isEmpty()) return null
        return SavedSession(
            songIds = ids,
            currentIndex = prefs[KEY_INDEX] ?: 0,
            positionMs = prefs[KEY_POSITION] ?: 0L,
            shuffleEnabled = prefs[KEY_SHUFFLE] ?: false,
            repeatMode = prefs[KEY_REPEAT] ?: PlaybackState.REPEAT_OFF
        )
    }

    suspend fun save(session: SavedSession) {
        context.playbackStateDataStore.edit { prefs ->
            if (session.songIds.isEmpty()) {
                prefs.remove(KEY_SONG_IDS)
                prefs.remove(KEY_INDEX)
                prefs.remove(KEY_POSITION)
            } else {
                prefs[KEY_SONG_IDS] = session.songIds.joinToString(SEPARATOR)
                prefs[KEY_INDEX] = session.currentIndex
                prefs[KEY_POSITION] = session.positionMs
            }
            prefs[KEY_SHUFFLE] = session.shuffleEnabled
            prefs[KEY_REPEAT] = session.repeatMode
        }
    }

    suspend fun clear() {
        context.playbackStateDataStore.edit { it.clear() }
    }

    /** Fire-and-forget clear for callers that are not in a suspend context. */
    fun clearAsync(scope: kotlinx.coroutines.CoroutineScope) {
        scope.launch {
            try {
                clear()
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                // Best-effort: failing to clear resume state must never crash the app.
            }
        }
    }
}
