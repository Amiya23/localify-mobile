package com.amiya.localify.ui.player

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.player.PlaybackState
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import com.amiya.localify.R

private fun formatMs(ms: Long): String {
    val s = (ms / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun NowPlayingScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    vm: PlayerViewModel = viewModel()
) {
    val song by vm.currentSong.collectAsState()
    val state by vm.playbackState.collectAsState()
    val sleepState by vm.sleepTimerState.collectAsState()
    val current = song
    var showSleepDialog by remember { mutableStateOf(false) }

    if (current == null) {
        Box(modifier = modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(48.dp))
                Text(stringResource(R.string.nothing_playing), color = LocalifyColors.TextSecondary, fontSize = 15.sp)
            }
        }
        return
    }

    val duration = state.durationMs.coerceAtLeast(1L)
    val isDragging = remember { mutableFloatStateOf(Float.NaN) }

    Column(modifier = modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary)) {
        // Header stays pinned; everything below scrolls. On short screens the
        // repeat/shuffle/favorite row used to be pushed off the bottom edge with
        // no way to reach it, which made those buttons look broken.
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = LocalifyColors.TextPrimary) }
            IconButton(onClick = onOpenQueue) { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = stringResource(R.string.queue), tint = LocalifyColors.TextPrimary) }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .sizeIn(maxWidth = 300.dp, maxHeight = 300.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LocalifyColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (current.artworkUri != null) {
                    AsyncImage(model = current.artworkUri, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)))
                } else {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(64.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(current.title, color = LocalifyColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(6.dp))
            Text(current.artist, color = LocalifyColors.TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!current.album.isNullOrBlank() && current.album != "Unknown Album") {
                Text(current.album, color = LocalifyColors.TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(24.dp))
            // Seek
            Slider(
                value = if (isDragging.floatValue.isNaN()) state.currentPositionMs.toFloat() else isDragging.floatValue,
                onValueChange = { isDragging.floatValue = it },
                onValueChangeFinished = { vm.seekTo(isDragging.floatValue.toLong()); isDragging.floatValue = Float.NaN },
                valueRange = 0f..duration.toFloat(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                colors = SliderDefaults.colors(thumbColor = LocalifyColors.PrimaryRed, activeTrackColor = LocalifyColors.PrimaryRed, inactiveTrackColor = LocalifyColors.Divider)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(state.currentPositionMs), color = LocalifyColors.TextMuted, fontSize = 12.sp)
                Text(current.formattedDuration, color = LocalifyColors.TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.previous() }) { Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.cd_previous), tint = LocalifyColors.TextPrimary, modifier = Modifier.size(40.dp)) }
                Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).background(LocalifyColors.PrimaryRed).clickable { vm.togglePlayPause() }, contentAlignment = Alignment.Center) {
                    Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.play), tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { vm.next() }) { Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.cd_next), tint = LocalifyColors.TextPrimary, modifier = Modifier.size(40.dp)) }
            }
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                // toggleable + Role.Switch: TalkBack announces "on"/"off"; a plain clickable only
                // said "Shuffle", so a blind user could not tell whether it was enabled.
                Box(
                    modifier = Modifier.requiredSize(48.dp).clip(CircleShape)
                        .toggleable(value = state.shuffleEnabled, role = Role.Switch, onValueChange = { vm.shuffle(it) }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = stringResource(R.string.shuffle), tint = if (state.shuffleEnabled) LocalifyColors.PrimaryRed else LocalifyColors.TextSecondary, modifier = Modifier.requiredSize(28.dp))
                }
                Box(modifier = Modifier.requiredSize(48.dp).clip(CircleShape).clickable { vm.toggleFavorite(current) }, contentAlignment = Alignment.Center) {
                    Icon(
                        if (current.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        // The label must describe the action, not the current state, or
                        // TalkBack says "Favorite" on a song that already is one.
                        contentDescription = stringResource(
                            if (current.isFavorite) R.string.cd_unfavorite else R.string.cd_favorite
                        ),
                        tint = if (current.isFavorite) LocalifyColors.PrimaryRed else LocalifyColors.TextSecondary,
                        modifier = Modifier.requiredSize(28.dp)
                    )
                }
                val repeatState = stringResource(
                    when (state.repeatMode) {
                        PlaybackState.REPEAT_ONE -> R.string.repeat_state_one
                        PlaybackState.REPEAT_ALL -> R.string.repeat_state_all
                        else -> R.string.repeat_state_off
                    }
                )
                Box(
                    modifier = Modifier.requiredSize(48.dp).clip(CircleShape)
                        .clickable(role = Role.Button) { vm.cycleRepeat() }
                        // Three states, so not a switch: announce the current mode explicitly.
                        .semantics { stateDescription = repeatState },
                    contentAlignment = Alignment.Center
                ) {
                    val icon = if (state.repeatMode == PlaybackState.REPEAT_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                    val tint = if (state.repeatMode != PlaybackState.REPEAT_OFF) LocalifyColors.PrimaryRed else LocalifyColors.TextSecondary
                    Icon(icon, contentDescription = stringResource(R.string.cd_repeat), tint = tint, modifier = Modifier.requiredSize(28.dp))
                }
                val sleepStateText = stringResource(if (sleepState.isActive) R.string.sleep_timer_state_on else R.string.sleep_timer_state_off)
                Box(
                    modifier = Modifier.requiredSize(48.dp).clip(CircleShape)
                        .clickable(role = Role.Button) { showSleepDialog = true }
                        .semantics { stateDescription = sleepStateText },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Bedtime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = if (sleepState.isActive) LocalifyColors.PrimaryRed else LocalifyColors.TextSecondary,
                        modifier = Modifier.requiredSize(28.dp)
                    )
                }
            }
            // Live countdown, only visible while a timer is running.
            sleepState.formattedRemaining?.let { remaining ->
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.sleep_timer_remaining, remaining),
                    color = LocalifyColors.TextMuted,
                    fontSize = 12.sp
                )
            }
            if (sleepState.isActive && sleepState.pauseAtEndOfTrack) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.sleep_timer_end_of_track),
                    color = LocalifyColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            isActive = sleepState.isActive,
            onDismiss = { showSleepDialog = false },
            onPickMinutes = { minutes -> vm.startSleepTimer(minutes); showSleepDialog = false },
            onPauseAtEndOfTrack = { vm.sleepTimerPauseAtEndOfTrack(); showSleepDialog = false },
            onCancel = { vm.cancelSleepTimer(); showSleepDialog = false }
        )
    }
}

/**
 * Duration picker for the sleep timer. Offers both a fixed countdown and the
 * "pause when this song ends" option, which is what people actually want when
 * they are already in bed and do not know how long they will stay awake.
 */
@Composable
private fun SleepTimerDialog(
    isActive: Boolean,
    onDismiss: () -> Unit,
    onPickMinutes: (Int) -> Unit,
    onPauseAtEndOfTrack: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    TextButton(onClick = { onPickMinutes(minutes) }) {
                        Text(englishPluralStringResource(R.plurals.sleep_timer_minutes, minutes, minutes))
                    }
                }
                TextButton(onClick = onPauseAtEndOfTrack) {
                    Text(stringResource(R.string.sleep_timer_end_of_track_option))
                }
            }
        },
        confirmButton = {
            if (isActive) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.sleep_timer_cancel)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}
