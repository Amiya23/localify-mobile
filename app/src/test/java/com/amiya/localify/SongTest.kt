package com.amiya.localify

import com.amiya.localify.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for Song domain model (formattedDuration, etc).
 */
class SongTest {

    @Test
    fun formattedDurationFormatsCorrectly() {
        val song = Song(
            id = 1, title = "Test", artist = "Artist", album = null, albumArtist = null,
            durationMs = 185_000, localUri = "c://1", artworkUri = null, mimeType = null,
            sourceType = "local", sourceReference = null, dateAdded = java.time.Instant.now(),
            lastPlayed = null, playCount = 0, isFavorite = false
        )
        assertEquals("3:05", song.formattedDuration)
    }

    @Test
    fun formattedDurationHandlesZero() {
        val song = Song(
            id = 1, title = "Test", artist = "Artist", album = null, albumArtist = null,
            durationMs = 0, localUri = "c://1", artworkUri = null, mimeType = null,
            sourceType = "local", sourceReference = null, dateAdded = java.time.Instant.now(),
            lastPlayed = null, playCount = 0, isFavorite = false
        )
        assertEquals("0:00", song.formattedDuration)
    }

    @Test
    fun playbackStateProgressIsNormalized() {
        val state = com.amiya.localify.player.PlaybackState(
            isPlaying = true, currentPositionMs = 15_000, durationMs = 60_000,
            bufferedPositionMs = 30_000, shuffleEnabled = false, repeatMode = 0, error = null
        )
        assertEquals(0.25f, state.progress, 0.001f)
    }
}
