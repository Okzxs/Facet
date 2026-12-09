package com.facet.music.feature.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.facet.music.R
import com.facet.music.core.ui.components.DockAwareSnackbarHost
import com.facet.music.core.service.ServiceHealth
import com.facet.music.core.service.ServiceType
import com.facet.music.core.ui.theme.CloudReveal
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.springItemEntrance
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.core.ui.theme.StatusOnlineDark
import com.facet.music.core.ui.theme.StatusOnlineLight
import com.facet.music.core.ui.components.AddToPlaylistSheet
import com.facet.music.core.ui.components.AppLoadingIndicator
import com.facet.music.core.ui.components.EmptyState
import com.facet.music.core.ui.components.TrackCard
import com.facet.music.core.ui.components.TrackSourcesSheet
import com.facet.music.core.ui.components.formatDuration
import com.facet.music.navigation.LocalBottomDockHeight
import com.facet.music.data.model.Artist
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import kotlinx.coroutines.launch

private enum class SearchContentState { Idle, Loading, Error, Empty, Results }

private val searchSuggestions = listOf("Electronic", "Hip-Hop", "Rock", "Chill", "Pop", "R&B")

private val sourceButtonOrder = listOf(
    ServiceType.YOUTUBE,
    ServiceType.SOUNDCLOUD,
    ServiceType.SPOTIFY,
)

private val YoutubeRed = Color(0xFFFF0000)
private val SoundCloudOrange = Color(0xFFFF5500)
private val SpotifyGreen = Color(0xFF1DB954)

private fun ServiceType.brandIconRes(): Int = when (this) {
    ServiceType.YOUTUBE -> R.drawable.ic_brand_youtube
    ServiceType.SOUNDCLOUD -> R.drawable.ic_brand_soundcloud
    ServiceType.SPOTIFY -> R.drawable.ic_brand_spotify
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onTrackClick: (track: Track, queue: List<Track>) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onTrackArtistClick: (Track) -> Unit,
    onPlayNext: (Track) -> Boolean,
    onAddToQueue: (Track) -> Boolean,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val downloadedIds by viewModel.downloadedIds.collectAsState()
    val serviceStatuses by viewModel.serviceStatuses.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var playlistTrack by remember { mutableStateOf<Track?>(null) }

    val handlePlayNext: (Track) -> Unit = { track ->
        if (onPlayNext(track)) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.queue_play_next_done, track.title),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }
    val handleAddToQueue: (Track) -> Unit = { track ->
        val added = onAddToQueue(track)
        scope.launch {
            snackbarHostState.showSnackbar(
                message = context.getString(
                    if (added) R.string.queue_added_done else R.string.queue_already_added,
                    track.title,
                ),
                duration = SnackbarDuration.Short,
            )
        }
    }

    val hasRemote = state.results.isNotEmpty() || state.artists.isNotEmpty()
    val hasLocal = state.localResults.isNotEmpty()
    val contentState = when {
        hasRemote || hasLocal -> SearchContentState.Results
        state.isLoading -> SearchContentState.Loading
        state.error != null -> SearchContentState.Error
        state.query.length >= 2 -> SearchContentState.Empty
        else -> SearchContentState.Idle
    }
    val sourceName = if (state.selectedSources.size == ServiceType.entries.size) {
        stringResource(R.string.search_all_sources)
    } else {
        state.selectedSources.joinToString(", ") { it.displayName }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { DockAwareSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            CloudSearchHeader(compact = state.query.isNotBlank())

            ExpressiveSearchField(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            AnimatedVisibility(
                visible = state.suggestions.isNotEmpty() &&
                    state.query.isNotBlank() &&
                    state.results.isEmpty() &&
                    state.artists.isEmpty(),
                enter = fadeIn(tween(140)) + expandVertically(),
                exit = fadeOut(tween(100)) + shrinkVertically(tween(140)),
            ) {
                SearchSuggestionList(
                    suggestions = state.suggestions,
                    onSelect = viewModel::onSuggestionSelected,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            AnimatedVisibility(
                visible = state.query.isBlank(),
                enter = fadeIn(tween(200)) + expandVertically(),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                CloudSourceCard {
                    SourceSwitcher(
                        selectedSources = state.selectedSources,
                        statuses = serviceStatuses,
                        onToggle = viewModel::onSourceToggle,
                        onSelectAll = viewModel::onAllSourcesSelected,
                        onRefreshStatuses = viewModel::refreshStatuses,
                        onStatusOpened = viewModel::onStatusPanelOpened,
                        sourceHint = state.sourceHint,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            AnimatedVisibility(
                visible = state.isOffline,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
            ) {
                OfflineBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }

            AnimatedVisibility(
                visible = state.query.isBlank() && state.recentQueries.isNotEmpty(),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(120)),
            ) {
                RecentQueriesRow(
                    queries = state.recentQueries,
                    onClick = viewModel::onRecentQueryClick,
                    onClear = viewModel::clearHistory,
                )
            }

            AnimatedContent(
                targetState = contentState,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically { it / 16 }) togetherWith
                        fadeOut(tween(130))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "searchContent",
            ) { target ->
                when (target) {
                    SearchContentState.Idle -> IdleState(
                        query = state.query,
                        serviceName = sourceName,
                        recommendedArtists = state.recommendedArtists,
                        onRecommendationClick = viewModel::onRecommendationClick,
                        onGenreSelect = viewModel::onQueryChange,
                    )
                    SearchContentState.Loading -> SearchSkeletonList()
                    SearchContentState.Error -> ErrorState(
                        message = state.error.orEmpty(),
                        onRetry = viewModel::retry,
                    )
                    SearchContentState.Empty -> EmptyResultsState(
                        query = state.query,
                        serviceName = sourceName,
                    )
                    SearchContentState.Results -> CloudResultsGrid(
                        tracks = state.results,
                        localResults = state.localResults,
                        artists = state.artists,
                        featuredArtist = state.featuredArtist,
                        artistTracks = state.artistTracks,
                        artistTracksLoading = state.artistTracksLoading,
                        downloadedIds = downloadedIds,
                        sourceName = sourceName,
                        isLoadingMore = state.isLoadingMore,
                        onLoadMore = viewModel::loadMore,
                        onTrackClick = onTrackClick,
                        onAddToPlaylist = { track -> playlistTrack = track },
                        onArtistClick = onArtistClick,
                        onTrackArtistClick = onTrackArtistClick,
                        onArtistListen = { tracks ->
                            tracks.firstOrNull()?.let { onTrackClick(it, tracks) }
                        },
                        onPlayNext = handlePlayNext,
                        onAddToQueue = handleAddToQueue,
                        onSourcesClick = viewModel::onShowSources,
                    )
                }
            }
        }
    }

    if (state.sourcesTrack != null || state.sourcesLoading) {
        TrackSourcesSheet(
            canonical = state.sourcesTrack,
            currentTrackId = null,
            isLoading = state.sourcesLoading,
            onPlay = { selected ->
                viewModel.dismissSources()
                onTrackClick(selected, listOf(selected))
            },
            onDismiss = viewModel::dismissSources,
        )
    }

    playlistTrack?.let { track ->
        AddToPlaylistSheet(
            track = track,
            onDismiss = { playlistTrack = null },
            onAdded = { playlistName ->
                playlistTrack = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.playlist_added_to, playlistName),
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }
}
@Composable
private fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(R.string.search_offline_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(R.string.search_offline_message),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceSwitcher(
    selectedSources: Set<ServiceType>,
    statuses: Map<ServiceType, ServiceHealth>,
    onToggle: (ServiceType) -> Unit,
    onSelectAll: () -> Unit,
    onRefreshStatuses: () -> Unit,
    onStatusOpened: () -> Unit,
    sourceHint: String?,
    modifier: Modifier = Modifier,
) {
    val allSelected = selectedSources.size == ServiceType.entries.size
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "src_all") {
                    FilterChip(
                        selected = allSelected,
                        onClick = onSelectAll,
                        shape = CircleShape,
                        label = {
                            Text(
                                text = stringResource(R.string.library_filter_all),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                items(sourceButtonOrder, key = { it.name }) { service ->
                    val health = statuses[service] ?: ServiceHealth()
                    FilterChip(
                        selected = service in selectedSources,
                        enabled = health.isConfigured || service in selectedSources,
                        onClick = { onToggle(service) },
                        shape = CircleShape,
                        label = {
                            Text(
                                text = service.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(service.brandIconRes()),
                                contentDescription = stringResource(
                                    R.string.search_source_cd,
                                    service.displayName,
                                ),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
            ServiceStatusButton(
                statuses = statuses,
                onRefresh = onRefreshStatuses,
                onOpen = onStatusOpened,
            )
        }

        AnimatedVisibility(
            visible = sourceHint != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(100)),
        ) {
            Text(
                text = sourceHint.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
@Composable
private fun ServiceStatusButton(
    statuses: Map<ServiceType, ServiceHealth>,
    onRefresh: () -> Unit,
    onOpen: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val anyChecking = statuses.values.any { it.isChecking }
    val anyUnavailable = statuses.values.any { !it.isAvailable && !it.isChecking }
    val onlineColor = serviceOnlineColor()

    val indicatorColor by animateColorAsState(
        targetValue = when {
            anyChecking -> MaterialTheme.colorScheme.primary
            anyUnavailable -> MaterialTheme.colorScheme.error
            else -> onlineColor
        },
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "statusBadge",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            anyUnavailable -> MaterialTheme.colorScheme.error
            anyChecking -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "statusIcon",
    )

    Box {
        Surface(
            onClick = {
                expanded = true
                onOpen()
            },
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (anyUnavailable) {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                },
            ),
            tonalElevation = 1.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = when {
                        anyChecking -> stringResource(R.string.search_status_cd_checking)
                        anyUnavailable -> stringResource(R.string.search_status_cd_unavailable)
                        else -> stringResource(R.string.search_status_cd_online)
                    },
                    tint = iconTint,
                    modifier = Modifier.size(21.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(indicatorColor),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(304.dp),
            offset = DpOffset(x = 0.dp, y = 6.dp),
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.search_status_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.search_status_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                ServiceType.entries.forEachIndexed { index, service ->
                    ServiceStatusRow(
                        service = service,
                        health = statuses[service] ?: ServiceHealth(isChecking = true),
                    )
                    if (index < ServiceType.entries.lastIndex) {
                        Spacer(Modifier.height(2.dp))
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                )

                FilledTonalButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = MaterialTheme.shapes.large,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    if (anyChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.search_status_refresh))
                }
            }
        }
    }
}

@Composable
private fun ServiceStatusRow(
    service: ServiceType,
    health: ServiceHealth,
) {
    val onlineColor = serviceOnlineColor()
    val isUnavailable = !health.isAvailable && !health.isChecking
    val statusColor = when {
        health.isChecking -> MaterialTheme.colorScheme.primary
        health.isAvailable -> onlineColor
        else -> MaterialTheme.colorScheme.error
    }
    val statusLabel = when {
        health.isChecking -> stringResource(R.string.search_status_checking)
        health.isAvailable -> stringResource(R.string.search_status_online)
        else -> stringResource(R.string.search_status_error)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = MaterialTheme.shapes.medium,
            color = if (isUnavailable) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = serviceIcon(service),
                    contentDescription = null,
                    tint = if (isUnavailable) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = service.displayName,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (health.isChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
private fun serviceIcon(service: ServiceType) = when (service) {
    ServiceType.SOUNDCLOUD -> Icons.Rounded.Cloud
    ServiceType.YOUTUBE -> Icons.Rounded.SmartDisplay
    ServiceType.SPOTIFY -> Icons.Rounded.GraphicEq
}

@Composable
private fun serviceOnlineColor(): Color =
    if (isSystemInDarkTheme()) StatusOnlineDark else StatusOnlineLight

@Composable
private fun ExpressiveSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    val style = LocalFacetStyle.current
    val isLiquid = style.effectiveGlassLevel.usesLiquidLens
    val containerColor by animateColorAsState(
        targetValue = when {
            isLiquid && focused -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
            isLiquid -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f)
            focused -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(200),
        label = "searchContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        animationSpec = tween(200),
        label = "searchBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "searchIconTint",
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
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
        shape = CircleShape,
        color = containerColor,
        border = if (isLiquid && !focused) {
            glassRimBorder(style.effectiveGlassLevel, style.glassIntensity)
        } else {
            BorderStroke(if (focused) 1.dp else 0.5.dp, borderColor)
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    interactionSource = interactionSource,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(tween(150)) + scaleIn(
                    initialScale = 0.75f,
                    animationSpec = spring(
                        dampingRatio = 0.65f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                ),
                exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.75f, animationSpec = tween(110)),
            ) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.search_clear_input),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionChips(onSuggestion: (String) -> Unit) {
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    ) {
        Text(
            text = stringResource(R.string.search_try),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            searchSuggestions.forEach { suggestion ->
                SuggestionChip(
                    onClick = { onSuggestion(suggestion) },
                    label = {
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    },
                    shape = MaterialTheme.shapes.large,
                    colors = androidx.compose.material3.SuggestionChipDefaults.suggestionChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecentQueriesRow(
    queries: List<String>,
    onClick: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_recent),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onClear,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text(
                    text = stringResource(R.string.search_clear),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(queries, key = { it }) { query ->
                AssistChip(
                    onClick = { onClick(query) },
                    label = {
                        Text(
                            text = query,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    shape = CircleShape,
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

private data class BrowseGenreCard(
    val label: String,
    val query: String,
    val accent: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val browseGenreCards = listOf(
    BrowseGenreCard("Electronic", "Electronic", Color(0xFF4A5FD9), Icons.Rounded.GraphicEq),
    BrowseGenreCard("Hip-Hop", "Hip-Hop", Color(0xFFD1603D), Icons.Rounded.MusicNote),
    BrowseGenreCard("Rock", "Rock", Color(0xFFB33F62), Icons.Rounded.Album),
    BrowseGenreCard("Chill", "Chill", Color(0xFF2E8B7A), Icons.Rounded.AutoAwesome),
    BrowseGenreCard("Pop", "Pop", Color(0xFF9E4784), Icons.Rounded.LibraryMusic),
    BrowseGenreCard("R&B", "R&B", Color(0xFF6B4E9B), Icons.AutoMirrored.Rounded.QueueMusic),
    BrowseGenreCard("Lo-Fi", "Lo-Fi beats", Color(0xFF3E6B89), Icons.Rounded.Cloud),
    BrowseGenreCard("Indie", "Indie", Color(0xFF7B6B3B), Icons.Rounded.SmartDisplay),
)

@Composable
private fun IdleState(
    query: String,
    serviceName: String,
    recommendedArtists: List<SearchArtistRecommendation>,
    onRecommendationClick: (SearchArtistRecommendation) -> Unit,
    onGenreSelect: (String) -> Unit,
) {
    if (query.isNotEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .padding(bottom = LocalBottomDockHeight.current),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                text = stringResource(R.string.search_idle_hint_short),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 28.dp + LocalBottomDockHeight.current,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (recommendedArtists.isNotEmpty()) {
            item(key = "rec_title", span = { GridItemSpan(2) }) {
                Text(
                    text = stringResource(R.string.search_try_for_you),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            items(recommendedArtists.size, key = { "rec_${recommendedArtists[it].name}" }) { index ->
                val rec = recommendedArtists[index]
                val tint = browseGenreCards[index % browseGenreCards.size].accent
                val interaction = remember { MutableInteractionSource() }
                val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
                val accentOverlay = tint.copy(alpha = if (dark) 0.24f else 0.14f)
                Surface(
                    onClick = { onRecommendationClick(rec) },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    border = BorderStroke(
                        0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (dark) 0.35f else 0.28f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .animateItem(placementSpec = Motion.expressiveEnter())
                        .springItemEntrance(key = "rec_${rec.name}", index = index)
                        .cloudPress(interaction),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accentOverlay, Color.Transparent),
                                ),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = if (dark) 0.35f else 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!rec.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(rec.avatarUrl)
                                            .crossfade(200)
                                            .build(),
                                        contentDescription = rec.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = rec.name.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.search_try_prefix),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = rec.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                rec.seedArtist?.let { seed ->
                                    Text(
                                        text = stringResource(R.string.search_similar_to, seed),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "browse_title", span = { GridItemSpan(2) }) {
                Text(
                    text = stringResource(R.string.search_try),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            items(browseGenreCards.size, key = { browseGenreCards[it].label }) { index ->
                val card = browseGenreCards[index]
                val interaction = remember { MutableInteractionSource() }
                val startColor = card.accent.copy(alpha = if (dark) 0.56f else 0.24f)
                val endColor = card.accent.copy(alpha = if (dark) 0.22f else 0.10f)
                val textColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
                Surface(
                    onClick = { onGenreSelect(card.query) },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = BorderStroke(0.5.dp, card.accent.copy(alpha = if (dark) 0.42f else 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .cloudPress(interaction),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(startColor, endColor)))
                            .clipToBounds(),
                    ) {
                        Text(
                            text = card.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 14.dp, top = 14.dp, end = 48.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = card.accent.copy(alpha = if (dark) 0.55f else 0.26f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(54.dp)
                                .graphicsLayer {
                                    translationX = 14f
                                    translationY = 14f
                                    rotationZ = 20f
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = card.icon,
                                    contentDescription = null,
                                    tint = if (dark) Color.White.copy(alpha = 0.92f) else card.accent,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "browse_hint", span = { GridItemSpan(2) }) {
            Text(
                text = stringResource(R.string.search_idle_hint, serviceName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun EmptyResultsState(
    query: String,
    serviceName: String,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = LocalBottomDockHeight.current + 88.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            icon = Icons.Rounded.SearchOff,
            title = stringResource(R.string.search_empty_title),
            message = stringResource(R.string.search_empty_message, query, serviceName),
        )
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = LocalBottomDockHeight.current + 88.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            icon = Icons.Rounded.CloudOff,
            title = stringResource(R.string.search_error_title),
            message = message,
            iconContainerColor = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.onErrorContainer,
            actionLabel = stringResource(R.string.search_retry),
            actionIcon = Icons.Rounded.Refresh,
            onAction = onRetry,
        )
    }
}
@Composable
private fun ArtistSection(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
) {
    if (artists.isEmpty()) return
    Column(modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)) {
        Text(
            text = stringResource(R.string.search_artists_section),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            modifier = Modifier.height(116.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(artists, key = { it.id }) { artist ->
                ArtistBubble(artist = artist, onClick = { onArtistClick(artist) })
            }
        }
    }
}

@Composable
private fun ArtistBubble(
    artist: Artist,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            ArtistAvatar(artist = artist, size = 72.dp)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(artist.source.brandIconRes()),
                        contentDescription = artist.source.shortName(),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FeaturedArtistCard(
    artist: Artist,
    canListen: Boolean,
    onOpen: () -> Unit,
    onListen: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtistAvatar(artist = artist, size = 88.dp)
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = artist.source.shortName(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Text(stringResource(R.string.search_artist_open), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onListen,
                    enabled = canListen,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Text(stringResource(R.string.search_artist_listen), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ArtistTracksSection(
    artist: Artist,
    tracks: List<Track>,
    isLoading: Boolean,
    downloadedIds: Set<String>,
    onTrackClick: (Track, List<Track>) -> Unit,
    onArtistClick: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSourcesClick: (Track) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.search_artist_tracks, artist.name),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onArtistClick) {
                Text(stringResource(R.string.search_all_artist_tracks))
            }
        }
        if (isLoading && tracks.isEmpty()) {
            repeat(3) {
                ShimmerTrackRow()
            }
        } else {
            tracks.forEachIndexed { index, track ->
                TrackCard(
                    track = track,
                    isDownloaded = track.id in downloadedIds,
                    onClick = { onTrackClick(track, tracks) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onArtistClick = {},
                    modifier = Modifier.springItemEntrance(key = "artist_track_${track.id}", index = index),
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onSourcesClick = if (track.sourceCount > 1) {
                        { onSourcesClick(track) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun ArtistAvatar(
    artist: Artist,
    size: androidx.compose.ui.unit.Dp,
) {
    val shape = CircleShape
    if (artist.avatarUrl != null) {
        AsyncImage(
            model = artist.avatarUrl,
            contentDescription = stringResource(R.string.artist_avatar_cd, artist.name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

private fun Source.shortName(): String = when (this) {
    Source.SOUNDCLOUD -> "SoundCloud"
    Source.YOUTUBE -> "YouTube"
    Source.SPOTIFY -> "Spotify"
    else -> name
}

private fun Source.brandIconRes(): Int = when (this) {
    Source.SOUNDCLOUD -> R.drawable.ic_brand_soundcloud
    Source.YOUTUBE -> R.drawable.ic_brand_youtube
    Source.SPOTIFY -> R.drawable.ic_brand_spotify
    else -> R.drawable.ic_brand_soundcloud
}

@Composable
private fun SearchSuggestionList(
    suggestions: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            suggestions.take(5).forEach { suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(suggestion) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSkeletonList() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(4) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShimmerBlock(
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                    )
                    Spacer(Modifier.height(8.dp))
                    ShimmerBlock(
                        modifier = Modifier
                            .width(64.dp)
                            .height(10.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        repeat(4) {
            ShimmerTrackRow()
        }
    }
}

@Composable
private fun ShimmerTrackRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBlock(
            modifier = Modifier.size(56.dp),
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            ShimmerBlock(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(15.dp),
            )
            Spacer(Modifier.height(8.dp))
            ShimmerBlock(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .height(11.dp),
            )
        }
    }
}

@Composable
private fun ShimmerBlock(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.extraSmall,
) {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerProgress",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val highlight = MaterialTheme.colorScheme.surfaceContainerLow
    Box(
        modifier = modifier
            .clip(shape)
            .background(base),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationX = progress.value * size.width * 2f - size.width
                }
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            highlight.copy(alpha = 0.9f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
    }
}


@Composable
private fun CloudSearchHeader(compact: Boolean) {
    AnimatedVisibility(
        visible = !compact,
        enter = fadeIn(tween(180)) + expandVertically(),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        )
    }
    if (compact) {
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun CloudSourceCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CloudResultsGrid(
    tracks: List<Track>,
    localResults: List<Track>,
    artists: List<Artist>,
    featuredArtist: Artist?,
    artistTracks: List<Track>,
    artistTracksLoading: Boolean,
    downloadedIds: Set<String>,
    sourceName: String,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onTrackArtistClick: (Track) -> Unit,
    onArtistListen: (List<Track>) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onSourcesClick: (Track) -> Unit,
) {
    val gridState = rememberLazyGridState()

    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 96.dp + LocalBottomDockHeight.current,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (localResults.isNotEmpty()) {
            item(key = "cloud_local_header", span = { GridItemSpan(maxLineSpan) }) {
                BentoSectionLabel(
                    title = stringResource(R.string.search_local_section),
                    count = localResults.size,
                )
            }
            localResults.forEachIndexed { index, track ->
                item(
                    key = "cloud_local_${track.id}",
                    span = {
                        GridItemSpan(
                            if (localResults.size == 1) maxLineSpan else 1,
                        )
                    },
                ) {
                                        CloudTrackBentoCard(
                        track = track,
                        isDownloaded = track.id in downloadedIds,
                        hero = true,
                        onClick = { onTrackClick(track, localResults) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onArtistClick = { onTrackArtistClick(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onSourcesClick = if (track.sourceCount > 1) {
                            { onSourcesClick(track) }
                        } else {
                            null
                        },
                    )

                }
            }
        }

        item(key = "cloud_remote_header", span = { GridItemSpan(maxLineSpan) }) {
            BentoResultsHeader(sourceName = sourceName, count = tracks.size)
        }

        if (artists.isNotEmpty()) {
            item(key = "cloud_artists", span = { GridItemSpan(maxLineSpan) }) {
                ArtistSection(
                    artists = artists.filter { it.id != featuredArtist?.id }.take(10),
                    onArtistClick = onArtistClick,
                )
            }
        }

        if (featuredArtist != null) {
            item(key = "cloud_featured", span = { GridItemSpan(maxLineSpan) }) {
                FeaturedArtistCard(
                    artist = featuredArtist,
                    canListen = artistTracks.isNotEmpty(),
                    onOpen = { onArtistClick(featuredArtist) },
                    onListen = { onArtistListen(artistTracks) },
                )
            }
            if (artistTracksLoading || artistTracks.isNotEmpty()) {
                item(key = "cloud_artist_tracks", span = { GridItemSpan(maxLineSpan) }) {
                    ArtistTracksSection(
                        artist = featuredArtist,
                        tracks = artistTracks,
                        isLoading = artistTracksLoading,
                        downloadedIds = downloadedIds,
                        onTrackClick = onTrackClick,
                        onArtistClick = { onArtistClick(featuredArtist) },
                        onAddToPlaylist = onAddToPlaylist,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onSourcesClick = onSourcesClick,
                    )
                }
            }
        }

        tracks.forEachIndexed { index, track ->
            val hero = index == 0
            item(
                key = "cloud_track_${track.id}",
                span = { GridItemSpan(if (hero) maxLineSpan else 1) },
            ) {
                                CloudTrackBentoCard(
                    track = track,
                    isDownloaded = track.id in downloadedIds,
                    hero = true,
                    onClick = { onTrackClick(track, tracks) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onArtistClick = { onTrackArtistClick(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onSourcesClick = if (track.sourceCount > 1) {
                        { onSourcesClick(track) }
                    } else {
                        null
                    },
                )

            }
        }

        if (tracks.isNotEmpty()) {
            item(key = "cloud_load_more", span = { GridItemSpan(maxLineSpan) }) {
                LaunchedEffect(tracks.size) { onLoadMore() }
                if (isLoadingMore) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AppLoadingIndicator(size = 24.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoSectionLabel(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun BentoResultsHeader(sourceName: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.search_results, sourceName),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CloudTrackBentoCard(
    track: Track,
    isDownloaded: Boolean,
    hero: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onArtistClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onSourcesClick: (() -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.extraLarge

    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .cloudPress(interactionSource)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClickLabel = stringResource(R.string.common_play_cd),
                    onLongClickLabel = stringResource(R.string.track_actions_cd),
                    onLongClick = { menuExpanded = true },
                    onClick = onClick,
                ),
            shape = shape,
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            if (hero) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BentoArtwork(
                        track = track,
                        onMenuClick = { menuExpanded = true },
                        onPlayClick = onClick,
                        modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BentoMetaChip(
                                text = buildString {
                                    if (track.durationMs > 0) append(formatDuration(track.durationMs))
                                    if (track.genre.isNullOrBlank().not()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(track.genre)
                                    }
                                },
                            )
                            if (isDownloaded) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = stringResource(R.string.track_downloaded_cd),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Column {
                    BentoArtwork(
                        track = track,
                        onMenuClick = { menuExpanded = true },
                        onPlayClick = onClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (track.durationMs > 0) {
                                BentoMetaChip(text = formatDuration(track.durationMs))
                            }
                            if (isDownloaded) {
                                Spacer(Modifier.weight(1f))
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = stringResource(R.string.track_downloaded_cd),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.queue_play_next)) },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onPlayNext()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.queue_add)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onAddToQueue()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.playlist_add_to_cd)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onAddToPlaylist()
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
            if (onSourcesClick != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sources_sheet_title)) },
                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onSourcesClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun BentoArtwork(
    track: Track,
    onMenuClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        AsyncImage(
            model = track.artworkUrl,
            contentDescription = stringResource(R.string.track_artwork_cd, track.title),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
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
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun BentoMetaChip(text: String) {
    if (text.isBlank()) return
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
