package com.amiya.localify.player

import com.amiya.localify.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/**
 * The queue allows the same song more than once. These tests pin that down: the
 * list keys must stay unique even when every entry is the same track, otherwise
 * Compose rejects the list with "Key was already used" and the queue screen
 * fails to render.
 */
class QueueEntryKeyTest {

    private fun song(id: Long, title: String = "Track $id") = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        albumArtist = null,
        durationMs = 180_000L,
        localUri = "content://test/$id.mp3",
        artworkUri = null,
        mimeType = "audio/mpeg",
        sourceType = "FOLDER",
        sourceReference = null,
        dateAdded = Instant.EPOCH,
        lastPlayed = null,
        playCount = 0,
        isFavorite = false
    )

    @Test
    fun `keys are unique when the same song is queued repeatedly`() {
        val queue = listOf(song(1), song(1), song(1), song(1))
        val keys = queueEntryKeys(queue)
        assertEquals(4, keys.size)
        assertEquals(4, keys.toSet().size)
    }

    @Test
    fun `keys are unique for a mixed queue with duplicates`() {
        val queue = listOf(song(7), song(3), song(7), song(9), song(3))
        val keys = queueEntryKeys(queue)
        assertEquals(queue.size, keys.toSet().size)
    }

    @Test
    fun `a key keeps the song id so the row still identifies its track`() {
        val keys = queueEntryKeys(listOf(song(42), song(42)))
        keys.forEach { assertEquals(true, it.startsWith("42#")) }
    }

    @Test
    fun `key stays stable for the same position and song`() {
        val s = song(5)
        assertEquals(queueEntryKey(s, 2), queueEntryKey(s, 2))
    }

    @Test
    fun `the same song at different positions gets different keys`() {
        val s = song(5)
        assertEquals(false, queueEntryKey(s, 0) == queueEntryKey(s, 1))
    }

    @Test
    fun `an empty queue produces no keys`() {
        assertEquals(emptyList<String>(), queueEntryKeys(emptyList()))
    }

    @Test
    fun `a single song queue produces exactly one key`() {
        assertEquals(1, queueEntryKeys(listOf(song(1))).size)
    }
}
