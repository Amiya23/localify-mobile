package com.amiya.localify.domain.repository

import com.amiya.localify.domain.model.AlbumSummary
import com.amiya.localify.domain.model.ArtistSummary
import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for songs.
 */
interface SongRepository {

    suspend fun insert(song: Song): Long
    fun getById(id: Long): Flow<Song?>
    fun getAll(): Flow<List<Song>>
    fun getFavorites(): Flow<List<Song>>
    fun search(query: String): Flow<List<Song>>
    fun getRecentlyPlayed(limit: Int): Flow<List<Song>>
    fun getRecentlyAdded(limit: Int): Flow<List<Song>>
    fun getByArtist(artist: String): Flow<List<Song>>
    fun getByAlbum(album: String): Flow<List<Song>>

    // --- Artist / album indexes ---
    // Derived from the songs table: there is no artist/album table, and adding one
    // is not part of this sprint. See [com.amiya.localify.data.local.SongDao].
    fun getArtistSummaries(): Flow<List<ArtistSummary>>
    fun searchArtistSummaries(query: String): Flow<List<ArtistSummary>>
    fun getAlbumSummaries(): Flow<List<AlbumSummary>>
    fun searchAlbumSummaries(query: String): Flow<List<AlbumSummary>>

    suspend fun setFavorite(id: Long, favorite: Boolean): Int
    suspend fun recordPlay(id: Long, lastPlayed: java.time.Instant): Int
    suspend fun delete(id: Long): Int
    suspend fun updateArtwork(id: Long, artworkUri: String?): Int
    suspend fun findByUri(uri: String): Song?

    /**
     * Find a song that is the same audio file as [title]/[artist]/[durationMs] even if it
     * was imported under a different URI. See [com.amiya.localify.data.local.SongDao.findByContent].
     */
    suspend fun findByContent(title: String, artist: String, durationMs: Long): Song?

    // --- Scan reconciliation ---

    /**
     * Every song row, including ones already flagged missing. Reconciliation needs the
     * full set: a row that is still hidden must be visible to the plan so a file that
     * came back can be restored.
     */
    suspend fun getAllSync(): List<Song>

    /**
     * Every song currently visible in the library (missing rows excluded). A scan compares
     * this against what it found on disk to decide what disappeared.
     */
    suspend fun getVisibleSync(): List<Song>

    /** Hide [ids] from the library without deleting their history or playlist membership. */
    suspend fun markMissing(ids: List<Long>): Int

    /** Un-hide a song whose file is back. */
    suspend fun clearMissing(id: Long): Int

    /**
     * Refresh the descriptive tags of an existing song after the file's metadata changed.
     * Favorite state, play count, last-played and dateAdded are preserved by design.
     */
    suspend fun updateMetadata(
        id: Long,
        title: String,
        artist: String,
        album: String?,
        albumArtist: String?,
        durationMs: Long,
        mimeType: String?
    ): Int
}