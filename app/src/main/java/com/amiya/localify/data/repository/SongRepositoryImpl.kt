package com.amiya.localify.data.repository

import com.amiya.localify.data.local.AlbumSummaryRow
import com.amiya.localify.data.local.ArtistSummaryRow
import com.amiya.localify.data.local.LikeEscape
import com.amiya.localify.data.local.LocalifyDatabase
import com.amiya.localify.data.local.SongEntity
import com.amiya.localify.domain.model.AlbumSummary
import com.amiya.localify.domain.model.ArtistSummary
import com.amiya.localify.domain.model.Song
import com.amiya.localify.domain.repository.SongRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * SongRepository implementation using Room.
 */
class SongRepositoryImpl(
    private val database: LocalifyDatabase
) : SongRepository {

    private val songDao = database.songDao()

    private fun SongEntity.toDomain(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        durationMs = durationMs,
        localUri = localUri,
        artworkUri = artworkUri,
        mimeType = mimeType,
        sourceType = sourceType,
        sourceReference = sourceReference,
        dateAdded = dateAdded,
        lastPlayed = lastPlayed,
        playCount = playCount,
        isFavorite = isFavorite,
        isMissing = isMissing
    )

    private fun Song.toEntity(): SongEntity = SongEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        durationMs = durationMs,
        localUri = localUri,
        artworkUri = artworkUri,
        mimeType = mimeType,
        sourceType = sourceType,
        sourceReference = sourceReference,
        dateAdded = dateAdded,
        lastPlayed = lastPlayed,
        playCount = playCount,
        isFavorite = isFavorite,
        isMissing = isMissing
    )

    override suspend fun insert(song: Song): Long = songDao.insert(song.toEntity())

    override fun getById(id: Long): Flow<Song?> = songDao.getById(id).map { it?.toDomain() }

    override fun getAll(): Flow<List<Song>> = songDao.getAll().map { list -> list.map { it.toDomain() } }

    override fun getFavorites(): Flow<List<Song>> = songDao.getFavorites().map { list -> list.map { it.toDomain() } }

    override fun search(query: String): Flow<List<Song>> = songDao.search(LikeEscape.escapeLike(query)).map { list -> list.map { it.toDomain() } }

    override fun getRecentlyPlayed(limit: Int): Flow<List<Song>> = songDao.getRecentlyPlayed(limit).map { list -> list.map { it.toDomain() } }

    override fun getRecentlyAdded(limit: Int): Flow<List<Song>> = songDao.getRecentlyAdded(limit).map { list -> list.map { it.toDomain() } }

    override fun getByArtist(artist: String): Flow<List<Song>> = songDao.getByArtist(artist).map { list -> list.map { it.toDomain() } }

    override fun getByAlbum(album: String): Flow<List<Song>> = songDao.getByAlbum(album).map { list -> list.map { it.toDomain() } }

    override fun getArtistSummaries(): Flow<List<ArtistSummary>> =
        songDao.getArtistSummaries().map { rows -> rows.map { it.toDomain() } }

    override fun searchArtistSummaries(query: String): Flow<List<ArtistSummary>> =
        songDao.searchArtistSummaries(LikeEscape.escapeLike(query)).map { rows -> rows.map { it.toDomain() } }

    override fun getAlbumSummaries(): Flow<List<AlbumSummary>> =
        songDao.getAlbumSummaries().map { rows -> rows.map { it.toDomain() } }

    override fun searchAlbumSummaries(query: String): Flow<List<AlbumSummary>> =
        songDao.searchAlbumSummaries(LikeEscape.escapeLike(query)).map { rows -> rows.map { it.toDomain() } }

    private fun ArtistSummaryRow.toDomain(): ArtistSummary =
        ArtistSummary(name = name, songCount = songCount, albumCount = albumCount, artworkUri = artworkUri)

    private fun AlbumSummaryRow.toDomain(): AlbumSummary =
        AlbumSummary(name = name, artist = artist, songCount = songCount, artworkUri = artworkUri)

    override suspend fun setFavorite(id: Long, favorite: Boolean): Int = songDao.setFavorite(id, favorite)

    override suspend fun recordPlay(id: Long, lastPlayed: java.time.Instant): Int = songDao.recordPlay(id, lastPlayed)

    override suspend fun delete(id: Long): Int = songDao.delete(id)

    override suspend fun updateArtwork(id: Long, artworkUri: String?): Int =
        songDao.updateArtwork(id, artworkUri)

    /**
     * Restore a saved queue. Room returns rows in unspecified order for an IN(...)
     * clause, so results are re-ordered to match [songIds]. Ids with no matching row
     * (song deleted or removed from the library) are dropped, which shrinks the queue
     * instead of leaving a hole in it.
     */
    suspend fun getByIdsOrdered(songIds: List<Long>): List<Song> {
        if (songIds.isEmpty()) return emptyList()
        val byId = songDao.getByIdsSync(songIds).associate { it.id to it.toDomain() }
        return songIds.mapNotNull { byId[it] }
    }


    override suspend fun findByUri(uri: String): Song? = songDao.findByUri(uri)?.toDomain()

    override suspend fun findByContent(title: String, artist: String, durationMs: Long): Song? =
        songDao.findByContent(title, artist, durationMs)?.toDomain()

    // --- Scan reconciliation ---

    override suspend fun getAllSync(): List<Song> =
        songDao.getAllSync().map { it.toDomain() }

    override suspend fun getVisibleSync(): List<Song> =
        songDao.getVisibleSync().map { it.toDomain() }

    override suspend fun markMissing(ids: List<Long>): Int {
        if (ids.isEmpty()) return 0
        // Chunked: SQLite caps the number of bound variables per statement (999 on older
        // versions), and a large library can easily produce more missing ids than that.
        return ids.chunked(SQLITE_MAX_VARIABLES).sumOf { songDao.setMissing(it, true) }
    }

    override suspend fun clearMissing(id: Long): Int = songDao.clearMissing(id)

    override suspend fun updateMetadata(
        id: Long,
        title: String,
        artist: String,
        album: String?,
        albumArtist: String?,
        durationMs: Long,
        mimeType: String?
    ): Int = songDao.updateMetadata(id, title, artist, album, albumArtist, durationMs, mimeType)

    private companion object {
        /** Conservative bound on SQLite host parameters per statement. */
        const val SQLITE_MAX_VARIABLES = 900
    }
}
