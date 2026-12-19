package com.amiya.localify.player

import com.amiya.localify.domain.model.Song

/**
 * Stable, unique list key for one queue entry.
 *
 * The queue deliberately allows the same song more than once, so keying a list by
 * song id alone produces repeated keys and Compose rejects the list outright
 * ("Key was already used"). Pairing the id with the entry's position keeps every
 * row addressable while staying stable across recomposition.
 */
internal fun queueEntryKey(song: Song, index: Int): String = "${song.id}#$index"

/** Keys for a whole queue. Guaranteed unique even when songs repeat. */
internal fun queueEntryKeys(songs: List<Song>): List<String> =
    songs.mapIndexed { index, song -> queueEntryKey(song, index) }
