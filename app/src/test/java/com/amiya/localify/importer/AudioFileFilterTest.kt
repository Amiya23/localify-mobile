package com.amiya.localify.importer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rules that keep recordings out of a bulk scan.
 *
 * Regression context: a real device scan imported six WhatsApp voice notes as songs
 * ("<unknown> · WhatsApp Audio") because MediaStore's IS_MUSIC flag was 1 for them.
 */
class AudioFileFilterTest {

    @Test
    fun whatsappVoiceNotePath_isExcluded() {
        assertTrue(
            AudioFileFilter.isExcludedPath(
                "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/2026/AUD-20260512-WA0003.opus"
            )
        )
    }

    @Test
    fun percentEncodedContentUri_isExcluded() {
        assertTrue(
            AudioFileFilter.isExcludedPath(
                "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia/document/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2FWhatsApp%20Voice%20Notes%2FAUD-1.opus"
            )
        )
    }

    @Test
    fun recorderAndRingtonePaths_areExcluded() {
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/Recordings/meeting.m4a"))
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/Call Recordings/call.mp3"))
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/Ringtones/bell.ogg"))
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/Notifications/ping.mp3"))
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/Alarms/wake.mp3"))
    }

    @Test
    fun ordinaryMusicPath_isNotExcluded() {
        assertFalse(AudioFileFilter.isExcludedPath("/storage/emulated/0/Music/A - Antithesis - Dika/110 - Tenxi, RYO.mp3"))
        assertFalse(AudioFileFilter.isExcludedPath("content://media/external/audio/media/118243"))
    }

    @Test
    fun nullAndBlankPaths_areNotExcluded() {
        assertFalse(AudioFileFilter.isExcludedPath(null))
        assertFalse(AudioFileFilter.isExcludedPath(""))
        assertFalse(AudioFileFilter.isExcludedPath("   "))
    }

    @Test
    fun matchingIsCaseInsensitive() {
        assertTrue(AudioFileFilter.isExcludedPath("/storage/emulated/0/WHATSAPP VOICE NOTES/a.opus"))
        assertTrue(AudioFileFilter.isExcludedPath("C:\\Users\\me\\Recordings\\a.mp3"))
    }

    @Test
    fun shorterThanThirtySeconds_isTooShort() {
        assertTrue(AudioFileFilter.isTooShortForMusic(15_500L))
        assertTrue(AudioFileFilter.isTooShortForMusic(29_999L))
    }

    @Test
    fun thirtySecondsOrLonger_isAcceptable() {
        assertFalse(AudioFileFilter.isTooShortForMusic(AudioFileFilter.MIN_MUSIC_DURATION_MS))
        assertFalse(AudioFileFilter.isTooShortForMusic(214_000L))
    }

    @Test
    fun unknownDuration_isNotTreatedAsShort() {
        // MediaStore reports 0 for rows whose duration it has not measured yet; hiding those
        // would drop real songs instead of recordings.
        assertFalse(AudioFileFilter.isTooShortForMusic(0L))
        assertFalse(AudioFileFilter.isTooShortForMusic(-1L))
    }
}
