package com.amiya.localify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for SongEntity.
 */
@Dao
interface SongDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(song: SongEntity): Long

    @Query("SELECT * FROM songs WHERE id = :id")
    fun getById(id: Long): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getByIdSync(id: Long): SongEntity?

    /**
     * Everything the user can see. Rows flagged [SongEntity.isMissing] are excluded:
     * their file is gone, so they must not appear in the library, search, favorites,
     * artist/album pages or Home rails. They are kept in the table so history,
     * favorites and playlist memberships survive a file that later reappears.
     */
    @Query("SELECT * FROM songs WHERE isMissing = 0 ORDER BY dateAdded DESC")
    fun getAll(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isFavorite = 1 AND isMissing = 0 ORDER BY dateAdded DESC")
    fun getFavorites(): Flow<List<SongEntity>>

    @Query(
        "SELECT * FROM songs WHERE isMissing = 0 AND (title LIKE '%' || :query || '%' ESCAPE '\\' " +
            "OR artist LIKE '%' || :query || '%' ESCAPE '\\' OR album LIKE '%' || :query || '%' ESCAPE '\\') " +
            "ORDER BY dateAdded DESC"
    )
    fun search(query: String): Flow<List<SongEntity>>

    @Query(
        "SELECT * FROM songs WHERE isMissing = 0 " +
            "ORDER BY CASE WHEN lastPlayed IS NULL THEN 1 ELSE 0 END, lastPlayed DESC LIMIT :limit"
    )
    fun getRecentlyPlayed(limit: Int): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE isMissing = 0 ORDER BY dateAdded DESC LIMIT :limit")
    fun getRecentlyAdded(limit: Int): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE artist = :artist AND isMissing = 0 ORDER BY album, title")
    fun getByArtist(artist: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE album = :album AND isMissing = 0 ORDER BY title")
    fun getByAlbum(album: String): Flow<List<SongEntity>>

    // --- Artist / album indexes (Sprint 2) ---
    //
    // The library has no artist/album tables, so these are derived by grouping songs.
    // Rows flagged isMissing are excluded in the WHERE clause: an artist whose every
    // song disappeared must not leave an empty entry behind. Blank and placeholder
    // names are filtered here rather than in the UI so every caller gets the same set.

    @Query(
        "SELECT artist AS name, COUNT(*) AS songCount, " +
            "COUNT(DISTINCT CASE WHEN album IS NOT NULL AND album != '' AND album != 'Unknown Album' " +
            "THEN album END) AS albumCount, " +
            "MAX(artworkUri) AS artworkUri " +
            "FROM songs " +
            "WHERE isMissing = 0 AND artist != '' " +
            "AND LOWER(artist) NOT IN ('unknown artist', '<unknown>', 'unknown') " +
            "GROUP BY artist " +
            "ORDER BY artist COLLATE NOCASE"
    )
    fun getArtistSummaries(): Flow<List<ArtistSummaryRow>>

    @Query(
        "SELECT artist AS name, COUNT(*) AS songCount, " +
            "COUNT(DISTINCT CASE WHEN album IS NOT NULL AND album != '' AND album != 'Unknown Album' " +
            "THEN album END) AS albumCount, " +
            "MAX(artworkUri) AS artworkUri " +
            "FROM songs " +
            "WHERE isMissing = 0 AND artist != '' " +
            "AND LOWER(artist) NOT IN ('unknown artist', '<unknown>', 'unknown') " +
            "AND artist LIKE '%' || :query || '%' ESCAPE '\\' " +
            "GROUP BY artist " +
            "ORDER BY artist COLLATE NOCASE"
    )
    fun searchArtistSummaries(query: String): Flow<List<ArtistSummaryRow>>

    @Query(
        "SELECT album AS name, MIN(artist) AS artist, COUNT(*) AS songCount, " +
            "MAX(artworkUri) AS artworkUri " +
            "FROM songs " +
            "WHERE isMissing = 0 AND album IS NOT NULL AND album != '' " +
            "AND LOWER(album) NOT IN ('unknown album', '<unknown>', 'unknown') " +
            "GROUP BY album " +
            "ORDER BY album COLLATE NOCASE"
    )
    fun getAlbumSummaries(): Flow<List<AlbumSummaryRow>>

    @Query(
        "SELECT album AS name, MIN(artist) AS artist, COUNT(*) AS songCount, " +
            "MAX(artworkUri) AS artworkUri " +
            "FROM songs " +
            "WHERE isMissing = 0 AND album IS NOT NULL AND album != '' " +
            "AND LOWER(album) NOT IN ('unknown album', '<unknown>', 'unknown') " +
            "AND album LIKE '%' || :query || '%' ESCAPE '\\' " +
            "GROUP BY album " +
            "ORDER BY album COLLATE NOCASE"
    )
    fun searchAlbumSummaries(query: String): Flow<List<AlbumSummaryRow>>

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean): Int

    @Query("UPDATE songs SET lastPlayed = :lastPlayed, playCount = playCount + 1 WHERE id = :id")
    suspend fun recordPlay(id: Long, lastPlayed: java.time.Instant): Int

    @Query("UPDATE songs SET artworkUri = :artworkUri WHERE id = :id")
    suspend fun updateArtwork(id: Long, artworkUri: String?): Int

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun delete(id: Long): Int

    /**
     * Synchronous variant used to rebuild a saved playback queue. SQLite does not
     * preserve the order of an IN(...) clause, so the caller must reorder the result
     * against the id list it passed in.
     */
    @Query("SELECT * FROM songs WHERE id IN (:songIds)")
    suspend fun getByIdsSync(songIds: List<Long>): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs WHERE localUri = :uri")
    suspend fun countByUri(uri: String): Int

    @Query("SELECT * FROM songs WHERE localUri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): SongEntity?

    /**
     * Content-identity lookup used to stop the same audio file being imported twice
     * under two different URI forms.
     *
     * The same file legitimately has two URIs on Android: the SAF tree form
     * (`content://...documents/tree/.../document/...`) used by folder import, and the
     * MediaStore form (`content://media/external/audio/media/<id>`) used by device scan.
     * Comparing URI strings alone therefore never matches, and one "Scan Device" tap
     * duplicated an entire 244-song folder library.
     *
     * Title + artist + exact duration is stable across both URI forms because it comes
     * from the same tags and the same decoder. Duration is compared exactly (not within
     * a tolerance) so two different tracks that merely share a title are never merged.
     */
    @Query(
        "SELECT * FROM songs WHERE title = :title AND artist = :artist " +
            "AND durationMs = :durationMs AND durationMs > 0 LIMIT 1"
    )
    suspend fun findByContent(title: String, artist: String, durationMs: Long): SongEntity?

    @Query("SELECT * FROM songs")
    suspend fun getAllSync(): List<SongEntity>

    // --- Scan reconciliation (v10) ---

    /**
     * Rows the scanner is allowed to mark missing: everything currently visible.
     * Already-missing rows are excluded so a song that stays gone is not rewritten on
     * every scan.
     */
    @Query("SELECT * FROM songs WHERE isMissing = 0")
    suspend fun getVisibleSync(): List<SongEntity>

    /** Flip the missing flag for [ids] in one statement instead of N updates. */
    @Query("UPDATE songs SET isMissing = :missing WHERE id IN (:ids)")
    suspend fun setMissing(ids: List<Long>, missing: Boolean): Int

    /** A row that was flagged missing is back: unhide it. */
    @Query("UPDATE songs SET isMissing = 0 WHERE id = :id")
    suspend fun clearMissing(id: Long): Int

    /**
     * Refresh the tags of an already-imported song.
     *
     * Only descriptive fields are touched. Favorite state, play count, last-played and
     * [dateAdded] are user data owned by the app, not by the file, and must survive a
     * re-tag. Artwork is handled separately because re-extracting it is expensive and
     * only needed when the current one is gone.
     */
    @Query(
        "UPDATE songs SET title = :title, artist = :artist, album = :album, " +
            "albumArtist = :albumArtist, durationMs = :durationMs, mimeType = :mimeType " +
            "WHERE id = :id"
    )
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
