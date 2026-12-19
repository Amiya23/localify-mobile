package com.amiya.localify

import android.app.Application
import com.amiya.localify.core.crash.CrashLog
import com.amiya.localify.data.local.LocalifyDatabase
import com.amiya.localify.data.repository.PlaylistRepositoryImpl
import com.amiya.localify.data.repository.SongRepositoryImpl
import com.amiya.localify.player.PlaybackStateStore
import com.amiya.localify.player.PlayerHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Localify Application — holds singletons for Phase 2.
 * No DI framework; manual provision keeps build simple.
 */
class LocalifyApplication : Application() {

    lateinit var database: LocalifyDatabase
        private set
    lateinit var songRepository: SongRepositoryImpl
        private set
    lateinit var playlistRepository: PlaylistRepositoryImpl
        private set

    /** App-lifetime scope for work that must outlive any single screen. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Installed before anything else: a crash during startup is exactly the kind that
        // leaves no trace otherwise.
        CrashLog(this).install()
        database = LocalifyDatabase.getInstance(this)
        songRepository = SongRepositoryImpl(database)
        playlistRepository = PlaylistRepositoryImpl(database)
        restoreSavedSession()
    }

    /**
     * Rebuild the queue the user had last time, paused at the saved position.
     *
     * Deliberately does the disk read on IO but touches the player only on Main —
     * ExoPlayer throws if any of its methods are called off the main thread.
     *
     * Best-effort by design: a failure here must never stop the app from starting,
     * so everything is caught. The player is only created when a session actually
     * exists, so a fresh install pays nothing for this feature at cold start.
     */
    private fun restoreSavedSession() {
        appScope.launch {
            try {
                val saved = PlaybackStateStore(this@LocalifyApplication).load() ?: return@launch
                if (saved.isEmpty) return@launch
                val songs = songRepository.getByIdsOrdered(saved.songIds)
                if (songs.isEmpty()) return@launch

                // The saved index referred to the pre-filter list; recompute it against
                // the songs that actually survived, by matching the anchor song id.
                val anchorId = saved.songIds.getOrNull(saved.currentIndex)
                val newIndex = songs.indexOfFirst { it.id == anchorId }.takeIf { it >= 0 } ?: 0

                withContext(Dispatchers.Main) {
                    PlayerHolder.get(this@LocalifyApplication).restoreQueue(
                        songs = songs,
                        startIndex = newIndex,
                        positionMs = saved.positionMs,
                        shuffleEnabled = saved.shuffleEnabled,
                        repeatMode = saved.repeatMode
                    )
                }
            } catch (_: Exception) {
                // Restoring a session is a convenience, never a requirement.
            }
        }
    }
}

val Application.localifyApp: LocalifyApplication get() = this as LocalifyApplication
