package com.amiya.localify.ui.search

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException

/** A damaged file must degrade to "no recent searches", not kill the process. */
private val Context.recentSearchDataStore by preferencesDataStore(
    name = "recent_searches",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * Recent search queries, capped at [SearchGrouping.MAX_RECENT_SEARCHES].
 *
 * Stored as one newline-delimited string: the list is tiny (10 short queries), and a
 * string set would lose order. Queries are sanitized before writing, so a newline can
 * never appear inside an entry and break the format.
 */
class RecentSearchStore(private val context: Context) {

    private companion object {
        val KEY_QUERIES = stringPreferencesKey("queries")
        const val SEPARATOR = "\n"
    }

    val queries: Flow<List<String>> = context.recentSearchDataStore.data.map { prefs ->
        decode(prefs[KEY_QUERIES])
    }

    suspend fun add(raw: String) = write { prefs ->
        val updated = SearchGrouping.addRecent(decode(prefs[KEY_QUERIES]), raw)
        prefs[KEY_QUERIES] = encode(updated)
    }

    suspend fun remove(query: String) = write { prefs ->
        val updated = decode(prefs[KEY_QUERIES]).filterNot { it.equals(query, ignoreCase = true) }
        prefs[KEY_QUERIES] = encode(updated)
    }

    suspend fun clear() = write { prefs -> prefs.remove(KEY_QUERIES) }

    /**
     * Callers launch these writes fire-and-forget from `viewModelScope`, where an uncaught
     * exception would take down the process. Recent searches are a convenience, so a failed
     * write is dropped instead.
     */
    private suspend fun write(transform: suspend (MutablePreferences) -> Unit) {
        try {
            context.recentSearchDataStore.edit(transform)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            // Dropped.
        }
    }

    private fun decode(raw: String?): List<String> =
        raw?.split(SEPARATOR)
            ?.mapNotNull { SearchGrouping.sanitizeQuery(it) }
            ?.take(SearchGrouping.MAX_RECENT_SEARCHES)
            ?: emptyList()

    private fun encode(queries: List<String>): String = queries.joinToString(SEPARATOR)
}
