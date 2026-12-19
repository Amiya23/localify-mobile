package com.amiya.localify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.player.QueueNotice

/**
 * Short confirmation for a queue action, shown over whatever screen is visible.
 *
 * Anchored at the top on purpose: the bottom of the screen already carries the
 * mini-player, the tab bar, and Library's undo snackbar, and "Added to queue" must not
 * fight any of them for the same strip.
 */
@Composable
fun QueueNoticePill(
    notice: QueueNotice?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notice != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        // Keep showing the last notice while the exit animation runs: `notice` is already
        // null by then, so reading it directly would blank the pill mid-slide.
        var lastNotice by remember { mutableStateOf(notice) }
        LaunchedEffect(notice) { if (notice != null) lastNotice = notice }
        val shown = notice ?: lastNotice ?: return@AnimatedVisibility
        val message = when (shown.kind) {
            QueueNotice.Kind.PLAYING_NEXT -> stringResource(R.string.queue_notice_playing_next, shown.songTitle)
            QueueNotice.Kind.ADDED_TO_QUEUE -> stringResource(R.string.queue_notice_added, shown.songTitle)
            QueueNotice.Kind.PLAYING_NOW -> stringResource(R.string.queue_notice_playing_now, shown.songTitle)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LocalifyColors.SurfaceElevated)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                // TalkBack announces it without stealing focus from the list.
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                color = LocalifyColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
