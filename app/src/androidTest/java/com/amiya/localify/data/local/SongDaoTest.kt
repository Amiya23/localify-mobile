package com.amiya.localify.data.local

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Instrumentation tests for SongDao + LocalifyDatabase (in-memory).
 * Run on Android since Room needs Android runtime.
 */
class SongDaoTest {

    private fun db(): LocalifyDatabase =
        LocalifyDatabase.createInMemory(ApplicationProvider.getApplicationContext())

    @Test
    fun insertAndQuerySong() = runTest {
        val db = db()
        val entity = SongEntity(
            title = "Test Song", artist = "Test Artist", album = "Test Album", albumArtist = "Test AA",
            durationMs = 180_000, localUri = "content://test/song.mp3", artworkUri = null,
            mimeType = "audio/mpeg", sourceType = "local", sourceReference = null,
            dateAdded = java.time.Instant.now(), lastPlayed = null, playCount = 0, isFavorite = false
        )
        val id = db.songDao().insert(entity)
        assertThat(id).isGreaterThan(0L)

        val loaded = db.songDao().getByIdSync(id)
        assertThat(loaded).isNotNull()
        assertThat(loaded?.title).isEqualTo("Test Song")
        assertThat(loaded?.artist).isEqualTo("Test Artist")
        db.close()
    }

    @Test
    fun favoriteAndUnfavorite() = runTest {
        val db = db()
        val id = db.songDao().insert(SongEntity(
            title = "Fav", artist = "A", album = null, albumArtist = null, durationMs = 1,
            localUri = "c://f", artworkUri = null, mimeType = null, sourceType = "local", sourceReference = null,
            dateAdded = java.time.Instant.now(), lastPlayed = null, playCount = 0, isFavorite = false
        ))
        db.songDao().setFavorite(id, true)
        assertThat(db.songDao().getFavorites().first()).hasSize(1)

        db.songDao().setFavorite(id, false)
        assertThat(db.songDao().getFavorites().first()).isEmpty()
        db.close()
    }

    @Test
    fun duplicateDetectionByUri() = runTest {
        val db = db()
        val id = db.songDao().insert(SongEntity(
            title = "D", artist = "A", album = null, albumArtist = null, durationMs = 1,
            localUri = "content://same/uri", artworkUri = null, mimeType = null, sourceType = "local", sourceReference = null,
            dateAdded = java.time.Instant.now(), lastPlayed = null, playCount = 0, isFavorite = false
        ))
        assertThat(db.songDao().countByUri("content://same/uri")).isEqualTo(1)
        assertThat(db.songDao().findByUri("content://same/uri")?.id).isEqualTo(id)
        db.close()
    }

    /**
     * The same audio file has a SAF tree URI and a MediaStore URI. URI-string dedupe can
     * never match them, so "Scan Device" after a folder import duplicated the whole
     * library. Content identity (title + artist + exact duration) must match instead.
     */
    @Test
    fun contentDedupeMatchesAcrossUriForms() = runTest {
        val db = db()
        val id = db.songDao().insert(SongEntity(
            title = "Same Track", artist = "Same Artist", album = null, albumArtist = null,
            durationMs = 180_000,
            localUri = "content://com.android.externalstorage.documents/tree/x/document/y",
            artworkUri = null, mimeType = null, sourceType = "local", sourceReference = null,
            dateAdded = java.time.Instant.now(), lastPlayed = null, playCount = 0, isFavorite = false
        ))
        assertThat(db.songDao().findByContent("Same Track", "Same Artist", 180_000)?.id)
            .isEqualTo(id)
        // Different duration is a different recording, not a duplicate.
        assertThat(db.songDao().findByContent("Same Track", "Same Artist", 181_000)).isNull()
        db.close()
    }

    @Test
    fun recordPlayUpdatesStats() = runTest {
        val db = db()
        val id = db.songDao().insert(SongEntity(
            title = "P", artist = "A", album = null, albumArtist = null, durationMs = 1,
            localUri = "c://p", artworkUri = null, mimeType = null, sourceType = "local", sourceReference = null,
            dateAdded = java.time.Instant.now(), lastPlayed = null, playCount = 0, isFavorite = false
        ))
        // Instants are stored as epoch millis. Newer Android clocks report microseconds, so an
        // untruncated Instant.now() can never round-trip equal.
        val now = java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS)
        db.songDao().recordPlay(id, now)
        val loaded = db.songDao().getByIdSync(id)
        assertThat(loaded?.playCount).isEqualTo(1)
        assertThat(loaded?.lastPlayed).isEqualTo(now)
        db.close()
    }

    private fun song(
        uri: String,
        title: String = "Song",
        artist: String = "Artist",
        album: String? = null
    ) = SongEntity(
        title = title, artist = artist, album = album, albumArtist = null, durationMs = 1,
        localUri = uri, artworkUri = null, mimeType = null, sourceType = "local",
        sourceReference = null, dateAdded = java.time.Instant.now(), lastPlayed = null,
        playCount = 0, isFavorite = false
    )

    /**
     * A scan flags a deleted file missing. The row must disappear from every listing
     * without being deleted, so its favorite/play stats survive a restore.
     */
    @Test
    fun missingRow_isHiddenFromListingsButKept() = runTest {
        val db = db()
        val kept = db.songDao().insert(song("c://kept", "Kept"))
        val gone = db.songDao().insert(song("c://gone", "Gone"))
        db.songDao().setMissing(listOf(gone), true)

        assertThat(db.songDao().getAll().first().map { it.id }).containsExactly(kept)
        assertThat(db.songDao().getVisibleSync().map { it.id }).containsExactly(kept)
        assertThat(db.songDao().getAllSync().map { it.id }).containsExactly(kept, gone)
        assertThat(db.songDao().getByIdSync(gone)?.isMissing).isTrue()
        db.close()
    }

    @Test
    fun clearMissing_restoresRowWithUserDataIntact() = runTest {
        val db = db()
        val id = db.songDao().insert(song("c://back", "Back"))
        db.songDao().setFavorite(id, true)
        db.songDao().recordPlay(id, java.time.Instant.now())
        db.songDao().setMissing(listOf(id), true)

        db.songDao().clearMissing(id)

        val restored = db.songDao().getByIdSync(id)
        assertThat(restored?.isMissing).isFalse()
        assertThat(restored?.isFavorite).isTrue()
        assertThat(restored?.playCount).isEqualTo(1)
        assertThat(db.songDao().getAll().first().map { it.id }).containsExactly(id)
        db.close()
    }

    @Test
    fun setMissing_updatesEveryGivenId() = runTest {
        val db = db()
        val a = db.songDao().insert(song("c://a"))
        val b = db.songDao().insert(song("c://b"))

        assertThat(db.songDao().setMissing(listOf(a, b), true)).isEqualTo(2)
        assertThat(db.songDao().getAll().first()).isEmpty()
        assertThat(db.songDao().getFavorites().first()).isEmpty()
        db.close()
    }

    /**
     * Re-tagging a file must not reset what the user did with it: a title refresh is
     * not a reason to lose a favorite or a play count.
     */
    @Test
    fun updateMetadata_keepsUserData() = runTest {
        val db = db()
        val id = db.songDao().insert(song("c://retag", "Old Title", "Old Artist"))
        db.songDao().setFavorite(id, true)
        db.songDao().recordPlay(id, java.time.Instant.now())
        val dateAdded = db.songDao().getByIdSync(id)!!.dateAdded

        db.songDao().updateMetadata(
            id = id,
            title = "New Title",
            artist = "New Artist",
            album = "New Album",
            albumArtist = "New Album Artist",
            durationMs = 200_000,
            mimeType = "audio/flac"
        )

        val updated = db.songDao().getByIdSync(id)!!
        assertThat(updated.title).isEqualTo("New Title")
        assertThat(updated.artist).isEqualTo("New Artist")
        assertThat(updated.album).isEqualTo("New Album")
        assertThat(updated.albumArtist).isEqualTo("New Album Artist")
        assertThat(updated.durationMs).isEqualTo(200_000)
        assertThat(updated.mimeType).isEqualTo("audio/flac")
        assertThat(updated.isFavorite).isTrue()
        assertThat(updated.playCount).isEqualTo(1)
        assertThat(updated.dateAdded).isEqualTo(dateAdded)
        db.close()
    }

    /**
     * A missing song keeps its playlist membership so a returning file heals, but the
     * playlist must stop listing it — otherwise the row is hidden in the Library and
     * still visible (and unplayable) in the playlist.
     */
    @Test
    fun missingSong_isHiddenFromPlaylistSongsButMembershipKept() = runTest {
        val db = db()
        val playlistId = db.playlistDao().insert(
            PlaylistEntity(name = "Mix", description = null, artworkUri = null)
        )
        val present = db.songDao().insert(song("c://present"))
        val gone = db.songDao().insert(song("c://gone"))
        db.playlistSongDao().insert(PlaylistSongEntity(playlistId, present, 0))
        db.playlistSongDao().insert(PlaylistSongEntity(playlistId, gone, 1))

        db.songDao().setMissing(listOf(gone), true)

        assertThat(db.playlistSongDao().getSongsByPlaylistIdSync(playlistId).map { it.id })
            .containsExactly(present)
        assertThat(db.playlistSongDao().getSongsByPlaylistId(playlistId).first().map { it.id })
            .containsExactly(present)
        assertThat(db.playlistSongDao().getByPlaylistIdSync(playlistId).map { it.songId })
            .containsExactly(present, gone)
        db.close()
    }

    /**
     * Artist index: one row per artist, missing songs excluded, placeholder/blank names
     * dropped, and albumCount derived from the distinct non-placeholder albums.
     */
    @Test
    fun artistSummaries_groupAndExcludeMissingAndPlaceholders() = runTest {
        val db = db()
        db.songDao().insert(song("c://a1", "One", "Artist A", album = "Album X"))
        db.songDao().insert(song("c://a2", "Two", "Artist A", album = "Album X"))
        db.songDao().insert(song("c://a3", "Three", "Artist A", album = "Album Y"))
        db.songDao().insert(song("c://b1", "B", "Artist B"))
        val gone = db.songDao().insert(song("c://gone", "Gone", "Gone Artist"))
        db.songDao().setMissing(listOf(gone), true)
        db.songDao().insert(song("c://unknown", "U", "Unknown Artist"))
        db.songDao().insert(song("c://mediastore", "M", "<unknown>"))
        db.songDao().insert(song("c://blank", "Blank", ""))

        val artists = db.songDao().getArtistSummaries().first()

        assertThat(artists.map { it.name }).containsExactly("Artist A", "Artist B").inOrder()
        val artistA = artists.first { it.name == "Artist A" }
        assertThat(artistA.songCount).isEqualTo(3)
        assertThat(artistA.albumCount).isEqualTo(2)
        assertThat(artists.none { it.name == "Gone Artist" }).isTrue()
        db.close()
    }

    @Test
    fun albumSummaries_groupAndExcludeMissingAndPlaceholders() = runTest {
        val db = db()
        db.songDao().insert(song("c://x1", "One", "Artist A", album = "Album X"))
        db.songDao().insert(song("c://x2", "Two", "Artist A", album = "Album X"))
        db.songDao().insert(song("c://y1", "Y", "Artist B", album = "Album Y"))
        val gone = db.songDao().insert(song("c://gone", "Gone", "Artist C", album = "Gone Album"))
        db.songDao().setMissing(listOf(gone), true)
        db.songDao().insert(song("c://none", "No Album", "Artist D", album = null))
        db.songDao().insert(song("c://unknown", "Unknown", "Artist E", album = "Unknown Album"))
        db.songDao().insert(song("c://mediastore", "MediaStore", "Artist G", album = "<unknown>"))
        db.songDao().insert(song("c://blank", "Blank", "Artist F", album = ""))

        val albums = db.songDao().getAlbumSummaries().first()

        assertThat(albums.map { it.name }).containsExactly("Album X", "Album Y").inOrder()
        val albumX = albums.first { it.name == "Album X" }
        assertThat(albumX.songCount).isEqualTo(2)
        assertThat(albumX.artist).isEqualTo("Artist A")
        assertThat(albums.none { it.name == "Gone Album" }).isTrue()
        db.close()
    }

    @Test
    fun artistAndAlbumSearch_onlyReturnVisibleMatches() = runTest {
        val db = db()
        db.songDao().insert(song("c://1", "One", "The Beatles", album = "Abbey Road"))
        db.songDao().insert(song("c://2", "Two", "Other", album = "Other Album"))
        val gone = db.songDao().insert(song("c://gone", "Gone", "The Beatles", album = "Abbey Road"))
        db.songDao().setMissing(listOf(gone), true)

        val artists = db.songDao().searchArtistSummaries("beatles").first()
        assertThat(artists.map { it.name }).containsExactly("The Beatles")
        assertThat(artists.first().songCount).isEqualTo(1)

        val albums = db.songDao().searchAlbumSummaries("abbey").first()
        assertThat(albums.map { it.name }).containsExactly("Abbey Road")
        assertThat(albums.first().songCount).isEqualTo(1)
        db.close()
    }
}
