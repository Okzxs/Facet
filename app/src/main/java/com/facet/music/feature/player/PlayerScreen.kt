package com.facet.music.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import android.content.Intent
import android.util.Log
import android.text.format.DateFormat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.facet.music.R
import com.facet.music.core.ui.components.DockAwareSnackbarHost
import com.facet.music.core.download.DownloadMessages
import com.facet.music.core.download.DownloadState
import com.facet.music.core.location.LocationPermissions
import com.facet.music.core.ui.components.ExpressivePlayerSlider
import com.facet.music.core.ui.components.PlayerControlIsland
import com.facet.music.core.ui.components.PlayerQueueSheet
import com.facet.music.core.ui.components.PlayerSliderState
import com.facet.music.core.ui.components.AddToPlaylistSheet
import com.facet.music.core.ui.components.SleepTimerSheet
import com.facet.music.core.ui.components.TrackSourcesSheet
import com.facet.music.feature.player.EqualizerSheet
import com.facet.music.feature.player.LyricsProviderSheet
import com.facet.music.core.ui.theme.GlassLevel
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.glassSurfaceColor
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.core.ui.theme.PillShape
import com.facet.music.core.ui.theme.bestContentColor
import com.facet.music.core.ui.theme.contrastContentColor
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import com.facet.music.core.ui.theme.PlayerDynamicColors
import com.facet.music.core.ui.theme.rememberPlayerDynamicColors
import com.facet.music.core.player.PlaybackTuning
import com.facet.music.core.player.PlaybackVariation
import com.facet.music.data.model.LyricsResult
import com.facet.music.data.model.Source
import com.facet.music.data.repository.AppSettings
import com.facet.music.data.model.Track
import com.facet.music.data.model.isMetadataOnly
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    onFindOnYouTube: (Track) -> Unit,
    onArtistClick: (Track) -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
    coverModifier: Modifier = Modifier,
    foregroundModifier: Modifier = Modifier,
    isClosing: Boolean = false,
    swipeState: PlayerSwipeState,
    onCoverBoundsChanged: (Rect?) -> Unit = {},
    swipeEnabled: Boolean = true,
    sheetMode: Boolean = false,
    sheetExpandProgress: () -> Float = { 1f },
    onDragDownAllowedChange: (Boolean) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val isLiked by viewModel.isLiked.collectAsState()
    val isDisliked by viewModel.isDisliked.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val sleepTimer by viewModel.sleepTimer.collectAsState()

    var isLyricsMode by remember { mutableStateOf(false) }
    var lyricsControlsVisible by remember { mutableStateOf(true) }
    val coverMorph = remember { Animatable(0f) }
    var headerArtBounds by remember { mutableStateOf<Rect?>(null) }
    var heroArtBounds by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    val showControlsLabel = stringResource(R.string.player_lyrics_show_controls)

    LaunchedEffect(isLyricsMode) {
        if (isLyricsMode) {
            lyricsControlsVisible = true
            withFrameNanos { }
            val from = heroArtBounds
            val to = headerArtBounds
            if (from != null && to != null) {
                coverMorph.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
            } else {
                coverMorph.snapTo(1f)
            }
            delay(700L)
            if (isLyricsMode) lyricsControlsVisible = false
        } else {
            lyricsControlsVisible = true
            withFrameNanos { }
            val from = headerArtBounds
            val to = heroArtBounds
            if (from != null && to != null) {
                coverMorph.snapTo(1f)
                coverMorph.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
            } else {
                coverMorph.snapTo(0f)
            }
        }
    }
    BackHandler(enabled = isLyricsMode) { isLyricsMode = false }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showTuning by remember { mutableStateOf(false) }
    var showVariations by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showLyricsProvider by remember { mutableStateOf(false) }
    var showLyricsOffset by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val context = LocalContext.current
    var pendingLike by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (pendingLike) {
            pendingLike = false
            viewModel.toggleLike()
        }
    }

    fun toggleLikeWithPermission() {
        if (!isLiked && !LocationPermissions.hasPermission(context)) {
            pendingLike = true
            locationPermissionLauncher.launch(LocationPermissions.permissions)
        } else {
            viewModel.toggleLike()
        }
    }

    val track = playerState.currentTrack ?: uiState.track
    val canDownload = track != null && track.source != Source.LOCAL
    val sleepTimerEndsAtText = sleepTimer?.let { timer ->
        DateFormat.getTimeFormat(context).format(Date(timer.endsAtMillis))
    }

    val snackbarScope = rememberCoroutineScope()
    val downloadFailedMessage = stringResource(R.string.player_download_failed)
    val findOnYouTubeLabel = stringResource(R.string.player_find_on_youtube)
    LaunchedEffect(downloadState, track?.id) {
        val error = downloadState as? DownloadState.Error
        if (error?.cause != DownloadState.Cause.FAILED || track == null) return@LaunchedEffect

        val isSoundCloud = track.source == Source.SOUNDCLOUD
        val workerMessage = DownloadMessages.friendly(error.message)
        snackbarScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = workerMessage ?: if (isSoundCloud) {
                    DownloadMessages.SOURCE_NOT_FOUND
                } else {
                    downloadFailedMessage
                },
                actionLabel = if (isSoundCloud) findOnYouTubeLabel else null,
                duration = if (isSoundCloud) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (isSoundCloud && result == SnackbarResult.ActionPerformed) {
                onFindOnYouTube(track)
            }
        }
    }

    LaunchedEffect(uiState.downloadError) {
        val message = uiState.downloadError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short,
        )
        viewModel.consumeDownloadError()
    }

    LaunchedEffect(track?.id) {
        if (track != null && uiState.lyricsData == null && !uiState.isLyricsLoading) {
            viewModel.loadLyricsIfNeeded(track)
        }
    }

    val defaultSurface = MaterialTheme.colorScheme.surface
    val defaultPrimary = MaterialTheme.colorScheme.primary
    val defaultOnPrimary = MaterialTheme.colorScheme.onPrimary
    val defaultPrimaryContainer = MaterialTheme.colorScheme.primaryContainer
    val defaultOnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    val rawPlayerColors = rememberPlayerDynamicColors(
        artworkUrl = if (appSettings.dynamicCoverColors) track?.artworkUrl else null,
        defaultSurface = defaultSurface,
        defaultPrimary = defaultPrimary,
        defaultOnPrimary = defaultOnPrimary,
        defaultPrimaryContainer = defaultPrimaryContainer,
        defaultOnPrimaryContainer = defaultOnPrimaryContainer,
    )

    val customAccent = appSettings.customAccentColor?.let { Color(it) }
    val playerColors = remember(rawPlayerColors, customAccent) {
        if (customAccent == null) {
            rawPlayerColors
        } else {
            blendPaletteWithAccent(rawPlayerColors, customAccent)
        }
    }

    val dynamicColorsEnabled = appSettings.dynamicCoverColors
    val targetAccent = if (dynamicColorsEnabled) playerColors.primary else defaultPrimary
    val coverAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 420),
        label = "coverAccent",
    )
    val onCoverAccent = contrastContentColor(coverAccent)
    val themeBackground = MaterialTheme.colorScheme.background

    val playbackClock = rememberPlaybackClock(
        positionMs = { viewModel.currentPositionMs() },
        isPlaying = playerState.isPlaying,
        playbackSpeed = playerState.playbackSpeed * playerState.variation.speed,
    )

    val heroActionContainer by animateColorAsState(
        targetValue = if (dynamicColorsEnabled) playerColors.primaryContainer else defaultPrimaryContainer,
        animationSpec = tween(durationMillis = 420),
        label = "heroActionContainer",
    )
    val heroActionIdleContainer by animateColorAsState(
        targetValue = if (dynamicColorsEnabled) {
            coverAccent.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(durationMillis = 420),
        label = "heroActionIdleContainer",
    )

    val gradientBackdrop = dynamicColorsEnabled &&
        appSettings.playerBackdrop == AppSettings.BACKDROP_COVER
    val isClassicFamily = LocalFacetStyle.current.family == com.facet.music.core.ui.theme.ThemeFamily.CLASSIC
    val backgroundBrush = remember(gradientBackdrop, isClassicFamily, coverAccent, playerColors.primaryContainer, themeBackground) {
        if (isClassicFamily && !gradientBackdrop) {
            Brush.verticalGradient(
                0f to themeBackground,
                1f to themeBackground,
            )
        } else {
            val dark = themeBackground.luminance() < 0.4f
            val baseDeep = if (dark) {
                lerpColor(Color(0xFF0A0B0F), coverAccent, if (gradientBackdrop) 0.14f else 0.04f)
            } else {
                lerpColor(themeBackground, coverAccent, if (gradientBackdrop) 0.08f else 0.02f)
            }
            val topTint = coverAccent.copy(alpha = if (gradientBackdrop) (if (dark) 0.52f else 0.30f) else 0.12f)
                .compositeOver(baseDeep)
            val midTint = playerColors.primaryContainer.copy(alpha = if (gradientBackdrop) (if (dark) 0.36f else 0.22f) else 0.06f)
                .compositeOver(baseDeep)
            Brush.verticalGradient(
                0.0f to topTint,
                0.42f to midTint,
                0.78f to lerpColor(midTint, baseDeep, 0.55f),
                1.0f to baseDeep,
            )
        }
    }

    val lyricsBackdrop by animateFloatAsState(
        targetValue = if (isLyricsMode) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "lyricsBackdrop",
    )

    val surfaceColor = glassSurfaceColor(playerColors.surfaceContainerHigh)
    val notePainter = rememberVectorPainter(Icons.Rounded.MusicNote)
    val placeholderPainter = remember(surfaceColor) { ColorPainter(surfaceColor) }

    LaunchedEffect(Unit) {
        swipeState.reset()
    }

    val controlIslandBounds = remember { BoundsHolder() }
    val artworkBounds = remember { BoundsHolder() }
    val lyricsListBounds = remember { BoundsHolder() }
    val lyricsListState = rememberLazyListState()

    val coverSwipeModifier = Modifier.graphicsLayer {
        val progress = if (swipeState.isDismissed) 0f else swipeState.progress
        if (progress > 0f) {
            val scale = 1f - 0.75f * progress
            scaleX = scale
            scaleY = scale
            translationX = -swipeState.screenWidthPx * 0.35f * progress
            translationY = swipeState.screenHeightPx * 0.4f * progress
            clip = false
        }
    }

    fun settlePlayer(velocity: Float = 0f) {
        swipeState.settle(velocity)
    }

    fun dismissPlayer() {
        if (swipeState.isDismissed) return
        swipeState.dismiss()
        onBack()
    }

    fun finishPlayerDrag(velocityY: Float = 0f) {
        val height = swipeState.screenHeightPx
        val threshold = dismissThresholdPx(height, density, appSettings.dismissSensitivity)
        val fastDown = kotlin.math.abs(velocityY) >
            closeVelocityPxS(appSettings.dismissSensitivity)
        if (height > 0f && (swipeState.offsetPx > threshold || fastDown)) {
            dismissPlayer()
        } else {
            settlePlayer(velocityY)
        }
    }

    val dragDownAllowed by remember(isLyricsMode, showQueueSheet) {
        derivedStateOf {
            !showQueueSheet && (!isLyricsMode || !lyricsListState.canScrollBackward)
        }
    }
    LaunchedEffect(dragDownAllowed) {
        onDragDownAllowedChange(dragDownAllowed)
    }

    val swipeToDismissModifier = if (!swipeEnabled || showQueueSheet || swipeState.isDismissed) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val island = controlIslandBounds.value
                if (island != null && island.contains(down.position)) {
                    return@awaitEachGesture
                }
                var dragStarted = false
                var totalDy = 0f
                val velocityTracker = VelocityTracker()

                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            if (dragStarted) change.consume()
                            break
                        }
                        if (!change.pressed) break

                        val dy = change.positionChange().y
                        totalDy += dy
                        if (dragStarted) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                        }

                        if (!dragStarted) {
                            if (abs(totalDy) < viewConfiguration.touchSlop) continue
                            val inLyricsList =
                                lyricsListBounds.value?.contains(down.position) == true
                            val lyricsAtTop = !lyricsListState.canScrollBackward
                            if (totalDy <= 0f || (isLyricsMode && inLyricsList && !lyricsAtTop)) {
                                return@awaitEachGesture
                            }
                            dragStarted = true
                            swipeState.beginDrag()
                            swipeState.dragTo(totalDy)
                        } else {
                            swipeState.dragTo(swipeState.offsetPx + dy)
                        }
                        change.consume()
                    }

                    if (dragStarted) {
                        finishPlayerDrag(velocityTracker.calculateVelocity().y)
                    }
                } finally {
                    if (dragStarted && !swipeState.isDismissed) settlePlayer()
                }
            }
        }
    }

    val panelModifier = foregroundModifier.then(
        Modifier.graphicsLayer {
            if (isClosing) {
                translationY = swipeState.offsetPx
                alpha = 1f - swipeState.progress
            }
        },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                swipeState.onSizeChanged(it.width, it.height)
            }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                translationY = swipeState.offsetPx
                val progress = swipeState.progress
                alpha = 1f - progress
                val scale = 1f - 0.06f * progress
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .background(backgroundBrush)
            .then(swipeToDismissModifier),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            snackbarHost = { DockAwareSnackbarHost(snackbarHostState) },
            topBar = {
                val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
                val dynamicTop = if (sheetMode) {
                    statusTop * ((sheetExpandProgress() - 0.72f) / 0.28f).coerceIn(0f, 1f)
                } else {
                    0.dp
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = dynamicTop),
                ) {
                    if (sheetMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 38.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)),
                            )
                        }
                    }
                    TopAppBar(
                        windowInsets = if (sheetMode) {
                            WindowInsets(0, 0, 0, 0)
                        } else {
                            TopAppBarDefaults.windowInsets
                        },
                        navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.common_back),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    },
                    title = {
                        AnimatedContent(
                            targetState = isLyricsMode,
                            transitionSpec = {
                                fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                            },
                            label = "playerTopBarTitle",
                        ) { lyricsMode ->
                            if (lyricsMode) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .graphicsLayer {
                                                alpha = ((coverMorph.value - 0.98f) / 0.02f)
                                                    .coerceIn(0f, 1f)
                                            }
                                            .clip(RoundedCornerShape(10.dp))
                                            .onGloballyPositioned {
                                                headerArtBounds = it.boundsInRoot()
                                            },
                                    ) {
                                        AsyncImage(
                                            model = track?.artworkUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = track?.title ?: "—",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = track?.artist ?: "—",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.player_now_playing),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (isLyricsMode) {
                            IconButton(onClick = { toggleLikeWithPermission() }) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = stringResource(R.string.player_like_cd),
                                    tint = if (isLiked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.player_menu_cd),
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                if (isLyricsMode) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.player_dislike_cd)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.ThumbDown,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.toggleDislike()
                                        },
                                    )
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playlist_add_title)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                            contentDescription = null,
                                        )
                                    },
                                    enabled = track != null,
                                    onClick = {
                                        showMenu = false
                                        showAddToPlaylist = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_radio_start)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Radio,
                                            contentDescription = null,
                                        )
                                    },
                                    enabled = track != null && !uiState.isRadioLoading,
                                    onClick = {
                                        showMenu = false
                                        track?.let { viewModel.startWaveFromTrack(it) }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_block_artist)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonOff,
                                            contentDescription = null,
                                        )
                                    },
                                    enabled = track != null,
                                    onClick = {
                                        showMenu = false
                                        viewModel.blockCurrentArtist()
                                    },
                                )
                                HorizontalDivider()
                                MenuLabel(stringResource(R.string.player_menu_sound))
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_tuning)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                        )
                                    },
                                    trailingIcon = {
                                        Text(
                                            text = "${playerState.tuningHz} Hz",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showTuning = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_variations)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = null,
                                        )
                                    },
                                    trailingIcon = {
                                        Text(
                                            text = stringResource(
                                                variationLabelRes(playerState.variation),
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showVariations = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_equalizer)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        showEqualizer = true
                                    },
                                )
                                MenuLabel(stringResource(R.string.player_menu_text))
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = when {
                                                uiState.isLyricsTranslationLoading -> stringResource(R.string.player_lyrics_translating)
                                                uiState.isLyricsTranslated -> stringResource(R.string.player_lyrics_original)
                                                else -> stringResource(R.string.player_lyrics_translate)
                                            },
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Translate,
                                            contentDescription = null,
                                        )
                                    },
                                    enabled = uiState.lyricsData != null && !uiState.isLyricsTranslationLoading,
                                    onClick = {
                                        showMenu = false
                                        viewModel.toggleLyricsTranslation()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_lyrics_auto_timing)) },
                                    enabled = uiState.lyricsData?.isSynced == false,
                                    onClick = {
                                        showMenu = false
                                        viewModel.autoTimeLyrics()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (uiState.lyricsEditMode) {
                                                    R.string.player_lyrics_edit_timing_on
                                                } else {
                                                    R.string.player_lyrics_edit_timing
                                                },
                                            ),
                                        )
                                    },
                                    enabled = uiState.lyricsData != null,
                                    onClick = {
                                        showMenu = false
                                        viewModel.toggleLyricsEditMode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_lyrics_offset)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Translate, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        Text(
                                            text = "${uiState.lyricsOffsetMs} ms",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    enabled = uiState.lyricsData != null,
                                    onClick = {
                                        showMenu = false
                                        showLyricsOffset = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.player_lyrics_source,
                                                uiState.lyricsProviderMode
                                                    ?: uiState.lyricsProvider
                                                    ?: stringResource(R.string.player_lyrics_source_auto),
                                            ),
                                        )
                                    },
                                    enabled = uiState.lyricsData != null,
                                    onClick = {
                                        showMenu = false
                                        showLyricsProvider = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_lyrics_share)) },
                                    enabled = uiState.lyricsData != null,
                                    onClick = {
                                        showMenu = false
                                        val text = uiState.lyricsData?.lines?.joinToString("\n").orEmpty()
                                        if (text.isNotBlank()) {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            context.startActivity(Intent.createChooser(intent, null))
                                        }
                                    },
                                )
                                HorizontalDivider()
                                MenuLabel(stringResource(R.string.player_menu_session))
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = sleepTimerEndsAtText?.let { time ->
                                                stringResource(R.string.player_sleep_timer_active, time)
                                            } ?: stringResource(R.string.player_sleep_timer),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Bedtime,
                                            contentDescription = null,
                                        )
                                    },
                                    enabled = track != null,
                                    onClick = {
                                        showMenu = false
                                        showSleepTimer = true
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                )
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                    ExpressiveHeroZone(
                        variant = PLAYER_LAYOUT_VARIANT,
                        layout = appSettings.playerLayout,
                        coverSize = appSettings.coverSize,
                        coverShapeOverride = when (appSettings.coverShape) {
                            AppSettings.COVER_CIRCLE -> CircleShape
                            AppSettings.COVER_SQUARE -> RoundedCornerShape(4.dp)
                            else -> null
                        },
                        title = track?.title ?: stringResource(R.string.player_no_track),
                        artist = track?.artist ?: "—",
                        source = track?.source,
                        artworkUrl = track?.artworkUrl,
                        isLiked = isLiked,
                        isDisliked = isDisliked,
                        canDownload = canDownload,
                        downloadState = downloadState,
                        isLyricsMode = isLyricsMode,
                        trackKey = track?.id,
                        lyricsData = uiState.lyricsData,
                        isLyricsLoading = uiState.isLyricsLoading,
                        lyricsError = uiState.lyricsError?.let { stringResource(it.messageRes) },
                        lyricsListState = lyricsListState,
                        lyricsOffsetMs = uiState.lyricsOffsetMs,
                        lyricsEditMode = uiState.lyricsEditMode,
                        lyricScale = appSettings.lyricScale,
                        lyricBold = appSettings.lyricBold,
                        lyricBlurEnabled = appSettings.lyricBlur,
                        palette = playerColors,
                        actionAccent = coverAccent,
                        actionContainer = heroActionContainer,
                        actionIdleContainer = heroActionIdleContainer,
                        notePainter = notePainter,
                        placeholderPainter = placeholderPainter,
                        isPlaying = playerState.isPlaying,
                        playbackClock = playbackClock,
                        onNext = { viewModel.playNext() },
                        onPrevious = {
                            if (viewModel.currentPositionMs() > PREVIOUS_REWIND_MS) {
                                viewModel.seekToMs(0)
                            } else {
                                viewModel.playPrevious(force = true)
                            }
                        },
                        previousArtworkUrl = playerState.queue.getOrNull(playerState.currentIndex - 1)?.artworkUrl,
                        nextArtworkUrl = playerState.queue.getOrNull(playerState.currentIndex + 1)?.artworkUrl,
                        nextTitle = playerState.queue.getOrNull(playerState.currentIndex + 1)?.title,
                        nextArtist = playerState.queue.getOrNull(playerState.currentIndex + 1)?.artist,
                        onOpenQueue = { showQueueSheet = true },
                        onArtworkBoundsChanged = {
                            artworkBounds.value = it
                            if (it != null) {
                                heroArtBounds = it
                                onCoverBoundsChanged(it)
                            }
                        },
                        isDismissDragging = swipeState.isDragging,
                        onSeekToLine = { timeMs -> viewModel.seekToMs(timeMs) },
                        onRetryLyrics = { viewModel.loadLyricsIfNeeded(track) },
                        onLyricsListBoundsChanged = { lyricsListBounds.value = it },
                        onSetLineTime = viewModel::setLineTime,
                        onToggleLike = { toggleLikeWithPermission() },
                        onToggleDislike = { viewModel.toggleDislike() },
                        onDownloadClick = { viewModel.toggleDownload() },
                        onArtistClick = track?.let { current -> { onArtistClick(current) } },
                        onSourceClick = { viewModel.openSources() },
                        sourceSubstitution = playerState.sourceSubstitution,
                        coverAlpha = if (isLyricsMode) {
                            0f
                        } else {
                            ((0.02f - coverMorph.value) / 0.02f).coerceIn(0f, 1f)
                        },
                        coverModifier = if (swipeState.isDragging) Modifier else coverModifier,
                        coverSwipeModifier = coverSwipeModifier,
                        panelModifier = panelModifier,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )

                    val isPlayerReady = playerState.playbackState == androidx.media3.common.Player.STATE_READY
                    val error = if (isPlayerReady) null else (uiState.error ?: playerState.error)

                    if (error != null && !isLyricsMode) {
                        Text(
                            text = stringResource(error.messageRes),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = !isLyricsMode || lyricsControlsVisible,
                        enter = fadeIn(tween(220)) +
                            slideInVertically(tween(260)) { it / 3 },
                        exit = fadeOut(tween(160)) +
                            slideOutVertically(tween(200)) { it / 3 },
                    ) {
                    CloudPlayerPanel(
                        isPlaying = playerState.isPlaying,
                        isBuffering = isBuffering,
                        playbackSpeed = playerState.playbackSpeed,
                        containerColor = if (dynamicColorsEnabled) {
                            lerpColor(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                coverAccent,
                                0.10f,
                            )
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        accentColor = coverAccent,
                        onAccentColor = onCoverAccent,
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrev = { viewModel.playPrevious(force = false) },
                        onNext = { viewModel.playNext() },
                        onSpeedClick = { viewModel.cyclePlaybackSpeed() },
                        onQueueClick = { showQueueSheet = true },
                        isLyricsMode = isLyricsMode,
                        onLyricsClick = {
                            val nextMode = !isLyricsMode
                            isLyricsMode = nextMode
                            if (nextMode) {
                                viewModel.loadLyricsIfNeeded(track)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(panelModifier)
                            .padding(horizontal = 20.dp)
                            .onGloballyPositioned { controlIslandBounds.value = it.boundsInRoot() }
                            .padding(top = 8.dp),
                    ) {
                        PlayerProgressSection(
                            isPlaying = playerState.isPlaying,
                            playbackClock = playbackClock,
                            positionMs = { viewModel.currentPositionMs() },
                            trackId = track?.id,
                            durationMs = track?.durationMs ?: 0L,
                            primaryColor = coverAccent,
                            isBuffering = isBuffering,
                            isResolving = uiState.isResolving,
                            bufferedFraction = { viewModel.bufferedFraction() },
                            progressStyle = appSettings.progressStyle,
                            onSeek = { fraction -> viewModel.seekTo(fraction) },
                        )
                    }
                    }
                }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    if (isLyricsMode && !lyricsControlsVisible) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp)
                .size(width = 24.dp, height = 112.dp)
                .clip(RoundedCornerShape(50))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { lyricsControlsVisible = true }
                .semantics { contentDescription = showControlsLabel },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight(0.55f)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)),
            )
        }
    }

    val morphHero = heroArtBounds
    val morphHeader = headerArtBounds
    val morphValue = coverMorph.value
    if (morphHero != null && morphHeader != null && morphValue > 0.001f && morphValue < 0.999f) {
        val left = lerp(morphHero.left, morphHeader.left, morphValue)
        val top = lerp(morphHero.top, morphHeader.top, morphValue)
        val right = lerp(morphHero.right, morphHeader.right, morphValue)
        val bottom = lerp(morphHero.bottom, morphHeader.bottom, morphValue)
        Box(
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(
                    width = with(density) { (right - left).toDp() },
                    height = with(density) { (bottom - top).toDp() },
                )
                .clip(RoundedCornerShape(lerp(28f, 12f, morphValue).dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = track?.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    }
    if (showLyricsOffset) {
        LyricsOffsetDialog(
            offsetMs = uiState.lyricsOffsetMs,
            onOffsetChange = viewModel::setLyricsOffsetMs,
            onDismiss = { showLyricsOffset = false },
        )
    }

    if (showTuning) {
        TuningDialog(
            selectedHz = playerState.tuningHz,
            onSelect = { hz ->
                viewModel.setTuning(hz)
                showTuning = false
            },
            onDismiss = { showTuning = false },
        )
    }

    if (showLyricsProvider) {
        LyricsProviderSheet(
            current = uiState.lyricsProviderMode,
            onSelect = viewModel::setLyricsProvider,
            onDismiss = { showLyricsProvider = false },
        )
    }

    if (showEqualizer) {
        EqualizerSheet(
            enabled = appSettings.equalizerEnabled,
            preset = appSettings.equalizerPreset,
            customBands = appSettings.equalizerCustomBands,
            skipSilence = appSettings.skipSilenceEnabled,
            onEnabledChange = viewModel::setEqualizerEnabled,
            onPresetSelect = viewModel::setEqualizerPreset,
            onCustomBandsChange = viewModel::setEqualizerCustomBands,
            onSkipSilenceChange = viewModel::setSkipSilence,
            onDismiss = { showEqualizer = false },
        )
    }

    if (showVariations) {
        VariationsSheet(
            selected = playerState.variation,
            onSelect = { variation ->
                viewModel.setVariation(variation)
                showVariations = false
            },
            onDismiss = { showVariations = false },
        )
    }

    if (uiState.showSources) {
        TrackSourcesSheet(
            canonical = uiState.sourcesTrack,
            currentTrackId = track?.id,
            isLoading = uiState.isSourcesLoading,
            onPlay = viewModel::switchVariant,
            onDismiss = viewModel::closeSources,
        )
    }

    if (showQueueSheet) {
        PlayerQueueSheet(
            queue = playerState.queue,
            currentIndex = playerState.currentIndex,
            isShuffle = playerState.isShuffle,
            repeatMode = playerState.repeatMode,
            autoplayEnabled = playerState.autoplayEnabled,
            autoplayTrackIds = playerState.autoplayTrackIds,
            queueOrigin = playerState.queueOrigin,
            onTrackClick = { index -> viewModel.playQueueTrack(index) },
            onRemoveTrack = { index -> viewModel.removeQueueTrack(index) },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onToggleRepeat = { viewModel.toggleRepeat() },
            onToggleAutoplay = { viewModel.toggleAutoplay() },
            onDismiss = { showQueueSheet = false },
        )
    }

    val playlistTrack = track
    if (showAddToPlaylist && playlistTrack != null) {
        AddToPlaylistSheet(
            track = playlistTrack,
            onDismiss = { showAddToPlaylist = false },
            onAdded = { playlistName ->
                showAddToPlaylist = false
                snackbarScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.playlist_added_to, playlistName),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }

    if (showSleepTimer) {
        SleepTimerSheet(
            state = sleepTimer,
            onSelectMinutes = { minutes ->
                showSleepTimer = false
                viewModel.startSleepTimer(minutes)
                snackbarScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.sleep_timer_started, minutes),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onCancelTimer = {
                showSleepTimer = false
                viewModel.cancelSleepTimer()
                snackbarScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.sleep_timer_cancelled),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDismiss = { showSleepTimer = false },
        )
    }
}

internal data class TrackDisplay(
    val key: String?,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
)

private fun blendPaletteWithAccent(
    palette: PlayerDynamicColors,
    accent: Color,
): PlayerDynamicColors {
    fun tinted(color: Color): Color =
        lerpColor(color, accent.copy(alpha = color.alpha), 0.4f)

    val primary = lerpColor(palette.primary, accent, 0.4f)
    val (accessiblePrimary, onTint) = bestContentColor(primary)

    return palette.copy(
        dominant = lerpColor(palette.dominant, accent, 0.4f),
        backgroundTop = tinted(palette.backgroundTop),
        backgroundBottom = tinted(palette.backgroundBottom),
        primary = accessiblePrimary,
        onPrimary = onTint,
        primaryContainer = tinted(palette.primaryContainer),
        onPrimaryContainer = onTint,
        secondaryContainer = tinted(palette.secondaryContainer),
        onSecondaryContainer = onTint,
    )
}

@Composable
private fun LyricsOffsetDialog(
    offsetMs: Int,
    onOffsetChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.player_lyrics_offset)) },
        text = {
            Column {
                Text(stringResource(R.string.player_lyrics_offset_value, offsetMs))
                Slider(
                    value = offsetMs.toFloat(),
                    onValueChange = { onOffsetChange((it / 100f).toInt() * 100) },
                    valueRange = -2_000f..2_000f,
                    steps = 39,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.player_lyrics_done))
            }
        },
        dismissButton = {
            TextButton(onClick = { onOffsetChange(0) }) {
                Text(stringResource(R.string.player_lyrics_reset))
            }
        },
    )
}


@Composable
private fun MenuLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun CloudPlayerPanel(
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackSpeed: Float,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    onAccentColor: Color,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSpeedClick: () -> Unit,
    onQueueClick: () -> Unit,
    isLyricsMode: Boolean = false,
    onLyricsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    progressContent: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        progressContent()

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.common_previous_cd),
                    tint = contentColor,
                    modifier = Modifier.size(36.dp),
                )
            }

            ExpressiveMorphPlayButton(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onClick = onPlayPause,
            )

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.common_next_cd),
                    tint = contentColor,
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        val facetStyle = LocalFacetStyle.current
        val isLiquidGlass = facetStyle.effectiveGlassLevel.usesLiquidLens
        val pillGlassBorder = if (isLiquidGlass) {
            glassRimBorder(facetStyle.effectiveGlassLevel, facetStyle.glassIntensity)
        } else {
            null
        }
        val pillGlassMod = if (isLiquidGlass) {
            Modifier.liquidGlassHighlightRim(
                alpha = (0.75f * facetStyle.glassIntensity).coerceIn(0.45f, 1f),
                strokeWidthDp = 1.dp,
            )
        } else {
            Modifier
        }

        val speedInteraction = remember { MutableInteractionSource() }
        val lyricsInteraction = remember { MutableInteractionSource() }
        val queueInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onSpeedClick,
                interactionSource = speedInteraction,
                shape = CircleShape,
                color = contentColor.copy(alpha = if (isLiquidGlass) 0.12f else 0.08f),
                contentColor = contentColor.copy(alpha = 0.88f),
                border = pillGlassBorder,
                modifier = Modifier.cloudPress(speedInteraction, pressedScale = 0.88f),
            ) {
                Box(
                    modifier = pillGlassMod.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (playbackSpeed == 1f) "1×" else "${playbackSpeed}×",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            if (onLyricsClick != null) {
                Surface(
                    onClick = onLyricsClick,
                    interactionSource = lyricsInteraction,
                    shape = CircleShape,
                    color = if (isLyricsMode) {
                        accentColor.copy(alpha = if (isLiquidGlass) 0.28f else 0.22f)
                    } else {
                        contentColor.copy(alpha = if (isLiquidGlass) 0.12f else 0.08f)
                    },
                    contentColor = if (isLyricsMode) accentColor else contentColor.copy(alpha = 0.90f),
                    border = pillGlassBorder,
                    modifier = Modifier.cloudPress(lyricsInteraction, pressedScale = 0.88f),
                ) {
                    Row(
                        modifier = pillGlassMod.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isLyricsMode) R.string.player_cover else R.string.player_lyrics,
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                    }
                }
            }

            Surface(
                onClick = onQueueClick,
                interactionSource = queueInteraction,
                shape = CircleShape,
                color = contentColor.copy(alpha = if (isLiquidGlass) 0.12f else 0.08f),
                contentColor = contentColor.copy(alpha = 0.88f),
                border = pillGlassBorder,
                modifier = Modifier.cloudPress(queueInteraction, pressedScale = 0.88f),
            ) {
                Box(
                    modifier = pillGlassMod.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = stringResource(R.string.queue_title),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressiveMorphPlayButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 24.dp else 38.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "playMorphCorner",
    )
    val pop = remember { Animatable(1f) }
    LaunchedEffect(isPlaying) {
        pop.snapTo(0.90f)
        pop.animateTo(1f, Motion.bounce())
    }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(76.dp)
            .cloudPress(interactionSource)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        shape = RoundedCornerShape(cornerRadius),
        color = accentColor,
        contentColor = onAccentColor,
        tonalElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = onAccentColor,
                    strokeWidth = 3.dp,
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.common_pause_cd else R.string.common_play_cd,
                    ),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}
