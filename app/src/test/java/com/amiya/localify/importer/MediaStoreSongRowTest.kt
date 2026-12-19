package com.amiya.localify.importer

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant

/**
 * Unit tests for MediaStoreSongRow fallback logic (pure Kotlin, no Android runtime).
 */
class MediaStoreSongRowTest {

    @Test
    fun fallbackTitleUsesDisplayNameWhenTitleMissing() {
        val row = MediaStoreSongRow(
            mediaStoreId = 1L, contentUri = "content://media/external/audio/media/1",
            title = null, artist = "Artist", album = "Album", albumArtist = null,
            durationMs = 180_000, mimeType = "audio/mpeg", dateAdded = null, sizeBytes = 5_000_000
        )
        val entity = row.toEntity()
        assertThat(entity.title).isEqualTo("1") // fallback to last path segment
    }

    @Test
    fun fallbackArtistUsesAlbumArtistWhenArtistNull() {
        val row = MediaStoreSongRow(1L, "content://x/1", "Title", null, null, "AA", 1000, null, null, 0)
        val entity = row.toEntity()
        assertThat(entity.artist).isEqualTo("AA")
    }

    @Test
    fun fallbackArtistIsUnknownWhenAllNull() {
        val row = MediaStoreSongRow(2L, "content://x/2", "Title", null, null, null, 1000, null, null, 0)
        val entity = row.toEntity()
        assertThat(entity.artist).isEqualTo("Unknown Artist")
    }

    @Test
    fun fallbackAlbumIsUnknownWhenNull() {
        val row = MediaStoreSongRow(3L, "content://x/3", "Title", "Artist", null, null, 1000, null, null, 0)
        val entity = row.toEntity()
        assertThat(entity.album).isEqualTo("Unknown Album")
    }

    @Test
    fun sourceTypeIsMediaStore() {
        val row = MediaStoreSongRow(4L, "content://x/4", "T", "A", "B", null, 5000, "audio/mpeg", null, 0)
        val entity = row.toEntity()
        assertThat(entity.sourceType).isEqualTo("media_store")
        assertThat(entity.sourceReference).isEqualTo("4")
    }

    @Test
    fun artworkUriIsNullAtCreation() {
        val row = MediaStoreSongRow(5L, "content://x/5", "T", "A", null, null, 5000, null, null, 0)
        val entity = row.toEntity()
        assertThat(entity.artworkUri).isNull()
    }

    @Test
    fun dateAddedFallbackUsesNowWhenNull() {
        val before = Instant.now()
        val row = MediaStoreSongRow(6L, "content://x/6", "T", "A", null, null, 5000, null, null, 0)
        val entity = row.toEntity()
        assertThat(entity.dateAdded.epochSecond).isGreaterThan(before.epochSecond.minus(1))
    }
}
