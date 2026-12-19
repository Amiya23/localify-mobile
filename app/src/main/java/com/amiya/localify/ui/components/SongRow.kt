package com.amiya.localify.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.domain.model.MusicPlaceholders
import com.amiya.localify.domain.model.Song
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** True when this row is the song currently loaded in the player. */
    isCurrentSong: Boolean = false,
    /** True while that current song is actually playing (not merely paused). */
    isPlaying: Boolean = false,
    /** 1-based list position, shown by album pages. Not an ID3 track tag. */
    trackNumber: Int? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            // The row that is playing gets a tinted background, so the list shows where
            // playback actually is. Without it, Library/Playlist/Search gave no clue.
            .background(if (isCurrentSong) LocalifyColors.PrimaryRedSoft.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (trackNumber != null) {
            Text(
                text = trackNumber.toString(),
                color = LocalifyColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.width(22.dp)
            )
        }
        // Artwork
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(LocalifyColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            if (song.artworkUri != null) {
                AsyncImage(
                    model = song.artworkUri,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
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
                    if (!MusicPlaceholders.isUnknownAlbum(song.album)) {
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
        if (onToggleFavorite != null) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = stringResource(if (song.isFavorite) R.string.cd_unfavorite else R.string.cd_favorite),
                    tint = if (song.isFavorite) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        // Only show the overflow button when it would actually contain something.
        val hasMenuActions = onMoveUp != null || onMoveDown != null || onAddToQueue != null ||
            onPlayNext != null || onToggleFavorite != null || onAddToPlaylist != null ||
            onGoToArtist != null || onGoToAlbum != null || onRemove != null
        if (hasMenuActions) Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_more), tint = LocalifyColors.TextMuted)
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                if (onMoveUp != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, onClick = { showMenu = false; onMoveUp() })
                }
                if (onMoveDown != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, onClick = { showMenu = false; onMoveDown() })
                }
                if (onPlayNext != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.play_next)) }, onClick = { showMenu = false; onPlayNext() })
                }
                if (onAddToQueue != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_to_queue)) }, onClick = { showMenu = false; onAddToQueue() })
                }
                if (onToggleFavorite != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (song.isFavorite) R.string.favorite_remove else R.string.favorite_add)) },
                        onClick = { showMenu = false; onToggleFavorite() }
                    )
                }
                if (onAddToPlaylist != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.add_to_playlist)) }, onClick = { showMenu = false; onAddToPlaylist() })
                }
                // Artist/album detail screens were unreachable placeholders before.
                if (onGoToArtist != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.go_to_artist)) }, onClick = { showMenu = false; onGoToArtist() })
                }
                if (onGoToAlbum != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.go_to_album)) }, onClick = { showMenu = false; onGoToAlbum() })
                }
                if (onRemove != null) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.remove)) }, onClick = { showMenu = false; onRemove() })
                }
            }
        }
    }
}
