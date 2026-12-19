package com.amiya.localify.player

import com.amiya.localify.LocalifyApplication
import com.amiya.localify.data.local.PlaybackHistoryEntity
import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/**
 * Records a play once the track has actually been listened to, and prunes old history.
 *
 * This used to be copy-pasted into PlayerViewModel and PlaylistDetailViewModel — same
 * 10s debounce, same 3s "meaningful play" delay, same two writes — which meant a fix in
 * one place silently left the other wrong. Both now share this one implementation.
 */
class PlaybackHistoryRecorder(
    private val app: LocalifyApplication,
    private val player: Media3MusicPlayer,
    private val scope: CoroutineScope
) {

    private var job: Job? = null
    private var lastSongId: Long? = null
    private var lastRequestAt = 0L

    /** Call when [song] starts playing. Rapid skips are collapsed by the debounce. */
    fun record(song: Song) {
        val now = System.currentTimeMillis()
        if (lastSongId == song.id && now - lastRequestAt < SKIP_DEBOUNCE_MS) return
        lastSongId = song.id
        lastRequestAt = now
        job?.cancel()
        job = scope.launch {
            delay(MEANINGFUL_PLAY_MS)
            try {
                app.songRepository.recordPlay(song.id, Instant.now())
                app.database.playbackHistoryDao().insert(
                    PlaybackHistoryEntity(
                        songId = song.id,
                        playedAt = Instant.now(),
                        positionMs = player.playbackState.value.currentPositionMs,
                        // Nothing can observe completion yet, so this stays false. It is
                        // still written because the column is NOT NULL.
                        completed = false
                    )
                )
                // Bounded retention: nothing else ever pruned this table, so every play
                // appended a row for the lifetime of the install.
                app.database.playbackHistoryDao()
                    .deleteOlderThan(Instant.now().minus(RETENTION))
            } catch (_: Exception) {
                // History is a convenience; a failed write must never break playback.
            }
        }
    }

    /** Cancel a pending write, e.g. when the owning ViewModel is cleared. */
    fun cancel() {
        job?.cancel()
    }

    private companion object {
        const val SKIP_DEBOUNCE_MS = 10_000L
        const val MEANINGFUL_PLAY_MS = 3_000L
        val RETENTION: Duration = Duration.ofDays(90)
    }
}
