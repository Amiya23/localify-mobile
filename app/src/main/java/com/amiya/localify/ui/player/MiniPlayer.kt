package com.amiya.localify.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.player.PlayerViewModel
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

@Composable
fun MiniPlayer(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    vm: PlayerViewModel = viewModel()
) {
    val song by vm.currentSong.collectAsState()
    val state by vm.playbackState.collectAsState()
    val current = song ?: return

    Column(modifier = modifier.fillMaxWidth().background(LocalifyColors.SurfaceElevated)) {
        // Playback failures were completely silent before: ExoPlayer reported
        // "Source error" (deleted file, revoked SAF grant, unreadable codec) and the UI
        // just stayed paused with no explanation. Surface it above the transport row.
        state.error?.let { message ->
            Text(
                text = stringResource(R.string.playback_failed, message),
                color = LocalifyColors.Error,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.dismissPlaybackError() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(64.dp).clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(LocalifyColors.PrimaryRedSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        if (current.artworkUri != null) {
                            AsyncImage(model = current.artworkUri, contentDescription = null, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)))
                        } else {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.PrimaryRed)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(current.title, color = LocalifyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(current.artist, color = LocalifyColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = { vm.togglePlayPause() }) {
                    if (state.isBuffering) {
                        // Buffering used to look identical to "paused": the button flipped to
                        // Play while the file was still loading and taps appeared ignored.
                        // A spinner makes the wait legible and stops the button from lying.
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = LocalifyColors.PrimaryRed
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.play),
                            tint = LocalifyColors.TextPrimary
                        )
                    }
                }
            }
        }
        if (state.durationMs > 0) {
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = LocalifyColors.PrimaryRed,
                trackColor = LocalifyColors.Divider,
                drawStopIndicator = {}
            )
        }
    }
}
