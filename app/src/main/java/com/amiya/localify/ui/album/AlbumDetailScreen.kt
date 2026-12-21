package com.amiya.localify.ui.album

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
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
 * Album detail — lists every song whose album matches [album].
 *
 * Album is a plain String column on Song, so we key by NAME. Track numbers shown in
 * the list are the list position, not ID3 tags: SongEntity has no trackNumber column
 * and adding one is a schema change outside this sprint.
 */
@Composable
fun AlbumDetailScreen(
    album: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    playerVm: PlayerViewModel = viewModel(),
    vm: AlbumDetailViewModel = viewModel(
        factory = albumDetailViewModelFactory(
            LocalContext.current.applicationContext as android.app.Application,
            album
        )
    )
) {
    val songs by vm.songs.collectAsState()
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()
    // Match the album index, which shows MIN(artist) from its GROUP BY query. Using the
    // first song here made the grid and the header disagree for a merged album name.
    val albumArtist = songs.minOfOrNull { it.artist }
    val canOpenArtist = albumArtist != null && !MusicPlaceholders.isUnknownArtist(albumArtist)
    val artistLabel = albumArtist?.takeUnless { MusicPlaceholders.isUnknownArtist(it) }
        ?: stringResource(R.string.unknown_artist)
    val artworkUri = songs.firstNotNullOfOrNull { it.artworkUri }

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
                modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp)).background(LocalifyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (artworkUri != null) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Icon(Icons.Default.Album, contentDescription = stringResource(R.string.cd_album), tint = LocalifyColors.TextMuted, modifier = Modifier.size(64.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(album, color = LocalifyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = artistLabel,
                    color = if (canOpenArtist) LocalifyColors.PrimaryRed else LocalifyColors.TextSecondary,
                    fontSize = 15.sp,
                    fontWeight = if (canOpenArtist) FontWeight.Medium else FontWeight.Normal,
                    modifier = if (canOpenArtist) {
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClickLabel = artistLabel) { onNavigateToArtist(artistLabel) }
                            .padding(vertical = 2.dp)
                    } else {
                        Modifier
                    }
                )
                Text(
                    text = stringResource(R.string.summary_separator) +
                        englishPluralStringResource(R.plurals.song_count, songs.size, songs.size),
                    color = LocalifyColors.TextSecondary,
                    fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (songs.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
                Text(stringResource(R.string.no_tracks_album), color = LocalifyColors.TextMuted, fontSize = 13.sp)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { playerVm.playAll(songs, 0) },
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
                    onClick = { playerVm.playAll(songs.shuffled(), 0) },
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    AlbumSongRow(
                        song = song,
                        trackNumber = index + 1,
                        onClick = { playerVm.playSong(song, songs) },
                        isCurrentSong = currentSong?.id == song.id,
                        isPlaying = pb.isPlaying,
                        onGoToArtist = if (canOpenArtist) {
                            { onNavigateToArtist(artistLabel) }
                        } else null,
                        playerVm = playerVm
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumSongRow(
    song: Song,
    trackNumber: Int,
    onClick: () -> Unit,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    onGoToArtist: (() -> Unit)?,
    playerVm: PlayerViewModel
) {
    SongRow(
        song = song,
        onClick = onClick,
        isCurrentSong = isCurrentSong,
        isPlaying = isPlaying,
        trackNumber = trackNumber,
        onToggleFavorite = { playerVm.toggleFavorite(song) },
        onPlayNext = { playerVm.playNext(song) },
        onAddToQueue = { playerVm.addToQueue(song) },
        onGoToArtist = onGoToArtist
    )
}
