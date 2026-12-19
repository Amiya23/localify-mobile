package com.amiya.localify.player

import com.amiya.localify.domain.model.Song
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Tapping a row in the queue re-sends the queue that is already loaded. When the
 * tracks match, playback must jump to the row instead of rebuilding the playlist:
 * a rebuild re-prepares every MediaSource, which stalls audibly and discards the
 * next track that was already buffered for a gapless join.
 */
class SameQueueTest {

    private fun song(id: Long, title: String = "Track $id") = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        albumArtist = null,
        durationMs = 180_000L,
        localUri = "content://media/$id",
        artworkUri = null,
        mimeType = "audio/mpeg",
        sourceType = "FOLDER",
        sourceReference = "/music",
        dateAdded = Instant.EPOCH,
        lastPlayed = null,
        playCount = 0,
        isFavorite = false
    )

    @Test
    fun `identical queues match`() {
        val a = listOf(song(1), song(2), song(3))
        assertTrue(isSameQueue(a, listOf(song(1), song(2), song(3))))
    }

    @Test
    fun `same tracks in different order do not match`() {
        val a = listOf(song(1), song(2), song(3))
        assertFalse(isSameQueue(a, listOf(song(3), song(2), song(1))))
    }

    @Test
    fun `different length does not match`() {
        assertFalse(isSameQueue(listOf(song(1), song(2)), listOf(song(1))))
    }

    @Test
    fun `different track ids do not match`() {
        assertFalse(isSameQueue(listOf(song(1), song(2)), listOf(song(1), song(9))))
    }

    @Test
    fun `metadata changes do not break the match`() {
        // Favoriting a song while it sits in the queue must not force a reload.
        val before = listOf(song(1, "Old Title"), song(2))
        val after = listOf(song(1, "New Title").copy(isFavorite = true), song(2))
        assertTrue(isSameQueue(before, after))
    }

    @Test
    fun `two empty queues match`() {
        assertTrue(isSameQueue(emptyList(), emptyList()))
    }
}
