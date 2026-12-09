package com.facet.music.core.player

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.os.SystemClock
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.facet.music.MainActivity
import com.facet.music.core.di.ApplicationScope
import com.facet.music.core.network.MediaClient
import com.facet.music.core.widget.ACTION_WIDGET_LIKE
import com.facet.music.core.widget.ACTION_WIDGET_NEXT
import com.facet.music.core.widget.ACTION_WIDGET_PREVIOUS
import com.facet.music.core.widget.ACTION_WIDGET_SEEK
import com.facet.music.core.widget.EXTRA_SEEK_FRACTION
import com.facet.music.core.widget.FacetWidgetReceiver
import com.facet.music.core.widget.WidgetArtworkStore
import com.facet.music.core.widget.WidgetFormat
import com.facet.music.core.widget.WidgetWave
import com.facet.music.core.widget.WidgetWaveSpec
import com.facet.music.core.widget.WidgetWaveSpecStore
import com.facet.music.core.widget.waveRemoteViews
import com.facet.music.core.widget.WidgetSnapshotStore
import com.facet.music.core.widget.hasWidgets
import com.facet.music.core.widget.pushWidgetState
import com.facet.music.core.widget.WidgetSnapshot
import com.facet.music.data.model.Track
import com.facet.music.core.source.PlaybackResolver
import com.facet.music.data.repository.LikedTracksRepository
import com.facet.music.data.repository.QueueRepository
import com.facet.music.data.repository.SettingsRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class MusicService : MediaSessionService() {

    @Inject
    lateinit var playbackDataSourceFactory: PlaybackDataSourceFactory

    @Inject
    lateinit var loadErrorPolicy: PlaybackLoadErrorPolicy

    @Inject
    lateinit var queueRepository: QueueRepository

    @Inject
    lateinit var playbackResolver: PlaybackResolver

    @Inject
    lateinit var likedTracksRepository: LikedTracksRepository

    @Inject
    lateinit var trackLikeManager: TrackLikeManager

    @Inject
    lateinit var equalizerController: EqualizerController

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var coordinator: PlaybackSessionCoordinator

    @Inject
    @MediaClient
    lateinit var mediaClient: OkHttpClient

    @Inject
    @ApplicationScope
    lateinit var scope: CoroutineScope

    @Volatile
    private var widgetSnapshot = WidgetSnapshot()
    private var widgetTicker: Job? = null
    private var widgetArtworkJob: Job? = null
    private var widgetLikedJob: Job? = null
    private var settingsCollectorJob: Job? = null
    private var widgetLikedTrackId: String? = null
    private var widgetArtworkTrackId: String? = null
    private var widgetFrameManager: android.appwidget.AppWidgetManager? = null
    private var widgetFrameIds: IntArray = IntArray(0)
    private var widgetFrameSpecs: Map<Int, WidgetWaveSpec> = emptyMap()
    private var widgetFrameAt = 0L
    private var widgetFrameScreenOn = true
    @Volatile
    private var widgetTrack: Track? = null
    private var widgetThemeKey = ""

    private var exoPlayer: ExoPlayer? = null
    private var standbyPlayer: ExoPlayer? = null
    private val playerDspMap = java.util.IdentityHashMap<ExoPlayer, RustLoudnessAudioProcessor>()
    private var crossfadeEngine: CrossfadeEngine? = null
    private var sessionAudioAttributes: AudioAttributes? = null
    private var sharedAudioSessionId: Int = 0
    private var mediaSession: MediaSession? = null
    private lateinit var sessionActivity: PendingIntent

    private val activePlayerListener = object : Player.Listener {
        override fun onMediaItemTransition(
            mediaItem: androidx.media3.common.MediaItem?,
            reason: Int,
        ) {
            android.util.Log.d(
                "FacetPlayback",
                "Service.onMediaItemTransition id=${mediaItem?.mediaId} reason=$reason pos=${exoPlayer?.currentPosition}",
            )
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
            ) {
                crossfadeEngine?.onUserSeekOrSkip()
            }
            mediaSession?.let(::updateLikeButton)
            exoPlayer?.let(::syncWidget)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            exoPlayer?.let(::syncWidget)
            crossfadeEngine?.onPlayingStateChanged(isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val active = exoPlayer ?: return
            if (playbackState == Player.STATE_READY) {
                loadErrorPolicy.reset(TrackMediaItem.trackOf(active.currentMediaItem)?.id)
            }
        }

        override fun onPlaybackParametersChanged(
            playbackParameters: androidx.media3.common.PlaybackParameters,
        ) {
            android.util.Log.d(
                "FacetPlayback",
                "Service.onPlaybackParametersChanged speed=${playbackParameters.speed} pitch=${playbackParameters.pitch}",
            )
            crossfadeEngine?.onUserSeekOrSkip()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            android.util.Log.d(
                "FacetPlayback",
                "Service.onPositionDiscontinuity reason=$reason ${oldPosition.mediaItemIndex}:${oldPosition.positionMs}->${newPosition.mediaItemIndex}:${newPosition.positionMs}",
            )
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT ||
                reason == Player.DISCONTINUITY_REASON_SKIP
            ) {
                crossfadeEngine?.onUserSeekOrSkip()
            }
            exoPlayer?.let(::syncWidget)
        }
    }

    private val widgetCommandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_WIDGET_LIKE -> handleWidgetLike()
                ACTION_WIDGET_SEEK -> handleWidgetSeek(
                    intent.getFloatExtra(EXTRA_SEEK_FRACTION, -1f),
                )
                ACTION_WIDGET_NEXT -> handleWidgetSkip(next = true)
                ACTION_WIDGET_PREVIOUS -> handleWidgetSkip(next = false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        coordinator.start()
        widgetSnapshot = WidgetSnapshotStore.read(this)
        ContextCompat.registerReceiver(
            this,
            widgetCommandReceiver,
            IntentFilter().apply {
                addAction(ACTION_WIDGET_LIKE)
                addAction(ACTION_WIDGET_SEEK)
                addAction(ACTION_WIDGET_NEXT)
                addAction(ACTION_WIDGET_PREVIOUS)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun handleWidgetSkip(next: Boolean) {
        scope.launch {
            withContext(Dispatchers.Main.immediate) {
                val player = mediaSession?.player ?: exoPlayer ?: return@withContext
                if (next) player.seekToNext() else player.seekToPrevious()
            }
        }
    }

    private fun handleWidgetSeek(fraction: Float) {
        if (fraction < 0f || fraction > 1f) return
        scope.launch {
            withContext(Dispatchers.Main.immediate) {
                val player = exoPlayer ?: return@withContext
                val duration = player.duration
                if (duration == C.TIME_UNSET || duration <= 0L) return@withContext
                val target = (duration * fraction).toLong().coerceIn(0L, duration)
                player.seekTo(target)
            }
        }
    }

    private fun handleWidgetLike() {
        scope.launch {
            val track = withContext(Dispatchers.Main.immediate) {
                exoPlayer?.let { TrackMediaItem.trackOf(it.currentMediaItem) }
            } ?: return@launch
            trackLikeManager.toggle(track)
            mediaSession?.let(::updateLikeButton)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        mediaSession?.let { return it }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        sessionAudioAttributes = audioAttributes

        val audioSessionId = runCatching {
            (getSystemService(android.content.Context.AUDIO_SERVICE) as? android.media.AudioManager)
                ?.generateAudioSessionId()
        }.getOrNull()?.takeIf { it > 0 } ?: 0
        sharedAudioSessionId = audioSessionId

        val silenceSkipping = androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor()
        val primaryLoudness = createConfiguredDspProcessor()
        val player = buildManagedPlayer(
            audioAttributes = audioAttributes,
            handleAudioFocus = true,
            silenceSkipping = silenceSkipping,
            loudnessNormalizer = primaryLoudness,
        )
        playerDspMap[player] = primaryLoudness

        var lastSkipSilence: Boolean? = null
        settingsCollectorJob?.cancel()
        settingsCollectorJob = scope.launch {
            settingsRepository.settings.collect { settings ->
                val eqBands = resolveEqBands(settings.equalizerPreset, settings.equalizerCustomBands)
                val skipChanged = lastSkipSilence != settings.skipSilenceEnabled
                if (skipChanged) {
                    lastSkipSilence = settings.skipSilenceEnabled
                    silenceSkipping.setEnabled(settings.skipSilenceEnabled)
                }
                withContext(Dispatchers.Main.immediate) {
                    playerDspMap.values.forEach { dsp ->
                        dsp.setEnabled(settings.loudnessNormalizationEnabled)
                        dsp.setEqualizer(settings.equalizerEnabled, eqBands)
                    }
                    if (skipChanged) {
                        exoPlayer?.let { p ->
                            if (p.skipSilenceEnabled != settings.skipSilenceEnabled) {
                                p.skipSilenceEnabled = settings.skipSilenceEnabled
                            }
                        }
                        standbyPlayer?.let { p ->
                            if (p.skipSilenceEnabled != settings.skipSilenceEnabled) {
                                p.skipSilenceEnabled = settings.skipSilenceEnabled
                            }
                        }
                    }
                }
                val themeKey = listOf(
                    settings.themeMode.name,
                    settings.amoledBlack,
                    settings.customAccentColor,
                    settings.accentEnabled,
                    settings.paletteMode,
                    settings.shapeStyle,
                    settings.serifDisplay,
                ).joinToString("|")
                if (widgetThemeKey.isNotEmpty() && themeKey != widgetThemeKey && widgetSnapshot.hasTrack) {
                    scope.launch { runCatching { pushWidgetState(this@MusicService) } }
                }
                widgetThemeKey = themeKey
            }
        }

        if (audioSessionId > 0) {
            AudioSessionBridge.set(audioSessionId)
        }

        player.addListener(activePlayerListener)
        exoPlayer = player

        val engine = CrossfadeEngine(
            scope = scope,
            activePlayer = { exoPlayer },
            acquireStandby = { ensureStandbyPlayer(audioAttributes) },
            fadeDurationMs = { settingsRepository.snapshot?.fadeMs ?: 0 },
            onHandoff = ::adoptPlayer,
            setPlayerGain = { targetPlayer, gain, rampMs ->
                val dsp = playerDspMap[targetPlayer]
                if (dsp != null && RustAudioDsp.isAvailable) {
                    dsp.setCrossfadeGain(gain, rampMs)
                } else {
                    runCatching { targetPlayer.volume = gain }
                }
            },
        )
        crossfadeEngine = engine
        engine.startWatching()

        val forwardingPlayer = wrapSessionPlayer(player)
        val session = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivity)
            .setCallback(sessionCallback)
            .setBitmapLoader(ArtworkBitmapLoader(this))
            .setMediaButtonPreferences(listOf(PlaybackSessionCommands.likeButton(false)))
            .build()
        mediaSession = session
        updateLikeButton(session)
        return session
    }

    private fun buildManagedPlayer(
        audioAttributes: AudioAttributes,
        handleAudioFocus: Boolean,
        silenceSkipping: androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor? = null,
        loudnessNormalizer: RustLoudnessAudioProcessor? = null,
    ): ExoPlayer {
        val mediaSourceFactory = DefaultMediaSourceFactory(
            playbackDataSourceFactory.cacheDataSourceFactory,
        ).setLoadErrorHandlingPolicy(loadErrorPolicy)
        val buffer = PlaybackAudioConfig.bufferProfile(
            settingsRepository.snapshot?.audioBufferProfile ?: "MEDIUM",
        )
        val processor = silenceSkipping
            ?: androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor().apply {
                setEnabled(settingsRepository.snapshot?.skipSilenceEnabled == true)
            }
        val normalizer = loudnessNormalizer ?: RustLoudnessAudioProcessor().apply {
            setEnabled(settingsRepository.snapshot?.loudnessNormalizationEnabled ?: true)
        }
        val built = ExoPlayer.Builder(this)
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        buffer.minBufferMs,
                        buffer.maxBufferMs,
                        buffer.playBufferMs,
                        buffer.rebufferMs,
                    )
                    .build(),
            )
            .setMediaSourceFactory(mediaSourceFactory)
            .setRenderersFactory(FacetRenderersFactory(this, processor, normalizer))
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(handleAudioFocus)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        if (sharedAudioSessionId > 0) {
            runCatching { built.setAudioSessionId(sharedAudioSessionId) }
        }
        return built
    }

    private fun resolveEqBands(presetName: String?, customBands: List<Float>): FloatArray {
        val isCustom = presetName.equals(EqualizerCurve.CUSTOM_PRESET, ignoreCase = true)
        val list = if (isCustom) {
            customBands
        } else {
            EqualizerCurve.bandsForPreset(EqualizerPreset.fromName(presetName))
        }
        return FloatArray(EqualizerCurve.BAND_CENTERS_HZ.size) { index ->
            list.getOrNull(index)?.coerceIn(-12f, 12f) ?: 0f
        }
    }

    private fun createConfiguredDspProcessor(): RustLoudnessAudioProcessor {
        val snap = settingsRepository.snapshot
        return RustLoudnessAudioProcessor().apply {
            setEnabled(snap?.loudnessNormalizationEnabled ?: true)
            setEqualizer(
                enabled = snap?.equalizerEnabled == true,
                bandsDb = resolveEqBands(
                    snap?.equalizerPreset,
                    snap?.equalizerCustomBands ?: EqualizerCurve.DEFAULT_CUSTOM_BANDS,
                ),
            )
        }
    }

    private fun ensureStandbyPlayer(audioAttributes: AudioAttributes): ExoPlayer {
        standbyPlayer?.let { return it }
        val normalizer = createConfiguredDspProcessor()
        return buildManagedPlayer(
            audioAttributes = audioAttributes,
            handleAudioFocus = false,
            loudnessNormalizer = normalizer,
        ).also { built ->
            playerDspMap[built] = normalizer
            standbyPlayer = built
        }
    }

    private fun wrapSessionPlayer(player: ExoPlayer): ForwardingPlayer =
        object : ForwardingPlayer(player) {
            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> true
                    Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun seekToPrevious() {
                if (player.currentPosition >= PREVIOUS_REWIND_MS || !player.hasPreviousMediaItem()) {
                    player.seekTo(0L)
                } else {
                    player.seekToPreviousMediaItem()
                }
            }
        }

    private fun adoptPlayer(outgoing: ExoPlayer, incoming: ExoPlayer) {
        val attrs = sessionAudioAttributes ?: return
        runCatching {
            outgoing.setAudioAttributes(attrs, false)
            outgoing.setHandleAudioBecomingNoisy(false)
            incoming.setAudioAttributes(attrs, true)
            incoming.setHandleAudioBecomingNoisy(true)
        }
        outgoing.removeListener(activePlayerListener)
        exoPlayer = incoming
        standbyPlayer = outgoing
        incoming.addListener(activePlayerListener)
        mediaSession?.let { session ->
            session.player = wrapSessionPlayer(incoming)
            updateLikeButton(session)
        }
        syncWidget(incoming)
    }

    private fun updateLikeButton(session: MediaSession) {
        scope.launch {
            val track = withContext(Dispatchers.Main.immediate) {
                TrackMediaItem.trackOf(session.player.currentMediaItem)
            } ?: return@launch
            val liked = runCatching {
                likedTracksRepository.isLiked(track.id).first()
            }.getOrDefault(false)
            withContext(Dispatchers.Main.immediate) {
                runCatching {
                    session.setMediaButtonPreferences(
                        listOf(PlaybackSessionCommands.likeButton(liked)),
                    )
                }
            }
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val trusted = controller.packageName == packageName ||
                controller.isTrusted ||
                session.isMediaNotificationController(controller) ||
                session.isAutomotiveController(controller) ||
                session.isAutoCompanionController(controller)
            return if (trusted) {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(PlaybackSessionCommands.LIKE)
                    .build()
                MediaSession.ConnectionResult.accept(
                    commands,
                    MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
                )
            } else {
                MediaSession.ConnectionResult.accept(
                    SessionCommands.EMPTY,
                    SAFE_CONTROLLER_COMMANDS,
                )
            }
        }

        override fun onPlaybackResumption(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            scope.launch {
                val snapshot = runCatching { queueRepository.load() }.getOrNull()
                if (snapshot == null || snapshot.tracks.isEmpty()) {
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L),
                    )
                    return@launch
                }
                val index = snapshot.currentIndex.coerceIn(0, snapshot.tracks.lastIndex)
                snapshot.tracks.forEach(playbackResolver::remember)
                val current = snapshot.tracks[index]
                val currentMime = runCatching {
                    playbackResolver.resolve(current).getOrNull()?.mimeType
                }.getOrNull()
                val items = snapshot.tracks.mapIndexed { itemIndex, track ->
                    TrackMediaItem.create(
                        track = track,
                        mimeType = if (itemIndex == index && currentMime != null) {
                            currentMime
                        } else {
                            TrackMediaItem.defaultMimeType(track)
                        },
                    )
                }
                future.set(
                    MediaSession.MediaItemsWithStartPosition(
                        items,
                        index,
                        snapshot.positionMs,
                    ),
                )
            }
            return future
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: android.os.Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand != PlaybackSessionCommands.LIKE) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            scope.launch {
                val track = withContext(Dispatchers.Main.immediate) {
                    TrackMediaItem.trackOf(session.player.currentMediaItem)
                }
                if (track != null) {
                    trackLikeManager.toggle(track)
                    updateLikeButton(session)
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (mediaSession?.player?.isPlaying != true) {
            pauseAllPlayersAndStopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun syncWidget(player: Player) {
        val item = player.currentMediaItem
        val track = TrackMediaItem.trackOf(item)
        val trackChanged = track?.id != widgetSnapshot.trackId
        pushWidget(
            WidgetSnapshot(
                trackId = track?.id.orEmpty(),
                title = item?.mediaMetadata?.title?.toString().orEmpty(),
                artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
                artworkUrl = track?.artworkUrl.orEmpty(),
                artToken = if (trackChanged) "" else widgetSnapshot.artToken,
                isPlaying = player.isPlaying,
                isLiked = if (trackChanged) false else widgetSnapshot.isLiked,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = playerDuration(player, track),
            ),
        )
        widgetTrack = track
        if (track != null) {
            observeWidgetLiked(track)
            if (trackChanged) widgetArtworkTrackId = null
            if (trackChanged || !widgetSnapshot.hasArtwork) refreshWidgetArtwork(track)
        }
        updateWidgetTicker(player)
    }

    private fun playerDuration(player: Player, track: Track?): Long {
        val current = player.duration
        return if (current != C.TIME_UNSET && current > 0L) {
            current
        } else {
            track?.durationMs ?: 0L
        }
    }

    private fun pushWidget(snapshot: WidgetSnapshot) {
        widgetSnapshot = snapshot
        WidgetSnapshotStore.write(this, snapshot)
        scope.launch { runCatching { pushWidgetState(this@MusicService) } }
    }

    private fun observeWidgetLiked(track: Track) {
        if (widgetLikedTrackId == track.id) return
        widgetLikedTrackId = track.id
        widgetLikedJob?.cancel()
        widgetLikedJob = scope.launch {
            likedTracksRepository.isLiked(track.id).collect { liked ->
                val current = widgetSnapshot
                if (current.trackId == track.id && current.isLiked != liked) {
                    pushWidget(current.copy(isLiked = liked))
                }
            }
        }
    }

    private fun refreshWidgetArtwork(track: Track) {
        if (widgetArtworkTrackId == track.id) return
        val url = track.artworkUrl?.takeIf { it.isNotBlank() } ?: return
        widgetArtworkTrackId = track.id
        widgetArtworkJob?.cancel()
        widgetArtworkJob = scope.launch {
            if (!hasWidgets(this@MusicService)) {
                widgetArtworkTrackId = null
                return@launch
            }
            val changed = runCatching {
                WidgetArtworkStore.refresh(
                    context = this@MusicService,
                    trackId = track.id,
                    artworkUrl = url,
                    client = mediaClient,
                )
            }.getOrDefault(false)
            if (changed && widgetSnapshot.trackId == track.id) {
                pushWidget(widgetSnapshot.copy(artToken = track.id))
            }
        }
    }

    private fun updateWidgetTicker(player: Player) {
        if (!player.isPlaying) {
            widgetTicker?.cancel()
            widgetTicker = null
            return
        }
        if (widgetTicker?.isActive == true) return
        widgetTicker = scope.launch {
            var ticks = 0
            while (isActive) {
                delay(WIDGET_TICK_MS)
                refreshWidgetFrameCache()
                if (widgetFrameIds.isEmpty() || !widgetFrameScreenOn) continue
                val state = withContext(Dispatchers.Main.immediate) {
                    val active = exoPlayer
                    if (active == null || !active.isPlaying) {
                        null
                    } else {
                        active.currentPosition.coerceAtLeast(0L) to playerDuration(active, null)
                    }
                } ?: break
                val current = widgetSnapshot
                val duration = if (state.second > 0L) state.second else current.durationMs
                updateWidgetWave(state.first, duration)
                ticks++
                if (ticks % FULL_SYNC_TICKS == 0) {
                    val track = widgetTrack
                    if (track != null && !current.hasArtwork) refreshWidgetArtwork(track)
                    pushWidget(
                        current.copy(
                            positionMs = state.first,
                            durationMs = duration,
                            isPlaying = true,
                        ),
                    )
                }
            }
        }
    }

    private fun refreshWidgetFrameCache() {
        val now = SystemClock.elapsedRealtime()
        if (now - widgetFrameAt < FRAME_CACHE_MS) return
        widgetFrameAt = now
        val manager = widgetFrameManager
            ?: android.appwidget.AppWidgetManager.getInstance(this)
                .also { widgetFrameManager = it }
        widgetFrameIds = manager.getAppWidgetIds(
            android.content.ComponentName(this, FacetWidgetReceiver::class.java),
        )
        widgetFrameSpecs = WidgetWaveSpecStore.read(this)
        widgetFrameScreenOn =
            getSystemService(android.os.PowerManager::class.java)?.isInteractive ?: true
    }

    private fun updateWidgetWave(positionMs: Long, durationMs: Long) {
        val manager = widgetFrameManager ?: return
        val progress = WidgetFormat.fraction(positionMs, durationMs)
        val phase = WidgetWave.phase(positionMs)
        widgetFrameIds.forEach { id ->
            val spec = widgetFrameSpecs[id] ?: return@forEach
            val bitmap = WidgetWave.render(
                context = this,
                width = spec.widthDp.dp,
                height = spec.heightDp.dp,
                progress = progress,
                phase = phase,
                amplitudeFactor = 1f,
                accent = Color(spec.accent),
                track = Color(spec.track),
            ) ?: return@forEach
            runCatching {
                manager.partiallyUpdateAppWidget(id, waveRemoteViews(this, bitmap))
            }
        }
    }

    override fun onDestroy() {
        crossfadeEngine?.stopWatching()
        crossfadeEngine = null
        widgetTicker?.cancel()
        widgetTicker = null
        widgetArtworkJob?.cancel()
        widgetArtworkJob = null
        widgetLikedJob?.cancel()
        widgetLikedJob = null
        settingsCollectorJob?.cancel()
        settingsCollectorJob = null
        runCatching { unregisterReceiver(widgetCommandReceiver) }
        standbyPlayer?.release()
        standbyPlayer = null
        exoPlayer?.release()
        playerDspMap.clear()
        exoPlayer = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val PREVIOUS_REWIND_MS = 15_000L
        const val WIDGET_TICK_MS = 250L
        const val FULL_SYNC_TICKS = 40
        const val FRAME_CACHE_MS = 1_000L

        val SAFE_CONTROLLER_COMMANDS: Player.Commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
            )
            .build()
    }
}
