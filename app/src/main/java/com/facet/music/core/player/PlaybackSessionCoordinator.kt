package com.facet.music.core.player

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.facet.music.core.analytics.AnalyticsEvents
import com.facet.music.core.analytics.AnalyticsTracker
import com.facet.music.core.di.ApplicationScope
import com.facet.music.core.network.ConnectivityObserver
import com.facet.music.core.wave.WaveOutcome
import com.facet.music.data.model.Track
import com.facet.music.data.repository.PlayHistoryRepository
import com.facet.music.data.repository.QueueRepository
import com.facet.music.data.repository.TasteContext
import com.facet.music.data.repository.TasteRepository
import com.facet.music.data.repository.WaveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackSessionCoordinator @Inject constructor(
    private val playerController: PlayerController,
    private val queueRepository: QueueRepository,
    private val playHistoryRepository: PlayHistoryRepository,
    private val tasteRepository: TasteRepository,
    private val waveRepository: WaveRepository,
    private val analyticsTracker: AnalyticsTracker,
    private val connectivityObserver: ConnectivityObserver,
    @ApplicationScope private val scope: CoroutineScope,
) {

    @Volatile
    private var started = false

    private var tickerJob: Job? = null
    private var waveRefillJob: Job? = null
    private var autoplayRefillJob: Job? = null
    private var lastAutoplaySeedId: String? = null
    private var lastAutoplayAttemptAt: Long = 0L

    internal var currentTrack: Track? = null
    internal var currentOrigin: QueueOrigin = QueueOrigin.MAIN
    internal var playedMs = 0L
    internal var lastTickAt = 0L
    internal var historyWritten = false
    private var analyticsFired = false
    internal var wasPlaying = false
    private var lastSavedAt = 0L
    internal var elapsedMs: () -> Long = { SystemClock.elapsedRealtime() }

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            scope.launch { playerController.resumeAfterFocusLoss() }
        }
    }

    @Synchronized
    fun start() {
        if (started) return
        started = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
        tickerJob = scope.launch { tick() }
        scope.launch { runCatching { waveRepository.restoreSession() } }
        scope.launch { runCatching { waveRepository.cleanupIfNeeded() } }
    }

    private suspend fun tick() {
        lastTickAt = elapsedMs()
        while (scope.isActive) {
            delay(TICK_MS)
            tickOnce()
        }
    }

    internal suspend fun tickOnce() {
        val state = playerController.state.value
        val now = elapsedMs()
        val playingNow = state.isPlaying
        if (playingNow && wasPlaying) {
            playedMs += (now - lastTickAt).coerceAtLeast(0L)
        }
        lastTickAt = now

        val track = state.currentTrack
        if (track?.id != currentTrack?.id) {
            val previous = currentTrack
            if (previous != null) finalizeTrack(previous, playedMs, currentOrigin)
            currentTrack = track
            currentOrigin = state.queueOrigin
            playedMs = 0L
            historyWritten = false
            analyticsFired = false
            if (track != null) {
                if (currentOrigin == QueueOrigin.WAVE ||
                    currentOrigin == QueueOrigin.WAVE_FROM_TRACK
                ) {
                    runCatching { waveRepository.recordShown(track) }
                }
                playerController.preloadNext()
                saveQueue()
            }
        }

        if (track != null && !historyWritten) {
            val fraction = if (track.durationMs > 0L) {
                playedMs.toFloat() / track.durationMs
            } else {
                0f
            }
            if (playedMs >= HISTORY_MIN_MS || fraction >= 0.5f) {
                historyWritten = true
                runCatching {
                    playHistoryRepository.addToHistory(track, playedFraction = fraction)
                }
            }
        }

        if (track != null && playingNow && !analyticsFired) {
            analyticsFired = true
            analyticsTracker.track(AnalyticsEvents.TRACK_PLAY)
        }

        if (playingNow) {
            maybeRefillWave(state)
            maybeRefillAutoplay(state)
            if (now - lastSavedAt >= SAVE_INTERVAL_MS) saveQueue()
        } else if (wasPlaying) {
            saveQueue()
        }
        wasPlaying = playingNow
    }

    internal suspend fun finalizeTrack(track: Track, played: Long, origin: QueueOrigin) {
        if (played <= 0L) return
        val context = if (origin == QueueOrigin.MAIN) {
            TasteContext.NORMAL
        } else {
            TasteContext.WAVE
        }
        val fraction = if (track.durationMs > 0L) {
            (played.toFloat() / track.durationMs).coerceIn(0f, 1f)
        } else {
            0f
        }
        runCatching {
            when {
                fraction > FINISHED_THRESHOLD -> tasteRepository.onTrackFinished(track, fraction, context)
                played < SKIP_THRESHOLD_MS -> tasteRepository.onSkip(track, played, context)
            }
        }
        if (fraction > FINISHED_THRESHOLD) {
            runCatching { playHistoryRepository.updatePlayedFraction(track.id, fraction) }
        }

        if (origin == QueueOrigin.WAVE || origin == QueueOrigin.WAVE_FROM_TRACK) {
            val outcome = when {
                fraction > FINISHED_THRESHOLD -> WaveOutcome.FINISHED
                played < SKIP_THRESHOLD_MS -> WaveOutcome.SKIPPED
                else -> WaveOutcome.PLAYED
            }
            runCatching { waveRepository.recordOutcome(track, outcome, played) }
            if (outcome == WaveOutcome.SKIPPED || outcome == WaveOutcome.PLAYED ||
                outcome == WaveOutcome.FINISHED
            ) {
                scope.launch {
                    if (waveRepository.consumeMoodRefresh()) replaceWaveQueue()
                }
            }
        }
    }

    private suspend fun replaceWaveQueue() {
        val origin = playerController.state.value.queueOrigin
        if (origin != QueueOrigin.WAVE && origin != QueueOrigin.WAVE_FROM_TRACK) return
        if (waveRefillJob?.isActive == true) return
        waveRefillJob = scope.launch {
            waveRepository.nextBatch(size = WAVE_REFILL_BATCH).onSuccess { batch ->
                val latestOrigin = playerController.state.value.queueOrigin
                if (batch.tracks.isNotEmpty() &&
                    (latestOrigin == QueueOrigin.WAVE || latestOrigin == QueueOrigin.WAVE_FROM_TRACK)
                ) {
                    playerController.replaceUpcoming(batch.tracks)
                }
            }
        }
    }

    private fun maybeRefillWave(state: PlayerState) {
        if (state.queueOrigin != QueueOrigin.WAVE && state.queueOrigin != QueueOrigin.WAVE_FROM_TRACK) {
            return
        }
        val session = waveRepository.activeSession.value ?: return
        if (session.isTerminated) return
        if (state.currentTrack == null || state.queue.isEmpty()) return
        if (state.queue.lastIndex - state.currentIndex > WAVE_REFILL_THRESHOLD) return
        if (!connectivityObserver.isOnline.value) return
        if (waveRefillJob?.isActive == true) return
        waveRefillJob = scope.launch {
            for ((attempt, waitMs) in WAVE_REFILL_RETRY_DELAYS.withIndex()) {
                if (!connectivityObserver.isOnline.value) return@launch
                val result = waveRepository.nextBatch(size = WAVE_REFILL_BATCH)
                val batch = result.getOrNull()
                if (batch != null && batch.tracks.isNotEmpty()) {
                    val active = waveRepository.activeSession.value
                    val latestOrigin = playerController.state.value.queueOrigin
                    if (active?.sessionId == batch.session.sessionId &&
                        (latestOrigin == QueueOrigin.WAVE || latestOrigin == QueueOrigin.WAVE_FROM_TRACK)
                    ) {
                        playerController.appendToQueue(batch.tracks)
                    }
                    return@launch
                }
                if (attempt < WAVE_REFILL_RETRY_DELAYS.lastIndex) delay(waitMs)
            }
        }
    }

    private fun maybeRefillAutoplay(state: PlayerState) {
        if (state.queueOrigin != QueueOrigin.MAIN) return
        if (!state.autoplayEnabled) return
        if (state.repeatMode != RepeatMode.OFF) return
        val current = state.currentTrack ?: return
        if (state.queue.isEmpty()) return
        val remaining = state.queue.lastIndex - state.currentIndex
        if (remaining > AUTOPLAY_REFILL_THRESHOLD) return
        if (!connectivityObserver.isOnline.value) return
        if (autoplayRefillJob?.isActive == true) return
        val seed = state.queue.lastOrNull() ?: current
        val now = elapsedMs()
        if (seed.id == lastAutoplaySeedId && now - lastAutoplayAttemptAt < AUTOPLAY_COOLDOWN_MS) return
        lastAutoplaySeedId = seed.id
        lastAutoplayAttemptAt = now
        val excludeIds = state.queue.mapTo(hashSetOf()) { it.id }
        autoplayRefillJob = scope.launch {
            val suggestions = runCatching {
                waveRepository.suggestAutoplay(
                    seed = seed,
                    excludeIds = excludeIds,
                    size = AUTOPLAY_BATCH_SIZE,
                ).getOrNull().orEmpty()
            }.getOrDefault(emptyList())
            val latest = playerController.state.value
            if (suggestions.isNotEmpty() &&
                latest.autoplayEnabled &&
                latest.queueOrigin == QueueOrigin.MAIN
            ) {
                playerController.appendAutoplayTracks(suggestions)
            }
        }
    }

    private suspend fun saveQueue() {
        val state = playerController.state.value
        if (state.queue.isEmpty()) return
        val position = withContext(Dispatchers.Main.immediate) {
            playerController.currentPositionMs()
        }
        queueRepository.save(
            tracks = state.queue,
            currentIndex = state.currentIndex.coerceIn(0, state.queue.lastIndex),
            positionMs = position,
        )
        lastSavedAt = elapsedMs()
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val HISTORY_MIN_MS = 30_000L
        const val FINISHED_THRESHOLD = 0.8f
        const val SKIP_THRESHOLD_MS = 30_000L
        const val WAVE_REFILL_THRESHOLD = 5
        const val WAVE_REFILL_BATCH = 10
        val WAVE_REFILL_RETRY_DELAYS = longArrayOf(2_000L, 5_000L, 15_000L)
        const val AUTOPLAY_REFILL_THRESHOLD = 2
        const val AUTOPLAY_BATCH_SIZE = 6
        const val AUTOPLAY_COOLDOWN_MS = 20_000L
        const val SAVE_INTERVAL_MS = 10_000L
    }
}
