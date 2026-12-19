package com.amiya.localify.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPlaceholdersTest {

    @Test
    fun unknownArtist_coversNullBlankLegacyAndMediaStoreSpellings() {
        assertTrue(MusicPlaceholders.isUnknownArtist(null))
        assertTrue(MusicPlaceholders.isUnknownArtist(""))
        assertTrue(MusicPlaceholders.isUnknownArtist("Unknown Artist"))
        assertTrue(MusicPlaceholders.isUnknownArtist("<unknown>"))
        assertTrue(MusicPlaceholders.isUnknownArtist("unknown"))
        assertFalse(MusicPlaceholders.isUnknownArtist("Artist Alpha"))
    }

    @Test
    fun unknownAlbum_coversNullBlankLegacyAndMediaStoreSpellings() {
        assertTrue(MusicPlaceholders.isUnknownAlbum(null))
        assertTrue(MusicPlaceholders.isUnknownAlbum("  "))
        assertTrue(MusicPlaceholders.isUnknownAlbum("Unknown Album"))
        assertTrue(MusicPlaceholders.isUnknownAlbum("<unknown>"))
        assertTrue(MusicPlaceholders.isUnknownAlbum("unknown"))
        assertFalse(MusicPlaceholders.isUnknownAlbum("Test Album"))
    }
}
