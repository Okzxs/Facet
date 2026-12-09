package com.facet.music.core.player

import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import com.facet.music.core.error.UiError
import com.facet.music.core.source.PlaybackResolver
import com.facet.music.core.source.ResolvedStream
import com.facet.music.core.text.MusicNormalizer
import com.facet.music.data.model.Source
import com.facet.music.data.model.Track
import com.facet.music.data.repository.QueueRepository
import com.facet.music.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlayerController @Inject constructor(
    private val connection: PlayerConnection,
    private val playbackResolver: PlaybackResolver,
    private val queueRepository: QueueRepository,
    private val settingsRepository: SettingsRepository,
    private val prefetcher: PlaybackPrefetcher,
) {

    private val tag = "PlayerController"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var attachedPlayer: Player? = null
    private var originalQueue: List<Track> = emptyList()
    private var resolveJob: Job? = null
    private var playbackGeneration = 0L
    private var preloadJob: Job? = null
    private var prefetchJob: Job? = null

    @Volatile
    private var audioFocusPausedAt: Long? = null

    @Volatile
    private var errorStreak = 0

    @Volatile
    private var formatRetries = 0

    @Volatile
    private var resolving = false

    @Volatile
    private var errorPositionMs: Long = 0L

    @Volatile
    private var pendingSeekMs: Long? = null

    internal var nowMs: () -> Long = { System.currentTimeMillis() }

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) errorStreak = 0
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                resolving = false
                val deferred = pendingSeekMs
                if (deferred != null) {
                    pendingSeekMs = null
                    attachedPlayer?.let { p ->
                        val dur = p.duration.takeIf { it > 0L }
                            ?: _state.value.currentTrack?.durationMs?.takeIf { it > 0L }
                            ?: 0L
                        val target = clampSeekPosition(deferred, dur)
                        Log.d(tag, "Applying deferred seek on READY: ${target}ms dur=${dur}ms")
                        p.seekTo(target)
                    }
                }
            }
            _state.update {
                it.copy(
                    isLoading = buffering || resolving,
                    isBuffering = buffering || resolving,
                    playbackState = playbackState,
                    error = if (playbackState == Player.STATE_READY) null else it.error,
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            Log.d(tag, "onMediaItemTransition id=${mediaItem?.mediaId} reason=$reason")
            errorPositionMs = 0L
            errorStreak = 0
            formatRetries = 0
            syncFromPlayer()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlayerError(error)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) {
                audioFocusPausedAt = null
            } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) {
                audioFocusPausedAt = nowMs()
            } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                audioFocusPausedAt = null
            }
        }
    }

    init {
        scope.launch {
            connection.player.collect { attachPlayer(it) }
        }
        scope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { it.copy(autoplayEnabled = settings.autoplayEnabled) }
            }
        }
        scope.launch { connection.connect() }
        restoreQueueFromDb()
    }

    private fun attachPlayer(player: Player?) {
        if (attachedPlayer === player) return
        attachedPlayer?.removeListener(playerListener)
        attachedPlayer = player
        if (player == null) {
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
            return
        }
        player.addListener(playerListener)
        syncFromPlayer()
        _state.update {
            it.copy(
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                playbackSpeed = player.playbackParameters.speed,
                isBuffering = player.playbackState == Player.STATE_BUFFERING || resolving,
                isLoading = player.playbackState == Player.STATE_BUFFERING || resolving,
            )
        }
        applyPlaybackParameters()
    }

    private fun syncFromPlayer() {
        val player = attachedPlayer ?: return
        val tracks = (0 until player.mediaItemCount)
            .mapNotNull { TrackMediaItem.trackOf(player.getMediaItemAt(it)) }
        tracks.forEach(playbackResolver::remember)
        val index = player.currentMediaItemIndex
        val current = TrackMediaItem.trackOf(player.currentMediaItem)
            ?: tracks.getOrNull(index)
        _state.update {
            if (tracks.isNotEmpty()) {
                it.copy(
                    queue = tracks,
                    currentIndex = index,
                    currentTrack = current,
                    playbackState = player.playbackState,
                    isPlaying = player.isPlaying,
                    isBuffering = player.playbackState == Player.STATE_BUFFERING || resolving,
                    isLoading = player.playbackState == Player.STATE_BUFFERING || resolving,
                )
            } else {
                it.copy(
                    playbackState = player.playbackState,
                    isPlaying = player.isPlaying,
                    isBuffering = player.playbackState == Player.STATE_BUFFERING || resolving,
                    isLoading = player.playbackState == Player.STATE_BUFFERING || resolving,
                )
            }
        }
    }

    private suspend fun awaitPlayer(): Player? = connection.connect()

    private fun defaultMime(track: Track): String =
        playbackResolver.cached(track.id)?.mimeType ?: TrackMediaItem.defaultMimeType(track)

    private fun mediaItems(queue: List<Track>): List<MediaItem> =
        queue.map { track -> TrackMediaItem.create(track, defaultMime(track)) }

    private fun mediaItems(
        queue: List<Track>,
        currentIndex: Int,
        currentMime: String?,
        nextIndex: Int? = null,
        nextMime: String? = null,
    ): List<MediaItem> = queue.mapIndexed { index, track ->
        val mime = when (index) {
            currentIndex -> currentMime
            nextIndex -> nextMime
            else -> null
        }
        TrackMediaItem.create(
            track = track,
            mimeType = mime ?: defaultMime(track),
        )
    }

    private fun repeatMode() = when (_state.value.repeatMode) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    fun setQueueAndPlay(
        tracks: List<Track>,
        startIndex: Int = 0,
        origin: QueueOrigin = QueueOrigin.MAIN,
    ) {
        if (tracks.isEmpty()) return
        val generation = ++playbackGeneration
        val clampedIndex = startIndex.coerceIn(0, tracks.lastIndex)
        originalQueue = tracks
        val effectiveQueue = if (_state.value.isShuffle) {
            val selected = tracks[clampedIndex]
            val rest = tracks.filterIndexed { index, _ -> index != clampedIndex }.shuffled()
            listOf(selected) + rest
        } else {
            tracks
        }
        val effectiveIndex = if (_state.value.isShuffle) 0 else clampedIndex

        resolving = true
        pendingSeekMs = null
        _state.update {
            it.copy(
                queue = effectiveQueue,
                currentIndex = effectiveIndex,
                currentTrack = effectiveQueue[effectiveIndex],
                queueOrigin = origin,
                autoplayTrackIds = emptySet(),
                isBuffering = true,
                isLoading = true,
                error = null,
            )
        }

        scope.launch {
            val player = awaitPlayer() ?: run {
                if (generation != playbackGeneration) return@launch
                resolving = false
                _state.update { it.copy(isBuffering = false, isLoading = false) }
                return@launch
            }
            if (generation != playbackGeneration) return@launch
            val stream = playbackResolver.resolve(effectiveQueue[effectiveIndex]).getOrNull()
            if (generation != playbackGeneration) return@launch
            val startPos = pendingSeekMs?.let { clampSeekPosition(it, effectiveQueue[effectiveIndex].durationMs) } ?: 0L
            pendingSeekMs = null
            player.setMediaItems(
                mediaItems(effectiveQueue, effectiveIndex, stream?.mimeType),
                effectiveIndex,
                startPos,
            )
            player.repeatMode = repeatMode()
            player.shuffleModeEnabled = false
            applySourceSubstitution(effectiveQueue[effectiveIndex], stream)
            player.prepare()
            player.play()
            preloadNext()
        }
    }

    fun appendToQueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val knownIds = _state.value.queue.mapTo(mutableSetOf()) { it.id }
        val additions = tracks.filter { it.id.isNotBlank() && knownIds.add(it.id) }
        if (additions.isEmpty()) return
        originalQueue = if (originalQueue.isEmpty()) {
            _state.value.queue + additions
        } else {
            originalQueue + additions
        }
        _state.update { it.copy(queue = it.queue + additions) }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            player.addMediaItems(
                player.mediaItemCount,
                additions.map { TrackMediaItem.create(it) },
            )
        }
    }

    fun playNext(track: Track): Boolean {
        if (track.id.isBlank()) return false
        val state = _state.value
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) {
            setQueueAndPlay(listOf(track))
            return true
        }
        val insertion = insertNextTrack(state.queue, state.currentIndex, track)
        if (insertion.queue == state.queue) return false
        originalQueue = when {
            originalQueue.isEmpty() -> insertion.queue
            originalQueue.any { it.id == track.id } -> originalQueue
            state.isShuffle -> originalQueue + track
            else -> insertion.queue
        }
        _state.update {
            it.copy(
                queue = insertion.queue,
                currentIndex = insertion.currentIndex,
                autoplayTrackIds = it.autoplayTrackIds - track.id,
            )
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val currentAt = player.currentMediaItemIndex
            val existingAt = (0 until player.mediaItemCount).firstOrNull {
                player.getMediaItemAt(it).mediaId == track.id
            }
            if (existingAt != null && existingAt != currentAt) {
                val target = if (existingAt < currentAt) currentAt else currentAt + 1
                player.moveMediaItem(existingAt, target.coerceIn(0, player.mediaItemCount - 1))
            } else if (existingAt == null) {
                val insertAt = (currentAt + 1).coerceAtMost(player.mediaItemCount)
                player.addMediaItems(insertAt, listOf(TrackMediaItem.create(track)))
            }
        }
        return true
    }

    fun addToQueue(track: Track): Boolean {
        if (track.id.isBlank()) return false
        val state = _state.value
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) {
            setQueueAndPlay(listOf(track))
            return true
        }
        if (state.queue.any { it.id == track.id }) return false
        appendToQueue(listOf(track))
        return true
    }

    fun playTrackAt(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        val generation = ++playbackGeneration
        resolving = true
        pendingSeekMs = null
        _state.update { it.copy(isBuffering = true, isLoading = true, error = null) }
        scope.launch {
            val player = awaitPlayer() ?: run {
                if (generation != playbackGeneration) return@launch
                resolving = false
                _state.update { it.copy(isBuffering = false, isLoading = false) }
                return@launch
            }
            if (generation != playbackGeneration) return@launch
            ensurePlayerQueue(player, queue, index)
            val stream = playbackResolver.resolve(queue[index]).getOrNull()
            if (generation != playbackGeneration) return@launch
            val startPos = pendingSeekMs?.let { clampSeekPosition(it, queue[index].durationMs) } ?: 0L
            pendingSeekMs = null
            if (stream != null) {
                player.setMediaItems(
                    mediaItems(queue, index, stream.mimeType),
                    index,
                    startPos,
                )
            }
            applySourceSubstitution(queue[index], stream)
            player.seekTo(index, startPos)
            player.prepare()
            player.play()
            preloadNext()
        }
    }

    fun switchToVariant(track: Track) {
        val state = _state.value
        val index = state.currentIndex
        if (track.id.isBlank() || index !in state.queue.indices) return
        val position = currentPositionMs()
        val previous = state.queue[index]
        val nextQueue = state.queue.toMutableList().also { it[index] = track }
        if (originalQueue.isNotEmpty()) {
            originalQueue = originalQueue.map { queued ->
                if (queued.id == previous.id) track else queued
            }
        }
        _state.update {
            it.copy(
                queue = nextQueue,
                currentTrack = track,
                isBuffering = true,
                isLoading = true,
                error = null,
                sourceSubstitution = null,
            )
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val stream = playbackResolver.resolve(track).getOrNull()
            val mime = stream?.mimeType ?: defaultMime(track)
            val currentMime = runCatching {
                player.getMediaItemAt(index).localConfiguration?.mimeType
            }.getOrNull()
            if (stream?.isHls == true && currentMime != mime) {
                player.setMediaItems(mediaItems(nextQueue, index, mime), index, position)
            } else {
                player.replaceMediaItem(index, TrackMediaItem.create(track, mime))
                player.seekTo(index, position)
            }
            applySourceSubstitution(track, stream)
            player.prepare()
            player.play()
        }
    }

    private fun applySourceSubstitution(track: Track, stream: ResolvedStream?) {
        val actual = stream?.source
        val substitution = if (actual != null && actual != track.source) {
            SourceSubstitution(original = track.source, actual = actual)
        } else {
            null
        }
        _state.update { it.copy(sourceSubstitution = substitution) }
    }

    fun playNext(loop: Boolean = false) {
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val queue = _state.value.queue
            when {
                player.hasNextMediaItem() -> {
                    val nextIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount - 1)
                    val nextTrack = queue.getOrNull(nextIndex)
                    val stream = nextTrack?.let { playbackResolver.resolve(it).getOrNull() }
                    val nextMime = runCatching {
                        player.getMediaItemAt(nextIndex).localConfiguration?.mimeType
                    }.getOrNull()
                    if (stream != null && stream.isHls && nextMime != stream.mimeType && queue.isNotEmpty()) {
                        player.setMediaItems(
                            mediaItems(queue, nextIndex, stream.mimeType),
                            nextIndex,
                            0L,
                        )
                        applySourceSubstitution(nextTrack, stream)
                    } else {
                        if (stream != null) applyMime(player, nextIndex, stream.mimeType)
                        player.seekToNextMediaItem()
                    }
                }
                loop || _state.value.repeatMode == RepeatMode.ALL -> {
                    val firstTrack = queue.firstOrNull()
                    val stream = firstTrack?.let { playbackResolver.resolve(it).getOrNull() }
                    val firstMime = runCatching {
                        player.getMediaItemAt(0).localConfiguration?.mimeType
                    }.getOrNull()
                    if (stream != null && stream.isHls && firstMime != stream.mimeType && queue.isNotEmpty()) {
                        player.setMediaItems(mediaItems(queue, 0, stream.mimeType), 0, 0L)
                        applySourceSubstitution(firstTrack, stream)
                    } else {
                        if (stream != null) applyMime(player, 0, stream.mimeType)
                        player.seekTo(0, 0L)
                    }
                }
                else -> return@launch
            }
            player.prepare()
            player.play()
        }
    }

    fun playPrevious(force: Boolean = false) {
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val pos = player.currentPosition
            Log.d(tag, "playPrevious force=$force pos=$pos hasPrev=${player.hasPreviousMediaItem()} idx=${player.currentMediaItemIndex}")
            if (!force && pos >= PREVIOUS_REWIND_MS) {
                player.seekTo(0L)
                return@launch
            }
            when {
                player.hasPreviousMediaItem() -> {
                    val queue = _state.value.queue
                    val prevIndex = (player.currentMediaItemIndex - 1).coerceAtLeast(0)
                    val prevTrack = queue.getOrNull(prevIndex)
                    val stream = prevTrack?.let { playbackResolver.resolve(it).getOrNull() }
                    val prevMime = runCatching {
                        player.getMediaItemAt(prevIndex).localConfiguration?.mimeType
                    }.getOrNull()
                    if (stream != null && stream.isHls && prevMime != stream.mimeType && queue.isNotEmpty()) {
                        player.setMediaItems(
                            mediaItems(queue, prevIndex, stream.mimeType),
                            prevIndex,
                            0L,
                        )
                        applySourceSubstitution(prevTrack, stream)
                    } else {
                        if (stream != null) applyMime(player, prevIndex, stream.mimeType)
                        player.seekToPreviousMediaItem()
                    }
                }
                _state.value.repeatMode == RepeatMode.ALL -> {
                    val queue = _state.value.queue
                    val lastIndex = (player.mediaItemCount - 1).coerceAtLeast(0)
                    val lastTrack = queue.getOrNull(lastIndex)
                    val stream = lastTrack?.let { playbackResolver.resolve(it).getOrNull() }
                    val lastMime = runCatching {
                        player.getMediaItemAt(lastIndex).localConfiguration?.mimeType
                    }.getOrNull()
                    if (stream != null && stream.isHls && lastMime != stream.mimeType && queue.isNotEmpty()) {
                        player.setMediaItems(
                            mediaItems(queue, lastIndex, stream.mimeType),
                            lastIndex,
                            0L,
                        )
                        applySourceSubstitution(lastTrack, stream)
                    } else {
                        if (stream != null) applyMime(player, lastIndex, stream.mimeType)
                        player.seekTo(lastIndex, 0L)
                    }
                }
                else -> player.seekTo(0L)
            }
            player.prepare()
            player.play()
        }
    }

    fun hasNext(): Boolean {
        val state = _state.value
        return state.currentIndex + 1 in state.queue.indices ||
            state.repeatMode == RepeatMode.ALL
    }

    fun hasPrevious(): Boolean {
        val state = _state.value
        return state.currentIndex - 1 in state.queue.indices ||
            state.repeatMode == RepeatMode.ALL
    }

    fun toggleShuffle() {
        val currentQueue = _state.value.queue
        val currentTrack = _state.value.currentTrack
        val newShuffle = !_state.value.isShuffle
        val newQueue: List<Track>
        val newIndex: Int
        if (newShuffle) {
            if (originalQueue.isEmpty() || originalQueue.size != currentQueue.size) {
                originalQueue = currentQueue
            }
            val others = currentQueue.filter { it.id != currentTrack?.id }.shuffled()
            newQueue = if (currentTrack != null) listOf(currentTrack) + others else others
            newIndex = 0
        } else {
            newQueue = if (originalQueue.isNotEmpty()) originalQueue else currentQueue
            newIndex = newQueue.indexOfFirst { it.id == currentTrack?.id }.coerceAtLeast(0)
        }
        _state.update {
            it.copy(isShuffle = newShuffle, queue = newQueue, currentIndex = newIndex)
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val position = player.currentPosition
            val wasPlaying = player.playWhenReady
            player.setMediaItems(mediaItems(newQueue), newIndex, position)
            player.shuffleModeEnabled = false
            val stream = playbackResolver.resolve(newQueue[newIndex]).getOrNull()
            if (stream != null) applyMime(player, newIndex, stream.mimeType)
            player.prepare()
            if (wasPlaying) player.play()
        }
    }

    fun appendAutoplayTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val knownIds = _state.value.queue.mapTo(mutableSetOf()) { it.id }
        val additions = tracks.filter { it.id.isNotBlank() && knownIds.add(it.id) }
        if (additions.isEmpty()) return
        val addedIds = additions.mapTo(mutableSetOf()) { it.id }
        _state.update { it.copy(autoplayTrackIds = it.autoplayTrackIds + addedIds) }
        appendToQueue(additions)
    }

    fun toggleAutoplay() {
        val next = !_state.value.autoplayEnabled
        _state.update { it.copy(autoplayEnabled = next) }
        scope.launch {
            runCatching { settingsRepository.setAutoplayEnabled(next) }
        }
        if (!next) {
            clearUpcomingAutoplay()
        }
    }

    private fun clearUpcomingAutoplay() {
        val state = _state.value
        val autoplayIds = state.autoplayTrackIds
        if (autoplayIds.isEmpty()) return
        val current = state.currentIndex.coerceAtLeast(0)
        val removedIndices = state.queue.indices.filter { idx ->
            idx > current && state.queue[idx].id in autoplayIds
        }
        if (removedIndices.isEmpty()) {
            _state.update { it.copy(autoplayTrackIds = emptySet()) }
            return
        }
        val removedIds = removedIndices.mapTo(hashSetOf()) { state.queue[it].id }
        originalQueue = originalQueue.filterNot { it.id in removedIds }
        val newQueue = state.queue.filterIndexed { idx, _ -> idx !in removedIndices }
        _state.update {
            it.copy(
                queue = newQueue,
                autoplayTrackIds = it.autoplayTrackIds - removedIds,
            )
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            removedIndices.asReversed().forEach { idx ->
                if (idx < player.mediaItemCount) player.removeMediaItem(idx)
            }
        }
    }

    fun toggleRepeat() {
        val nextMode = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _state.update { it.copy(repeatMode = nextMode) }
        scope.launch {
            awaitPlayer()?.repeatMode = repeatMode()
        }
    }

    fun removeTrackAt(index: Int) {
        val currentQueue = _state.value.queue
        if (index !in currentQueue.indices) return
        val removed = currentQueue[index]
        originalQueue = originalQueue.filter { it.id != removed.id }
        val newQueue = currentQueue.filterIndexed { i, _ -> i != index }
        _state.update {
            if (newQueue.isEmpty()) {
                it.copy(
                    queue = emptyList(),
                    currentIndex = -1,
                    currentTrack = null,
                    autoplayTrackIds = emptySet(),
                )
            } else {
                it.copy(
                    queue = newQueue,
                    autoplayTrackIds = it.autoplayTrackIds - removed.id,
                )
            }
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            if (index < player.mediaItemCount) player.removeMediaItem(index)
            if (player.mediaItemCount == 0) player.clearMediaItems()
        }
    }


    fun removeUpcomingByArtist(artist: String): Int {
        val target = MusicNormalizer.normalizeArtist(artist)
        if (target.isBlank()) return 0
        val state = _state.value
        val current = state.currentIndex.coerceAtLeast(0)
        val removedIndices = state.queue.indices.filter { index ->
            index > current && MusicNormalizer.normalizeArtist(state.queue[index].artist) == target
        }
        if (removedIndices.isEmpty()) return 0
        val removedIds = removedIndices.mapTo(hashSetOf()) { state.queue[it].id }
        originalQueue = originalQueue.filterNot { it.id in removedIds }
        val newQueue = state.queue.filterIndexed { index, _ -> index !in removedIndices }
        _state.update { it.copy(queue = newQueue) }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            removedIndices.asReversed().forEach { index ->
                if (index < player.mediaItemCount) player.removeMediaItem(index)
            }
        }
        return removedIndices.size
    }

    fun replaceUpcoming(tracks: List<Track>) {
        val state = _state.value
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        val keep = state.queue.take(state.currentIndex + 1)
        val keptIds = keep.mapTo(hashSetOf()) { it.id }
        val additions = tracks.filter { it.id.isNotBlank() && keptIds.add(it.id) }
        originalQueue = keep + additions
        _state.update { it.copy(queue = keep + additions) }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val from = state.currentIndex + 1
            if (from < player.mediaItemCount) {
                player.removeMediaItems(from, player.mediaItemCount - from)
            }
            if (additions.isNotEmpty()) {
                player.addMediaItems(
                    player.mediaItemCount,
                    additions.map { TrackMediaItem.create(it) },
                )
            }
        }
    }

    fun retryAfterError() {
        val position = errorPositionMs.coerceAtLeast(0L)
        errorStreak = 0
        resolving = true
        _state.update { it.copy(error = null, isBuffering = true, isLoading = true) }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            player.seekTo(position)
            player.prepare()
            player.play()
        }
    }

    private fun handlePlayerError(error: PlaybackException) {
        val player = attachedPlayer
        errorPositionMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val track = _state.value.currentTrack
        val currentIdx = player?.currentMediaItemIndex ?: _state.value.currentIndex
        val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        val isFormatError = error.cause is UnrecognizedInputFormatException ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
        val isRecoverableHttp = httpCode != null && httpCode in RECOVERABLE_HTTP_CODES
        Log.w(
            tag,
            "handlePlayerError code=${error.errorCodeName} http=$httpCode cause=${error.cause?.javaClass?.simpleName} track=${track?.id} idx=$currentIdx pos=$errorPositionMs retries=$formatRetries streak=$errorStreak",
        )
        if (
            player != null &&
            track != null &&
            (isFormatError || isRecoverableHttp) &&
            formatRetries < MAX_FORMAT_RETRIES
        ) {
            formatRetries++
            val savedPos = errorPositionMs
            val generation = playbackGeneration
            playbackResolver.invalidateHard(track.id)
            _state.update { it.copy(error = null, isBuffering = true, isLoading = true) }
            Log.w(tag, "Перерезолв потока (попытка $formatRetries) для ${track.id} с позиции $savedPos мс")
            scope.launch {
                val fresh = playbackResolver.resolve(track).getOrNull()
                if (generation != playbackGeneration) return@launch
                val activePlayer = attachedPlayer ?: return@launch
                val queue = _state.value.queue
                val idx = activePlayer.currentMediaItemIndex
                if (idx in 0 until activePlayer.mediaItemCount) {
                    val targetMime = fresh?.mimeType ?: defaultMime(track)
                    val currentMime = runCatching {
                        activePlayer.getMediaItemAt(idx).localConfiguration?.mimeType
                    }.getOrNull()
                    val safePos = clampSeekPosition(savedPos, track.durationMs)
                    if ((fresh?.isHls == true || currentMime != targetMime) && queue.isNotEmpty() && idx in queue.indices) {
                        activePlayer.setMediaItems(
                            mediaItems(queue, idx, targetMime),
                            idx,
                            safePos,
                        )
                    } else {
                        if (currentMime != targetMime) {
                            activePlayer.replaceMediaItem(idx, TrackMediaItem.create(track, targetMime))
                        }
                        if (safePos > 0L) {
                            activePlayer.seekTo(idx, safePos)
                        }
                    }
                }
                activePlayer.prepare()
                activePlayer.play()
            }
            return
        }
        errorStreak++
        val canAdvance = player != null &&
            (player.hasNextMediaItem() || player.repeatMode == Player.REPEAT_MODE_ALL)
        if (player != null && errorStreak < MAX_CONSECUTIVE_ERRORS && canAdvance) {
            _state.update { it.copy(error = null, isBuffering = true, isLoading = true) }
            if (player.hasNextMediaItem()) player.seekToNextMediaItem() else player.seekTo(0, 0L)
            player.prepare()
            player.play()
            return
        }
        player?.pause()
        resolving = false
        _state.update {
            it.copy(
                isLoading = false,
                isBuffering = false,
                error = error.toFriendlyPlaybackError(),
            )
        }
        Log.e(tag, "Плеер остановлен после $errorStreak ошибок: ${error.errorCodeName}")
    }

    fun pauseOrResume() {
        if (_state.value.error != null) {
            retryAfterError()
            return
        }
        if (_state.value.isBuffering) return
        scope.launch {
            val player = awaitPlayer()
            if (player == null) {
                _state.update { it.copy(error = UiError.PlayerUnavailable) }
                return@launch
            }
            if (player.mediaItemCount == 0) {
                val snapshot = runCatching { queueRepository.load() }.getOrNull()
                if (snapshot != null && snapshot.tracks.isNotEmpty()) {
                    val index = snapshot.currentIndex.coerceIn(0, snapshot.tracks.lastIndex)
                    originalQueue = snapshot.tracks
                    _state.update {
                        it.copy(
                            queue = snapshot.tracks,
                            currentIndex = index,
                            currentTrack = snapshot.tracks[index],
                            error = null,
                            isBuffering = true,
                            isLoading = true,
                        )
                    }
                    val currentMime = playbackResolver
                        .resolve(snapshot.tracks[index])
                        .getOrNull()
                        ?.mimeType
                    player.setMediaItems(
                        mediaItems(snapshot.tracks, index, currentMime),
                        index,
                        snapshot.positionMs,
                    )
                    player.repeatMode = repeatMode()
                    player.prepare()
                    player.play()
                    return@launch
                }
                if (_state.value.queue.isNotEmpty()) {
                    val index = _state.value.currentIndex.coerceIn(0, _state.value.queue.lastIndex)
                    player.setMediaItems(
                        mediaItems(_state.value.queue),
                        index,
                        0L,
                    )
                    player.prepare()
                    player.play()
                    return@launch
                }
            }
            if (player.playbackState == Player.STATE_IDLE) {
                resolving = true
                _state.update { it.copy(isBuffering = true, isLoading = true) }
                if (player.mediaItemCount > 0) {
                    val queue = _state.value.queue
                    val index = player.currentMediaItemIndex
                    queue.getOrNull(index)?.let { track ->
                        val position = player.currentPosition
                        val stream = playbackResolver.resolve(track).getOrNull()
                        val currentMime = player.getMediaItemAt(index).localConfiguration?.mimeType
                        if (stream != null && stream.mimeType != currentMime) {
                            player.setMediaItems(
                                mediaItems(queue, index, stream.mimeType),
                                index,
                                position,
                            )
                        } else if (position > 0L) {
                            player.seekTo(index, position)
                        }
                    }
                }
                player.prepare()
            }
            if (player.isPlaying) player.pause() else player.play()
        }
    }

    fun clearQueue() {
        ++playbackGeneration
        resolveJob?.cancel()
        resolving = false
        scope.launch {
            val player = awaitPlayer()
            player?.clearMediaItems()
            player?.stop()
            runCatching { queueRepository.clear() }
        }
        originalQueue = emptyList()
        _state.update {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                isLoading = false,
                isBuffering = false,
                playbackState = Player.STATE_IDLE,
                queue = emptyList(),
                currentIndex = -1,
                error = null,
                queueOrigin = QueueOrigin.MAIN,
                autoplayTrackIds = emptySet(),
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val safeRequested = positionMs.coerceAtLeast(0L)
        if (resolving) {
            pendingSeekMs = safeRequested
            Log.d(tag, "seekTo deferred while resolving: ${safeRequested}ms")
            return
        }
        scope.launch {
            val player = awaitPlayer() ?: return@launch
            val duration = player.duration.takeIf { it > 0L }
                ?: _state.value.currentTrack?.durationMs?.takeIf { it > 0L }
                ?: 0L
            val target = clampSeekPosition(safeRequested, duration)
            Log.d(tag, "seekTo req=${safeRequested}ms target=${target}ms dur=${duration}ms state=${player.playbackState}")
            player.seekTo(target)
        }
    }

    private fun clampSeekPosition(positionMs: Long, durationMs: Long): Long {
        val nonNeg = positionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return nonNeg
        val maxSeek = (durationMs - SEEK_END_MARGIN_MS).coerceAtLeast(0L)
        return nonNeg.coerceAtMost(maxSeek)
    }

    fun pause() {
        scope.launch { awaitPlayer()?.pause() }
    }

    fun setPlaybackSpeed(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed) }
        applyPlaybackParameters()
    }

    fun setTuning(frequencyHz: Int) {
        if (frequencyHz !in PlaybackTuning.FREQUENCIES) return
        _state.update { it.copy(tuningHz = frequencyHz) }
        applyPlaybackParameters()
    }

    fun setVariation(variation: PlaybackVariation) {
        _state.update { it.copy(variation = variation) }
        applyPlaybackParameters()
    }

    private fun applyPlaybackParameters() {
        val state = _state.value
        val speed = (state.playbackSpeed * state.variation.speed).coerceIn(0.25f, 4f)
        val pitch = (state.variation.pitch * PlaybackTuning.pitchFactor(state.tuningHz.toFloat()))
            .coerceIn(0.25f, 4f)
        attachedPlayer?.setPlaybackParameters(PlaybackParameters(speed, pitch))
    }

    fun currentPositionMs(): Long = attachedPlayer?.currentPosition ?: 0L

    fun durationMs(): Long = attachedPlayer?.duration?.coerceAtLeast(0L) ?: 0L

    fun bufferedPositionMs(): Long = attachedPlayer?.bufferedPosition?.coerceAtLeast(0L) ?: 0L

    fun bufferedFraction(): Float {
        val duration = durationMs()
        return if (duration > 0) (bufferedPositionMs().toFloat() / duration).coerceIn(0f, 1f) else 0f
    }

    fun preloadNext() {
        val state = _state.value
        if (state.queue.isEmpty()) return
        preloadJob?.cancel()
        preloadJob = scope.launch {
            val player = attachedPlayer ?: return@launch
            val mediaCount = player.mediaItemCount
            if (mediaCount <= 0) return@launch
            val currentIndex = player.currentMediaItemIndex
                .takeIf { it in 0 until mediaCount && it in state.queue.indices }
                ?: return@launch
            val nextIndex = (currentIndex + 1)
                .takeIf { it in 0 until mediaCount && it in state.queue.indices }
                ?: return@launch
            val currentItem = runCatching { player.getMediaItemAt(currentIndex) }
                .getOrNull() ?: return@launch
            val nextItem = runCatching { player.getMediaItemAt(nextIndex) }
                .getOrNull() ?: return@launch
            val stream = playbackResolver.resolve(state.queue[nextIndex]).getOrNull()
                ?: return@launch
            val currentMime = currentItem.localConfiguration?.mimeType
            val nextMime = nextItem.localConfiguration?.mimeType
            if (stream.isHls && nextMime != stream.mimeType) {
                val position = player.currentPosition
                val wasPlaying = player.playWhenReady
                player.setMediaItems(
                    mediaItems(
                        queue = state.queue,
                        currentIndex = currentIndex,
                        currentMime = currentMime,
                        nextIndex = nextIndex,
                        nextMime = stream.mimeType,
                    ),
                    currentIndex,
                    position,
                )
                player.prepare()
                if (wasPlaying) player.play()
            } else {
                applyMime(player, nextIndex, stream.mimeType)
            }
            schedulePrefetch(state.queue[nextIndex])
        }
    }

    private fun schedulePrefetch(track: Track) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            repeat(PREFETCH_MAX_POLLS) {
                if (!isActive) return@launch
                val player = attachedPlayer ?: return@launch
                val duration = player.duration
                if (duration > 0L) {
                    val remaining = duration - player.currentPosition
                    if (remaining <= PREFETCH_BEFORE_END_MS) {
                        prefetcher.prefetch(track)
                        return@launch
                    }
                }
                delay(PREFETCH_POLL_MS)
            }
        }
    }


    private fun applyMime(player: Player, index: Int, mimeType: String?) {
        if (index !in 0 until player.mediaItemCount) return
        val item = runCatching { player.getMediaItemAt(index) }.getOrNull() ?: return
        val desired = mimeType ?: TrackMediaItem.trackOf(item)?.let(::defaultMime) ?: return
        val current = item.localConfiguration?.mimeType
        if (current != desired) {
            player.replaceMediaItem(index, TrackMediaItem.withMimeType(item, desired))
        }
    }

    private fun ensurePlayerQueue(player: Player, queue: List<Track>, index: Int) {
        if (player.mediaItemCount == queue.size) return
        player.setMediaItems(mediaItems(queue), index, 0L)
        player.repeatMode = repeatMode()
    }

    private fun restoreQueueFromDb() {
        scope.launch {
            val snapshot = runCatching { queueRepository.load() }.getOrNull() ?: return@launch
            if (snapshot.tracks.isEmpty()) return@launch
            if (_state.value.queue.isNotEmpty() || _state.value.currentTrack != null) return@launch
            val index = snapshot.currentIndex.coerceIn(0, snapshot.tracks.lastIndex)
            originalQueue = snapshot.tracks
            snapshot.tracks.forEach(playbackResolver::remember)
            _state.update {
                it.copy(
                    queue = snapshot.tracks,
                    currentIndex = index,
                    currentTrack = snapshot.tracks[index],
                    isPlaying = false,
                    isBuffering = false,
                    isLoading = false,
                )
            }
            val player = awaitPlayer() ?: return@launch
            if (player.mediaItemCount == 0) {
                val currentMime = playbackResolver
                    .resolve(snapshot.tracks[index])
                    .getOrNull()
                    ?.mimeType
                player.setMediaItems(
                    mediaItems(snapshot.tracks, index, currentMime),
                    index,
                    snapshot.positionMs,
                )
                player.repeatMode = repeatMode()
                preloadNext()
            }
        }
    }

    suspend fun resumeAfterFocusLoss() {
        val pausedAt = audioFocusPausedAt ?: return
        if (nowMs() - pausedAt > FOCUS_RESUME_WINDOW_MS) {
            audioFocusPausedAt = null
            return
        }
        val enabled = runCatching {
            settingsRepository.settings.first().resumeAfterFocusLoss
        }.getOrDefault(true)
        if (!enabled) return
        val player = awaitPlayer() ?: return
        if (!player.isPlaying) player.play()
        audioFocusPausedAt = null
    }

    private companion object {
        const val MAX_CONSECUTIVE_ERRORS = 3
        const val MAX_FORMAT_RETRIES = 2
        const val PREVIOUS_REWIND_MS = 15_000L
        const val SEEK_END_MARGIN_MS = 500L
        const val FOCUS_RESUME_WINDOW_MS = 15 * 60 * 1000L
        val RECOVERABLE_HTTP_CODES = setOf(401, 403, 404, 410)

        const val PREFETCH_BEFORE_END_MS = 15_000L
        const val PREFETCH_POLL_MS = 2_000L
        const val PREFETCH_MAX_POLLS = 30
    }
}

enum class QueueOrigin {
    MAIN,
    WAVE,
    WAVE_FROM_TRACK,
}

data class PlayerState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val playbackSpeed: Float = 1.0f,
    val tuningHz: Int = 440,
    val variation: PlaybackVariation = PlaybackVariation.NORMAL,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffle: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val autoplayTrackIds: Set<String> = emptySet(),
    val queueOrigin: QueueOrigin = QueueOrigin.MAIN,
    val error: UiError? = null,
    val sourceSubstitution: SourceSubstitution? = null,
)

data class SourceSubstitution(
    val original: Source,
    val actual: Source,
)
