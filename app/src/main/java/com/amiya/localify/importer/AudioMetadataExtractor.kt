package com.amiya.localify.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns
import android.util.Size
import java.io.File
import java.io.FileOutputStream

/**
 * Extracts audio metadata + embedded artwork from a content Uri.
 *
 * Artwork strategy:
 * - getEmbeddedPicture() returns raw bytes (may be large JPEG/PNG).
 * - Decode bounds-only first; if dimensions exceed maxArtworkSize, subsample.
 * - Write to application-managed FILES dir as artwork_<hash>.jpg.
 * - Return a stable absolute-file URI string (file://) so Coil can load it.
 * - If no artwork / decode fails, returns null — UI falls back to MusicNote icon.
 * - Never stores blobs in Room.
 *
 * Why filesDir and not cacheDir: the system may delete cacheDir at any time
 * (low storage, "clear cache", app update). Artwork written there silently
 * disappeared, leaving a stale file:// URI in the DB — the "banner was there on
 * first import and later vanished" defect. filesDir is persistent.
 */
object AudioMetadataExtractor {

    data class ExtractedMetadata(
        val title: String,
        val artist: String,
        val album: String?,
        val albumArtist: String?,
        val durationMs: Long,
        val mimeType: String?,
        val artworkUri: String? = null
    )

    private const val MAX_ARTWORK_SIZE = 512 // max width/height for cached artwork

    fun extract(context: Context, uri: Uri): ExtractedMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val rawAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val rawAlbumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            val rawDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val rawMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)

            val durationMs = rawDuration?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val mimeType = rawMime ?: context.contentResolver.getType(uri)

            val displayName = queryDisplayName(context, uri)
            val title = when {
                !rawTitle.isNullOrBlank() -> rawTitle
                !displayName.isNullOrBlank() -> displayName.substringBeforeLast(".")
                else -> "Unknown Title"
            }
            val artist = when {
                !rawArtist.isNullOrBlank() -> rawArtist
                !rawAlbumArtist.isNullOrBlank() -> rawAlbumArtist!!
                else -> "Unknown Artist"
            }
            val album = rawAlbum?.takeIf { it.isNotBlank() } ?: "Unknown Album"
            val albumArtist = rawAlbumArtist?.takeIf { it.isNotBlank() }

            val artworkUri = extractAndCacheArtwork(context, uri, retriever)

            ExtractedMetadata(
                title = title, artist = artist, album = album,
                albumArtist = albumArtist, durationMs = durationMs,
                mimeType = mimeType, artworkUri = artworkUri
            )
        } catch (_: Exception) {
            // Fallback: derive from display name, no artwork
            val displayName = queryDisplayName(context, uri) ?: "Unknown Title"
            val title = displayName.substringBeforeLast(".").ifBlank { "Unknown Title" }
            ExtractedMetadata(
                title = title, artist = "Unknown Artist",
                album = "Unknown Album", albumArtist = null,
                durationMs = 0L, mimeType = context.contentResolver.getType(uri),
                artworkUri = null
            )
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * Extract embedded artwork, downsample, and store in the app's persistent
     * files dir. Returns a file:// URI string, or null if no artwork or decode fails.
     */
    private fun extractAndCacheArtwork(context: Context, uri: Uri, retriever: MediaMetadataRetriever): String? {
        val bytes = try {
            retriever.getEmbeddedPicture()
        } catch (_: Exception) { null } ?: return null

        if (bytes.isEmpty()) return null

        // Decode bounds to check size
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null // malformed

        val ratio = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / MAX_ARTWORK_SIZE)

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = ratio }
        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: Exception) { return null }

        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null

        // Stable filename based on uri hash, stored in PERSISTENT files dir.
        val artworkDir = File(context.filesDir, "artwork")
        if (!artworkDir.exists()) artworkDir.mkdirs()
        val filename = "artwork_${uri.toString().hashCode()}.jpg"
        val file = File(artworkDir, filename)

        var fos: FileOutputStream? = null
        return try {
            fos = FileOutputStream(file)
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            "file://${file.absolutePath}"
        } catch (_: Exception) {
            null // write failure — UI falls back to MusicNote
        } finally {
            try { fos?.close() } catch (_: Exception) {}
            try { bitmap.recycle() } catch (_: Exception) {}
        }
    }

    /**
     * True when [artworkUri] points at a local file that no longer exists on disk,
     * meaning the artwork must be re-extracted.
     *
     * Returns false for a null/blank URI: those songs genuinely have no embedded
     * artwork, and re-extracting them on every scan (the folder rescan runs each
     * time the Library opens) would be a needless per-track I/O cost.
     * Non-file URIs (content://) are left alone — they are not ours to validate.
     */
    fun isArtworkMissing(artworkUri: String?): Boolean {
        if (artworkUri.isNullOrBlank()) return false
        if (!artworkUri.startsWith("file://")) return false
        return try {
            !File(Uri.parse(artworkUri).path ?: return false).exists()
        } catch (_: Exception) {
            false
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) { null }
    }
}
