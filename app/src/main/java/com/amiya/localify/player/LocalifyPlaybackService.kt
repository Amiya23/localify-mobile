package com.amiya.localify.player

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.amiya.localify.R
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor

/**
 * MediaSessionService — provides background playback, lock-screen and notification
 * controls. Uses the shared Media3MusicPlayer via PlayerHolder so UI and service share
 * one ExoPlayer.
 *
 * The notification is provided by Media3's [DefaultMediaNotificationProvider], set on
 * this service via [setMediaNotificationProvider]: it shows title/artist/artwork,
 * Play/Pause, Previous/Next and progress, is promoted to a foreground service while
 * playing, and is dismissed when playback stops.
 *
 * NOTE: does NOT release the player in onDestroy — PlayerHolder is a singleton that may
 * be reused by a new Service instance or retained by the Activity process.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class LocalifyPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var artworkLoader: LocalArtworkBitmapLoader? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        // Notification / Bluetooth commands drive the MediaSession's player directly.
        // RetryingPlayer adds the same "leave STATE_IDLE after an error" behaviour the
        // in-app controls get from Media3MusicPlayer.retryIfIdle().
        val player = RetryingPlayer(PlayerHolder.get(this).getOrCreatePlayer())
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, com.amiya.localify.MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        artworkLoader = LocalArtworkBitmapLoader(this)
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(artworkLoader!!)
            .build()
        // The service owns the playback notification (Media3 1.4.x API).
        setMediaNotificationProvider(createNotificationProvider())
    }

    /** Build the notification provider with the channel + small icon. */
    private fun createNotificationProvider(): MediaNotification.Provider {
        val provider = DefaultMediaNotificationProvider(this)
        // A framework drawable (android.R.drawable.ic_media_play) is not the app's identity
        // and renders inconsistently once the system tints small icons. Use our own
        // monochrome vector instead.
        provider.setSmallIcon(R.drawable.ic_stat_localify)
        return provider
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing when the user swipes the app away; the media notification
        // (foreground service) continues to control playback.
    }

    override fun onDestroy() {
        // Release the MediaSession but NOT the shared ExoPlayer — it is retained in PlayerHolder
        // so that if the Activity is still alive it can query/resume state.
        mediaSession?.release()
        mediaSession = null
        artworkLoader?.shutdown()
        artworkLoader = null
        super.onDestroy()
    }
}

/**
 * Wraps the shared ExoPlayer for the [MediaSession].
 *
 * Notification, lock-screen and Bluetooth controls talk to the session's player
 * directly, so the retry guard in [Media3MusicPlayer] never runs for them. A failed
 * source leaves ExoPlayer in [Player.STATE_IDLE], where [play], seek and
 * `playWhenReady` are no-ops until [prepare] is called again; without this wrapper the
 * hardware Next/Play buttons stayed wedged on the broken item exactly like the in-app
 * ones did.
 */
@androidx.annotation.OptIn(UnstableApi::class)
private class RetryingPlayer(player: Player) : ForwardingPlayer(player) {

    private fun prepareIfIdle() {
        if (playbackState == Player.STATE_IDLE && mediaItemCount > 0) prepare()
    }

    override fun play() {
        prepareIfIdle()
        super.play()
    }

    // Seek first, then prepare: preparing before a seek would retry the item that just
    // failed, while doing it after lets the new index load cleanly.
    override fun seekToNextMediaItem() {
        super.seekToNextMediaItem()
        prepareIfIdle()
    }

    override fun seekToPreviousMediaItem() {
        super.seekToPreviousMediaItem()
        prepareIfIdle()
    }

    override fun seekToNext() {
        super.seekToNext()
        prepareIfIdle()
    }

    override fun seekToPrevious() {
        super.seekToPrevious()
        prepareIfIdle()
    }

    override fun seekToDefaultPosition() {
        super.seekToDefaultPosition()
        prepareIfIdle()
    }

    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        super.seekToDefaultPosition(mediaItemIndex)
        prepareIfIdle()
    }
}

/**
 * Decodes local artwork (file:// cache paths written by AudioMetadataExtractor) and
 * content:// artwork for the media notification. Never touches audio bytes.
 */
@UnstableApi
internal class LocalArtworkBitmapLoader(
    private val context: android.content.Context
) : BitmapLoader {

    private val executor: Executor = java.util.concurrent.Executors.newSingleThreadExecutor()

    fun shutdown() {
        try { (executor as? java.util.concurrent.ExecutorService)?.shutdownNow() } catch (_: Exception) {}
    }

    override fun supportsMimeType(mimeType: String): Boolean = true

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future: com.google.common.util.concurrent.SettableFuture<Bitmap> =
            com.google.common.util.concurrent.SettableFuture.create()
        executor.execute {
            try {
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                if (bitmap != null) future.set(bitmap)
                else future.setException(IllegalStateException("No artwork"))
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future: com.google.common.util.concurrent.SettableFuture<Bitmap> =
            com.google.common.util.concurrent.SettableFuture.create()
        executor.execute {
            try {
                val bitmap = decode(uri)
                if (bitmap != null) future.set(bitmap)
                else future.setException(IllegalStateException("No artwork"))
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    private fun decode(uri: Uri): Bitmap? = try {
        when {
            uri.scheme == "file" -> BitmapFactory.decodeFile(uri.path)
            uri.scheme == "content" -> context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}
