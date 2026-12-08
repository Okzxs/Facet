package com.facet.music.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.facet.music.R
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.glassSurfaceColor
import com.facet.music.core.ui.theme.rememberPlayerDynamicColors
import com.facet.music.data.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

internal val MiniPlayerIslandHeight = 60.dp

internal val MiniPlayerHorizontalMargin = 16.dp

internal val MiniPlayerGap = 8.dp

private const val SwipeThresholdFraction = 0.3f

private const val SwipeVelocityThreshold = 1000f

internal fun swipeTrackDirection(offsetPx: Float, widthPx: Float, velocityX: Float): Int {
    if (widthPx <= 0f) return 0
    val threshold = widthPx * SwipeThresholdFraction
    return when {
        offsetPx <= -threshold || velocityX < -SwipeVelocityThreshold -> 1
        offsetPx >= threshold || velocityX > SwipeVelocityThreshold -> -1
        else -> 0
    }
}

@Composable
internal fun FloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onExpandClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCloseClick: () -> Unit,
    currentFraction: () -> Float,
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
    showClose: Boolean = true,
    showProgress: Boolean = true,
    embedded: Boolean = false,
    onPullExpandStart: () -> Unit = {},
    onPullExpandDelta: (Float) -> Unit = {},
    onPullExpandEnd: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val family = LocalFacetStyle.current.family
    val dynamicColors = rememberPlayerDynamicColors(
        artworkUrl = if (family == ThemeFamily.CLASSIC) null else track.artworkUrl,
        defaultSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
        defaultPrimary = MaterialTheme.colorScheme.primary,
        defaultOnPrimary = MaterialTheme.colorScheme.onPrimary,
        defaultPrimaryContainer = MaterialTheme.colorScheme.primaryContainer,
        defaultOnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    val dynamicAccent = dynamicColors.primary
    val tintOverlay = if (family != ThemeFamily.CLASSIC) {
        dynamicAccent.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }
    val shape = RoundedCornerShape(if (family == ThemeFamily.CLASSIC) 14.dp else 22.dp)
    val surfaceColor = if (embedded) {
        tintOverlay
    } else {
        lerp(glassSurfaceColor(MaterialTheme.colorScheme.surfaceContainerHigh), dynamicAccent, 0.08f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val notePainter = rememberVectorPainter(Icons.Rounded.MusicNote)
    val placeholderColor = MaterialTheme.colorScheme.surfaceVariant
    val placeholderPainter = remember(placeholderColor) { ColorPainter(placeholderColor) }

    val latestFraction = rememberUpdatedState(currentFraction)
    val latestNext = rememberUpdatedState(onNext)
    val latestPrevious = rememberUpdatedState(onPrevious)
    val latestPullStart = rememberUpdatedState(onPullExpandStart)
    val latestPullDelta = rememberUpdatedState(onPullExpandDelta)
    val latestPullEnd = rememberUpdatedState(onPullExpandEnd)

    val stateText = stringResource(
        when {
            isBuffering -> R.string.mini_player_state_loading
            isPlaying -> R.string.mini_player_state_playing
            else -> R.string.mini_player_state_paused
        },
    )
    val nextLabel = stringResource(R.string.common_next_cd)
    val previousLabel = stringResource(R.string.common_previous_cd)

    val offsetState = remember { mutableFloatStateOf(0f) }
    val widthState = remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val draggableState = remember {
        DraggableState { delta ->
            val max = widthState.floatValue.coerceAtLeast(1f)
            offsetState.floatValue = (offsetState.floatValue + delta).coerceIn(-max, max)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MiniPlayerIslandHeight)
            .clip(shape)
            .background(surfaceColor)
            .onSizeChanged { widthState.floatValue = it.width.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var pullingUp = false
                    var totalDx = 0f
                    var totalDy = 0f
                    val tracker = VelocityTracker()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) {
                                if (pullingUp) change.consume()
                                break
                            }
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            if (!pullingUp) {
                                val slop = viewConfiguration.touchSlop
                                if (abs(totalDy) < slop && abs(totalDx) < slop) continue
                                if (abs(totalDx) >= abs(totalDy) || totalDy >= 0f) {
                                    return@awaitEachGesture
                                }
                                pullingUp = true
                                latestPullStart.value()
                                latestPullDelta.value(totalDy)
                            } else {
                                latestPullDelta.value(delta.y)
                            }
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                        }
                        if (pullingUp) {
                            latestPullEnd.value(tracker.calculateVelocity().y)
                        }
                    } finally {
                        if (pullingUp) pullingUp = false
                    }
                }
            }
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                onDragStarted = { settleJob?.cancel() },
                onDragStopped = { velocity ->
                    val direction = swipeTrackDirection(
                        offsetPx = offsetState.floatValue,
                        widthPx = widthState.floatValue,
                        velocityX = velocity,
                    )
                    if (direction != 0) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (direction > 0) latestNext.value() else latestPrevious.value()
                    }
                    settleJob = scope.launch {
                        settle.snapTo(offsetState.floatValue)
                        settle.animateTo(0f, Motion.spatialDefault()) {
                            offsetState.floatValue = value
                        }
                    }
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onExpandClick,
            )
            .cloudPress(interactionSource)
            .semantics {
                stateDescription = stateText
                customActions = listOf(
                    CustomAccessibilityAction(nextLabel) { latestNext.value(); true },
                    CustomAccessibilityAction(previousLabel) { latestPrevious.value(); true },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = offsetState.floatValue
                        val travel = (abs(offsetState.floatValue) / size.width.toFloat().coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                        alpha = 1f - travel * 0.28f
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .then(coverModifier),
                    shape = RoundedCornerShape(10.dp),
                    color = placeholderColor,
                ) {
                    if (!track.artworkUrl.isNullOrBlank()) {
                        val imageRequest = remember(track.artworkUrl) {
                            ImageRequest.Builder(context)
                                .data(track.artworkUrl)
                                .crossfade(180)
                                .build()
                        }
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            placeholder = placeholderPainter,
                            error = notePainter,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = notePainter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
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
            }

            Spacer(Modifier.width(4.dp))

            IconButton(
                onClick = onPlayPauseClick,
                enabled = !isBuffering,
                modifier = Modifier.size(42.dp),
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.2.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.common_pause_cd)
                        } else {
                            stringResource(R.string.common_play_cd)
                        },
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = nextLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        if (showProgress) {
            val barAccent = if (family == ThemeFamily.CLASSIC) {
                MaterialTheme.colorScheme.primary
            } else {
                dynamicAccent
            }
            MiniPlayerProgressBar(
                fraction = { latestFraction.value() },
                isPlaying = isPlaying,
                resetKey = track.id,
                accentColor = barAccent,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    fraction: () -> Float,
    isPlaying: Boolean,
    resetKey: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val latestFraction = rememberUpdatedState(fraction)
    val progress = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(resetKey, isPlaying) {
        progress.floatValue = latestFraction.value().coerceIn(0f, 1f)
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            withFrameMillis {
                progress.floatValue = latestFraction.value().coerceIn(0f, 1f)
            }
        }
    }

    Box(
        modifier = modifier
            .height(2.5.dp)
            .drawBehind {
                val f = progress.floatValue
                drawRect(trackColor)
                drawRect(accentColor, size = Size(size.width * f, size.height))
            },
    )
}
