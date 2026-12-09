@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.facet.music.feature.wave

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.facet.music.BuildConfig
import com.facet.music.R
import com.facet.music.core.text.MusicNormalizer
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.core.ui.components.AppLoadingIndicator
import com.facet.music.core.ui.components.EmptyState
import com.facet.music.core.ui.components.formatDuration
import com.facet.music.core.ui.theme.CloudReveal
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.PillShape
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.wave.WaveCandidateDetails
import com.facet.music.core.wave.WaveExplanation
import com.facet.music.core.wave.WaveMood
import com.facet.music.core.wave.WaveReason
import com.facet.music.core.wave.WaveReasonType
import com.facet.music.core.wave.WaveVibe
import com.facet.music.data.model.Track
import com.facet.music.navigation.LocalBottomDockHeight

private val WaveScreenPadding = 16.dp
private val WaveGridGap = 14.dp

@Composable
fun WaveScreen(
    onArtistClick: (Track) -> Unit,
    viewModel: WaveViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalBottomDockHeight.current
    val haptic = LocalHapticFeedback.current
    var debugTrack by remember { mutableStateOf<Track?>(null) }

    val tracks = uiState.tracks
    val hasTracks = tracks.isNotEmpty()
    val rows = remember(tracks) { tracks.drop(1).chunked(2) }
    val hasMeta = hasTracks &&
        (
            uiState.genres.isNotEmpty() ||
                uiState.fromSimilar > 0 ||
                uiState.fromLikes > 0 ||
                uiState.fromHistory > 0 ||
                uiState.fromGenres > 0
            )

    val onStartWave: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.generateWave()
    }
    val onRestartWave: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.refreshWave()
    }
    val onHeroPlay: () -> Unit = {
        if (tracks.isEmpty()) {
            onStartWave()
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            viewModel.playTrack(tracks.first())
        }
    }

    val vibeColor by animateColorAsState(
        targetValue = vibeAccentColor(uiState.vibe),
        animationSpec = tween(420),
        label = "waveVibeAccent",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        WaveFullBleedBackdrop(
            accent = vibeColor,
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + 360.dp),
        )

        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topInset + 16.dp,
                bottom = 36.dp + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "wave_hero") {
                CloudReveal(index = 0) {
                    WaveHero(
                        mood = uiState.mood,
                        vibe = uiState.vibe,
                        accent = vibeColor,
                        trackCount = tracks.size,
                        isGenerating = uiState.isGenerating,
                        onPlay = onHeroPlay,
                        onRestart = onRestartWave,
                    )
                }
            }

            item(key = "wave_mood") {
                WaveMoodSection(
                    mood = uiState.mood,
                    accent = vibeColor,
                    onMood = viewModel::setMood,
                    modifier = Modifier.padding(horizontal = WaveScreenPadding),
                )
            }

            item(key = "wave_vibe") {
                WaveVibeSection(
                    vibe = uiState.vibe,
                    onVibe = viewModel::setVibe,
                )
            }

            if (hasMeta) {
                item(key = "wave_meta") {
                    Box(modifier = Modifier.padding(horizontal = WaveScreenPadding)) {
                        WaveMetaRow(
                            genres = uiState.genres,
                            fromSimilar = uiState.fromSimilar,
                            fromLikes = uiState.fromLikes,
                            fromHistory = uiState.fromHistory,
                            fromGenres = uiState.fromGenres,
                        )
                    }
                }
            }

            uiState.error?.let { message ->
                item(key = "wave_error") {
                    WaveStatusBanner(
                        message = message,
                        actionLabel = stringResource(R.string.home_retry),
                        onAction = onRestartWave,
                        icon = Icons.Rounded.ErrorOutline,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = WaveScreenPadding, vertical = 6.dp),
                    )
                }
            }

            if (uiState.isGenerating) {
                item(key = "wave_loading") {
                    WaveGeneratingPanel(
                        modifier = Modifier.padding(horizontal = WaveScreenPadding, vertical = 6.dp),
                    )
                }
            }

            if (!uiState.isGenerating && !hasTracks && uiState.error == null) {
                item(key = "wave_empty") {
                    Box(modifier = Modifier.padding(horizontal = WaveScreenPadding)) {
                        EmptyState(
                            icon = Icons.Rounded.Waves,
                            title = stringResource(R.string.wave_title),
                            message = stringResource(R.string.wave_empty_hint),
                            actionLabel = stringResource(R.string.wave_start),
                            actionIcon = Icons.Rounded.PlayArrow,
                            onAction = onStartWave,
                        )
                    }
                }
            }

            if (hasTracks) {
                item(key = "wave_queue_header") {
                    WaveQueueHeader(
                        count = tracks.size,
                        isGenerating = uiState.isGenerating,
                        onReset = viewModel::resetWave,
                        modifier = Modifier.padding(horizontal = WaveScreenPadding),
                    )
                }

                itemsIndexed(
                    items = tracks,
                    key = { index, track -> "wave_track_${index}_${track.id}" },
                ) { index, track ->
                    WaveTrackCard(
                        track = track,
                        index = index,
                        hero = true,
                        debugEnabled = BuildConfig.DEBUG,
                        onClick = { viewModel.playTrack(track) },
                        onLongClick = { debugTrack = track },
                        onArtistClick = { onArtistClick(track) },
                        onExplain = { viewModel.openExplanation(track) },
                    )
                }

                if (uiState.isExhausted) {
                    item(key = "wave_exhausted") {
                        WaveStatusBanner(
                            message = stringResource(R.string.wave_ended),
                            actionLabel = stringResource(R.string.wave_new),
                            onAction = onRestartWave,
                            icon = Icons.Rounded.Waves,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = WaveScreenPadding, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            debugTrack?.let { track ->
                CandidateDebugDialog(
                    track = track,
                    details = uiState.details[trackKey(track)],
                    onDismiss = { debugTrack = null },
                )
            }
        }

        val explainTrack = uiState.explanationTrack
        if (explainTrack != null) {
            WaveExplanationDialog(
                track = explainTrack,
                explanation = uiState.explanation,
                isLoading = uiState.isExplanationLoading,
                onMoreLikeThis = viewModel::moreLikeThis,
                onLessLikeThis = viewModel::lessLikeThis,
                onBlockArtist = viewModel::blockFromExplanation,
                onDismiss = viewModel::dismissExplanation,
            )
        }

        if (uiState.showColdStart) {
            ColdStartDialog(
                artists = uiState.coldStartArtists,
                selected = uiState.selectedColdStartArtists,
                loading = uiState.isColdStartLoading,
                onToggle = viewModel::toggleColdStartArtist,
                onConfirm = viewModel::confirmColdStart,
                onDismiss = viewModel::dismissColdStart,
            )
        }
    }
}

@Composable
private fun WaveReveal(
    index: Int,
    content: @Composable () -> Unit,
) {
    if (index <= 6) {
        CloudReveal(index = index) { content() }
    } else {
        content()
    }
}

private fun trackKey(track: Track): String =
    MusicNormalizer.trackKey(track.artist, track.title)

@Composable
private fun WaveFullBleedBackdrop(
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.background
    val transition = rememberInfiniteTransition(label = "waveStationAura")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wavePulse",
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.5f, size.height * 0.44f)
        val mainRadius = size.width * 0.68f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = 0.34f),
                    0.52f to accent.copy(alpha = 0.14f),
                    1.0f to Color.Transparent,
                ),
                center = center,
                radius = mainRadius,
            ),
            radius = mainRadius,
            center = center,
        )

        repeat(3) { layer ->
            val path = Path()
            val yBase = size.height * (0.48f + layer * 0.08f)
            val amp = (14f + layer * 5f).dp.toPx()
            val step = 12f
            var x = 0f
            while (x <= size.width + step) {
                val y = yBase + sin((x / size.width) * PI * 2.4 + phase + layer * 1.3).toFloat() * amp
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            drawPath(
                path = path,
                color = accent.copy(alpha = 0.18f - layer * 0.04f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.65f to Color.Transparent,
                    1.0f to bg,
                ),
            ),
        )
    }
}

@Composable
private fun WaveHero(
    mood: WaveMood,
    vibe: WaveVibe,
    accent: Color,
    trackCount: Int,
    isGenerating: Boolean,
    onPlay: () -> Unit,
    onRestart: () -> Unit,
) {
    val hasTracks = trackCount > 0
    val interactionSource = remember { MutableInteractionSource() }
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val playLabel = stringResource(
        when {
            isGenerating -> R.string.wave_generating
            hasTracks -> R.string.common_play_cd
            else -> R.string.wave_start
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WaveScreenPadding, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.wave_title),
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (vibe == WaveVibe.ANY) {
                "${moodLabel(mood)} · ${
                    if (hasTracks) pluralStringResource(R.plurals.track_count, trackCount, trackCount)
                    else stringResource(R.string.wave_subtitle)
                }"
            } else {
                "${vibeLabel(vibe)} · ${moodLabel(mood)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(26.dp))

        Box(
            modifier = Modifier.size(136.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
            )
            Box(
                modifier = Modifier
                    .size(114.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
            )
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(accent)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = onAccent),
                        enabled = !isGenerating,
                        onClick = onPlay,
                    )
                    .cloudPress(interactionSource),
                contentAlignment = Alignment.Center,
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        color = onAccent,
                        strokeWidth = 3.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = playLabel,
                        tint = onAccent,
                        modifier = Modifier.size(46.dp),
                    )
                }
            }
        }

        if (hasTracks && !isGenerating) {
            Spacer(Modifier.height(16.dp))
            WavePillAction(
                icon = Icons.Rounded.Refresh,
                label = stringResource(R.string.wave_new),
                onClick = onRestart,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun vibeAccentColor(vibe: WaveVibe): Color = when (vibe) {
    WaveVibe.ANY -> MaterialTheme.colorScheme.primary
    WaveVibe.FOCUS -> Color(0xFF2E8B7A)
    WaveVibe.NIGHT -> Color(0xFF5C6BC0)
    WaveVibe.ENERGY -> Color(0xFFD8603C)
    WaveVibe.CHILL -> Color(0xFF4F8A5B)
}

@Composable
private fun WaveMoodSection(
    mood: WaveMood,
    accent: Color,
    onMood: (WaveMood) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalFacetStyle.current
    val isLiquid = style.effectiveGlassLevel.usesLiquidLens
    Surface(
        modifier = modifier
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
        shape = PillShape,
        color = if (isLiquid) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (isLiquid) {
            glassRimBorder(style.effectiveGlassLevel, style.glassIntensity)
        } else {
            BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WaveMood.entries.forEach { item ->
                val selected = mood == item
                Surface(
                    onClick = { onMood(item) },
                    modifier = Modifier.weight(1f),
                    shape = PillShape,
                    color = if (selected) accent else Color.Transparent,
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = moodIcon(item),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = moodLabel(item),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveVibeSection(
    vibe: WaveVibe,
    onVibe: (WaveVibe) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = WaveScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(WaveVibe.entries, key = { it.name }) { item ->
            val selected = vibe == item
            FilterChip(
                selected = selected,
                onClick = { onVibe(item) },
                shape = PillShape,
                label = {
                    Text(
                        text = vibeLabel(item),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = vibeIcon(item),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}

private fun vibeIcon(vibe: WaveVibe): ImageVector = when (vibe) {
    WaveVibe.ANY -> Icons.Rounded.Waves
    WaveVibe.FOCUS -> Icons.Rounded.CenterFocusStrong
    WaveVibe.NIGHT -> Icons.Rounded.Bedtime
    WaveVibe.ENERGY -> Icons.Rounded.Bolt
    WaveVibe.CHILL -> Icons.Rounded.Spa
}

@Composable
private fun vibeLabel(vibe: WaveVibe): String = stringResource(
    when (vibe) {
        WaveVibe.ANY -> R.string.wave_vibe_any
        WaveVibe.FOCUS -> R.string.wave_vibe_focus
        WaveVibe.NIGHT -> R.string.wave_vibe_night
        WaveVibe.ENERGY -> R.string.wave_vibe_energy
        WaveVibe.CHILL -> R.string.wave_vibe_chill
    },
)

@Composable
private fun WaveMoodChip(
    mood: WaveMood,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val selectedScale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = Motion.bounce<Float>(),
        label = "waveMoodBounce",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .graphicsLayer {
                scaleX = selectedScale
                scaleY = selectedScale
            }
            .cloudPress(interactionSource),
        shape = PillShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = moodIcon(mood),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = moodLabel(mood),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WaveMetaRow(
    genres: List<String>,
    fromSimilar: Int,
    fromLikes: Int,
    fromHistory: Int,
    fromGenres: Int,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            items = genres.distinctBy { it.lowercase() }.take(3),
            key = { "genre_$it" },
        ) { genre ->
            WaveMetaPill(
                icon = Icons.Rounded.MusicNote,
                label = genre.replaceFirstChar { it.uppercase() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (fromSimilar > 0) {
            item(key = "meta_similar") {
                WaveMetaPill(
                    icon = Icons.Rounded.Waves,
                    label = stringResource(R.string.wave_from_similar, fromSimilar),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
        if (fromLikes > 0) {
            item(key = "meta_likes") {
                WaveMetaPill(
                    icon = Icons.Rounded.Favorite,
                    label = stringResource(R.string.wave_from_likes, fromLikes),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        if (fromHistory > 0) {
            item(key = "meta_history") {
                WaveMetaPill(
                    icon = Icons.Rounded.History,
                    label = stringResource(R.string.wave_from_history, fromHistory),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        if (fromGenres > 0) {
            item(key = "meta_discoveries") {
                WaveMetaPill(
                    icon = Icons.Rounded.AutoAwesome,
                    label = stringResource(R.string.wave_from_genres, fromGenres),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WaveMetaPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = PillShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WaveQueueHeader(
    count: Int,
    isGenerating: Boolean,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.wave_in_wave),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        WaveCountPill(count = count)
        Spacer(Modifier.width(8.dp))
        WavePillAction(
            icon = Icons.Rounded.Refresh,
            label = stringResource(R.string.wave_reset),
            onClick = onReset,
            enabled = !isGenerating,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WaveCountPill(count: Int) {
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun WavePillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.cloudPress(interactionSource),
        shape = PillShape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WaveBentoRow(
    tracks: List<Track>,
    startIndex: Int,
    debugEnabled: Boolean,
    onPlay: (Track) -> Unit,
    onLongClick: (Track) -> Unit,
    onArtistClick: (Track) -> Unit,
    onExplain: (Track) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tracks.forEachIndexed { offset, track ->
            WaveTrackCard(
                track = track,
                index = startIndex + offset,
                hero = true,
                debugEnabled = debugEnabled,
                onClick = { onPlay(track) },
                onLongClick = { onLongClick(track) },
                onArtistClick = { onArtistClick(track) },
                onExplain = { onExplain(track) },
            )
        }
    }
}

@Composable
private fun WaveTrackCard(
    track: Track,
    index: Int,
    hero: Boolean,
    debugEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onArtistClick: () -> Unit,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = if (hero) {
        MaterialTheme.shapes.extraLarge
    } else {
        MaterialTheme.shapes.large
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClickLabel = stringResource(R.string.common_play_cd),
                        onLongClickLabel = if (debugEnabled) {
                            stringResource(R.string.track_actions_cd)
                        } else {
                            null
                        },
                        onLongClick = if (debugEnabled) onLongClick else null,
                        onClick = onClick,
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WaveCleanArtwork(
                    track = track,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(onClick = onArtistClick),
                        )
                        if (track.durationMs > 0) {
                            Text(
                                text = " · ${formatDuration(track.durationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.track_actions_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 80.dp, end = 16.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_play_cd)) },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onClick()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wave_explain_title)) },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onExplain()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.artist_open)) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onArtistClick()
                },
            )
        }
    }
}

@Composable
private fun WaveCleanArtwork(
    track: Track,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp),
        )
        if (!track.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = stringResource(R.string.track_artwork_cd, track.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WaveBentoArtwork(
    track: Track,
    index: Int,
    onMenuClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(30.dp),
            )
        }
        if (!track.artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = stringResource(R.string.track_artwork_cd, track.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            shape = PillShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.track_actions_cd),
                modifier = Modifier.size(18.dp),
            )
        }
        FilledIconButton(
            onClick = onPlayClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(44.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.common_play_cd),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun WaveMetaChip(text: String) {
    if (text.isBlank()) return
    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun WaveGeneratingPanel(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waveSkeleton")
    val skeletonAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "waveSkeletonAlpha",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLoadingIndicator(size = 22.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.wave_generating),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier.graphicsLayer { alpha = skeletonAlpha },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(WaveGridGap)) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(118.dp)
                                .clip(MaterialTheme.shapes.large)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                }
                Spacer(Modifier.height(WaveGridGap))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
        }
    }
}

@Composable
private fun WaveStatusBanner(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                onClick = onAction,
                shape = PillShape,
                color = contentColor.copy(alpha = 0.12f),
                contentColor = contentColor,
                tonalElevation = 0.dp,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ColdStartDialog(
    artists: List<String>,
    selected: Set<String>,
    loading: Boolean,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.wave_cold_start_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.wave_cold_start_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(14.dp))
                if (loading) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLoadingIndicator(size = 28.dp)
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        artists.take(24).forEach { artist ->
                            FilterChip(
                                selected = artist in selected,
                                onClick = { onToggle(artist) },
                                label = { Text(artist) },
                                shape = PillShape,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = selected.size in 3..5,
                shape = PillShape,
            ) {
                Text(stringResource(R.string.wave_cold_start_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

@Composable
private fun CandidateDebugDialog(
    track: Track,
    details: WaveCandidateDetails?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (details == null) {
                    Text(stringResource(R.string.wave_debug_empty))
                } else {
                    DebugRow("origin", details.origin.name)
                    DebugRow("seed", details.seedKey ?: "—")
                    DebugRow("score", "%.3f".format(details.score))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DebugRow("artist", "%.3f".format(details.artistAffinity))
                    DebugRow("genre", "%.3f".format(details.genreAffinity))
                    DebugRow("origin prior", "%.3f".format(details.originPrior))
                    DebugRow("novelty", "%.3f".format(details.novelty))
                    DebugRow("seed weight", "%.3f".format(details.seedWeight))
                    DebugRow("popularity", "%.3f".format(details.popularity))
                    DebugRow("penalty", "%.3f".format(details.penalty))
                    DebugRow("noise", "%.3f".format(details.noise))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

@Composable
private fun DebugRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WaveExplanationDialog(
    track: Track,
    explanation: WaveExplanation?,
    isLoading: Boolean,
    onMoreLikeThis: () -> Unit,
    onLessLikeThis: () -> Unit,
    onBlockArtist: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.wave_explain_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                when {
                    isLoading -> Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLoadingIndicator(size = 28.dp)
                    }

                    explanation == null || explanation.reasons.isEmpty() -> Text(
                        text = stringResource(R.string.wave_explain_empty),
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        explanation.reasons.forEach { reason ->
                            WaveReasonCard(reason = reason)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                FilledTonalButton(
                    onClick = onMoreLikeThis,
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.wave_more_like))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onLessLikeThis,
                    modifier = Modifier.fillMaxWidth(),
                    shape = PillShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.wave_less_like))
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onBlockArtist,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wave_block_artist),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}

@Composable
private fun WaveReasonCard(reason: WaveReason) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = waveReasonText(reason),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun waveReasonText(reason: WaveReason): String = when (reason.type) {
    WaveReasonType.SEED_TRACK -> stringResource(
        R.string.wave_reason_seed_track,
        reason.value.orEmpty(),
    )

    WaveReasonType.SEED_ARTIST -> stringResource(
        R.string.wave_reason_seed_artist,
        reason.value.orEmpty(),
    )

    WaveReasonType.SIMILAR_ARTIST -> stringResource(
        R.string.wave_reason_similar_artist,
        reason.value.orEmpty(),
    )

    WaveReasonType.GENRE -> stringResource(R.string.wave_reason_genre, reason.value.orEmpty())
    WaveReasonType.NOVELTY -> stringResource(R.string.wave_reason_novelty)
    WaveReasonType.FAMILIAR -> stringResource(R.string.wave_reason_familiar)
    WaveReasonType.POPULAR -> stringResource(R.string.wave_reason_popular)
    WaveReasonType.FOLLOWED -> stringResource(R.string.wave_reason_followed)
    WaveReasonType.SECOND_HOP -> stringResource(R.string.wave_reason_second_hop)
    WaveReasonType.PENALTY -> stringResource(R.string.wave_reason_penalty, reason.value.orEmpty())
}

@Composable
private fun moodLabel(mood: WaveMood): String = stringResource(
    when (mood) {
        WaveMood.FAMILIAR -> R.string.wave_mood_familiar
        WaveMood.BALANCE -> R.string.wave_mood_balance
        WaveMood.DISCOVERY -> R.string.wave_mood_discovery
    },
)

private fun moodIcon(mood: WaveMood): ImageVector = when (mood) {
    WaveMood.FAMILIAR -> Icons.Rounded.Favorite
    WaveMood.BALANCE -> Icons.Rounded.Waves
    WaveMood.DISCOVERY -> Icons.Rounded.AutoAwesome
}
