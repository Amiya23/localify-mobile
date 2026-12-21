package com.amiya.localify.ui.playlist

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.Song
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

/**
 * "Add songs to playlist" screen (Phase 5C).
 *
 * Lists every song in the library with a checkbox. Songs already in the target playlist are
 * visibly distinguished (checked + disabled + muted) and cannot be selected again. Selected
 * songs are appended after the playlist's current max position by the repository.
 */
@Composable
fun AddSongsScreen(
    playlistId: Long,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val application = LocalContext.current.applicationContext as android.app.Application
    val vm: AddSongsViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                AddSongsViewModel(application, playlistId) as T
        }
    )

    val playlistName by vm.playlistName.collectAsState()
    val allSongs by vm.allSongs.collectAsState()
    val existingIds by vm.existingSongIds.collectAsState()
    val selected by vm.selected.collectAsState()
    val canAdd by vm.canAdd.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LocalifyColors.BackgroundPrimary)
    ) {
        // --- App bar ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDone) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = LocalifyColors.TextPrimary,
                )
            }
            Text(
                text = playlistName?.let { stringResource(R.string.add_songs_to, it) } ?: stringResource(R.string.add_songs),
                color = LocalifyColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = { vm.addSongs { onDone() } },
                enabled = canAdd,
            ) {
                Text(
                    text = if (selected.isEmpty()) stringResource(R.string.add) else stringResource(R.string.add_n, selected.size),
                    color = if (canAdd) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (allSongs.isEmpty()) {
            EmptyLibraryState(modifier = Modifier.weight(1f))
        } else {
            val selectableCount = (allSongs.size - existingIds.size).coerceAtLeast(0)
            val allSelected = selectableCount > 0 && selected.size == selectableCount
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(enabled = selectableCount > 0) { vm.toggleSelectAll() }
                ) {
                    Checkbox(
                        checked = allSelected,
                        onCheckedChange = { vm.toggleSelectAll() },
                        enabled = selectableCount > 0,
                        colors = CheckboxDefaults.colors(checkedColor = LocalifyColors.PrimaryRed, uncheckedColor = LocalifyColors.TextMuted, checkmarkColor = Color.White)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (allSelected) R.string.deselect_all else R.string.select_all), color = if (selectableCount > 0) LocalifyColors.TextSecondary else LocalifyColors.TextMuted, fontSize = 13.sp)
                }
                if (selected.isNotEmpty()) {
                    Text(englishPluralStringResource(R.plurals.selected_count, selected.size, selected.size), color = LocalifyColors.TextSecondary, fontSize = 12.sp)
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(allSongs, key = { it.id }) { song ->
                    val isInPlaylist = existingIds.contains(song.id)
                    val isSelected = selected.contains(song.id)
                    SelectableSongRow(
                        song = song,
                        isInPlaylist = isInPlaylist,
                        selected = isSelected,
                        onSelect = { vm.toggleSelection(song.id, isInPlaylist) }
                    )
                    HorizontalDivider(
                        color = LocalifyColors.Divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Footer hint when every library song is already in the playlist.
            if (selected.isEmpty()) {
                val allAlreadyIn = allSongs.isNotEmpty() &&
                    allSongs.all { existingIds.contains(it.id) }
                if (allAlreadyIn) {
                    Text(
                        text = stringResource(R.string.all_songs_in_playlist),
                        color = LocalifyColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = LocalifyColors.TextMuted,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = stringResource(R.string.no_songs_in_library),
                color = LocalifyColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = stringResource(R.string.no_songs_in_library_hint),
                color = LocalifyColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SelectableSongRow(
    song: Song,
    isInPlaylist: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LocalifyColors.Surface else LocalifyColors.SurfaceElevated)
            .clickable(enabled = !isInPlaylist, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = selected || isInPlaylist,
            onCheckedChange = { if (!isInPlaylist) onSelect() },
            enabled = !isInPlaylist,
            colors = CheckboxDefaults.colors(
                checkedColor = LocalifyColors.PrimaryRed,
                uncheckedColor = LocalifyColors.TextMuted,
                disabledCheckedColor = LocalifyColors.TextMuted,
                disabledUncheckedColor = LocalifyColors.Divider,
                checkmarkColor = Color.White
            ),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(LocalifyColors.BackgroundSecondary),
            contentAlignment = Alignment.Center
        ) {
            if (song.artworkUri != null) {
                AsyncImage(
                    model = song.artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = LocalifyColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isInPlaylist) LocalifyColors.TextSecondary else LocalifyColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = if (isInPlaylist) FontWeight.Normal else FontWeight.Medium,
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
        Text(
            text = song.formattedDuration.takeIf { song.durationMs > 0 } ?: "",
            color = LocalifyColors.TextMuted,
            fontSize = 12.sp
        )
    }
}
