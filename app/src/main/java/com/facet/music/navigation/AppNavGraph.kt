package com.facet.music.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.facet.music.core.ui.components.CloudBottomShelf
import com.facet.music.core.ui.components.DockLabels
import com.facet.music.core.ui.components.ExpressiveNavigationRail
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.facet.music.core.ui.theme.prewarmPlayerPalette
import com.facet.music.data.model.Artist
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.repository.AppSettings
import com.facet.music.feature.artist.ArtistScreen
import com.facet.music.feature.home.HomeScreen
import com.facet.music.feature.library.LibraryScreen
import com.facet.music.feature.library.LikedTracksScreen
import com.facet.music.feature.player.dismissThresholdPx
import com.facet.music.feature.player.PlayerSwipeState
import com.facet.music.feature.player.PlayerViewModel
import com.facet.music.feature.player.PlayerScreen
import com.facet.music.feature.playlist.PlaylistScreen
import com.facet.music.feature.search.SearchScreen
import com.facet.music.feature.settings.AboutSettingsScreen
import com.facet.music.feature.settings.DiagnosticsScreen
import com.facet.music.feature.settings.IntegrationsSettingsScreen
import com.facet.music.feature.settings.LanguageSettingsScreen
import com.facet.music.feature.settings.PlaybackSettingsScreen
import com.facet.music.feature.settings.PrivacySettingsScreen
import com.facet.music.feature.settings.SettingsHubScreen
import com.facet.music.feature.settings.SettingsScreen
import com.facet.music.feature.settings.ThemeStudioScreen
import com.facet.music.feature.wave.WaveScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppNavGraph(
    settings: AppSettings,
    openPlayerRequest: Boolean = false,
    onOpenPlayerHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }

    val navItems = remember(settings.tabOrder, settings.hiddenTabs) {
        val byRoute = bottomNavItems.associateBy { it.screen.route }
        settings.orderedTabs()
            .mapNotNull { byRoute[it] }
            .ifEmpty { listOf(bottomNavItems.first()) }
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(isPlayerOpen) {
        if (isPlayerOpen) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val showBottomBar by remember {
        derivedStateOf {
            val route = navBackStackEntry?.destination?.route
            val settingsRoute = route == Screen.Settings.route || route?.startsWith("settings/") == true
            !isPlayerOpen &&
                !settingsRoute &&
                route != Screen.ThemeStudio.route &&
                route != Screen.Import.route &&
                route != Screen.LikedTracks.route &&
                route != Screen.Playlist.route &&
                route != Screen.Artist.route &&
                route != Screen.ArtistDetail.route
        }
    }

    val isLikedTracksScreen =
        navBackStackEntry?.destination?.route == Screen.LikedTracks.route

    val selectedRoute by remember {
        derivedStateOf {
            val route = when (val current = navBackStackEntry?.destination?.route) {
                Screen.Import.route -> Screen.Library.route
                else -> current
            }
            navItems.firstOrNull { item -> item.screen.route == route }
                ?.screen?.route
        }
    }

    val playerViewModel: PlayerViewModel = hiltViewModel()
    val playerState by playerViewModel.playerState.collectAsState()
    val currentTrack = playerState.currentTrack

    var lastTrack by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(currentTrack) {
        if (currentTrack != null) lastTrack = currentTrack
    }
    val miniTrack = currentTrack ?: lastTrack

    LaunchedEffect(openPlayerRequest, miniTrack) {
        if (openPlayerRequest && miniTrack != null) {
            isPlayerOpen = true
            onOpenPlayerHandled()
        }
    }
    LaunchedEffect(openPlayerRequest) {
        if (openPlayerRequest) {
            delay(2000L)
            onOpenPlayerHandled()
        }
    }

    var isMiniPlayerDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(currentTrack) {
        if (currentTrack != null) isMiniPlayerDismissed = false
    }

    val onTabSelect: (BottomNavItem) -> Unit = remember(navController) {
        { item ->
            val current = navController.currentDestination?.route
            val popped = current != item.screen.route &&
                navController.popBackStack(item.screen.route, inclusive = false)
            if (!popped && current != item.screen.route) {
                navController.navigate(item.screen.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
    val onMiniPlayerExpand: () -> Unit = remember {
        { isPlayerOpen = true }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val playerSwipe = remember { PlayerSwipeState(scope) }
    val flowSheet = LocalFacetStyle.current.family == ThemeFamily.FLOW

    val playerVisibleState = remember { MutableTransitionState(false) }
    SideEffect { playerVisibleState.targetState = isPlayerOpen }

    fun openArtist(artist: Artist) {
        navController.navigate(
            Screen.ArtistDetail.createRoute(artist.source, artist.url, artist.name),
        )
    }

    fun openArtist(track: Track) {
        val url = track.artistUrl
        if (url != null && (track.source == Source.YOUTUBE || track.source == Source.SOUNDCLOUD)) {
            navController.navigate(
                Screen.ArtistDetail.createRoute(track.source, url, track.artist),
            )
        } else {
            navController.navigate(Screen.Artist.createRoute(track.artist))
        }
    }

    fun openPlayer(track: Track, queue: List<Track> = listOf(track)) {
        scope.launch { prewarmPlayerPalette(context, track.artworkUrl) }
        playerViewModel.playTrackWithQueue(track, queue)
        isPlayerOpen = true
    }

    val density = LocalDensity.current
    var navBarHeightPx by remember { mutableStateOf(0) }
    val navBarHeight = with(density) { navBarHeightPx.toDp() }
    val navigationBarInset = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    val showMiniPlayer = (showBottomBar || (isLikedTracksScreen && !isPlayerOpen)) &&
        miniTrack != null &&
        (navBarHeightPx > 0 || isLikedTracksScreen) &&
        !isMiniPlayerDismissed

    val wideLayout = LocalConfiguration.current.screenWidthDp >= 600
    val glassState = remember { HazeState() }
    val bottomDockHeight = navBarHeight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        CompositionLocalProvider(LocalBottomDockHeight provides bottomDockHeight) {
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = if (wideLayout) 80.dp else 0.dp)
                    .hazeSource(glassState),
                enterTransition = { tabEnterTransition(navItems) },
                exitTransition = { tabExitTransition(navItems) },
                popEnterTransition = { tabEnterTransition(navItems) },
                popExitTransition = { tabExitTransition(navItems) },
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        sections = settings.orderedHomeSections(),
                        heroStyle = settings.homeHeroStyle,
                        showWavePromo = settings.homeShowWavePromo,
                        onSettingsClick = { navController.navigate(Screen.Settings.route) },
                        onWaveClick = {
                            navController.navigate(Screen.Wave.route) {
                                popUpTo(Screen.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable(Screen.Search.route) {
                    SearchScreen(
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onArtistClick = { artist -> openArtist(artist) },
                        onTrackArtistClick = { track -> openArtist(track) },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                    )
                }
                composable(Screen.Library.route) {
                    LibraryScreen(
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onImportClick = { navController.navigate(Screen.Import.route) },
                        onOpenSearch = {
                            navController.navigate(Screen.Search.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onPlaylistClick = { playlistId ->
                            navController.navigate(Screen.Playlist.createRoute(playlistId))
                        },
                        onLikedTracksClick = {
                            navController.navigate(Screen.LikedTracks.route)
                        },
                        onArtistClick = { track -> openArtist(track) },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                    )
                }
                composable(Screen.Import.route) {
                    com.facet.music.feature.imports.ImportScreen(
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Screen.LikedTracks.route) {
                    LikedTracksScreen(
                        onBack = { navController.popBackStack() },
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onOpenSearch = {
                            navController.navigate(Screen.Search.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onArtistClick = { track -> openArtist(track) },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                        bottomInset = bottomDockHeight,
                    )
                }
                composable(
                    route = Screen.Playlist.route,
                    arguments = listOf(
                        navArgument(Screen.Playlist.ARG_ID) { type = NavType.LongType },
                    ),
                ) {
                    PlaylistScreen(
                        onBack = { navController.popBackStack() },
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onArtistClick = { track -> openArtist(track) },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                    )
                }
                composable(
                    route = Screen.Artist.route,
                    arguments = listOf(
                        navArgument(Screen.Artist.ARG_NAME) { type = NavType.StringType },
                    ),
                ) {
                    ArtistScreen(
                        onBack = { navController.popBackStack() },
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onArtistClick = { artist -> openArtist(artist) },
                        onTrackArtistClick = { track -> openArtist(track) },
                        onWaveClick = { artist ->
                            playerViewModel.startWaveFromArtist(artist)
                            isPlayerOpen = true
                        },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                    )
                }
                composable(
                    route = Screen.ArtistDetail.route,
                    arguments = listOf(
                        navArgument(Screen.ArtistDetail.ARG_SOURCE) { type = NavType.StringType },
                        navArgument(Screen.ArtistDetail.ARG_URL) { type = NavType.StringType },
                        navArgument(Screen.ArtistDetail.ARG_NAME) {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                    ),
                ) {
                    ArtistScreen(
                        onBack = { navController.popBackStack() },
                        onTrackClick = { track, queue -> openPlayer(track, queue) },
                        onArtistClick = { artist -> openArtist(artist) },
                        onTrackArtistClick = { track -> openArtist(track) },
                        onWaveClick = { artist ->
                            playerViewModel.startWaveFromArtist(artist)
                            isPlayerOpen = true
                        },
                        onPlayNext = { track -> playerViewModel.playNext(track) },
                        onAddToQueue = { track -> playerViewModel.addToQueue(track) },
                    )
                }
                composable(Screen.Wave.route) {
                    WaveScreen(onArtistClick = { track -> openArtist(track) })
                }
                composable(Screen.Settings.route) {
                    SettingsHubScreen(
                        onBack = { navController.popBackStack() },
                        onOpenStudio = { navController.navigate(Screen.ThemeStudio.route) },
                        onOpenLanguage = { navController.navigate(Screen.SettingsLanguage.route) },
                        onOpenPlayback = { navController.navigate(Screen.SettingsPlayback.route) },
                        onOpenIntegrations = { navController.navigate(Screen.SettingsIntegrations.route) },
                        onOpenPrivacy = { navController.navigate(Screen.SettingsPrivacy.route) },
                        onOpenDiagnostics = { navController.navigate(Screen.SettingsDiagnostics.route) },
                        onOpenAbout = { navController.navigate(Screen.SettingsAbout.route) },
                        onOpenAdvanced = { navController.navigate(Screen.SettingsAdvanced.route) },
                    )
                }
                composable(Screen.SettingsLanguage.route) {
                    LanguageSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.SettingsPlayback.route) {
                    PlaybackSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.SettingsIntegrations.route) {
                    IntegrationsSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAdvanced = { navController.navigate(Screen.SettingsAdvanced.route) },
                    )
                }
                composable(Screen.SettingsPrivacy.route) {
                    PrivacySettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenDiagnostics = { navController.navigate(Screen.SettingsDiagnostics.route) },
                    )
                }
                composable(Screen.SettingsDiagnostics.route) {
                    DiagnosticsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.SettingsAbout.route) {
                    AboutSettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(Screen.SettingsAdvanced.route) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenStudio = { navController.navigate(Screen.ThemeStudio.route) },
                    )
                }
                composable(Screen.ThemeStudio.route) {
                    ThemeStudioScreen(onBack = { navController.popBackStack() })
                }
            }
        }

        if (wideLayout) {
            ExpressiveNavigationRail(
                items = navItems,
                selectedRoute = selectedRoute,
                onSelect = onTabSelect,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        SharedTransitionLayout(
            modifier = Modifier.fillMaxSize(),
        ) {
            val sharedScope = this
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = (showBottomBar && !wideLayout) || showMiniPlayer,
                    enter = fadeIn(animationSpec = Motion.effectsDefault()) + scaleIn(
                        initialScale = 0.96f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                        animationSpec = Motion.spatialDefault(),
                    ),
                    exit = fadeOut(animationSpec = Motion.effectsDefault()) + scaleOut(
                        targetScale = 0.96f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                        animationSpec = Motion.spatialDefault(),
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { size -> navBarHeightPx = size.height },
                ) {
                    val animatedScope = this
                    val coverModifier = with(sharedScope) {
                        Modifier.sharedElement(
                            rememberSharedContentState(PlayerCoverSharedKey),
                            animatedVisibilityScope = animatedScope,
                            boundsTransform = { _, _ -> Motion.spatialDefault<Rect>() },
                        )
                    }
                    CloudBottomShelf(
                        items = navItems,
                        selectedRoute = selectedRoute,
                        onSelect = onTabSelect,
                        labels = when (settings.dockLabels) {
                            AppSettings.LABELS_NEVER -> DockLabels.NEVER
                            AppSettings.LABELS_SELECTED -> DockLabels.SELECTED
                            else -> DockLabels.ALWAYS
                        },
                        showDock = showBottomBar && !wideLayout,
                        showMiniPlayer = showMiniPlayer,
                        track = miniTrack,
                        isPlaying = playerState.isPlaying,
                        isBuffering = playerState.isBuffering || playerState.isLoading,
                        onExpandClick = onMiniPlayerExpand,
                        onPlayPauseClick = { playerViewModel.togglePlayPause() },
                        onNext = { playerViewModel.playNext() },
                        onPrevious = { playerViewModel.playPrevious(force = true) },
                        onCloseClick = {
                            isMiniPlayerDismissed = true
                            playerViewModel.clearQueue()
                        },
                        currentFraction = { playerViewModel.currentFraction() },
                        coverModifier = coverModifier,
                        showClose = settings.miniPlayerClose,
                        showProgress = settings.miniPlayerProgress,
                        attached = settings.dockStyle == AppSettings.DOCK_ATTACHED,
                        hazeState = glassState,
                    )
                }

                val playerEnter = if (flowSheet) {
                    slideInVertically(
                        animationSpec = spring(stiffness = 1500f, dampingRatio = 0.5f),
                    ) { it } + fadeIn(tween(120))
                } else {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = Motion.EnterMillis,
                            easing = Motion.EmphasizedDecelerate,
                        ),
                    )
                }
                val playerExit = if (flowSheet) {
                    slideOutVertically(animationSpec = tween(220)) { it } + fadeOut(tween(160))
                } else {
                    fadeOut(
                        animationSpec = tween(
                            durationMillis = Motion.ExitMillis,
                            easing = Motion.EmphasizedAccelerate,
                        ),
                    )
                }
                if (flowSheet) {
                    if (isPlayerOpen) {
                        ModalBottomSheet(
                            onDismissRequest = { isPlayerOpen = false },
                            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                            dragHandle = { BottomSheetDefaults.DragHandle() },
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                        ) {
                            PlayerScreen(
                                onBack = { isPlayerOpen = false },
                                onFindOnYouTube = { track ->
                                    playerViewModel.findOnYouTube(track)
                                    isPlayerOpen = false
                                    navController.navigate(Screen.Search.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onArtistClick = { track ->
                                    isPlayerOpen = false
                                    openArtist(track)
                                },
                                viewModel = playerViewModel,
                                swipeState = playerSwipe,
                            )
                        }
                    }
                } else {
                AnimatedVisibility(
                    visibleState = playerVisibleState,
                    enter = playerEnter,
                    exit = playerExit,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val animatedScope = this
                    val coverModifier = with(sharedScope) {
                        Modifier.sharedElement(
                            rememberSharedContentState(PlayerCoverSharedKey),
                            animatedVisibilityScope = animatedScope,
                            boundsTransform = { _, _ -> Motion.spatialDefault<Rect>() },
                        )
                    }
                    val foregroundModifier = with(sharedScope) {
                        Modifier
                            .renderInSharedTransitionScopeOverlay(
                                renderInOverlay = {
                                    !isPlayerOpen || animatedScope.transition.isRunning
                                },
                                zIndexInOverlay = 1f,
                            )
                            .then(
                                with(animatedScope) {
                                    Modifier.animateEnterExit(enter = playerEnter, exit = playerExit)
                                },
                            )
                    }
                    PlayerScreen(
                        onBack = { isPlayerOpen = false },
                        onFindOnYouTube = { track ->
                            playerViewModel.findOnYouTube(track)
                            isPlayerOpen = false
                            navController.navigate(Screen.Search.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onArtistClick = { track ->
                            isPlayerOpen = false
                            openArtist(track)
                        },
                        viewModel = playerViewModel,
                        coverModifier = coverModifier,
                        foregroundModifier = foregroundModifier,
                        isClosing = !isPlayerOpen,
                        swipeState = playerSwipe,
                    )
                }
                }
            }
        }
    }

    PredictiveBackHandler(enabled = isPlayerOpen && !flowSheet) { progressFlow ->
        playerSwipe.beginDrag()
        try {
            progressFlow.collect { event ->
                val height = playerSwipe.screenHeightPx
                if (height > 0f) {
                    playerSwipe.dragTo(event.progress * height * 0.9f)
                }
            }
        } finally {
            if (!playerSwipe.isDismissed) {
                val height = playerSwipe.screenHeightPx
                val passed = playerSwipe.offsetPx >
                    dismissThresholdPx(height, density, settings.dismissSensitivity)
                if (passed) {
                    playerSwipe.dismiss()
                    isPlayerOpen = false
                } else {
                    playerSwipe.settle()
                }
            }
        }
    }
}

private const val PlayerCoverSharedKey = "player-cover"

private fun NavBackStackEntry.tabIndex(items: List<BottomNavItem>): Int =
    items.indexOfFirst { item ->
        destination.hierarchy.any { it.route == item.screen.route }
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabDirection(
    items: List<BottomNavItem>,
): Int {
    val from = initialState.tabIndex(items)
    val to = targetState.tabIndex(items)
    if (from < 0 || to < 0 || from == to) return 0
    return if (to > from) 1 else -1
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnterTransition(
    items: List<BottomNavItem>,
): EnterTransition {
    val direction = tabDirection(items)
    if (direction == 0) {
        return fadeIn(animationSpec = Motion.effectsDefault()) + scaleIn(
            initialScale = 0.95f,
            animationSpec = Motion.nav(),
        )
    }
    return slideInHorizontally(
        initialOffsetX = { width -> direction * width / 2 },
        animationSpec = Motion.nav(),
    ) + scaleIn(
        initialScale = 0.92f,
        animationSpec = Motion.nav(),
    ) + fadeIn(
        animationSpec = Motion.effectsDefault(),
    )
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExitTransition(
    items: List<BottomNavItem>,
): ExitTransition {
    val direction = tabDirection(items)
    if (direction == 0) {
        return fadeOut(animationSpec = Motion.effectsFast()) + scaleOut(
            targetScale = 0.98f,
            animationSpec = Motion.nav(),
        )
    }
    return slideOutHorizontally(
        targetOffsetX = { width -> -direction * width / 2 },
        animationSpec = Motion.nav(),
    ) + scaleOut(
        targetScale = 0.95f,
        animationSpec = Motion.spatialDefault(),
    ) + fadeOut(
        animationSpec = Motion.effectsDefault(),
    )
}
