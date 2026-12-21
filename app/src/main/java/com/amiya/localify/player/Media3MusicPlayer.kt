package com.amiya.localify.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.amiya.localify.LocalifyApplication
import com.amiya.localify.R
import com.amiya.localify.domain.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Media3-backed MusicPlayer. UI never touches ExoPlayer directly.
 * Also exposes the underlying ExoPlayer for MediaSession (service) to reuse.
 */
class Media3MusicPlayer(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
) : MusicPlayer, Player.Listener {

    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    override val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    override val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    override val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    override val sleepTimerState: StateFlow<SleepTimerState> get() = sleepTimer.state

    /**
     * Confirmation for the last queue action ("Play next", "Add to queue").
     *
     * Both actions used to be completely silent: "Add to queue" appends to the END, so in
     * a 250-song queue the row lands out of view and nothing on screen changes. Users
     * concluded the tap did nothing. This is the signal that it worked, and where it went.
     */
    private val _queueNotice = MutableStateFlow<QueueNotice?>(null)
    val queueNotice: StateFlow<QueueNotice?> = _queueNotice.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var positionJob: Job? = null

    /**
     * Play history is recorded here, not in the ViewModels, because the player is the only
     * place that sees an automatic track change. Recording from `next()` covered manual
     * skips but silently missed every track that ended on its own, so Recently Played
     * drifted further from reality the longer a session ran.
     *
     * A single instance also removes the per-screen duplicate recorders: every screen used
     * to build its own PlayerViewModel and therefore its own recorder, with independent
     * debounce state, so the same play could be written twice.
     */
    private val historyRecorder: PlaybackHistoryRecorder? by lazy {
        (context.applicationContext as? LocalifyApplication)
            ?.let { PlaybackHistoryRecorder(it, this, scope) }
    }

    /**
     * Decides whether a track change counts as a play. Shared with the unit test rather
     * than re-implemented inline, so the tested rule is the shipped rule.
     */
    private val historyGate = PlayHistoryGate()

    private val stateStore = PlaybackStateStore(context)
    private var persistJob: Job? = null
    private var lastPersistAt = 0L

    /** Pauses playback after a deadline or at the end of the current track. */
    val sleepTimer = SleepTimer(scope) { exoPlayer }

    private fun player(): ExoPlayer {
        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context)
                // handleAudioFocus=true makes ExoPlayer duck/pause when another app
                // (phone call, navigation, voice note) takes audio focus, and resume
                // when it is handed back. Without it music plays over phone calls.
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    /* handleAudioFocus = */ true
                )
                // Pause when headphones are unplugged / bluetooth disconnects, instead
                // of blasting music out of the speaker.
                .setHandleAudioBecomingNoisy(true)
                // Keep the CPU awake while playing local files so a locked screen
                // does not stall the decoder. LOCAL, not NETWORK: no streaming here.
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
                .also { p ->
                    p.addListener(this)
                    p.repeatMode = Player.REPEAT_MODE_OFF
                    p.shuffleModeEnabled = false
                }
            startPositionPolling()
        }
        return exoPlayer!!
    }

    /** Expose player for MediaSessionService — creates if needed */
    fun getOrCreatePlayer(): ExoPlayer = player()

    private fun startPositionPolling() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                delay(500)
                val p = exoPlayer ?: continue
                if (p.isPlaying || p.playbackState == Player.STATE_READY) {
                    updatePlaybackState()
                    maybePersistSession()
                }
            }
        }
    }

    /**
     * Save the session at most once every [PERSIST_INTERVAL_MS]. Called from the
     * 500ms position poll, so without throttling this would write to DataStore
     * twice a second for the whole duration of a track.
     */
    private fun maybePersistSession() {
        val now = System.currentTimeMillis()
        if (now - lastPersistAt < PERSIST_INTERVAL_MS) return
        lastPersistAt = now
        persistSession()
    }

    /** Snapshot queue + position to disk. Safe to call often; cheap when unchanged. */
    private fun persistSession() {
        val songs = _queue.value
        if (songs.isEmpty()) {
            stateStore.clearAsync(scope)
            return
        }
        val p = exoPlayer
        val session = SavedSession(
            songIds = songs.map { it.id },
            currentIndex = _currentIndex.value.coerceAtLeast(0),
            positionMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L,
            shuffleEnabled = p?.shuffleModeEnabled ?: false,
            repeatMode = _playbackState.value.repeatMode
        )
        // Cancel the previous write: only the newest snapshot matters.
        // Launched on IO for clarity: DataStore already hops to IO internally, but
        // this call is made from onMediaItemTransition — the seam between two tracks —
        // so it should not even queue any work on the main thread there.
        persistJob?.cancel()
        persistJob = scope.launch(Dispatchers.IO) {
            try {
                stateStore.save(session)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                // Persisting resume state is best-effort: an unwritable file must not kill the
                // process from inside a launched coroutine while the user is playing a song.
            }
        }
    }

    private fun updatePlaybackState() {
        val p = exoPlayer ?: return
        val isPlaying = p.isPlaying
        val isBuffering = p.playbackState == Player.STATE_BUFFERING
        val pos = if (p.duration > 0) p.currentPosition else 0L
        val dur = if (p.duration > 0) p.duration else _currentSong.value?.durationMs ?: 0L
        val buffered = if (p.bufferedPosition > 0) p.bufferedPosition else 0L
        val shuffle = p.shuffleModeEnabled
        val repeat = when (p.repeatMode) {
            Player.REPEAT_MODE_ONE -> PlaybackState.REPEAT_ONE
            Player.REPEAT_MODE_ALL -> PlaybackState.REPEAT_ALL
            else -> PlaybackState.REPEAT_OFF
        }
        _playbackState.value = _playbackState.value.copy(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            currentPositionMs = pos,
            durationMs = dur,
            bufferedPositionMs = buffered,
            shuffleEnabled = shuffle,
            repeatMode = repeat
        )
    }

    private fun syncQueueIndex() {
        val p = exoPlayer ?: return
        val idx = if (p.mediaItemCount > 0) p.currentMediaItemIndex else -1
        _currentIndex.value = idx
        _currentSong.value = if (idx in _queue.value.indices) _queue.value[idx] else null
        updatePlaybackState()
    }

    /**
     * Record [song] as played, once per actual track change.
     *
     * The gate matters for restore: rebuilding the queue from a saved session fires a
     * transition for the song that was already playing, and counting that as a fresh play
     * would inflate play counts every time the app starts.
     */
    private fun recordHistory(song: Song) {
        if (!historyGate.shouldRecord(song.id)) return
        historyRecorder?.record(song)
    }

    // — Player.Listener —

    override fun onPlaybackStateChanged(state: Int) {
        updatePlaybackState()
        // Recovering from an error must clear the banner, otherwise a transient source
        // failure would leave a permanent red strip even after the next track plays.
        if (state == Player.STATE_READY && _playbackState.value.error != null) {
            _playbackState.value = _playbackState.value.copy(error = null)
        }
    }
    override fun onIsPlayingChanged(isPlaying: Boolean) {
        updatePlaybackState()
        // Pausing is the moment a user is most likely to leave the app, so snapshot
        // the position right away instead of waiting for the next throttled poll.
        if (!isPlaying) persistSession()
    }
    override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
        syncQueueIndex()
        persistSession()
        // Every track change funnels through here, manual or automatic: this is the one
        // place that knows a new song started, so history is recorded from here rather
        // than from each ViewModel that happens to call next().
        _currentSong.value?.let { recordHistory(it) }
        // "Pause at end of track" fires only when the track actually ended. A manual
        // skip (reason = SEEK) must not stop the music — the user is clearly awake.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            sleepTimer.onTrackTransition()
        }
    }
    override fun onShuffleModeEnabledChanged(enabled: Boolean) { updatePlaybackState() }
    override fun onRepeatModeChanged(mode: Int) { updatePlaybackState() }
    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        val p = exoPlayer
        _playbackState.value = _playbackState.value.copy(
            isPlaying = p?.isPlaying == true,
            isBuffering = p?.playbackState == Player.STATE_BUFFERING,
            error = describeError(error)
        )
    }

    private fun describeError(error: androidx.media3.common.PlaybackException): String =
        when (PlaybackErrorKind.classify(error.errorCode, error.cause)) {
            PlaybackErrorKind.NO_ACCESS -> context.getString(R.string.playback_err_no_access)
            PlaybackErrorKind.FILE_MISSING -> context.getString(R.string.playback_err_file_missing)
            PlaybackErrorKind.UNSUPPORTED -> context.getString(R.string.playback_err_unsupported)
            PlaybackErrorKind.OTHER -> error.message ?: context.getString(R.string.err_unknown)
        }

    // — MusicPlayer controls —

    override suspend fun play() {
        val p = player()
        p.retryIfIdle()
        p.play()
    }
    override suspend fun pause() { player().pause() }
    override suspend fun togglePlayPause() {
        val p = player()
        if (p.isPlaying) {
            p.pause()
        } else {
            p.retryIfIdle()
            p.play()
        }
    }
    override suspend fun seekTo(positionMs: Long) { player().seekTo(positionMs) }
    override suspend fun next() {
        val p = player()
        p.seekToNextMediaItem()
        p.retryIfIdle()
    }

    /**
     * Music-player convention: if the track is more than 3s in, "previous" restarts
     * it instead of jumping back a track. Only near the start does it go back.
     */
    override suspend fun previous() {
        val p = player()
        if (p.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
            p.seekTo(0)
        } else {
            p.seekToPreviousMediaItem()
        }
        // Same post-error trap as next(): seeking does not reload a failed source.
        p.retryIfIdle()
    }

    override suspend fun setShuffle(enabled: Boolean) {
        player().shuffleModeEnabled = enabled
        updatePlaybackState()
        // Persist: without this the choice was silently lost on the next launch.
        persistSession()
    }
    override suspend fun setRepeatMode(repeatMode: Int) {
        player().repeatMode = when (repeatMode) {
            PlaybackState.REPEAT_ONE -> Player.REPEAT_MODE_ONE
            PlaybackState.REPEAT_ALL -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        updatePlaybackState()
        // Persist: repeat used to look broken because it was never saved, so the
        // restored session always came back as REPEAT_OFF.
        persistSession()
    }

    override suspend fun setQueue(songs: List<Song>, startIndex: Int) {
        val p = player()
        val safeIndex = if (songs.isEmpty()) 0 else startIndex.coerceIn(0, songs.size - 1)

        // Fast path: same tracks in the same order. Tapping a row in the queue calls
        // playAll(queue, index) with the queue that is already loaded, so rebuilding
        // would tear down every MediaSource and re-prepare — a stall you can hear,
        // and it throws away the next track that was already buffered for gapless.
        // Jumping to the item instead keeps the playlist (and its buffer) intact.
        if (songs.isNotEmpty() && isSameQueue(_queue.value, songs)) {
            _queue.value = songs
            // Tapping the row that is already playing should not restart it.
            if (safeIndex != p.currentMediaItemIndex) {
                p.seekToDefaultPosition(safeIndex)
            }
            // A failed source leaves ExoPlayer in STATE_IDLE. Seeking and setting
            // playWhenReady do not get it out of that state: only prepare() re-opens
            // the MediaSource. Without this, picking another song after an error kept
            // the player stuck on the failed item, silent, with the red banner up.
            p.retryIfIdle()
            p.playWhenReady = true
            syncQueueIndex()
            persistSession()
            return
        }

        _queue.value = songs
        p.clearMediaItems()
        if (songs.isEmpty()) {
            _currentIndex.value = -1
            _currentSong.value = null
            persistSession()
            return
        }
        val items = songs.map { it.toQueueMediaItem() }
        p.setMediaItems(items, safeIndex, 0L)
        p.prepare()
        p.playWhenReady = true
        syncQueueIndex()
        persistSession()
    }

    /**
     * Rebuild a queue without starting playback — used when restoring the previous
     * session on app launch. The caller decides whether to resume.
     *
     * @param positionMs where to seek inside [startIndex]; 0 is fine for a fresh start.
     */
    suspend fun restoreQueue(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int
    ) {
        if (songs.isEmpty()) return
        _queue.value = songs
        val p = player()
        p.clearMediaItems()
        val safeIndex = startIndex.coerceIn(0, songs.size - 1)
        // Restoring is not playing: mark the anchor so the transition this call triggers
        // does not count as a fresh play (it would bump play counts on every launch).
        historyGate.markAlreadyPlayed(songs[safeIndex].id)
        p.setMediaItems(songs.map { it.toQueueMediaItem() }, safeIndex, positionMs.coerceAtLeast(0L))
        p.shuffleModeEnabled = shuffleEnabled
        p.repeatMode = when (repeatMode) {
            PlaybackState.REPEAT_ONE -> Player.REPEAT_MODE_ONE
            PlaybackState.REPEAT_ALL -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        // prepare() without play() — the user presses play, or the service resumes.
        p.prepare()
        syncQueueIndex()
    }

    override suspend fun playSong(song: Song, queue: List<Song>) {
        if (queue.isEmpty()) {
            setQueue(listOf(song), 0)
        } else {
            val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
            setQueue(queue, idx)
        }
    }

    override suspend fun playAll(songs: List<Song>, startIndex: Int) = setQueue(songs, startIndex)

    override suspend fun addToQueue(song: Song) {
        // Nothing playing: an append would land in a queue the UI cannot even show (the
        // queue screen is only reachable through Now Playing, which needs a current song),
        // and the next playSong/setQueue would overwrite it. Start playback instead, so
        // "Add to queue" always has a visible effect.
        if (_queue.value.isEmpty()) {
            setQueue(listOf(song), 0)
            _queueNotice.value = QueueNotice(QueueNotice.Kind.PLAYING_NOW, song.title)
            return
        }
        // Duplicates are allowed: adding the same song twice gives two separate
        // entries. Each entry gets its own mediaId (see toQueueMediaItem), so the
        // list keys stay unique and Compose will not reject the row.
        _queue.value = _queue.value + song
        player().addMediaItem(song.toQueueMediaItem())
        persistSession()
        _queueNotice.value = QueueNotice(QueueNotice.Kind.ADDED_TO_QUEUE, song.title)
    }

    override suspend fun insertNext(song: Song) {
        val list = _queue.value
        if (list.isEmpty()) {
            // Nothing is playing: "Play next" has no next slot, so it starts playback.
            setQueue(listOf(song), 0)
            _queueNotice.value = QueueNotice(QueueNotice.Kind.PLAYING_NOW, song.title)
            return
        }
        val p = player()
        val insertAt = QueueOrdering.nextInsertionIndex(p.currentMediaItemIndex, list.size)
        _queue.value = list.toMutableList().also { it.add(insertAt, song) }
        p.addMediaItem(insertAt, song.toQueueMediaItem())
        // Adding behind the current item must not move playback; re-read the index so the
        // UI highlight and persisted session stay in step with ExoPlayer's timeline.
        syncQueueIndex()
        persistSession()
        _queueNotice.value = QueueNotice(QueueNotice.Kind.PLAYING_NEXT, song.title)
    }

    override suspend fun removeFromQueue(index: Int) {
        if (index !in _queue.value.indices) return
        _queue.value = _queue.value.toMutableList().also { it.removeAt(index) }
        player().removeMediaItem(index)
        syncQueueIndex()
        persistSession()
    }

    override suspend fun insertAt(index: Int, song: Song) {
        val list = _queue.value
        if (list.isEmpty()) {
            setQueue(listOf(song), 0)
            return
        }
        val at = index.coerceIn(0, list.size)
        _queue.value = list.toMutableList().also { it.add(at, song) }
        player().addMediaItem(at, song.toQueueMediaItem())
        // Inserting before the current item shifts it; re-read the index so the highlight
        // and the persisted session follow ExoPlayer rather than the old position.
        syncQueueIndex()
        persistSession()
    }

    override suspend fun clearQueue() {
        _queue.value = emptyList()
        _currentIndex.value = -1
        _currentSong.value = null
        player().clearMediaItems()
        persistSession()
    }

    override suspend fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val list = QueueOrdering.moved(_queue.value, fromIndex, toIndex)
        if (list === _queue.value) return
        _queue.value = list
        player().moveMediaItem(fromIndex, toIndex)
        syncQueueIndex()
        persistSession()
    }

    // — Sleep timer —

    override fun startSleepTimer(minutes: Int) = sleepTimer.start(minutes)
    override fun sleepTimerPauseAtEndOfTrack() = sleepTimer.pauseAtEndOfTrack()
    override fun cancelSleepTimer() = sleepTimer.cancel()

    /** Immediate in-memory favorite flip for instant UI; DB persistence is done by ViewModel. */
    fun setFavoriteImmediate(songId: Long, favorite: Boolean) {
        _queue.value = _queue.value.map { if (it.id == songId) it.copy(isFavorite = favorite) else it }
        if (_currentSong.value?.id == songId) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = favorite)
        }
    }

    /** Clear the last playback error so the UI banner disappears. */
    fun clearError() {
        if (_playbackState.value.error != null) {
            _playbackState.value = _playbackState.value.copy(error = null)
        }
    }

    /** Clear the queue-action confirmation after the UI has shown it. */
    fun clearQueueNotice() {
        _queueNotice.value = null
    }

    /**
     * Re-open the current media item when ExoPlayer is sitting in [Player.STATE_IDLE].
     *
     * After a source failure ExoPlayer goes to STATE_IDLE but keeps the failed
     * MediaSource loaded, so [ExoPlayer.seekTo], [ExoPlayer.play] and
     * `playWhenReady` are all no-ops: the player silently stays on the broken item
     * until something calls [ExoPlayer.prepare] again. Every "start playing" path
     * (play, toggle, next/previous, tapping a row in the same queue) funnels through
     * here so one bad file cannot wedge playback for the rest of the session.
     *
     * The stored error describes the previous attempt, so it is cleared as soon as
     * the user retries; [onPlayerError] will set it again if the retry fails too.
     */
    private fun ExoPlayer.retryIfIdle() {
        if (playbackState == Player.STATE_IDLE && mediaItemCount > 0) {
            prepare()
            if (_playbackState.value.error != null) {
                _playbackState.value = _playbackState.value.copy(error = null)
            }
        }
    }

    companion object {
        /** Above this position, "previous" restarts the current track instead of skipping back. */
        const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L

        /** How often the queue + position snapshot is written while playing. */
        const val PERSIST_INTERVAL_MS = 5_000L
    }
}

/**
 * True when both lists hold the same tracks in the same order.
 *
 * Used to detect "the queue I already have" so playback can jump to another row
 * instead of rebuilding the whole playlist. Compares ids only: metadata edits
 * (a favorite toggle, a renamed title) must not count as a new queue, otherwise
 * tapping a row after favoriting it would reload everything.
 */
internal fun isSameQueue(current: List<Song>, incoming: List<Song>): Boolean {
    if (current.size != incoming.size) return false
    return current.indices.all { current[it].id == incoming[it].id }
}

private fun Song.toMediaItem(): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri?.let { Uri.parse(it) })
        .build()
    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(localUri)
        .setMediaMetadata(metadata)
        .build()
}

/**
 * Same as [toMediaItem] but with a mediaId that is unique per queue entry.
 *
 * The queue allows the same song more than once, so a mediaId of just [Song.id]
 * would repeat. ExoPlayer tolerates that, but the UI keys its list by entry, and
 * a repeated key makes Compose throw. A per-entry suffix keeps every entry
 * addressable on its own.
 */
private val queueEntryCounter = java.util.concurrent.atomic.AtomicLong(0)

private fun Song.toQueueMediaItem(): MediaItem = toMediaItem().buildUpon()
    .setMediaId("$id#${queueEntryCounter.incrementAndGet()}")
    .build()
