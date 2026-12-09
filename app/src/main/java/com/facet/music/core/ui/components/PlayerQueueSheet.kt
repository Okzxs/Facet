package com.facet.music.core.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.facet.music.R
import com.facet.music.core.player.QueueOrigin
import com.facet.music.core.player.RepeatMode
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.data.model.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerQueueSheet(
    queue: List<Track>,
    currentIndex: Int,
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    queueOrigin: QueueOrigin,
    onTrackClick: (Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onDismiss: () -> Unit,
    autoplayEnabled: Boolean = true,
    autoplayTrackIds: Set<String> = emptySet(),
    onToggleAutoplay: () -> Unit = {},
) {
    val configuration = LocalConfiguration.current
    val sheetHeight = (configuration.screenHeightDp * 0.80f).dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    LaunchedEffect(currentIndex, queue.size) {
        if (currentIndex in queue.indices) {
            listState.animateScrollToItem(0)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.queue_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pluralStringResource(R.plurals.track_count, queue.size, queue.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                when (queueOrigin) {
                                    QueueOrigin.MAIN -> R.string.queue_origin_main
                                    QueueOrigin.WAVE -> R.string.queue_origin_wave
                                    QueueOrigin.WAVE_FROM_TRACK -> R.string.queue_origin_wave_track
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            QueueModePillBar(
                isShuffle = isShuffle,
                repeatMode = repeatMode,
                autoplayEnabled = autoplayEnabled,
                showAutoplay = queueOrigin == QueueOrigin.MAIN,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeat = onToggleRepeat,
                onToggleAutoplay = onToggleAutoplay,
            )

            Spacer(Modifier.height(12.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                thickness = 0.5.dp,
            )

            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.queue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val safeIndex = currentIndex.coerceIn(0, queue.lastIndex)
                val playedItems = queue.take(safeIndex).mapIndexed { index, track -> index to track }
                val currentItem = queue.getOrNull(safeIndex)
                val upcoming = queue.drop(safeIndex + 1)
                    .mapIndexed { offset, track -> (safeIndex + 1 + offset) to track }

                val userNextItems = upcoming.filter { (_, track) -> track.id !in autoplayTrackIds }
                val autoplayItems = upcoming.filter { (_, track) -> track.id in autoplayTrackIds }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    currentItem?.let { track ->
                        item(key = "section_now") {
                            QueueSectionHeader(stringResource(R.string.queue_section_now))
                        }
                        item(key = "current_${track.id}_$safeIndex") {
                            QueueTrackItem(
                                track = track,
                                isPlaying = true,
                                showHandle = false,
                                onClick = { onTrackClick(safeIndex) },
                                onRemove = { onRemoveTrack(safeIndex) },
                            )
                        }
                    }

                    if (userNextItems.isNotEmpty()) {
                        item(key = "section_next") {
                            QueueSectionHeader(stringResource(R.string.queue_section_next))
                        }
                        items(
                            items = userNextItems,
                            key = { (index, track) -> "next_${track.id}_$index" },
                        ) { (index, track) ->
                            Box(Modifier.animateItem()) {
                                QueueTrackItem(
                                    track = track,
                                    isPlaying = false,
                                    showHandle = true,
                                    onClick = { onTrackClick(index) },
                                    onRemove = { onRemoveTrack(index) },
                                )
                            }
                        }
                    }

                    if (autoplayItems.isNotEmpty() || (queueOrigin == QueueOrigin.MAIN && autoplayEnabled)) {
                        item(key = "section_autoplay") {
                            AutoplaySectionHeader(
                                active = autoplayEnabled,
                                hasTracks = autoplayItems.isNotEmpty(),
                            )
                        }
                        items(
                            items = autoplayItems,
                            key = { (index, track) -> "autoplay_${track.id}_$index" },
                        ) { (index, track) ->
                            Box(Modifier.animateItem()) {
                                QueueTrackItem(
                                    track = track,
                                    isPlaying = false,
                                    showHandle = true,
                                    onClick = { onTrackClick(index) },
                                    onRemove = { onRemoveTrack(index) },
                                )
                            }
                        }
                    }

                    if (playedItems.isNotEmpty()) {
                        item(key = "section_played") {
                            QueueSectionHeader(stringResource(R.string.queue_section_played))
                        }
                        items(
                            items = playedItems,
                            key = { (index, track) -> "played_${track.id}_$index" },
                        ) { (index, track) ->
                            Box(Modifier.animateItem()) {
                                QueueTrackItem(
                                    track = track,
                                    isPlaying = false,
                                    showHandle = false,
                                    onClick = { onTrackClick(index) },
                                    onRemove = { onRemoveTrack(index) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueModePillBar(
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    autoplayEnabled: Boolean,
    showAutoplay: Boolean,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
) {
    val style = LocalFacetStyle.current
    val isLiquid = style.effectiveGlassLevel.usesLiquidLens
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isLiquid) {
                    Modifier.liquidGlassHighlightRim(
                        alpha = (0.72f * style.glassIntensity).coerceIn(0.45f, 1f),
                        strokeWidthDp = 1.dp,
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(percent = 50),
        color = if (isLiquid) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (isLiquid) {
            glassRimBorder(style.effectiveGlassLevel, style.glassIntensity)
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QueueModeSegment(
                icon = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.queue_shuffle_cd),
                active = isShuffle,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f),
            )
            QueueModeSegment(
                icon = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(R.string.queue_repeat_cd),
                active = repeatMode != RepeatMode.OFF,
                onClick = onToggleRepeat,
                modifier = Modifier.weight(1f),
            )
            if (showAutoplay) {
                QueueModeSegment(
                    icon = Icons.Rounded.AllInclusive,
                    contentDescription = stringResource(R.string.queue_autoplay_cd),
                    active = autoplayEnabled,
                    onClick = onToggleAutoplay,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QueueModeSegment(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "queueSegmentBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "queueSegmentFg",
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun QueueSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun AutoplaySectionHeader(
    active: Boolean,
    hasTracks: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.AllInclusive,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.queue_autoplay_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    if (hasTracks) R.string.queue_autoplay_subtitle else R.string.queue_autoplay_pending,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueTrackItem(
    track: Track,
    isPlaying: Boolean,
    showHandle: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onRemove()
                true
            } else {
                false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isDismissing = dismissState.targetValue != SwipeToDismissBoxValue.Settled
            val alignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }
            val color by animateColorAsState(
                targetValue = if (isDismissing) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    Color.Transparent
                },
                label = "dismissBackground",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = alignment,
            ) {
                if (isDismissing) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.queue_remove_cd),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
    ) {
        val containerColor = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        } else {
            Color.Transparent
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showHandle) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                }

                val context = LocalContext.current
                val notePainter = rememberVectorPainter(Icons.Rounded.MusicNote)
                val placeholderColor = MaterialTheme.colorScheme.surfaceVariant
                val placeholderPainter = remember(placeholderColor) { ColorPainter(placeholderColor) }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(track.artworkUrl)
                            .crossfade(200)
                            .build(),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        placeholder = placeholderPainter,
                        error = notePainter,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(20.dp),
                    )
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.queue_remove_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
