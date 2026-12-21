package com.amiya.localify.ui.playlist

import com.amiya.localify.ui.library.RenamePlaylistDialog
import androidx.compose.material3.AlertDialog
import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.Song
import com.amiya.localify.importer.PlaylistExport
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.R

@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToAddSongs: (Long) -> Unit = {},
    playerVm: PlayerViewModel = viewModel(),
) {
    val application = LocalContext.current.applicationContext as Application
    val vm: PlaylistDetailViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                PlaylistDetailViewModel(application, playlistId) as T
        }
    )
    val playlist by vm.playlist.collectAsState()
    val songs by vm.songs.collectAsState()
    val error by vm.error.collectAsState()
    val status by vm.status.collectAsState()
    val currentSong by playerVm.currentSong.collectAsState()
    val pb by playerVm.playbackState.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PlaylistExport.MIME_TYPE)
    ) { uri: Uri? ->
        if (uri != null) vm.exportM3u(uri) {}
    }
    val context = LocalContext.current
    val emptyExportText = stringResource(R.string.playlist_export_empty)
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    if (showRename) {
        playlist?.let { pl ->
            RenamePlaylistDialog(
                currentName = pl.name,
                onDismiss = { showRename = false },
                onConfirm = { newName -> vm.rename(newName); showRename = false }
            )
        }
    }
    if (showDelete) {
        playlist?.let { pl ->
            AlertDialog(
                onDismissRequest = { showDelete = false },
                title = { Text(stringResource(R.string.delete_playlist), color = LocalifyColors.TextPrimary) },
                text = { Text(stringResource(R.string.delete_playlist_confirm, pl.name), color = LocalifyColors.TextSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        showDelete = false
                        vm.delete(onDeleted = onBack)
                    }) { Text(stringResource(R.string.delete), color = LocalifyColors.Error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.cancel), color = LocalifyColors.TextSecondary) }
                },
                containerColor = LocalifyColors.SurfaceElevated
            )
        }
    }
    // Status is transient: an export confirmation should not sit on the screen forever.
    LaunchedEffect(status) {
        if (status != null) {
            kotlinx.coroutines.delay(EXPORT_STATUS_MS)
            vm.dismissStatus()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LocalifyColors.BackgroundPrimary)
    ) {
        // App bar: back button, playlist name, and Add songs action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalifyColors.SurfaceElevated,
                    contentColor = LocalifyColors.TextPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = LocalifyColors.TextPrimary,
                )
            }

            Text(
                text = playlist?.name ?: stringResource(R.string.playlist_fallback),
                color = LocalifyColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            TextButton(onClick = { onNavigateToAddSongs(playlistId) }) {
                Text(
                    text = stringResource(R.string.add_songs),
                    color = LocalifyColors.PrimaryRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Export lives behind the overflow: it is a rare action and the header is
            // already three controls wide on a 360dp screen.
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more),
                        tint = LocalifyColors.TextPrimary
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    // Rename/Delete used to exist only on the Library list row, so a user
                    // looking at the playlist itself had no way to manage it.
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        onClick = { menu = false; showRename = true }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = { menu = false; showDelete = true }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.export_playlist)) },
                        onClick = {
                            menu = false
                            if (songs.isEmpty()) {
                                android.widget.Toast.makeText(
                                    context, emptyExportText, android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                exportLauncher.launch(
                                    "${playlist?.name ?: "playlist"}.${PlaylistExport.EXTENSION}"
                                )
                            }
                        }
                    )
                }
            }
        }

        if (playlist == null) {
            ErrorState(playlistId = playlistId)
            return
        }

        // Surface reorder/remove/export failures — previously set on the ViewModel and
        // never rendered, so "Move up/down" could silently do nothing.
        error?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(LocalifyColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = message,
                    color = LocalifyColors.Error,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.dismiss),
                    color = LocalifyColors.PrimaryRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.dismissError() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Export confirmation. Shown ABOVE the list: the list fills the remaining height,
        // so anything placed after it is pushed off-screen and never seen.
        status?.let { message ->
            Text(
                text = message,
                color = LocalifyColors.TextPrimary,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LocalifyColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        SongsList(
            songs = songs,
            onAddSongsClick = { onNavigateToAddSongs(playlistId) },
            onPlayClick = { vm.playAll() },
            onShuffleClick = { vm.shufflePlaylist() },
            onSongClick = { index -> vm.playFromIndex(index) },
            onPlayNext = { song -> playerVm.playNext(song) },
            onMoveUp = { songId -> vm.moveUp(songId) },
            onMoveDown = { songId -> vm.moveDown(songId) },
            onRemove = { songId -> vm.removeSong(songId) },
            currentSongId = currentSong?.id,
            isPlaying = pb.isPlaying
        )
    }
}

@Composable
private fun ErrorState(playlistId: Long) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        colors = CardDefaults.cardColors(containerColor = LocalifyColors.SurfaceElevated),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = stringResource(R.string.cd_error_state),
                tint = LocalifyColors.TextMuted,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = stringResource(R.string.playlist_not_found),
                color = LocalifyColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(R.string.playlist_gone, playlistId),
                color = LocalifyColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SongsList(
    songs: List<Song>,
    onAddSongsClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onSongClick: (Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    currentSongId: Long?,
    isPlaying: Boolean,
) {
    if (songs.isEmpty()) {
        EmptyPlaylistState(onAddSongsClick = onAddSongsClick)
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            PlaybackActionBar(
                songCount = songs.size,
                onPlayClick = onPlayClick,
                onShuffleClick = onShuffleClick,
            )
            SongListContent(
                songs = songs,
                onSongClick = onSongClick,
                onPlayNext = onPlayNext,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onRemove = onRemove,
                currentSongId = currentSongId,
                isPlaying = isPlaying
            )
        }
    }
}

@Composable
private fun PlaybackActionBar(
    songCount: Int,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = englishPluralStringResource(R.plurals.song_count, songCount, songCount),
            color = LocalifyColors.TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onShuffleClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalifyColors.SurfaceElevated,
                contentColor = LocalifyColors.TextPrimary,
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = stringResource(R.string.shuffle),
                tint = LocalifyColors.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.shuffle), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Button(
            onClick = onPlayClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalifyColors.PrimaryRed,
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.play),
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.play), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SongListContent(
    songs: List<Song>,
    onSongClick: (Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    currentSongId: Long?,
    isPlaying: Boolean,
) {
    val lastIndex = songs.lastIndex
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = 16.dp,
            vertical = 8.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            PlaylistSongRow(
                song = song,
                position = index + 1,
                canMoveUp = index > 0,
                canMoveDown = index < lastIndex,
                onClick = { onSongClick(index) },
                onPlayNext = { onPlayNext(song) },
                onMoveUp = { onMoveUp(song.id) },
                onMoveDown = { onMoveDown(song.id) },
                onRemove = { onRemove(song.id) },
                isCurrentSong = currentSongId == song.id,
                isPlaying = isPlaying,
            )
        }
    }
}

@Composable
private fun PlaylistSongRow(
    song: Song,
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            // The playlist reorders rows, so a tint is the only cue that survives a move.
            .background(if (isCurrentSong) LocalifyColors.PrimaryRedSoft.copy(alpha = 0.12f) else LocalifyColors.Surface)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Position number (1-based, deterministic).
        Text(
            text = position.toString(),
            color = LocalifyColors.TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (song.artworkUri != null) {
                AsyncImage(
                    model = song.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = LocalifyColors.TextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrentSong) LocalifyColors.PrimaryRed else LocalifyColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(song.artist)
                    if (!song.album.isNullOrBlank() && song.album != "Unknown Album") {
                        append("  •  ")
                        append(song.album)
                    }
                },
                color = LocalifyColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrentSong) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = stringResource(R.string.cd_now_playing),
                tint = if (isPlaying) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = song.formattedDuration.takeIf { song.durationMs > 0 } ?: "",
            color = LocalifyColors.TextMuted,
            fontSize = 12.sp
        )
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.cd_more),
                    tint = LocalifyColors.TextMuted
                )
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.play_next)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = LocalifyColors.TextPrimary
                        )
                    },
                    onClick = { menu = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_up), color = if (canMoveUp) LocalifyColors.TextPrimary else LocalifyColors.TextMuted) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = if (canMoveUp) LocalifyColors.TextPrimary else LocalifyColors.TextMuted
                        )
                    },
                    enabled = canMoveUp,
                    onClick = { menu = false; onMoveUp() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_down), color = if (canMoveDown) LocalifyColors.TextPrimary else LocalifyColors.TextMuted) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = if (canMoveDown) LocalifyColors.TextPrimary else LocalifyColors.TextMuted
                        )
                    },
                    enabled = canMoveDown,
                    onClick = { menu = false; onMoveDown() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove), color = LocalifyColors.Error) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = LocalifyColors.Error
                        )
                    },
                    onClick = { menu = false; onRemove() }
                )
            }
        }
    }
}

private const val EXPORT_STATUS_MS = 2_500L

@Composable
private fun EmptyPlaylistState(
    onAddSongsClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        colors = CardDefaults.cardColors(containerColor = LocalifyColors.SurfaceElevated),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = stringResource(R.string.empty_playlist),
                tint = LocalifyColors.TextMuted,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = stringResource(R.string.empty_playlist),
                color = LocalifyColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(R.string.no_songs_in_playlist),
                color = LocalifyColors.TextSecondary,
                fontSize = 14.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onAddSongsClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalifyColors.PrimaryRed,
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    text = stringResource(R.string.add_songs_action),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
