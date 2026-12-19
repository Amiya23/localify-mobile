package com.amiya.localify.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3U output for playlist export.
 *
 * Context: playlists live only in the app's database, so uninstalling the app lost them.
 * Exporting to M3U is the escape hatch, and it has to produce a file other players read.
 */
class PlaylistExportTest {

    private fun entry(
        title: String,
        artist: String = "Artist",
        durationMs: Long = 214_000L,
        localUri: String = "content://media/external/audio/media/42"
    ) = PlaylistExport.Entry(title, artist, durationMs, localUri)

    @Test
    fun startsWithExtendedM3uHeader() {
        val text = PlaylistExport.buildM3u(emptyList())
        assertEquals("#EXTM3U\n", text)
    }

    @Test
    fun writesDurationInWholeSeconds() {
        val text = PlaylistExport.buildM3u(listOf(entry("Song", durationMs = 214_900L)))
        assertTrue(text.contains("#EXTINF:214,Artist - Song"))
    }

    @Test
    fun negativeOrUnknownDurationBecomesZero() {
        val text = PlaylistExport.buildM3u(listOf(entry("Song", durationMs = -1L)))
        assertTrue(text.contains("#EXTINF:0,"))
    }

    @Test
    fun unknownArtistDoesNotLeaveADanglingSeparator() {
        val text = PlaylistExport.buildM3u(listOf(entry("Voice note", artist = "")))
        assertTrue(text.contains("#EXTINF:214,Voice note"))
        assertFalse(text.contains(" - Voice note"))
    }

    @Test
    fun newlinesInTitlesCannotCorruptTheFile() {
        // A newline would start a new M3U line and silently become a bogus entry.
        val text = PlaylistExport.buildM3u(listOf(entry("Line1\nLine2")))
        assertTrue(text.contains("Artist - Line1 Line2"))
        // header, EXTINF, location, plus the empty string after the trailing newline
        assertEquals(4, text.lines().size)
    }

    @Test
    fun safDocumentUriBecomesAPlainPath() {
        assertEquals(
            "/storage/emulated/0/Music/A - Antithesis - Dika/110 - Tenxi.mp3",
            PlaylistExport.locationOf(
                "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FA%20-%20Antithesis%20-%20Dika%2F110%20-%20Tenxi.mp3"
            )
        )
    }

    @Test
    fun removableVolumeDocumentUriMapsToItsMountPoint() {
        assertEquals(
            "/storage/1B0E-3A4F/Music/song.flac",
            PlaylistExport.locationOf(
                "content://com.android.externalstorage.documents/document/1B0E-3A4F%3AMusic%2Fsong.flac"
            )
        )
    }

    @Test
    fun mediaStoreUriIsKeptAsIs() {
        val uri = "content://media/external/audio/media/118243"
        assertEquals(uri, PlaylistExport.locationOf(uri))
    }

    @Test
    fun plainPathIsUnchanged() {
        assertEquals("/sdcard/Music/a.mp3", PlaylistExport.locationOf("/sdcard/Music/a.mp3"))
    }

    @Test
    fun blankUriProducesEmptyLine() {
        assertEquals("", PlaylistExport.locationOf(""))
        assertEquals("", PlaylistExport.locationOf("   "))
    }

    @Test
    fun invalidPercentEscapeIsLeftAlone() {
        // Better to write something odd than to throw while exporting.
        assertEquals(
            "/storage/emulated/0/Music/100%.mp3",
            PlaylistExport.locationOf("content://x/document/primary%3AMusic%2F100%25.mp3")
        )
    }

    @Test
    fun orderIsPreserved() {
        val text = PlaylistExport.buildM3u(
            listOf(entry("First"), entry("Second"), entry("Third"))
        )
        val first = text.indexOf("First")
        val second = text.indexOf("Second")
        val third = text.indexOf("Third")
        assertTrue(first in 0 until second)
        assertTrue(second in 0 until third)
    }

    @Test
    fun everyEntryProducesTwoLinesAfterTheHeader() {
        val text = PlaylistExport.buildM3u(listOf(entry("A"), entry("B")))
        // header + (EXTINF + location) per song
        assertEquals(5, text.trimEnd('\n').lines().size)
    }
}
