package com.amiya.localify.data.repository

import com.amiya.localify.data.local.LocalifyDatabase
import com.amiya.localify.data.local.PlaylistEntity
import com.amiya.localify.data.local.PlaylistSongEntity
import com.amiya.localify.domain.model.Playlist
import com.amiya.localify.domain.model.PlaylistValidation
import com.amiya.localify.domain.model.Song
import com.amiya.localify.domain.playlist.PlaylistOrdering
import com.amiya.localify.domain.repository.AddSongsResult
import com.amiya.localify.domain.repository.PlaylistRepository
import com.amiya.localify.importer.FolderPlaylistNaming
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

class PlaylistRepositoryImpl(
    private val database: LocalifyDatabase
) : PlaylistRepository {

    private val playlistDao = database.playlistDao()
    private val playlistSongDao = database.playlistSongDao()
    private val songDao = database.songDao()

    private fun PlaylistEntity.toDomain(): Playlist = Playlist(
        id = id, name = name, description = description, artworkUri = artworkUri,
        dateCreated = dateCreated, dateModified = dateModified,
        sourceFolderUri = sourceFolderUri
    )

    private fun Playlist.toEntity(): PlaylistEntity = PlaylistEntity(
        id = id, name = name, description = description, artworkUri = artworkUri,
        dateCreated = dateCreated, dateModified = dateModified,
        sourceFolderUri = sourceFolderUri
    )

    // --- Base ---
    override suspend fun insert(playlist: Playlist): Long = playlistDao.insert(playlist.toEntity())
    override fun getById(id: Long): Flow<Playlist?> = playlistDao.getById(id).map { it?.toDomain() }
    override fun getAll(): Flow<List<Playlist>> = playlistDao.getAll().map { it.map { e -> e.toDomain() } }
    override suspend fun update(id: Long, name: String, description: String?, artworkUri: String?, dateModified: Instant): Int =
        playlistDao.update(id, name, description, artworkUri, dateModified)
    override suspend fun delete(id: Long): Int = playlistDao.delete(id)

    override suspend fun getByIdSync(id: Long): Playlist? = playlistDao.getByIdSync(id)?.toDomain()

    // --- Phase 5 ---
    override suspend fun create(name: String, description: String?): Result<Long> {
        when (val v = PlaylistValidation.validateName(name)) {
            is PlaylistValidation.Result.Invalid -> return Result.failure(IllegalArgumentException(v.reason))
            PlaylistValidation.Result.Valid -> {}
        }
        val clean = PlaylistValidation.sanitizeName(name)
        val now = Instant.now()
        val entity = PlaylistEntity(
            name = clean, description = description?.takeIf { it.isNotBlank() },
            artworkUri = null, dateCreated = now, dateModified = now
        )
        return try {
            val id = playlistDao.insert(entity)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun rename(id: Long, newName: String): Result<Unit> {
        when (val v = PlaylistValidation.validateName(newName)) {
            is PlaylistValidation.Result.Invalid -> return Result.failure(IllegalArgumentException(v.reason))
            PlaylistValidation.Result.Valid -> {}
        }
        val clean = PlaylistValidation.sanitizeName(newName)
        val existing = playlistDao.getByIdSync(id) ?: return Result.failure(NoSuchElementException("Playlist $id not found"))
        return try {
            playlistDao.update(id, clean, existing.description, existing.artworkUri, Instant.now())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getSongs(playlistId: Long): Flow<List<Song>> =
        playlistSongDao.getSongsByPlaylistId(playlistId).map { list -> list.map { it.toDomain() } }

    override suspend fun getSongsSync(playlistId: Long): List<Song> =
        playlistSongDao.getSongsByPlaylistIdSync(playlistId).map { it.toDomain() }

    override suspend fun addSongs(playlistId: Long, songIds: List<Long>): AddSongsResult {
        if (songIds.isEmpty()) return AddSongsResult(0, 0)
        val playlist = playlistDao.getByIdSync(playlistId) ?: return AddSongsResult(0, 0, songIds.size)
        var added = 0
        var dup = 0
        var missing = 0
        var nextPos = (playlistSongDao.getMaxPosition(playlistId) ?: -1) + 1
        for (sid in songIds.distinct()) {
            if (songDao.getByIdSync(sid) == null) { missing++; continue }
            if (playlistSongDao.exists(playlistId, sid) > 0) { dup++; continue }
            val row = playlistSongDao.insertIgnore(PlaylistSongEntity(playlistId, sid, nextPos))
            if (row != -1L) { added++; nextPos++ } else { dup++ }
        }
        return AddSongsResult(added, dup, missing)
    }

    /**
     * Bulk variant of [addSongs] for whole-folder syncs, where the input can be hundreds of ids.
     *
     * [addSongs] costs two queries per song (getByIdSync + exists), which is fine for a handful
     * of picks but not for a folder of 500 tracks re-scanned on every Library open. This reads
     * the playlist's existing membership and the library's id set once, then inserts the
     * remainder in a single batch. Semantics match [addSongs]: existing members are counted as
     * duplicates, unknown ids as missing, order is preserved, and nothing is removed.
     */
    override suspend fun addSongsBulk(
        playlistId: Long,
        songIds: List<Long>,
        knownSongIds: Set<Long>?
    ): AddSongsResult {
        if (songIds.isEmpty()) return AddSongsResult(0, 0)
        if (playlistDao.getByIdSync(playlistId) == null) return AddSongsResult(0, 0, songIds.size)

        val alreadyIn = playlistSongDao.getSongIdsSync(playlistId).toHashSet()
        // The folder-sync caller already holds the library in memory and passes it in; only a
        // caller without that context pays for the extra table read.
        val knownSongs = knownSongIds ?: songDao.getAllSync().mapTo(HashSet()) { it.id }
        var nextPos = (playlistSongDao.getMaxPosition(playlistId) ?: -1) + 1

        var missing = 0
        var dup = 0
        val toInsert = mutableListOf<PlaylistSongEntity>()
        for (sid in songIds.distinct()) {
            if (sid !in knownSongs) { missing++; continue }
            if (sid in alreadyIn) { dup++; continue }
            toInsert += PlaylistSongEntity(playlistId, sid, nextPos++)
        }
        if (toInsert.isEmpty()) return AddSongsResult(0, dup, missing)

        val rows = playlistSongDao.insertAllIgnore(toInsert)
        val added = rows.count { it != -1L }
        return AddSongsResult(added, dup + (toInsert.size - added), missing)
    }

    override suspend fun removeSong(playlistId: Long, songId: Long): Boolean =
        playlistSongDao.removeSong(playlistId, songId) > 0

    override suspend fun moveUp(playlistId: Long, songId: Long): Boolean {
        val rows = playlistSongDao.getByPlaylistIdSync(playlistId)
        val currentOrder = rows.map { it.songId }
        val plan = PlaylistOrdering.planMoveUp(currentOrder, songId)
        if (!plan.moved) return false
        return playlistSongDao.reorderWithinPlaylist(playlistId, plan.newOrder)
    }

    override suspend fun moveDown(playlistId: Long, songId: Long): Boolean {
        val rows = playlistSongDao.getByPlaylistIdSync(playlistId)
        val currentOrder = rows.map { it.songId }
        val plan = PlaylistOrdering.planMoveDown(currentOrder, songId)
        if (!plan.moved) return false
        return playlistSongDao.reorderWithinPlaylist(playlistId, plan.newOrder)
    }

    // --- Folder-generated playlists ---

    override suspend fun getBySourceFolderSync(folderUri: String): Playlist? =
        playlistDao.getBySourceFolderSync(folderUri)?.toDomain()

    override suspend fun createForFolder(
        name: String,
        folderUri: String,
        description: String?
    ): Result<Long> {
        if (folderUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Folder URI must not be blank"))
        }
        // Reuse an existing playlist for this folder instead of creating a second one. This is
        // the only uniqueness guard: the column is intentionally not UNIQUE, because a REPLACE
        // conflict would cascade-delete the old playlist's memberships.
        playlistDao.getBySourceFolderSync(folderUri)?.let { return Result.success(it.id) }

        // A folder name can be blank or longer than the playlist limit; validate and fall back
        // to a safe default rather than failing the import.
        val clean = PlaylistValidation.sanitizeName(name).ifBlank {
            FolderPlaylistNaming.FALLBACK_NAME
        }
        val safeName = if (PlaylistValidation.validateName(clean) is PlaylistValidation.Result.Valid) {
            clean
        } else {
            clean.take(PlaylistValidation.MAX_NAME_LENGTH)
        }

        val now = Instant.now()
        val entity = PlaylistEntity(
            name = safeName,
            description = description?.takeIf { it.isNotBlank() },
            artworkUri = null,
            dateCreated = now,
            dateModified = now,
            sourceFolderUri = folderUri
        )
        return try {
            Result.success(playlistDao.insert(entity))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun com.amiya.localify.data.local.SongEntity.toDomain(): Song = Song(
        id = id, title = title, artist = artist, album = album, albumArtist = albumArtist,
        durationMs = durationMs, localUri = localUri, artworkUri = artworkUri, mimeType = mimeType,
        sourceType = sourceType, sourceReference = sourceReference, dateAdded = dateAdded,
        lastPlayed = lastPlayed, playCount = playCount, isFavorite = isFavorite,
        isMissing = isMissing
    )
}
