package com.facet.music.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.facet.music.R
import com.facet.music.core.ui.components.DockAwareSnackbarHost
import com.facet.music.core.download.DownloadState
import com.facet.music.core.import.ImportError
import com.facet.music.core.spotify.SpotifyPlaylistSummary
import com.facet.music.core.import.ImportedPlaylist
import com.facet.music.core.ui.components.AddToPlaylistSheet
import com.facet.music.core.ui.components.AppLoadingIndicator
import com.facet.music.core.ui.components.CollectionChipCard
import com.facet.music.core.ui.components.CollectionSummary
import com.facet.music.core.ui.components.PlaylistCover
import com.facet.music.core.ui.components.PlaylistListRow
import com.facet.music.core.ui.components.PlaylistTile
import com.facet.music.core.ui.components.SectionHeader
import com.facet.music.core.ui.components.TrackCard
import com.facet.music.core.ui.theme.CloudReveal
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.springItemEntrance
import com.facet.music.core.ui.components.TrackDownloadButton
import com.facet.music.data.model.Playlist
import com.facet.music.data.model.Track
import com.facet.music.data.repository.AppSettings
import com.facet.music.data.model.toTrack
import com.facet.music.navigation.LocalBottomDockHeight
import kotlinx.coroutines.launch

private enum class LibraryFilter { ALL, LIKED, PLAYLISTS, DOWNLOADED }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    onTrackClick: (Track, List<Track>) -> Unit,
    onOpenSearch: () -> Unit,
    onPlaylistClick: (Long) -> Unit,
    onArtistClick: (Track) -> Unit,
    onLikedTracksClick: () -> Unit,
    onPlayNext: (Track) -> Boolean,
    onAddToQueue: (Track) -> Boolean,
    onImportClick: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val likedTracks by viewModel.likedTracks.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val downloadedIds by viewModel.downloadedIds.collectAsState()
    val downloadStates by viewModel.downloadStates.collectAsState()
    val downloadError by viewModel.downloadError.collectAsState()
    val likeError by viewModel.likeError.collectAsState()
    val playlistError by viewModel.playlistError.collectAsState()
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val spotifyConnected by viewModel.spotifyConnected.collectAsState()
    val spotifyPlaylists by viewModel.spotifyPlaylists.collectAsState()
    val spotifyLoading by viewModel.spotifyLoading.collectAsState()
    val spotifyError by viewModel.spotifyError.collectAsState()
    val spotifyLikesImported by viewModel.spotifyLikesImported.collectAsState()
    val spotifyLikesLoading by viewModel.spotifyLikesLoading.collectAsState()
    val spotifyLikesError by viewModel.spotifyLikesError.collectAsState()
    val importState by viewModel.importState.collectAsState()
    val importError by viewModel.importError.collectAsState()
    val importSuccess by viewModel.importSuccess.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Track?>(null) }
    var playlistTrack by remember { mutableStateOf<Track?>(null) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var importLink by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var newPlaylistName by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(LibraryFilter.ALL) }

    val showImportFab = !appSettings.importCompleted &&
        playlists.isEmpty() &&
        likedTracks.isEmpty()
    val showSpotifyImport = spotifyConnected && !appSettings.spotifyLikesImported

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

    LaunchedEffect(spotifyLikesImported) {
        val count = spotifyLikesImported ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = if (count > 0) {
                context.getString(R.string.library_import_likes_done, count)
            } else {
                context.getString(R.string.library_import_likes_empty)
            },
            duration = SnackbarDuration.Short,
        )
        viewModel.consumeSpotifyLikesResult()
    }

    LaunchedEffect(spotifyLikesError) {
        if (!spotifyLikesError) return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = context.getString(R.string.library_import_likes_error),
            duration = SnackbarDuration.Short,
        )
        viewModel.consumeSpotifyLikesError()
    }

    LaunchedEffect(downloadError) {
        val message = downloadError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumeDownloadError()
    }

    LaunchedEffect(likeError) {
        val message = likeError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumeLikeError()
    }

    LaunchedEffect(playlistError) {
        val message = playlistError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumePlaylistError()
    }

    val importErrorMessage = importError?.let { error -> stringResource(importErrorRes(error)) }
    LaunchedEffect(importErrorMessage) {
        val message = importErrorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumeImportError()
    }

    val importSuccessMessage = importSuccess?.let { name ->
        stringResource(R.string.import_success, name)
    }
    LaunchedEffect(importSuccessMessage) {
        val message = importSuccessMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumeImportSuccess()
    }

    val spotifyErrorMessage = stringResource(R.string.spotify_import_failed)
    LaunchedEffect(spotifyError) {
        if (!spotifyError) return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = spotifyErrorMessage,
            duration = SnackbarDuration.Short,
        )
        viewModel.consumeSpotifyError()
    }

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { DockAwareSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            newPlaylistName = ""
                            showCreateDialog = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.playlist_create),
                        )
                    }
                    IconButton(onClick = onImportClick) {
                        Icon(
                            imageVector = Icons.Rounded.AddLink,
                            contentDescription = stringResource(R.string.library_import_short),
                        )
                    }
                },
                scrollBehavior = topBarScrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showImportFab,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.9f,
                    animationSpec = tween(180),
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    targetScale = 0.9f,
                    animationSpec = tween(140),
                ),
            ) {
                ExtendedFloatingActionButton(
                    onClick = onImportClick,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AddLink,
                            contentDescription = null,
                        )
                    },
                    text = { Text(stringResource(R.string.import_entry)) },
                    modifier = Modifier.padding(
                        end = 4.dp,
                        bottom = LocalBottomDockHeight.current + 12.dp,
                    ),
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = (if (showImportFab) 96.dp else 28.dp) + LocalBottomDockHeight.current,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "library_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val filters = listOf(
                        LibraryFilter.ALL to R.string.library_filter_all,
                        LibraryFilter.LIKED to R.string.library_filter_liked,
                        LibraryFilter.PLAYLISTS to R.string.library_tab_playlists,
                        LibraryFilter.DOWNLOADED to R.string.library_tab_downloaded,
                    )
                    items(filters, key = { it.first.name }) { (filter, labelRes) ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            shape = CircleShape,
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL) {
                item(key = "library_dashboard") {
                    CloudReveal(index = 0) {
                        LibraryCollectionDashboard(
                            likedTracks = likedTracks,
                            likedSubtitle = likedTracksSubtitle(likedTracks),
                            downloadedCount = downloadedTracks.size,
                            onLikedClick = onLikedTracksClick,
                            onLikedPlay = {
                                likedTracks.firstOrNull()?.let { onTrackClick(it, likedTracks) }
                            },
                            onDownloadedClick = { selectedFilter = LibraryFilter.DOWNLOADED },
                        )
                    }
                }
            } else if (selectedFilter == LibraryFilter.LIKED) {
                item(key = "library_favorites") {
                    CloudReveal(index = 0) {
                        LibraryFavoritesHero(
                            likedTracks = likedTracks,
                            subtitle = likedTracksSubtitle(likedTracks),
                            onClick = onLikedTracksClick,
                            onPlay = {
                                likedTracks.firstOrNull()?.let { onTrackClick(it, likedTracks) }
                            },
                        )
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.LIKED) {
                if (likedTracks.isNotEmpty()) {
                    val previewLimit = if (selectedFilter == LibraryFilter.LIKED) 30 else 5
                    val previewTracks = likedTracks.take(previewLimit)
                    item(key = "library_recent_likes_header") {
                        SectionHeader(
                            title = stringResource(R.string.library_recent_likes),
                            actionLabel = if (likedTracks.size > previewLimit) {
                                stringResource(R.string.library_see_all)
                            } else {
                                null
                            },
                            onAction = if (likedTracks.size > previewLimit) onLikedTracksClick else null,
                        )
                    }
                    itemsIndexed(
                        items = previewTracks,
                        key = { _, track -> "liked_preview_${track.id}" },
                    ) { index, track ->
                        TrackCard(
                            track = track,
                            onClick = { onTrackClick(track, likedTracks) },
                            isDownloaded = track.id in downloadedIds,
                            onAddToPlaylist = { playlistTrack = track },
                            onArtistClick = { onArtistClick(track) },
                            onPlayNext = { handlePlayNext(track) },
                            onAddToQueue = { handleAddToQueue(track) },
                            modifier = Modifier
                                .animateItem(placementSpec = Motion.expressiveEnter())
                                .springItemEntrance(key = "liked_preview_${track.id}", index = index),
                        )
                    }
                }
            }

            if (showSpotifyImport && selectedFilter == LibraryFilter.ALL) {
                item(key = "library_import_likes") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        AssistChip(
                            onClick = { viewModel.importSpotifyLikes() },
                            enabled = !spotifyLikesLoading,
                            shape = CircleShape,
                            label = { Text(stringResource(R.string.library_import_likes)) },
                            leadingIcon = {
                                if (spotifyLikesLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS) {
                item(key = "library_playlists_header") {
                    SectionHeader(
                        title = stringResource(R.string.library_tab_playlists),
                        actionLabel = stringResource(R.string.library_import_short),
                        actionIcon = Icons.Rounded.AddLink,
                        onAction = onImportClick,
                        secondaryActionIcon = Icons.Rounded.Add,
                        secondaryActionContentDescription = stringResource(R.string.playlist_create),
                        onSecondaryAction = {
                            newPlaylistName = ""
                            showCreateDialog = true
                        },
                    )
                }

                if (playlists.isEmpty()) {
                    item(key = "library_playlists_empty") {
                        PlaylistsEmptyCard(
                            onCreate = {
                                newPlaylistName = ""
                                showCreateDialog = true
                            },
                            onImport = onImportClick,
                        )
                    }
                } else {
                    itemsIndexed(
                        items = playlists,
                        key = { _, playlist -> "playlist_${playlist.id}" },
                    ) { _, playlist ->
                        PlaylistListRow(
                            playlistName = playlist.name,
                            coverUrl = playlist.coverUrl,
                            trackCount = playlist.trackCount,
                            onClick = { onPlaylistClick(playlist.id) },
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                if (spotifyConnected) {
                    item(key = "library_spotify_header") {
                        SectionHeader(
                            title = stringResource(R.string.spotify_import_row),
                            actionIcon = Icons.Rounded.Refresh,
                            onAction = viewModel::refreshSpotifyPlaylists,
                        )
                    }
                    item(key = "library_spotify_row") {
                        when {
                            spotifyLoading -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppLoadingIndicator(size = 28.dp)
                            }
                            spotifyPlaylists.isEmpty() -> Text(
                                text = stringResource(R.string.spotify_import_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            else -> Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                spotifyPlaylists.forEach { playlist ->
                                    SpotifyPlaylistTile(
                                        playlist = playlist,
                                        onClick = { viewModel.importSpotifyPlaylist(playlist.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.DOWNLOADED) {
                item(key = "library_downloaded_header") {
                    SectionHeader(
                        title = stringResource(R.string.library_tab_downloaded),
                    )
                }

                if (downloadedTracks.isEmpty()) {
                    item(key = "library_downloaded_empty") {
                        DownloadsEmptyCard(onOpenSearch = onOpenSearch)
                    }
                } else {
                    val downloadedQueue = downloadedTracks.map { it.toTrack() }
                    itemsIndexed(
                        items = downloadedQueue,
                        key = { _, track -> track.id },
                    ) { _, track ->
                        LibraryDownloadBentoCard(
                            track = track,
                            onClick = { onTrackClick(track, downloadedQueue) },
                            onAddToPlaylist = { playlistTrack = track },
                            onArtistClick = { onArtistClick(track) },
                            onPlayNext = { handlePlayNext(track) },
                            onAddToQueue = { handleAddToQueue(track) },
                            onDelete = { pendingDelete = track },
                        )
                    }
                }
            }
        }

        pendingDelete?.let { track ->
            DeleteDownloadDialog(
                title = track.title,
                onConfirm = {
                    viewModel.removeDownload(track.id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null },
            )
        }
    }

    if (showImportDialog) {
        ImportLinkDialog(
            link = importLink,
            onLinkChange = { importLink = it },
            onConfirm = {
                showImportDialog = false
                viewModel.startImport(importLink)
            },
            onDismiss = { showImportDialog = false },
        )
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            name = newPlaylistName,
            onNameChange = { newPlaylistName = it },
            onConfirm = {
                viewModel.createPlaylist(newPlaylistName)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    when (val state = importState) {
        PlaylistImportState.Idle -> Unit
        PlaylistImportState.Loading -> ImportProgressDialog(
            text = stringResource(R.string.import_link_loading),
        )
        PlaylistImportState.Saving -> ImportProgressDialog(
            text = stringResource(R.string.import_link_saving),
        )
        is PlaylistImportState.Preview -> ImportPreviewDialog(
            playlist = state.playlist,
            onConfirm = viewModel::confirmImport,
            onDismiss = viewModel::cancelImport,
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
private fun likedTracksSubtitle(tracks: List<Track>): String {
    val count = pluralStringResource(R.plurals.track_count, tracks.size, tracks.size)
    val totalMs = tracks.sumOf { it.durationMs }
    return if (totalMs > 0L) "$count · ${formatTotalDuration(totalMs)}" else count
}

@Composable
private fun formatTotalDuration(ms: Long): String {
    val totalMinutes = ms / 60_000L
    val hours = (totalMinutes / 60).toInt()
    val minutes = (totalMinutes % 60).toInt()
    return if (hours > 0) {
        stringResource(R.string.duration_hours_minutes, hours, minutes)
    } else {
        stringResource(R.string.duration_minutes, minutes)
    }
}

@Composable
private fun PlaylistsEmptyCard(
    onCreate: () -> Unit,
    onImport: () -> Unit,
) {
    Surface(
        onClick = onCreate,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.playlist_create),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.playlist_empty_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onImport) {
                Text(stringResource(R.string.library_import_short))
            }
        }
    }
}

@Composable
private fun DownloadsEmptyCard(onOpenSearch: () -> Unit) {
    Surface(
        onClick = onOpenSearch,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.library_downloaded_empty_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.library_downloaded_empty_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SpotifyPlaylistTile(
    playlist: SpotifyPlaylistSummary,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick),
    ) {
        PlaylistCover(
            name = playlist.name,
            coverUrl = playlist.coverUrl,
            modifier = Modifier.size(132.dp),
            corner = 16.dp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(
                R.plurals.track_count,
                playlist.trackCount,
                playlist.trackCount,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DeleteDownloadDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_delete_title)) },
        text = { Text(stringResource(R.string.library_delete_message, title)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.library_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.library_delete_cancel)) }
        },
    )
}

@Composable
private fun CreatePlaylistDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.playlist_create_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.playlist_create_name)) },
                placeholder = { Text(stringResource(R.string.playlist_default_name)) },
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.playlist_create_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.playlist_create_cancel))
            }
        },
    )
}

@Composable
private fun ImportLinkDialog(
    link: String,
    onLinkChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_link_title)) },
        text = {
            OutlinedTextField(
                value = link,
                onValueChange = onLinkChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.import_link_label)) },
                placeholder = { Text(stringResource(R.string.import_link_hint)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (link.isNotBlank()) onConfirm() },
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = link.isNotBlank()) {
                Text(stringResource(R.string.import_link_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.import_link_cancel)) }
        },
    )
}

@Composable
private fun ImportProgressDialog(text: String) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text) },
        text = {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {},
    )
}

@Composable
private fun ImportPreviewDialog(
    playlist: ImportedPlaylist,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_preview_title)) },
        text = {
            Column {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.track_count,
                        playlist.tracks.size,
                        playlist.tracks.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                playlist.tracks.take(PREVIEW_TRACK_COUNT).forEach { track ->
                    Text(
                        text = stringResource(
                            R.string.import_track_line,
                            track.title,
                            track.artist,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.import_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.import_link_cancel)) }
        },
    )
}

private fun importErrorRes(error: ImportError): Int = when (error) {
    ImportError.EMPTY_LINK -> R.string.import_error_empty
    ImportError.UNSUPPORTED_LINK -> R.string.import_error_unsupported
    ImportError.YANDEX_UNSUPPORTED -> R.string.import_error_yandex
    ImportError.SPOTIFY_NOT_CONFIGURED -> R.string.import_error_spotify_keys
    ImportError.SOUNDCLOUD_CLIENT_ID_REQUIRED -> R.string.import_error_soundcloud_client
    ImportError.EMPTY_PLAYLIST -> R.string.import_error_empty_playlist
    ImportError.NETWORK -> R.string.import_error_network
    ImportError.SAVE_FAILED -> R.string.import_error_save
}

private const val PREVIEW_TRACK_COUNT = 10

private const val PLAYLIST_GRID_COLUMNS = 2

@Composable
private fun LibraryCollectionDashboard(
    likedTracks: List<Track>,
    likedSubtitle: String,
    downloadedCount: Int,
    onLikedClick: () -> Unit,
    onLikedPlay: () -> Unit,
    onDownloadedClick: () -> Unit,
) {
    val coverUrl = likedTracks.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            onClick = onLikedClick,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .weight(1.25f)
                .height(124.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    0.0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                    1.0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.80f),
                                ),
                            ),
                    )
                }
                val fg = if (coverUrl != null) androidx.compose.ui.graphics.Color.White
                else MaterialTheme.colorScheme.onPrimaryContainer
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        if (likedTracks.isNotEmpty()) {
                            FilledIconButton(
                                onClick = onLikedPlay,
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f),
                                    contentColor = androidx.compose.ui.graphics.Color.Black,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.common_play_cd),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.library_favorites),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = likedSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onDownloadedClick,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .weight(0.95f)
                .height(124.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.library_tab_downloaded),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.track_count,
                            downloadedCount,
                            downloadedCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryFavoritesHero(
    likedTracks: List<Track>,
    subtitle: String,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    val coverUrl = likedTracks.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                if (coverUrl != null) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.34f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.library_favorites),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (likedTracks.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = onPlay,
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.common_play_cd),
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryDownloadBentoCard(
    track: Track,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onArtistClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .cloudPress(interactionSource)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onLongClickLabel = stringResource(R.string.track_actions_cd),
                    onLongClick = { menuExpanded = true },
                    onClick = onClick,
                ),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = stringResource(
                            R.string.track_artwork_cd,
                            track.title,
                        ),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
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
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.library_downloaded_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.track_actions_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_delete_title)) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}
