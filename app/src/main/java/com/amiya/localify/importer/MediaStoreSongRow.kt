package com.amiya.localify.importer

import android.net.Uri
import java.time.Instant

/**
 * Lightweight metadata row read from MediaStore (no file I/O).
 * Used by MediaStoreScanner to drive the scan pipeline.
 */
data class MediaStoreSongRow(
    val mediaStoreId: Long,
    val contentUri: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val albumArtist: String?,
    val durationMs: Long,
    val mimeType: String?,
    val dateAdded: Instant?,
    val sizeBytes: Long
) {
    /**
     * Convert to SongEntity using MediaStore metadata + fallback rules.
     * ArtworkUri is null here; the scanner enriches it via AudioMetadataExtractor if the
     * URI also supports content-stream artwork (rare), otherwise relies on embedded art
     * from a later extraction step or the MusicNote fallback.
     */
    fun toEntity(): com.amiya.localify.data.local.SongEntity {
        val t = title?.takeIf { it.isNotBlank() } ?: displayNameFallback()
        val a = artist?.takeIf { it.isNotBlank() } ?: albumArtist?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
        val al = album?.takeIf { it.isNotBlank() } ?: "Unknown Album"
        return com.amiya.localify.data.local.SongEntity(
            title = t,
            artist = a,
            album = al,
            albumArtist = albumArtist?.takeIf { it.isNotBlank() },
            durationMs = durationMs,
            localUri = contentUri,
            artworkUri = null,
            mimeType = mimeType,
            sourceType = "media_store",
            sourceReference = mediaStoreId.toString(),
            dateAdded = dateAdded ?: Instant.now(),
            lastPlayed = null,
            playCount = 0,
            isFavorite = false
        )
    }

    private fun displayNameFallback(): String {
        val last = contentUri.substringAfterLast('/', "song")
        return if (last.contains('.')) last.substringBeforeLast('.') else last
    }
}
