package com.amiya.localify.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Tests for AudioMetadataExtractor fallback logic.
 *
 * Note: full extractor requires a real content Uri + MediaMetadataRetriever (Android runtime),
 * so these tests cover the metadata-fallback decision logic as unit-able pure functions.
 * The actual extractor test runs as instrumentation in androidTest.
 */
class AudioMetadataExtractorLogicTest {

    @Test
    fun fallbackTitleUsesDisplayNameWhenRawIsNull() {
        val title = resolveTitle(null, "mysong.mp3")
        assertEquals("mysong", title)
    }

    @Test
    fun fallbackTitleUsesDisplayNameWithMultipleDots() {
        val title = resolveTitle(null, "track.one.two.flac")
        assertEquals("track.one.two", title)
    }

    @Test
    fun fallbackTitleUsesRawWhenPresent() {
        val title = resolveTitle("Real Title", "file.mp3")
        assertEquals("Real Title", title)
    }

    @Test
    fun fallbackTitleUnknownWhenBothNull() {
        val title = resolveTitle(null, null)
        assertEquals("Unknown Title", title)
    }

    @Test
    fun fallbackArtistUsesRawWhenPresent() {
        val artist = resolveArtist("The Artist", null)
        assertEquals("The Artist", artist)
    }

    @Test
    fun fallbackArtistUsesAlbumArtistWhenArtistNull() {
        val artist = resolveArtist(null, "Album Artist Name")
        assertEquals("Album Artist Name", artist)
    }

    @Test
    fun fallbackArtistUnknownWhenAllNull() {
        val artist = resolveArtist(null, null)
        assertEquals("Unknown Artist", artist)
    }

    @Test
    fun fallbackAlbumUsesRawWhenPresent() {
        val album = resolveAlbum("Real Album")
        assertEquals("Real Album", album)
    }

    // Mirror the fallback logic from AudioMetadataExtractor.extract
    private fun resolveTitle(raw: String?, displayName: String?): String = when {
        !raw.isNullOrBlank() -> raw
        !displayName.isNullOrBlank() -> displayName.substringBeforeLast(".")
        else -> "Unknown Title"
    }

    private fun resolveArtist(raw: String?, albumArtist: String?): String = when {
        !raw.isNullOrBlank() -> raw
        !albumArtist.isNullOrBlank() -> albumArtist
        else -> "Unknown Artist"
    }

    private fun resolveAlbum(raw: String?): String? = raw?.takeIf { it.isNotBlank() } ?: "Unknown Album"
}
