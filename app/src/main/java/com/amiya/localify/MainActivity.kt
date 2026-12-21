package com.amiya.localify

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.amiya.localify.core.designsystem.LocalifyTheme
import com.amiya.localify.navigation.AppNavHost
import com.amiya.localify.navigation.AppRoutes
import com.amiya.localify.navigation.LocalifyBottomNavigation
import com.amiya.localify.player.LocalifyPlaybackService
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.player.MiniPlayer
import com.amiya.localify.ui.components.QueueNoticePill
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {

    private val playerVm: PlayerViewModel by viewModels()
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Notification permission is requested at the point of use (when playback
        // actually starts), not on cold start — see the LaunchedEffect in setContent.
        bindMediaController()
        setContent {
            LocalifyTheme {
                val navController = rememberNavController()
                val currentSong by playerVm.currentSong.collectAsState()
                val showMini = currentSong != null

                // The bottom navigation belongs to every browsing surface: Home, Search,
                // Library, and the detail screens reached from them (playlist, album,
                // artist, favorites). Hiding it on detail screens made a playlist feel like
                // a different app, and forced Back to reach another tab. It is hidden only
                // where the surface is a focused task or full-screen playback: Now Playing,
                // Queue, and the "add songs" picker (which carries its own Add action).
                //
                // The mini-player follows the user everywhere except the two full-screen
                // player surfaces.
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val isFullScreenPlayer =
                    currentRoute == AppRoutes.NOW_PLAYING || currentRoute == AppRoutes.QUEUE
                val isTaskFlow = currentRoute == AppRoutes.ADD_SONGS
                val showBottomNav = !isFullScreenPlayer && !isTaskFlow

                // The tab the user is "in" survives a detail screen pushed on top of it, so
                // the bar keeps Library lit while a playlist is open. The bar itself leaves
                // composition on Now Playing, which is why this cannot live inside it.
                var activeTabRoute by rememberSaveable { mutableStateOf(AppRoutes.HOME) }
                LaunchedEffect(currentRoute) {
                    AppRoutes.tabBaseRoute(currentRoute)?.let { activeTabRoute = it }
                }

                // Ask for POST_NOTIFICATIONS the first time playback becomes active,
                // so the media notification can be shown. Asking on launch (before the
                // user has played anything) was both premature and easy to deny.
                androidx.compose.runtime.LaunchedEffect(showMini) {
                    if (showMini) maybeRequestNotificationPermission()
                }

                // Phone in landscape: a bottom bar plus the mini-player took ~70% of the
                // height. On a short window the tabs move to a side rail instead.
                val useRail = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
                Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && showBottomNav) {
                    LocalifyBottomNavigation(
                        navController = navController,
                        activeTabRoute = activeTabRoute,
                        currentRoute = currentRoute,
                        onTabSelected = { activeTabRoute = it },
                        rail = true
                    )
                }
                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    bottomBar = {
                        androidx.compose.foundation.layout.Column {
                            if (showMini && !isFullScreenPlayer) {
                                MiniPlayer(
                                    onClick = { navController.navigate(AppRoutes.NOW_PLAYING) },
                                    vm = playerVm
                                )
                            }
                            if (showBottomNav && !useRail) {
                                LocalifyBottomNavigation(
                                    navController = navController,
                                    activeTabRoute = activeTabRoute,
                                    currentRoute = currentRoute,
                                    onTabSelected = { activeTabRoute = it }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        AppNavHost(navController = navController)
                        // One pill for the whole app: "Play next" and "Add to queue" are
                        // reachable from six screens, and the confirmation must not be
                        // duplicated per screen. Placed above the content so it never
                        // collides with the mini-player or the tab bar.
                        val queueNotice by playerVm.queueNotice.collectAsState()
                        QueueNoticePill(
                            notice = queueNotice,
                            modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                        )
                        androidx.compose.runtime.LaunchedEffect(queueNotice) {
                            if (queueNotice != null) {
                                kotlinx.coroutines.delay(QUEUE_NOTICE_MS)
                                playerVm.dismissQueueNotice()
                            }
                        }
                    }
                }
                }
            }
        }
    }

    private var notificationPermissionRequested = false

    private companion object {
        /** How long the queue-action confirmation stays up. */
        const val QUEUE_NOTICE_MS = 2_200L

        /** Below this window height the tabs render as a side rail (phone in landscape). */
        const val COMPACT_HEIGHT_DP = 480
    }

    private fun maybeRequestNotificationPermission() {
        if (notificationPermissionRequested) return
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionRequested = true
                ActivityCompat.requestPermissions(
                    this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1401
                )
            }
        }
    }

    /**
     * Binds the MediaSessionService so it starts and publishes the playback notification.
     *
     * Playback itself does not go through this controller: the Activity and the service
     * share one ExoPlayer through [com.amiya.localify.player.PlayerHolder], so the UI
     * calls the player directly on the main thread. The bind exists solely to bring the
     * service up (a MediaSessionService is created by a controller connection, not by
     * startService), which is what makes the media notification possible. The future is
     * kept only to release the connection in [onDestroy].
     */
    private fun bindMediaController() {
        val token = SessionToken(this, ComponentName(this, LocalifyPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}
