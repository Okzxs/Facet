package com.facet.music.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import android.text.format.DateFormat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.facet.music.R
import com.facet.music.core.download.DownloadMessages
import com.facet.music.core.download.DownloadState
import com.facet.music.core.location.LocationPermissions
import com.facet.music.core.ui.components.ExpressivePlayerSlider
import com.facet.music.data.repository.AppSettings
import com.facet.music.core.ui.components.PlayerControlIsland
import com.facet.music.core.ui.components.PlayerQueueSheet
import com.facet.music.core.ui.components.PlayerSliderState
import com.facet.music.core.ui.components.displayName
import com.facet.music.core.ui.components.AddToPlaylistSheet
import com.facet.music.core.ui.components.SleepTimerSheet
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.PillShape
import com.facet.music.core.ui.theme.bestContentColor
import com.facet.music.core.ui.theme.contrastContentColor
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import com.facet.music.core.ui.theme.PlayerDynamicColors
import com.facet.music.core.ui.theme.rememberPlayerDynamicColors
import com.facet.music.core.player.PlaybackTuning
import com.facet.music.core.player.SourceSubstitution
import com.facet.music.core.player.PlaybackVariation
import com.facet.music.data.model.LyricsResult
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.model.isMetadataOnly
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs

internal const val PLAYER_LAYOUT_VARIANT = 1

internal const val SWITCH_SHARE = 0.30f

internal const val SWITCH_VELOCITY_PX_S = 1000f

internal const val SWIPE_PREVIEW_SHARE = 0.15f

internal const val PREVIOUS_REWIND_MS = 15_000L

private data class HeroStyle(
    val widthFraction: Float,
    val alignment: Alignment,
    val topPadding: Dp,
    val offsetX: Dp,
    val overlap: Dp,
    val titleOnArtwork: Boolean,
)

private fun heroStyle(variant: Int): HeroStyle = when (variant) {
    2 -> HeroStyle(0.62f, Alignment.TopEnd, 26.dp, 16.dp, 60.dp, false)
    3 -> HeroStyle(0.94f, Alignment.TopCenter, 4.dp, 0.dp, 0.dp, true)
    else -> HeroStyle(0.88f, Alignment.TopCenter, 6.dp, 0.dp, 46.dp, false)
}

@Composable
internal fun ExpressiveHeroZone(
    variant: Int,
    trackKey: String?,
    title: String,
    artist: String,
    source: Source?,
    artworkUrl: String?,
    isLiked: Boolean,
    isDisliked: Boolean,
    canDownload: Boolean,
    downloadState: DownloadState,
    isLyricsMode: Boolean,
    lyricsData: LyricsData?,
    isLyricsLoading: Boolean,
    lyricsError: String?,
    lyricsListState: LazyListState,
    lyricsOffsetMs: Int,
    lyricsEditMode: Boolean,
    palette: PlayerDynamicColors,
    actionAccent: Color,
    actionContainer: Color,
    actionIdleContainer: Color,
    notePainter: Painter,
    placeholderPainter: Painter,
    isPlaying: Boolean,
    playbackClock: () -> Long,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    previousArtworkUrl: String?,
    nextArtworkUrl: String?,
    nextTitle: String?,
    nextArtist: String?,
    onOpenQueue: () -> Unit,
    onArtworkBoundsChanged: (Rect?) -> Unit,
    isDismissDragging: Boolean = false,
    onSeekToLine: (Long) -> Unit,
    onRetryLyrics: () -> Unit,
    onLyricsListBoundsChanged: (Rect?) -> Unit,
    onSetLineTime: ((Int) -> Unit)? = null,
    lyricScale: Float = 1f,
    lyricBold: Boolean = true,
    lyricBlurEnabled: Boolean = true,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onDownloadClick: () -> Unit,
    onArtistClick: (() -> Unit)? = null,
    onSourceClick: (() -> Unit)? = null,
    sourceSubstitution: SourceSubstitution? = null,
    coverAlpha: Float = 1f,
    layout: String = AppSettings.LAYOUT_ARTWORK,
    coverSize: String = AppSettings.COVER_LARGE,
    coverShapeOverride: Shape? = null,
    coverModifier: Modifier = Modifier,
    coverSwipeModifier: Modifier = Modifier,
    panelModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    val heroScroll = rememberScrollState()
    val artworkShape: Shape = coverShapeOverride ?: MaterialTheme.shapes.extraLarge
    val immersiveLayout = layout == AppSettings.LAYOUT_IMMERSIVE
    val compactLayout = layout == AppSettings.LAYOUT_SIDE
    val coverFraction = 0.88f
    val display = remember(trackKey, title, artist, artworkUrl) {
        TrackDisplay(trackKey, title, artist, artworkUrl)
    }
    val sensorContext = LocalContext.current
    val tiltX = remember { mutableFloatStateOf(0f) }
    val tiltY = remember { mutableFloatStateOf(0f) }
    DisposableEffect(sensorContext) {
        val manager = sensorContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                tiltX.floatValue = tiltX.floatValue * 0.86f + x * 0.14f
                tiltY.floatValue = tiltY.floatValue * 0.86f + y * 0.14f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose { manager?.unregisterListener(listener) }
    }

    val haptics = LocalHapticFeedback.current
    val heroScope = rememberCoroutineScope()
    var swipeDirection by remember(trackKey) { mutableIntStateOf(0) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val swipeVelocityTracker = remember { VelocityTracker() }
    var dragSettleJob by remember { mutableStateOf<Job?>(null) }

    Box(modifier = modifier) {
        AnimatedContent(
            targetState = isLyricsMode,
            modifier = Modifier
                .then(panelModifier)
                .then(if (isLyricsMode) Modifier.fillMaxSize() else Modifier),
            transitionSpec = {
                fadeIn(tween(durationMillis = 220)) togetherWith
                    fadeOut(tween(durationMillis = 160))
            },
            label = "playerModeContent",
        ) { lyricsMode ->
            if (lyricsMode) {
                LyricsForeground(
                    lyricsData = lyricsData,
                    isLoading = isLyricsLoading,
                    error = lyricsError,
                    listState = lyricsListState,
                    highlightColor = MaterialTheme.colorScheme.primary,
                    isPlaying = isPlaying,
                    playbackClock = playbackClock,
                    onSeekToLine = onSeekToLine,
                    onRetry = onRetryLyrics,
                    onListBoundsChanged = onLyricsListBoundsChanged,
                    offsetMs = lyricsOffsetMs,
                    editMode = lyricsEditMode,
                    onSetLineTime = onSetLineTime,
                    lyricScale = lyricScale,
                    lyricBold = lyricBold,
                    lyricBlurEnabled = lyricBlurEnabled,
                )
            } else {
                val artPlayScale by animateFloatAsState(
                    targetValue = if (isPlaying) 1f else 0.90f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                    label = "artPlayScale",
                )
                val coverCorner = coverShapeOverride ?: RoundedCornerShape(24.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AnimatedContent(
                        targetState = display,
                        transitionSpec = {
                            ((fadeIn(tween(durationMillis = 300)) +
                                slideInVertically(tween(durationMillis = 300)) { it / 16 }) togetherWith
                                (fadeOut(tween(durationMillis = 190)) +
                                    slideOutVertically(tween(durationMillis = 190)) { -it / 16 }))
                                .using(SizeTransform(clip = false))
                        },
                        contentAlignment = Alignment.Center,
                        label = "trackSwitch",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) { state ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.96f)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        alpha = coverAlpha
                                        scaleX = artPlayScale
                                        scaleY = artPlayScale
                                        rotationY = tiltX.floatValue * 2.5f
                                        rotationX = -tiltY.floatValue * 1.6f
                                        cameraDistance = 16f * density
                                    }
                                    .shadow(
                                        elevation = if (isPlaying) 28.dp else 12.dp,
                                        shape = coverCorner,
                                        clip = false,
                                        ambientColor = palette.primary.copy(alpha = 0.36f),
                                        spotColor = Color.Black.copy(alpha = 0.34f),
                                    )
                                    .clip(coverCorner)
                                    .then(coverSwipeModifier)
                                    .onGloballyPositioned {
                                        if (!isDismissDragging) {
                                            onArtworkBoundsChanged(it.boundsInRoot())
                                        }
                                    },
                            ) {
                                DisposableEffect(trackKey) {
                                    onDispose { onArtworkBoundsChanged(null) }
                                }
                                if (nextArtworkUrl != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                translationY = dragY + this.size.height
                                                alpha = if (dragY < -1f) 1f else 0f
                                            },
                                    ) {
                                        ArtworkImage(
                                            artworkUrl = nextArtworkUrl,
                                            shape = coverCorner,
                                            notePainter = notePainter,
                                            placeholderPainter = placeholderPainter,
                                        )
                                    }
                                }
                                if (previousArtworkUrl != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                translationY = dragY - this.size.height
                                                alpha = if (dragY > 1f) 1f else 0f
                                            },
                                    ) {
                                        ArtworkImage(
                                            artworkUrl = previousArtworkUrl,
                                            shape = coverCorner,
                                            notePainter = notePainter,
                                            placeholderPainter = placeholderPainter,
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { translationY = dragY }
                                        .then(if (state.key == trackKey) coverModifier else Modifier),
                                    shape = coverCorner,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    tonalElevation = 0.dp,
                                ) {
                                    ArtworkImage(
                                        artworkUrl = state.artworkUrl,
                                        shape = coverCorner,
                                        notePainter = notePainter,
                                        placeholderPainter = placeholderPainter,
                                    )
                                }
                                Crossfade(
                                    targetState = swipeDirection,
                                    modifier = Modifier.align(Alignment.Center),
                                    animationSpec = tween(140),
                                    label = "trackSwipeHud",
                                ) { direction ->
                                    if (direction != 0) {
                                        Surface(
                                            shape = MaterialTheme.shapes.large,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = if (direction < 0) {
                                                        Icons.Filled.SkipNext
                                                    } else {
                                                        Icons.Filled.SkipPrevious
                                                    },
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = stringResource(
                                                        if (direction < 0) {
                                                            R.string.player_swipe_next
                                                        } else {
                                                            R.string.player_swipe_previous
                                                        },
                                                    ),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(iterations = Int.MAX_VALUE),
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val artistClick = onArtistClick
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .then(
                                            if (artistClick != null) {
                                                Modifier.clickable { artistClick() }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                )
                                if (source != null && !source.isMetadataOnly) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = { onSourceClick?.invoke() },
                                        enabled = onSourceClick != null,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                    ) {
                                        Text(
                                            text = sourceLabel(source),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                            if (sourceSubstitution != null) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = stringResource(
                                        R.string.player_source_substituted,
                                        sourceSubstitution.actual.displayName(),
                                        sourceSubstitution.original.displayName(),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        val likeScale = remember { Animatable(1f) }
                        LaunchedEffect(isLiked) {
                            if (isLiked) {
                                likeScale.snapTo(0.75f)
                                likeScale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
                            }
                        }
                        IconButton(
                            onClick = onToggleLike,
                            modifier = Modifier
                                .size(44.dp)
                                .graphicsLayer {
                                    scaleX = likeScale.value
                                    scaleY = likeScale.value
                                },
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = stringResource(R.string.player_like_cd),
                                tint = if (isLiked) actionAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(25.dp),
                            )
                        }

                        if (canDownload) {
                            IconButton(
                                onClick = onDownloadClick,
                                modifier = Modifier.size(40.dp),
                            ) {
                                when (downloadState) {
                                    is DownloadState.InProgress -> CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = actionAccent,
                                    )
                                    is DownloadState.Downloaded -> Icon(
                                        imageVector = Icons.Rounded.DownloadDone,
                                        contentDescription = stringResource(R.string.player_download_cd),
                                        tint = actionAccent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.player_download_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleDislike,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ThumbDown,
                                contentDescription = stringResource(R.string.player_dislike_cd),
                                tint = if (isDisliked) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun CoverForeground(
    style: HeroStyle,
    heroScroll: ScrollState,
    title: String,
    artist: String,
    isLiked: Boolean,
    isDisliked: Boolean,
    canDownload: Boolean,
    downloadState: DownloadState,
    primaryColor: Color,
    primaryContainerColor: Color,
    surfaceColor: Color,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .verticalScroll(heroScroll)
            .padding(horizontal = 24.dp),
        horizontalAlignment = if (style.alignment == Alignment.TopEnd) Alignment.End else Alignment.Start,
    ) {
        Spacer(Modifier.height(style.topPadding))

        Spacer(
            modifier = Modifier
                .fillMaxWidth(style.widthFraction)
                .aspectRatio(1f),
        )

        if (style.titleOnArtwork) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                if (canDownload) {
                    DownloadSquircle(
                        state = downloadState,
                        primaryColor = primaryColor,
                        primaryContainerColor = primaryContainerColor,
                        onClick = onDownloadClick,
                    )
                } else {
                    Spacer(Modifier.size(46.dp))
                }
                Spacer(Modifier.width(8.dp))
                LikeSquircle(
                    isLiked = isLiked,
                    primaryColor = primaryColor,
                    primaryContainerColor = primaryContainerColor,
                    onToggleLike = onToggleLike,
                )
                Spacer(Modifier.width(8.dp))
                DislikeSquircle(
                    isDisliked = isDisliked,
                    onToggleDislike = onToggleDislike,
                )
            }
            Spacer(Modifier.height(16.dp))
        } else {
            TrackGlassCard(
                title = title,
                artist = artist,
                isLiked = isLiked,
                isDisliked = isDisliked,
                canDownload = canDownload,
                downloadState = downloadState,
                primaryColor = primaryColor,
                primaryContainerColor = primaryContainerColor,
                surfaceColor = surfaceColor,
                onToggleLike = onToggleLike,
                onToggleDislike = onToggleDislike,
                onDownloadClick = onDownloadClick,
                modifier = Modifier.offset(y = -style.overlap),
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TrackGlassCard(
    title: String,
    artist: String,
    isLiked: Boolean,
    isDisliked: Boolean,
    canDownload: Boolean,
    downloadState: DownloadState,
    primaryColor: Color,
    primaryContainerColor: Color,
    surfaceColor: Color,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
    ) {
        Column(modifier = Modifier.padding(26.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(primaryColor, primaryColor.copy(alpha = 0f)),
                            ),
                        ),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                if (canDownload) {
                    DownloadSquircle(
                        state = downloadState,
                        primaryColor = primaryColor,
                        primaryContainerColor = primaryContainerColor,
                        onClick = onDownloadClick,
                    )
                } else {
                    Spacer(Modifier.size(46.dp))
                }
                Spacer(Modifier.width(8.dp))
                LikeSquircle(
                    isLiked = isLiked,
                    primaryColor = primaryColor,
                    primaryContainerColor = primaryContainerColor,
                    onToggleLike = onToggleLike,
                )
                Spacer(Modifier.width(8.dp))
                DislikeSquircle(
                    isDisliked = isDisliked,
                    onToggleDislike = onToggleDislike,
                )
            }
        }
    }
}

@Composable
internal fun ArtworkImage(
    artworkUrl: String?,
    shape: Shape,
    notePainter: Painter,
    placeholderPainter: Painter,
) {
    val context = LocalContext.current
    if (!artworkUrl.isNullOrBlank()) {
        var useOriginal by remember(artworkUrl) { mutableStateOf(false) }
        val targetUrl = if (useOriginal) {
            artworkUrl
        } else {
            com.facet.music.core.ui.artwork.ArtworkUrl.highRes(artworkUrl) ?: artworkUrl
        }
        val imageRequest = remember(targetUrl) {
            ImageRequest.Builder(context)
                .data(targetUrl)
                .size(1024, 1024)
                .crossfade(240)
                .build()
        }
        AsyncImage(
            model = imageRequest,
            contentDescription = stringResource(R.string.player_cover_cd),
            contentScale = ContentScale.Crop,
            placeholder = placeholderPainter,
            error = notePainter,
            onError = { useOriginal = true },
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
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
                modifier = Modifier.size(48.dp),
            )
        }
    }
}

private fun sourceLabel(source: Source): String = when (source) {
    Source.SOUNDCLOUD -> "SoundCloud"
    Source.YOUTUBE -> "YouTube"
    Source.SPOTIFY -> "Spotify"
    Source.LOCAL -> "Local"
    else -> source.name
}
