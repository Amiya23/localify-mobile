package com.amiya.localify.ui.favorites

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.components.SongRow

/**
 * Liked Songs, reached from Home, Search and the Library card.
 *
 * The list is the same Room flow Home uses, so favoriting or unfavoriting here is
 * reflected everywhere without an explicit refresh.
 */
@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToLibrary: () -> Unit = {},
    vm: FavoritesViewModel = viewModel(),
    playerVm: PlayerViewModel = viewModel()
) {
    val songs by vm.songs.collectAsState()
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()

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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = LocalifyColors.TextPrimary
                )
            }
        }

        FavoritesHeader(
            songCount = songs.size,
            onPlay = { playerVm.playAll(songs, 0) },
            onShuffle = { playerVm.playAll(songs.shuffled(), 0) }
        )

        if (songs.isEmpty()) {
            EmptyFavorites(onNavigateToLibrary = onNavigateToLibrary)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(songs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        onClick = { playerVm.playSong(song, songs) },
                        isCurrentSong = currentSong?.id == song.id,
                        isPlaying = pb.isPlaying,
                        onToggleFavorite = { vm.removeFromFavorites(song) },
                        onPlayNext = { playerVm.playNext(song) },
                        onAddToQueue = { playerVm.addToQueue(song) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesHeader(
    songCount: Int,
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(LocalifyColors.PrimaryRed, LocalifyColors.BackgroundPrimary)
                    )
                )
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.liked_songs),
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = englishPluralStringResource(R.plurals.song_count, songCount, songCount),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPlay,
                enabled = songCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalifyColors.PrimaryRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.play), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = onShuffle,
                enabled = songCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalifyColors.SurfaceElevated,
                    contentColor = LocalifyColors.TextPrimary
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.shuffle), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EmptyFavorites(onNavigateToLibrary: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(72.dp).clip(CircleShape).background(LocalifyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = LocalifyColors.TextMuted,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = stringResource(R.string.liked_songs_empty),
                color = LocalifyColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.liked_songs_empty_hint),
                color = LocalifyColors.TextSecondary,
                fontSize = 13.sp
            )
            Button(
                onClick = onNavigateToLibrary,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalifyColors.PrimaryRed,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.go_to_library), fontSize = 13.sp)
            }
        }
    }
}

/**
 * Compact Liked Songs entry shown above the Library tabs. Tapping opens the full screen;
 * it deliberately does not start playback so the tap is predictable.
 */
@Composable
fun LikedSongsCard(
    favoriteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(LocalifyColors.PrimaryRed, LocalifyColors.BackgroundPrimary)
                )
            )
            .clickable(onClickLabel = stringResource(R.string.liked_songs), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.liked_songs),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = englishPluralStringResource(R.plurals.song_count, favoriteCount, favoriteCount),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f)
        )
    }
}
