package com.amiya.localify.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.MusicPlaceholders
import com.amiya.localify.domain.model.Song
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.components.SectionHeader
import com.amiya.localify.ui.library.LibraryTab

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNavigateToFavorites: () -> Unit = {},
    onNavigateToPlaylist: (Long) -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToLibraryTab: (LibraryTab) -> Unit = {},
    vm: HomeViewModel = viewModel(),
    playerVm: PlayerViewModel = viewModel()
) {
    val recentlyPlayed by vm.recentlyPlayed.collectAsState()
    val recentlyAdded by vm.recentlyAdded.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val favoriteCount by vm.favoriteCount.collectAsState()
    val playlists by vm.playlists.collectAsState()

    // Playlists count as library content even when they have no songs in the rails:
    // hiding Quick Access in that state made the playlists unreachable from Home.
    val hasAny = recentlyPlayed.isNotEmpty() || recentlyAdded.isNotEmpty() ||
        favorites.isNotEmpty() || playlists.isNotEmpty()

    Column(
        modifier = modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary)
    ) {
        HomeHeader()
        if (!hasAny) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(LocalifyColors.SurfaceElevated), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(32.dp))
                    }
                    Text(stringResource(R.string.home_tagline), color = LocalifyColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.home_import_hint), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(key = "quick_access") {
                    QuickAccess(
                        favoriteCount = favoriteCount,
                        playlists = playlists,
                        recentlyPlayed = recentlyPlayed,
                        onNavigateToFavorites = onNavigateToFavorites,
                        onNavigateToPlaylist = onNavigateToPlaylist,
                        onNavigateToAlbum = onNavigateToAlbum
                    )
                }
                if (recentlyPlayed.isNotEmpty()) {
                    item(key = "recently_played_header") {
                        SectionHeader(
                            title = stringResource(R.string.recently_played),
                            actionLabel = stringResource(R.string.see_all),
                            onAction = { onNavigateToLibraryTab(LibraryTab.ALL) }
                        )
                    }
                    item(key = "recently_played_row") { SongCardRow(songs = recentlyPlayed, onClick = { s -> playerVm.playSong(s, recentlyPlayed) }) }
                }
                if (recentlyAdded.isNotEmpty()) {
                    item(key = "recently_added_header") {
                        SectionHeader(
                            title = stringResource(R.string.recently_added),
                            actionLabel = stringResource(R.string.see_all),
                            onAction = { onNavigateToLibraryTab(LibraryTab.ALL) }
                        )
                    }
                    item(key = "recently_added_row") { SongCardRow(songs = recentlyAdded, onClick = { s -> playerVm.playSong(s, recentlyAdded) }) }
                }
                if (favorites.isNotEmpty()) {
                    item(key = "favorites_header") {
                        SectionHeader(
                            title = stringResource(R.string.favorites),
                            actionLabel = stringResource(R.string.see_all),
                            onAction = onNavigateToFavorites
                        )
                    }
                    item(key = "favorites_row") { SongCardRow(songs = favorites, onClick = { s -> playerVm.playSong(s, favorites) }) }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun HomeHeader() {
    val greetingRes = remember { Greeting.current().resId }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
        Text(stringResource(greetingRes), color = LocalifyColors.TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.home_prompt), color = LocalifyColors.TextSecondary, fontSize = 15.sp)
    }
}

private data class QuickTile(
    val key: String,
    val title: String,
    val subtitle: String,
    val artworkUri: String?,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun QuickAccess(
    favoriteCount: Int,
    playlists: List<com.amiya.localify.domain.model.Playlist>,
    recentlyPlayed: List<Song>,
    onNavigateToFavorites: () -> Unit,
    onNavigateToPlaylist: (Long) -> Unit,
    onNavigateToAlbum: (String) -> Unit
) {
    // Album tiles come from the existing Recently Played rail; no extra query.
    // Only the album placeholder is excluded: the Album tab lists albums whose artist is
    // unknown too, so filtering those here made some albums unreachable from Home.
    val recentAlbums = recentlyPlayed
        .filter { !MusicPlaceholders.isUnknownAlbum(it.album) }
        .distinctBy { it.album }
        .take(2)

    val playlistSubtitle = stringResource(R.string.playlist_fallback)
    val unknownArtist = stringResource(R.string.unknown_artist)
    val tiles = buildList {
        add(
            QuickTile(
                key = "liked",
                title = stringResource(R.string.liked_songs),
                subtitle = englishPluralStringResource(R.plurals.song_count, favoriteCount, favoriteCount),
                artworkUri = null,
                icon = Icons.Default.Favorite,
                onClick = onNavigateToFavorites
            )
        )
        playlists.take(3).forEach { playlist ->
            add(
                QuickTile(
                    key = "playlist_${playlist.id}",
                    title = playlist.name,
                    subtitle = playlistSubtitle,
                    artworkUri = playlist.artworkUri,
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    onClick = { onNavigateToPlaylist(playlist.id) }
                )
            )
        }
        recentAlbums.forEach { song ->
            val album = song.album ?: return@forEach
            add(
                QuickTile(
                    key = "album_$album",
                    title = album,
                    subtitle = song.artist.takeUnless { MusicPlaceholders.isUnknownArtist(it) } ?: unknownArtist,
                    artworkUri = song.artworkUri,
                    icon = Icons.Default.Album,
                    onClick = { onNavigateToAlbum(album) }
                )
            )
        }
    }.take(6)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = stringResource(R.string.quick_access))
        // Manual 2-column rows: a LazyVerticalGrid inside this LazyColumn would be a
        // nested vertical scroller and measure with unbounded height.
        tiles.chunked(2).forEach { rowTiles ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rowTiles.forEach { tile ->
                    QuickAccessTile(tile = tile, modifier = Modifier.weight(1f))
                }
                if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QuickAccessTile(tile: QuickTile, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LocalifyColors.Surface)
            .clickable(onClickLabel = tile.title, onClick = tile.onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (tile.artworkUri != null) {
                AsyncImage(
                    model = tile.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(tile.icon, contentDescription = null, tint = LocalifyColors.PrimaryRed, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(tile.title, color = LocalifyColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tile.subtitle, color = LocalifyColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SongCardRow(songs: List<Song>, onClick: (Song) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(songs, key = { it.id }) { song ->
            SongCard(song, onClick = { onClick(song) })
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) {
    val cardWidth = 150.dp
    Column(modifier = Modifier.width(cardWidth).clickable { onClick() }) {
        Box(
            modifier = Modifier.width(cardWidth).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (song.artworkUri != null) {
                AsyncImage(model = song.artworkUri, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
            } else {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(song.title, color = LocalifyColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(song.artist, color = LocalifyColors.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
