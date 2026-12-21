package com.amiya.localify.ui.player

import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.amiya.localify.ui.components.englishPluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amiya.localify.R
import com.amiya.localify.core.designsystem.LocalifyColors
import com.amiya.localify.player.PlayerViewModel
import com.amiya.localify.player.QueueOrdering
import com.amiya.localify.player.queueEntryKey
import com.amiya.localify.ui.components.SongRow
import kotlinx.coroutines.delay

private val RowSpacing = 4.dp
private val DragHandleWidth = 32.dp
private val AutoScrollEdge = 72.dp
private val AutoScrollStep = 10.dp

@Composable
fun QueueScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
    vm: PlayerViewModel = viewModel()
) {
    val queue by vm.queue.collectAsState()
    val currentIndex by vm.currentIndex.collectAsState()

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val spacingPx = with(density) { RowSpacing.toPx() }
    val edgePx = with(density) { AutoScrollEdge.toPx() }
    val scrollStepPx = with(density) { AutoScrollStep.toPx() }

    // Drag state. Kept here rather than in the ViewModel: it is pure UI gesture state
    // and must not survive configuration changes mid-drag.
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var scrolledDuringDrag by remember { mutableFloatStateOf(0f) }
    var itemStep by remember { mutableFloatStateOf(0f) }
    var startFingerY by remember { mutableFloatStateOf(0f) }
    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }
    var dragFirstIndex by remember { mutableIntStateOf(0) }
    var dragLastIndex by remember { mutableIntStateOf(0) }

    fun resetDrag() {
        draggingIndex = null
        dragOffset = 0f
        scrolledDuringDrag = 0f
        itemStep = 0f
        autoScrollSpeed = 0f
    }

    // Auto-scroll while the finger rests near an edge. Accumulating the consumed
    // distance keeps the drop target correct even though the rows move underneath.
    LaunchedEffect(draggingIndex, autoScrollSpeed) {
        if (draggingIndex == null) return@LaunchedEffect
        while (autoScrollSpeed != 0f) {
            scrolledDuringDrag += listState.scrollBy(autoScrollSpeed)
            delay(16)
        }
    }

    // Removing a row is one tap from the overflow menu, so it gets an Undo window.
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.undo)
    fun removeWithUndo(index: Int) {
        val removed = queue.getOrNull(index) ?: return
        vm.removeFromQueue(index)
        snackbarScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.queue_removed, removed.title),
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) vm.insertIntoQueue(index, removed)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().background(LocalifyColors.BackgroundPrimary)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(stringResource(R.string.queue), color = LocalifyColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(englishPluralStringResource(R.plurals.song_count, queue.size, queue.size), color = LocalifyColors.TextSecondary, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (queue.isNotEmpty()) {
                    // Was a dead label — now actually clears the queue.
                    Text(
                        stringResource(R.string.clear),
                        color = LocalifyColors.PrimaryRed,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(LocalifyColors.PrimaryRedSoft.copy(alpha = 0.15f))
                            .clickable { vm.clearQueue() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        if (queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(80.dp).clip(RoundedCornerShape(40.dp)).background(LocalifyColors.SurfaceElevated), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = LocalifyColors.TextMuted, modifier = Modifier.size(36.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.queue_empty), color = LocalifyColors.TextSecondary, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.queue_empty_hint), color = LocalifyColors.TextMuted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(RowSpacing)) {
                // Key by position + song id: the queue allows duplicates, so a bare
                // song id repeats and Compose throws "Key was already used".
                itemsIndexed(queue, key = { index, s -> queueEntryKey(s, index) }) { index, song ->
                    // Only rows after the current one can be dragged. Moving the playing
                    // row would swap what "current" means under the user, and rows above
                    // it are already behind the playhead. Up/down in the menu still works
                    // everywhere, which also gives screen readers an alternative.
                    val canDrag = index > currentIndex && queue.size > 1
                    val isDragging = draggingIndex == index
                    val minIndex = (currentIndex + 1).coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffset
                                    alpha = 0.92f
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (index == currentIndex) {
                            Box(modifier = Modifier.size(4.dp).clip(RoundedCornerShape(2.dp)).background(LocalifyColors.PrimaryRed))
                            Spacer(Modifier.size(8.dp))
                        } else if (canDrag) {
                            Box(
                                modifier = Modifier
                                    .size(width = DragHandleWidth, height = 48.dp)
                                    .pointerInput(index, queue.size, minIndex, spacingPx, edgePx, scrollStepPx) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                val info = listState.layoutInfo.visibleItemsInfo
                                                    .firstOrNull { it.index == index }
                                                draggingIndex = index
                                                dragOffset = 0f
                                                scrolledDuringDrag = 0f
                                                startFingerY = (info?.offset ?: 0) + (info?.size ?: 0) / 2f
                                                itemStep = ((info?.size ?: 0) + spacingPx).toFloat()
                                                dragFirstIndex = minIndex
                                                dragLastIndex = queue.lastIndex
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffset += dragAmount.y
                                                val viewport = listState.layoutInfo
                                                val fingerY = startFingerY + dragOffset
                                                autoScrollSpeed = when {
                                                    fingerY < viewport.viewportStartOffset + edgePx -> -scrollStepPx
                                                    fingerY > viewport.viewportEndOffset - edgePx -> scrollStepPx
                                                    else -> 0f
                                                }
                                            },
                                            onDragEnd = {
                                                val from = draggingIndex
                                                if (from != null && itemStep > 0f) {
                                                    val to = QueueOrdering.dragTargetIndex(
                                                        fromIndex = from,
                                                        offsetPx = dragOffset + scrolledDuringDrag,
                                                        stepPx = itemStep,
                                                        firstIndex = dragFirstIndex,
                                                        lastIndex = dragLastIndex
                                                    )
                                                    if (to != from) vm.moveQueueItem(from, to)
                                                }
                                                resetDrag()
                                            },
                                            onDragCancel = { resetDrag() }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = stringResource(R.string.cd_drag_handle),
                                    tint = if (isDragging) LocalifyColors.PrimaryRed else LocalifyColors.TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            // Keeps rows above the current track aligned with the rows
                            // that do have a handle.
                            Spacer(Modifier.width(DragHandleWidth))
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            SongRow(
                                song = song,
                                onClick = { vm.playAll(queue, index) },
                                onRemove = { removeWithUndo(index) },
                                // Queue reordering — moveQueueItem existed but had no UI caller.
                                onMoveUp = if (index > 0) {
                                    { vm.moveQueueItem(index, index - 1) }
                                } else null,
                                onMoveDown = if (index < queue.lastIndex) {
                                    { vm.moveQueueItem(index, index + 1) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}
