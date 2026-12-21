package com.amiya.localify.player

import androidx.media3.common.PlaybackException
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException

class PlaybackErrorKindTest {

    private val generic = PlaybackException.ERROR_CODE_IO_UNSPECIFIED

    @Test
    fun specificCodesWin() {
        assertThat(PlaybackErrorKind.classify(PlaybackException.ERROR_CODE_IO_NO_PERMISSION, null))
            .isEqualTo(PlaybackErrorKind.NO_ACCESS)
        assertThat(PlaybackErrorKind.classify(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, null))
            .isEqualTo(PlaybackErrorKind.FILE_MISSING)
        assertThat(PlaybackErrorKind.classify(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null))
            .isEqualTo(PlaybackErrorKind.UNSUPPORTED)
    }

    @Test
    fun revokedPermissionBuriedInCausesIsNoAccess() {
        val cause = IOException("open failed", SecurityException("Permission Denial: reading MediaProvider"))
        assertThat(PlaybackErrorKind.classify(generic, cause)).isEqualTo(PlaybackErrorKind.NO_ACCESS)
    }

    @Test
    fun missingFileBuriedInCausesIsFileMissing() {
        val cause = IOException("wrapped", FileNotFoundException("No such file"))
        assertThat(PlaybackErrorKind.classify(generic, cause)).isEqualTo(PlaybackErrorKind.FILE_MISSING)
    }

    @Test
    fun unknownStaysOther() {
        assertThat(PlaybackErrorKind.classify(generic, IOException("boom"))).isEqualTo(PlaybackErrorKind.OTHER)
        assertThat(PlaybackErrorKind.classify(generic, null)).isEqualTo(PlaybackErrorKind.OTHER)
    }
}
