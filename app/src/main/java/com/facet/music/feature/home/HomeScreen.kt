@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.facet.music.feature.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.facet.music.R
import com.facet.music.core.home.SmartCollections
import com.facet.music.core.ui.theme.CloudReveal
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.data.model.Track
import com.facet.music.data.repository.AppSettings
import com.facet.music.data.source.external.DeezerRelease
import com.facet.music.navigation.LocalBottomDockHeight
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val HomeGutter = 16.dp
private val HomeSectionGap = 24.dp
private const val CHART_PAGE_SIZE = 4

@Composable
fun HomeScreen(
    onTrackClick: (Track, List<Track>) -> Unit,
    onSettingsClick: () -> Unit,
    onWaveClick: () -> Unit,
    sections: List<String> = AppSettings.DEFAULT_HOME_SECTION_ORDER,
    heroStyle: String = AppSettings.HERO_EDITORIAL,
    showWavePromo: Boolean = true,
    viewModel: HomeViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val recentTracks = uiState.recentTracks
    val heroTrack = recentTracks.firstOrNull()
    val recentIds = remember(recentTracks) { recentTracks.map { it.id }.toSet() }
    val freshLikes = remember(uiState.likedTracks) {
        SmartCollections.freshLikes(uiState.likedTracks)
    }
    val forgotten = remember(uiState.likedTracks, recentIds, freshLikes) {
        SmartCollections.forgotten(
            liked = uiState.likedTracks,
            recentIds = recentIds,
            excludeIds = freshLikes.map { it.id }.toSet(),
        )
    }
    val quickPickTracks = remember(recentTracks, uiState.likedTracks, uiState.recommendations) {
        val combined = LinkedHashMap<String, Track>()
        recentTracks.forEach { combined.putIfAbsent(it.id, it) }
        uiState.likedTracks.take(4).forEach { combined.putIfAbsent(it.id, it) }
        uiState.recommendations.take(4).forEach { combined.putIfAbsent(it.id, it) }
        combined.values.take(6).toList()
    }

    val facetStyle = LocalFacetStyle.current
    val family = facetStyle.family
    val densityGap = (HomeSectionGap.value * facetStyle.densityScale).dp
    val topPadding = (12f * facetStyle.densityScale).dp

    val orderedSections = remember(
        sections,
        heroTrack,
        uiState.newReleases,
        uiState.charts,
        uiState.genreSections,
        recentTracks,
        uiState.memories,
        freshLikes,
        forgotten,
        uiState.recommendations,
    ) {
        sections.filter { section ->
            section != AppSettings.SECTION_WAVE &&
                section != AppSettings.SECTION_HERO &&
                when (section) {
                    AppSettings.SECTION_NEW_RELEASES -> uiState.newReleases.isNotEmpty()
                    AppSettings.SECTION_CHARTS -> uiState.charts.isNotEmpty()
                    AppSettings.SECTION_GENRES -> uiState.genreSections.isNotEmpty()
                    AppSettings.SECTION_RECOMMENDATIONS -> uiState.recommendations.isNotEmpty()
                    AppSettings.SECTION_RECENT -> recentTracks.isNotEmpty()
                    AppSettings.SECTION_MEMORIES -> uiState.memories.isNotEmpty()
                    AppSettings.SECTION_FRESH_LIKES -> freshLikes.isNotEmpty()
                    AppSettings.SECTION_FORGOTTEN -> forgotten.isNotEmpty()
                    else -> false
                }
        }
    }
    val homeListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.openPlayer.collect { (track, queue) -> onTrackClick(track, queue) }
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (family == ThemeFamily.FLOW) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to primaryGlow.copy(alpha = 0.13f),
                                    0.6f to primaryGlow.copy(alpha = 0.04f),
                                    1.0f to Color.Transparent,
                                ),
                            ),
                        ),
                )
            }

            LazyColumn(
                state = homeListState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    top = topPadding,
                    bottom = 28.dp + LocalBottomDockHeight.current,
                ),
                verticalArrangement = Arrangement.spacedBy(densityGap),
            ) {
                item(key = "home_header") {
                    CloudReveal(index = 0) {
                        HomeTopHeader(
                            family = family,
                            onSettingsClick = onSettingsClick,
                            modifier = Modifier.padding(horizontal = HomeGutter),
                        )
                    }
                }

                when (family) {
                    ThemeFamily.FLOW -> {
                        if (heroTrack != null) {
                            item(key = "flow_live_hero") {
                                CloudReveal(index = 1, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    FlowLiveCoverHero(
                                        track = heroTrack,
                                        onContinue = { onTrackClick(heroTrack, recentTracks) },
                                        onWaveClick = onWaveClick,
                                        showWave = showWavePromo,
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        } else if (showWavePromo) {
                            item(key = "home_wave_card") {
                                CloudReveal(index = 1, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    WavePromoBanner(
                                        family = family,
                                        onClick = onWaveClick,
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        }
                        if (quickPickTracks.size > 1) {
                            item(key = "home_quick_picks") {
                                CloudReveal(index = 2, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    QuickPickGrid(
                                        tracks = quickPickTracks.drop(1).take(4),
                                        family = family,
                                        onTrackClick = { track -> onTrackClick(track, quickPickTracks) },
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        }
                    }

                    ThemeFamily.CLOUD -> {
                        if (showWavePromo || uiState.recommendations.isNotEmpty() || recentTracks.isNotEmpty()) {
                            item(key = "cloud_expressive_carousel") {
                                CloudReveal(index = 1, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    CloudExpressiveHeroCarousel(
                                        showWave = showWavePromo,
                                        tracks = (uiState.recommendations + recentTracks).distinctBy { it.id }.take(5),
                                        onWaveClick = onWaveClick,
                                        onTrackClick = onTrackClick,
                                    )
                                }
                            }
                        }
                        if (quickPickTracks.isNotEmpty()) {
                            item(key = "home_quick_picks") {
                                CloudReveal(index = 2, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    QuickPickGrid(
                                        tracks = quickPickTracks.take(4),
                                        family = family,
                                        onTrackClick = { track -> onTrackClick(track, quickPickTracks) },
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        }
                    }

                    ThemeFamily.CLASSIC -> {
                        if (quickPickTracks.isNotEmpty()) {
                            item(key = "home_quick_picks") {
                                CloudReveal(index = 1, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    QuickPickGrid(
                                        tracks = quickPickTracks.take(4),
                                        family = family,
                                        onTrackClick = { track -> onTrackClick(track, quickPickTracks) },
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        }
                        if (showWavePromo) {
                            item(key = "home_wave_card") {
                                CloudReveal(index = 2, modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter())) {
                                    WavePromoBanner(
                                        family = family,
                                        onClick = onWaveClick,
                                        modifier = Modifier.padding(horizontal = HomeGutter),
                                    )
                                }
                            }
                        }
                    }
                }

                orderedSections.forEachIndexed { idx, section ->
                    item(key = "home_section_$section") {
                        CloudReveal(
                            index = (idx + 3).coerceAtMost(8),
                            modifier = Modifier.animateItem(placementSpec = Motion.expressiveEnter()),
                        ) {
                            when (section) {
                                AppSettings.SECTION_RECOMMENDATIONS -> HomeRecommendationsShelf(
                                    tracks = uiState.recommendations,
                                    isLoading = uiState.isRecommendationsLoading,
                                    error = uiState.recommendationsError,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                    onRetry = viewModel::refresh,
                                )

                                AppSettings.SECTION_CHARTS -> HomeChartsPager(
                                    tracks = uiState.charts,
                                    isLoading = uiState.isExtrasLoading,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                )

                                AppSettings.SECTION_NEW_RELEASES -> HomeReleasesShelf(
                                    releases = uiState.newReleases,
                                    isLoading = uiState.isExtrasLoading,
                                    family = family,
                                    onClick = viewModel::playRelease,
                                )

                                AppSettings.SECTION_GENRES -> HomeGenreChipsRow(
                                    sections = uiState.genreSections,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                )

                                AppSettings.SECTION_RECENT -> HomeTracksShelf(
                                    title = stringResource(R.string.home_recent),
                                    tracks = recentTracks,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                )

                                AppSettings.SECTION_FRESH_LIKES -> HomeTracksShelf(
                                    title = stringResource(R.string.home_fresh_likes),
                                    tracks = freshLikes,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                )

                                AppSettings.SECTION_FORGOTTEN -> HomeTracksShelf(
                                    title = stringResource(R.string.home_forgotten),
                                    tracks = forgotten,
                                    family = family,
                                    onTrackClick = onTrackClick,
                                )

                                AppSettings.SECTION_MEMORIES -> HomeTracksShelf(
                                    title = stringResource(R.string.home_memories),
                                    tracks = uiState.memories.map { it.track },
                                    family = family,
                                    onTrackClick = onTrackClick,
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
private fun HomeTopHeader(
    family: ThemeFamily,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] }
    val dateLabel = remember(locale) {
        SimpleDateFormat("EEEE, d MMMM", locale)
            .format(Date())
            .replaceFirstChar { it.uppercase(locale) }
    }
    val greeting = stringResource(
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..17 -> R.string.home_greeting_day
            in 18..22 -> R.string.home_greeting_evening
            else -> R.string.home_greeting_night
        },
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (family == ThemeFamily.CLASSIC) {
                    stringResource(R.string.nav_home)
                } else {
                    greeting
                },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (family != ThemeFamily.CLASSIC) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (family == ThemeFamily.CLASSIC) {
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.home_settings_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            FilledTonalIconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.home_settings_cd),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun FlowLiveCoverHero(
    track: Track,
    onContinue: () -> Unit,
    onWaveClick: () -> Unit,
    showWave: Boolean,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(28.dp)
    Surface(
        onClick = onContinue,
        interactionSource = interaction,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .fillMaxWidth()
            .height(198.dp)
            .cloudPress(interaction),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HomeArtwork(
                url = track.artworkUrl,
                modifier = Modifier.fillMaxSize(),
                shape = shape,
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.24f),
                                0.45f to Color.Black.copy(alpha = 0.56f),
                                1.0f to Color.Black.copy(alpha = 0.86f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = stringResource(R.string.home_continue),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Column {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onContinue,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.height(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.common_play_cd),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        if (showWave) {
                            Surface(
                                onClick = onWaveClick,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.height(38.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Waves,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.home_wave_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudExpressiveHeroCarousel(
    showWave: Boolean,
    tracks: List<Track>,
    onWaveClick: () -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeGutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showWave) {
            item(key = "carousel_wave") {
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onWaveClick,
                    interactionSource = interaction,
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .width(264.dp)
                        .height(164.dp)
                        .cloudPress(interaction),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WaveContourBackdrop(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            modifier = Modifier.matchParentSize(),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Waves,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                FilledIconButton(
                                    onClick = onWaveClick,
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.home_wave_title),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.home_wave_title),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                )
                                Text(
                                    text = stringResource(R.string.home_wave_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        items(tracks, key = { "hero_${it.id}" }) { track ->
            val interaction = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(28.dp)
            Surface(
                onClick = { onTrackClick(track, tracks) },
                interactionSource = interaction,
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .width(248.dp)
                    .height(164.dp)
                    .cloudPress(interaction),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeArtwork(
                        url = track.artworkUrl,
                        modifier = Modifier.fillMaxSize(),
                        shape = shape,
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.32f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.84f),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.24f),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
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
private fun QuickPickGrid(
    tracks: List<Track>,
    family: ThemeFamily,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(tracks) { tracks.chunked(2) }
    val cardShape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(12.dp)
        ThemeFamily.CLOUD -> RoundedCornerShape(16.dp)
        ThemeFamily.FLOW -> RoundedCornerShape(18.dp)
    }
    val artShape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
        ThemeFamily.CLOUD -> RoundedCornerShape(12.dp)
        ThemeFamily.FLOW -> RoundedCornerShape(14.dp)
    }
    val containerColor = when (family) {
        ThemeFamily.FLOW -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val border = if (family == ThemeFamily.FLOW) {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { track ->
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onTrackClick(track) },
                        interactionSource = interaction,
                        shape = cardShape,
                        color = containerColor,
                        border = border,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .cloudPress(interaction),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = if (family == ThemeFamily.CLASSIC) 0.dp else 6.dp,
                                    end = 10.dp,
                                    top = if (family == ThemeFamily.CLASSIC) 0.dp else 6.dp,
                                    bottom = if (family == ThemeFamily.CLASSIC) 0.dp else 6.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HomeArtwork(
                                url = track.artworkUrl,
                                modifier = Modifier.size(if (family == ThemeFamily.CLASSIC) 58.dp else 46.dp),
                                shape = artShape,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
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
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WavePromoBanner(
    family: ThemeFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(16.dp)
        ThemeFamily.CLOUD -> RoundedCornerShape(24.dp)
        ThemeFamily.FLOW -> RoundedCornerShape(26.dp)
    }
    val containerColor = when (family) {
        ThemeFamily.CLASSIC -> MaterialTheme.colorScheme.secondaryContainer
        ThemeFamily.CLOUD -> MaterialTheme.colorScheme.primaryContainer
        ThemeFamily.FLOW -> MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = when (family) {
        ThemeFamily.CLASSIC -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val waveTint = MaterialTheme.colorScheme.primary.copy(
        alpha = if (family == ThemeFamily.CLASSIC) 0.10f else 0.18f,
    )

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = shape,
        color = containerColor,
        border = if (family == ThemeFamily.FLOW) {
            BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .cloudPress(interaction),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            WaveContourBackdrop(
                color = waveTint,
                modifier = Modifier.matchParentSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.12f),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_wave_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = contentColor,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_wave_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                FilledIconButton(
                    onClick = onClick,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = contentColor,
                        contentColor = containerColor,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.home_wave_title),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WaveContourBackdrop(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val base = size.height * 0.56f
        val amplitude = size.height * 0.16f
        val strokeWidth = 2.dp.toPx()
        repeat(3) { layer ->
            val path = Path()
            val step = 10f
            var x = 0f
            while (x <= size.width + step) {
                val y = base + (layer - 1) * 14.dp.toPx() +
                    sin((x / size.width) * PI * 3.0 + layer * 1.15).toFloat() * amplitude
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun HomeSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HomeGutter),
    )
}

@Composable
private fun HomeRecommendationsShelf(
    tracks: List<Track>,
    isLoading: Boolean,
    error: String?,
    family: ThemeFamily,
    onTrackClick: (Track, List<Track>) -> Unit,
    onRetry: () -> Unit,
) {
    Column {
        HomeSectionTitle(title = stringResource(R.string.home_for_you))
        Spacer(Modifier.height(12.dp))
        when {
            tracks.isNotEmpty() -> HomeArtworkTrackRow(
                tracks = tracks,
                family = family,
                onTrackClick = onTrackClick,
            )
            isLoading -> HomeSkeletonRow()
            else -> HomeMessageCard(
                title = stringResource(
                    if (error != null) R.string.home_recs_error else R.string.home_recs_empty,
                ),
                message = error ?: stringResource(R.string.home_recs_empty_hint),
                actionLabel = stringResource(
                    if (error != null) R.string.home_retry else R.string.home_refresh,
                ),
                onAction = onRetry,
                modifier = Modifier.padding(horizontal = HomeGutter),
            )
        }
    }
}

@Composable
private fun HomeTracksShelf(
    title: String,
    tracks: List<Track>,
    family: ThemeFamily,
    onTrackClick: (Track, List<Track>) -> Unit,
) {
    if (tracks.isEmpty()) return
    Column {
        HomeSectionTitle(title = title)
        Spacer(Modifier.height(12.dp))
        HomeArtworkTrackRow(
            tracks = tracks,
            family = family,
            onTrackClick = onTrackClick,
        )
    }
}

@Composable
private fun HomeArtworkTrackRow(
    tracks: List<Track>,
    family: ThemeFamily,
    onTrackClick: (Track, List<Track>) -> Unit,
) {
    val artShape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(12.dp)
        ThemeFamily.CLOUD -> RoundedCornerShape(18.dp)
        ThemeFamily.FLOW -> RoundedCornerShape(20.dp)
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeGutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items = tracks.take(16), key = { it.id }) { track ->
            val interaction = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier
                    .width(146.dp)
                    .clip(artShape)
                    .cloudPress(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        onClick = { onTrackClick(track, tracks) },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                ) {
                    HomeArtwork(
                        url = track.artworkUrl,
                        modifier = Modifier.fillMaxSize(),
                        shape = artShape,
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeChartsPager(
    tracks: List<Track>,
    isLoading: Boolean,
    family: ThemeFamily,
    onTrackClick: (Track, List<Track>) -> Unit,
) {
    if (tracks.isEmpty() && !isLoading) return
    val pages = remember(tracks) { tracks.chunked(CHART_PAGE_SIZE) }
    val rowState = rememberLazyListState()
    val columnWidth = (LocalConfiguration.current.screenWidthDp * 0.84f).dp
    val artShape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(8.dp)
        else -> RoundedCornerShape(12.dp)
    }

    Column {
        HomeSectionTitle(title = stringResource(R.string.home_charts))
        Spacer(Modifier.height(10.dp))
        if (tracks.isNotEmpty()) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = HomeGutter),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(pages.size) { page ->
                    Column(
                        modifier = Modifier.width(columnWidth),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        pages[page].forEachIndexed { position, track ->
                            HomeChartRow(
                                rank = page * CHART_PAGE_SIZE + position + 1,
                                track = track,
                                artShape = artShape,
                                showDivider = position < pages[page].lastIndex,
                                onClick = { onTrackClick(track, tracks) },
                            )
                        }
                    }
                }
            }
        } else {
            HomeSkeletonRow()
        }
    }
}

@Composable
private fun HomeChartRow(
    rank: Int,
    track: Track,
    artShape: Shape,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .cloudPress(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    onClick = onClick,
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (rank <= 3) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier.width(26.dp),
            )
            HomeArtwork(
                url = track.artworkUrl,
                modifier = Modifier.size(46.dp),
                shape = artShape,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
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
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 88.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
            )
        }
    }
}

@Composable
private fun HomeReleasesShelf(
    releases: List<DeezerRelease>,
    isLoading: Boolean,
    family: ThemeFamily,
    onClick: (DeezerRelease) -> Unit,
) {
    if (releases.isEmpty() && !isLoading) return
    val artShape = when (family) {
        ThemeFamily.CLASSIC -> RoundedCornerShape(12.dp)
        ThemeFamily.CLOUD -> RoundedCornerShape(18.dp)
        ThemeFamily.FLOW -> RoundedCornerShape(20.dp)
    }

    Column {
        HomeSectionTitle(title = stringResource(R.string.home_new_releases))
        Spacer(Modifier.height(12.dp))
        if (releases.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = HomeGutter),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(items = releases, key = { _, item -> item.id }) { _, release ->
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .width(152.dp)
                            .clip(artShape)
                            .cloudPress(interaction)
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(),
                                onClick = { onClick(release) },
                            ),
                    ) {
                        HomeArtwork(
                            url = release.coverUrl,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            shape = artShape,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = release.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = release.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            HomeSkeletonRow()
        }
    }
}

@Composable
private fun HomeGenreChipsRow(
    sections: List<GenreSection>,
    family: ThemeFamily,
    onTrackClick: (Track, List<Track>) -> Unit,
) {
    if (sections.isEmpty()) return
    val chipShape = if (family == ThemeFamily.CLASSIC) {
        RoundedCornerShape(10.dp)
    } else {
        CircleShape
    }

    Column {
        HomeSectionTitle(title = stringResource(R.string.home_genre_playlists))
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = HomeGutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sections, key = { it.genre }) { section ->
                val track = section.tracks.firstOrNull() ?: return@items
                Surface(
                    onClick = { onTrackClick(track, section.tracks) },
                    shape = chipShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = if (family == ThemeFamily.FLOW) {
                        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    } else {
                        null
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = genreIcon(section.genre),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = section.genre,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun genreIcon(genre: String): ImageVector {
    val key = genre.lowercase()
    return when {
        key.contains("electronic") || key.contains("dance") -> Icons.Rounded.Bolt
        key.contains("dubstep") || key.contains("bass") -> Icons.Rounded.GraphicEq
        key.contains("hip") || key.contains("rap") || key.contains("trap") -> Icons.Rounded.Mic
        key.contains("jazz") || key.contains("classic") || key.contains("piano") -> Icons.Rounded.Piano
        key.contains("rock") || key.contains("metal") -> Icons.Rounded.MusicNote
        key.contains("pop") || key.contains("indie") -> Icons.Rounded.Album
        else -> Icons.Rounded.Waves
    }
}

@Composable
private fun HomeSkeletonRow() {
    val transition = rememberInfiniteTransition(label = "homeSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "homeSkeletonAlpha",
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = HomeGutter),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(3) {
            Column(modifier = Modifier.width(146.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)),
                )
            }
        }
    }
}

@Composable
private fun HomeMessageCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            FilledTonalButton(
                onClick = onAction,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun HomeArtwork(
    url: String?,
    modifier: Modifier,
    shape: Shape,
) {
    val context = LocalContext.current
    val placeholderColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val placeholder = remember(placeholderColor) { ColorPainter(placeholderColor) }
    val note = rememberVectorPainter(Icons.Rounded.MusicNote)
    val request = remember(url) {
        url?.takeIf { it.isNotBlank() }?.let {
            ImageRequest.Builder(context).data(it).build()
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(placeholderColor),
        contentAlignment = Alignment.Center,
    ) {
        if (request == null) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        } else {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = placeholder,
                error = note,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
