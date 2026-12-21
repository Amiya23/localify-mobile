package com.amiya.localify.ui.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.amiya.localify.ui.components.SongRow

/**
 * Artist detail — lists every song in the library whose artist matches [artist].
 *
 * The library model has no artist table (artist is a plain String on Song), so we key
 * by the artist NAME and query songs directly.
 */
@Composable
fun ArtistDetailScreen(
    artist: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    playerVm: PlayerViewModel = viewModel(),
    vm: ArtistDetailViewModel = viewModel(
        factory = artistDetailViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application,
            artist
        )
    )
) {
    val songs by vm.songs.collectAsState()
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()
    val artworkUri = songs.firstNotNullOfOrNull { it.artworkUri }
    // One entry per album name; album is nullable, and placeholder values are not albums.
    val albums = songs
        .filter { !MusicPlaceholders.isUnknownAlbum(it.album) }
        .groupBy { it.album!! }
        .map { (name, tracks) -> name to tracks.firstNotNullOfOrNull { it.artworkUri } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LocalifyColors.BackgroundPrimary)
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = LocalifyColors.TextPrimary)
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Box(
                modifier = Modifier.size(120.dp).clip(CircleShape).background(LocalifyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (artworkUri != null) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(120.dp).clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = stringResource(R.string.cd_artist), tint = LocalifyColors.TextMuted, modifier = Modifier.size(56.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(artist, color = LocalifyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.artist_summary,
                    englishPluralStringResource(R.plurals.song_count, songs.size, songs.size),
                    englishPluralStringResource(R.plurals.album_count, albums.size, albums.size)
                ),
                color = LocalifyColors.TextSecondary,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(8.dp))
        }

        if (songs.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
                Text(stringResource(R.string.no_songs_artist), color = LocalifyColors.TextMuted, fontSize = 13.sp)
            }
        } else {
            PlaybackActions(
                onPlay = { playerVm.playAll(songs, 0) },
                onShuffle = { playerVm.playAll(songs.shuffled(), 0) }
            )
            if (albums.isNotEmpty()) {
                AlbumsSection(albums = albums, onAlbumClick = onNavigateToAlbum)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(songs, key = { it.id }) { song ->
                    ArtistSongRow(
                        song = song,
                        onClick = { playerVm.playSong(song, songs) },
                        isCurrentSong = currentSong?.id == song.id,
                        isPlaying = pb.isPlaying,
                        playerVm = playerVm
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackActions(onPlay: () -> Unit, onShuffle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalifyColors.PrimaryRed,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.play), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Button(
            onClick = onShuffle,
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalifyColors.SurfaceElevated,
                contentColor = LocalifyColors.TextPrimary
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = null, tint = LocalifyColors.TextPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.shuffle), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun AlbumsSection(
    albums: List<Pair<String, String?>>,
    onAlbumClick: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            text = stringResource(R.string.artist_albums),
            color = LocalifyColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            albums.forEach { (name, artwork) ->
                AlbumTile(name = name, artworkUri = artwork, onClick = { onAlbumClick(name) })
            }
        }
    }
}

@Composable
private fun AlbumTile(name: String, artworkUri: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = name, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.size(116.dp).clip(RoundedCornerShape(10.dp)).background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (artworkUri != null) {
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(116.dp).clip(RoundedCornerShape(10.dp))
                )
            } else {
                Icon(Icons.Default.Album, contentDescription = stringResource(R.string.cd_album), tint = LocalifyColors.TextMuted, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, color = LocalifyColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistSongRow(
    song: Song,
    onClick: () -> Unit,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    playerVm: PlayerViewModel
) {
    SongRow(
        song = song,
        onClick = onClick,
        isCurrentSong = isCurrentSong,
        isPlaying = isPlaying,
        onToggleFavorite = { playerVm.toggleFavorite(song) },
        onPlayNext = { playerVm.playNext(song) },
        onAddToQueue = { playerVm.addToQueue(song) }
    )
}
