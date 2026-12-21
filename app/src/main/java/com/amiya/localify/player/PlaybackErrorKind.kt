package com.amiya.localify.player

import androidx.media3.common.PlaybackException
import java.io.FileNotFoundException

/**
 * What went wrong with playback, in terms the user can act on.
 *
 * ExoPlayer's own message for an unreadable source is just "Source error", which is what
 * the mini player showed after the audio permission was revoked. Classifying the failure
 * lets the UI say what to do instead.
 */
enum class PlaybackErrorKind {
    /** Audio permission revoked, or a SAF folder grant no longer held. */
    NO_ACCESS,

    /** The file was deleted or moved since it was added to the library. */
    FILE_MISSING,

    /** The file is there but this device cannot decode it. */
    UNSUPPORTED,

    OTHER;

    companion object {
        fun classify(errorCode: Int, cause: Throwable?): PlaybackErrorKind {
            when (errorCode) {
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> return NO_ACCESS
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> return FILE_MISSING
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> return UNSUPPORTED
            }
            // Data sources do not always map the exception to a specific code (a revoked
            // MediaStore grant surfaced as a generic source error), so check the causes too.
            var t = cause
            var depth = 0
            while (t != null && depth < 8) {
                if (t is SecurityException) return NO_ACCESS
                if (t is FileNotFoundException) return FILE_MISSING
                t = t.cause
                depth++
            }
            return OTHER
        }
    }
}
