package com.amiya.localify.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.amiya.localify.ui.album.AlbumDetailScreen
import com.amiya.localify.ui.artist.ArtistDetailScreen
import com.amiya.localify.ui.favorites.FavoritesScreen
import com.amiya.localify.ui.home.HomeScreen
import com.amiya.localify.ui.library.LibraryScreen
import com.amiya.localify.ui.library.LibraryTab
import com.amiya.localify.ui.player.NowPlayingScreen
import com.amiya.localify.ui.player.QueueScreen
import com.amiya.localify.ui.playlist.AddSongsScreen
import com.amiya.localify.ui.playlist.PlaylistDetailScreen
import com.amiya.localify.ui.search.SearchScreen

@Composable
fun AppNavHost(
    navController: androidx.navigation.NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = AppRoutes.HOME
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(AppRoutes.HOME) {
            HomeScreen(
                onNavigateToFavorites = { navController.navigate(AppRoutes.FAVORITES) },
                onNavigateToPlaylist = { id -> navController.navigate(AppRoutes.playlistDetail(id)) },
                onNavigateToAlbum = { name -> navController.navigate(AppRoutes.albumDetail(name)) },
                onNavigateToLibraryTab = { tab -> navController.navigate(AppRoutes.library(tab.arg)) }
            )
        }
        composable(AppRoutes.SEARCH) {
            SearchScreen(
                onNavigateToArtist = { name -> navController.navigate(AppRoutes.artistDetail(name)) },
                onNavigateToAlbum = { name -> navController.navigate(AppRoutes.albumDetail(name)) },
                onNavigateToPlaylist = { id -> navController.navigate(AppRoutes.playlistDetail(id)) },
                onNavigateToFavorites = { navController.navigate(AppRoutes.FAVORITES) },
                onNavigateToLibrary = { tab -> navController.navigate(AppRoutes.library(tab.arg)) }
            )
        }
        composable(
            route = AppRoutes.LIBRARY,
            arguments = listOf(navArgument("tab") {
                type = NavType.StringType
                defaultValue = LibraryTab.ALL.arg
            })
        ) { backStackEntry ->
            LibraryScreen(
                tabArg = backStackEntry.arguments?.getString("tab") ?: LibraryTab.ALL.arg,
                onNavigateToSearch = { navController.navigate(AppRoutes.SEARCH) },
                onNavigateToPlaylist = { playlistId -> navController.navigate(AppRoutes.playlistDetail(playlistId)) },
                onNavigateToArtist = { artistName -> navController.navigate(AppRoutes.artistDetail(artistName)) },
                onNavigateToAlbum = { albumName -> navController.navigate(AppRoutes.albumDetail(albumName)) },
                onNavigateToFavorites = { navController.navigate(AppRoutes.FAVORITES) }
            )
        }
        composable(AppRoutes.FAVORITES) {
            FavoritesScreen(
                onBack = { navController.popBackStack() },
                onNavigateToLibrary = { navController.navigate(AppRoutes.library(LibraryTab.ALL.arg)) }
            )
        }
        composable(AppRoutes.NOW_PLAYING) {
            NowPlayingScreen(onBack = { navController.popBackStack() }, onOpenQueue = { navController.navigate(AppRoutes.QUEUE) })
        }
        composable(AppRoutes.QUEUE) {
            QueueScreen(onClose = { navController.popBackStack() })
        }
        composable(
            route = AppRoutes.PLAYLIST_DETAIL,
            arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
        ) { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getLong("playlistId") ?: 0L
            PlaylistDetailScreen(
                playlistId = playlistId,
                onBack = { navController.popBackStack() },
                onNavigateToAddSongs = { id -> navController.navigate(AppRoutes.addSongs(id)) },
            )
        }
        composable(
            route = AppRoutes.ADD_SONGS,
            arguments = listOf(navArgument("playlistId") { type = NavType.LongType })
        ) { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getLong("playlistId") ?: 0L
            AddSongsScreen(playlistId = playlistId, onDone = { navController.popBackStack() })
        }
        composable(
            route = AppRoutes.ARTIST_DETAIL,
            arguments = listOf(navArgument("artistName") { type = NavType.StringType })
        ) { backStackEntry ->
            val artistName = backStackEntry.arguments?.getString("artistName") ?: ""
            ArtistDetailScreen(
                artist = artistName,
                onBack = { navController.popBackStack() },
                onNavigateToAlbum = { albumName -> navController.navigate(AppRoutes.albumDetail(albumName)) }
            )
        }
        composable(
            route = AppRoutes.ALBUM_DETAIL,
            arguments = listOf(navArgument("albumName") { type = NavType.StringType })
        ) { backStackEntry ->
            val albumName = backStackEntry.arguments?.getString("albumName") ?: ""
            AlbumDetailScreen(
                album = albumName,
                onBack = { navController.popBackStack() },
                onNavigateToArtist = { artistName -> navController.navigate(AppRoutes.artistDetail(artistName)) }
            )
        }
    }
}
