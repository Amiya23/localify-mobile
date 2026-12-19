package com.amiya.localify.domain.model

/**
 * One row in the album index.
 *
 * Albums are keyed by album NAME, matching [com.amiya.localify.data.local.SongDao.getByAlbum].
 * Two different artists with identically named albums are therefore merged; changing the key
 * would require an album id column and a schema migration, which is out of scope for this sprint.
 */
data class AlbumSummary(
    val name: String,
    val artist: String,
    val songCount: Int,
    val artworkUri: String?
)
