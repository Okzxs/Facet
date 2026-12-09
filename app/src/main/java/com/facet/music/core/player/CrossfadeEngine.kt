package com.facet.music.core.player

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@UnstableApi
class CrossfadeEngine(
    private val scope: CoroutineScope,
    private val activePlayer: () -> ExoPlayer?,
    private val acquireStandby: () -> ExoPlayer?,
    private val fadeDurationMs: () -> Int,
    private val onHandoff: (outgoing: ExoPlayer, incoming: ExoPlayer) -> Unit,
    private val setPlayerGain: (player: ExoPlayer, gain: Float, rampMs: Float) -> Unit = { p, g, _ ->
        runCatching { p.volume = g }
    },
    private val elapsedMs: () -> Long = { SystemClock.elapsedRealtime() },
) {

    private enum class Phase { IDLE, ARMED, FADING }

    private var phase = Phase.IDLE
    private var outgoing: ExoPlayer? = null
    private var incoming: ExoPlayer? = null
    private var armedNextMediaId: String? = null
    private var handedOff = false
    private var fadeStartedAtMs = 0L
    private var activeFadeMs = 0L
    private var tickerJob: Job? = null

    fun startWatching() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                tick()
                val sleepMs = if (phase == Phase.FADING) FADING_TICK_MS else WATCH_TICK_MS
                delay(sleepMs)
            }
        }
    }

    fun stopWatching() {
        tickerJob?.cancel()
        tickerJob = null
        cancelTransition()
    }

    fun onUserSeekOrSkip() {
        if (phase != Phase.IDLE) {
            cancelTransition()
        }
    }

    fun onPlayingStateChanged(isPlaying: Boolean) {
        if (!isPlaying && phase != Phase.IDLE) {
            cancelTransition()
        } else if (isPlaying) {
            startWatching()
        }
    }

    internal fun tickNow() = tick()

    private fun tick() {
        val fadeMs = fadeDurationMs()
        if (fadeMs <= 0) {
            if (phase != Phase.IDLE) cancelTransition()
            activePlayer()?.let { player ->
                setPlayerGain(player, 1f, 0f)
                if (player.volume < 0.99f) runCatching { player.volume = 1f }
            }
            return
        }

        when (phase) {
            Phase.IDLE -> checkArm(fadeMs)
            Phase.ARMED -> checkStartFade(fadeMs)
            Phase.FADING -> stepFade()
        }
    }

    private fun checkArm(fadeMs: Int) {
        val active = activePlayer() ?: return
        if (!active.isPlaying || active.playbackState != Player.STATE_READY) return
        if (active.repeatMode == Player.REPEAT_MODE_ONE) return
        val nextIndex = active.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex !in 0 until active.mediaItemCount) return
        val duration = active.duration
        if (duration == C.TIME_UNSET || duration < fadeMs * 2L + MIN_TRACK_MARGIN_MS) return
        val speed = active.playbackParameters.speed.coerceAtLeast(0.25f)
        val remaining = ((duration - active.currentPosition) / speed).toLong()
        if (remaining > fadeMs + ARM_LEAD_MS || remaining <= MIN_START_REMAINING_MS) return

        val standby = acquireStandby() ?: return
        if (standby === active) return

        val items = ArrayList<MediaItem>(active.mediaItemCount)
        for (i in 0 until active.mediaItemCount) {
            items.add(active.getMediaItemAt(i))
        }
        val nextItem = items.getOrNull(nextIndex) ?: return

        runCatching {
            standby.pause()
            standby.volume = 0f
            setPlayerGain(standby, 0f, 0f)
            standby.repeatMode = active.repeatMode
            standby.shuffleModeEnabled = false
            standby.playbackParameters = active.playbackParameters
            standby.setMediaItems(items, nextIndex, 0L)
            standby.prepare()
        }.onSuccess {
            outgoing = active
            incoming = standby
            armedNextMediaId = nextItem.mediaId
            handedOff = false
            phase = Phase.ARMED
            Log.d(TAG, "ARMED next=${nextItem.mediaId} remainingMs=$remaining fadeMs=$fadeMs speed=$speed")
        }.onFailure {
            resetStandby(standby)
        }
    }

    private fun checkStartFade(fadeMs: Int) {
        val out = outgoing ?: return cancelTransition()
        val into = incoming ?: return cancelTransition()
        if (!out.isPlaying || out.playbackState != Player.STATE_READY || out.repeatMode == Player.REPEAT_MODE_ONE) {
            cancelTransition()
            return
        }
        val nextIndex = out.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET ||
            out.getMediaItemAt(nextIndex).mediaId != armedNextMediaId
        ) {
            cancelTransition()
            return
        }
        val duration = out.duration
        if (duration == C.TIME_UNSET || duration <= 0L) {
            cancelTransition()
            return
        }
        val speed = out.playbackParameters.speed.coerceAtLeast(0.25f)
        val remaining = ((duration - out.currentPosition) / speed).toLong()
        if (remaining > fadeMs + ARM_LEAD_MS + 1_500L) {
            cancelTransition()
            return
        }
        if (remaining > fadeMs) return

        val readyState = into.playbackState
        if (readyState == Player.STATE_ENDED || readyState == Player.STATE_IDLE) {
            cancelTransition()
            return
        }
        if (readyState == Player.STATE_BUFFERING && remaining > FORCE_START_MS) return

        activeFadeMs = remaining.coerceIn(MIN_EFFECTIVE_FADE_MS, fadeMs.toLong())
        fadeStartedAtMs = elapsedMs()
        runCatching {
            setPlayerGain(into, 0f, 0f)
            into.volume = if (RustAudioDsp.isAvailable) 1f else 0f
            into.play()
        }.onSuccess {
            phase = Phase.FADING
            Log.d(TAG, "FADING start activeFadeMs=$activeFadeMs next=$armedNextMediaId")
        }.onFailure {
            cancelTransition()
        }
    }

    private fun stepFade() {
        val out = outgoing ?: return cancelTransition()
        val into = incoming ?: return cancelTransition()
        val active = activePlayer()
        if (active !== out && active !== into) {
            cancelTransition()
            return
        }
        if (!handedOff && !out.isPlaying) {
            cancelTransition()
            return
        }
        if (handedOff && !into.isPlaying) {
            finishTransition()
            return
        }

        val elapsed = (elapsedMs() - fadeStartedAtMs).coerceAtLeast(0L)
        val progress = (elapsed.toFloat() / activeFadeMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        val gains = PlaybackAudioConfig.equalPowerGains(progress)
        runCatching {
            setPlayerGain(out, gains.outgoing, FADING_TICK_MS.toFloat())
            setPlayerGain(into, gains.incoming, FADING_TICK_MS.toFloat())
        }

        if (!handedOff && progress >= HANDOFF_PROGRESS) {
            handedOff = true
            reconcileTailQueue(out, into)
            onHandoff(out, into)
        }

        if (progress >= 1f || out.playbackState == Player.STATE_ENDED) {
            finishTransition()
        }
    }

    private fun reconcileTailQueue(out: ExoPlayer, into: ExoPlayer) {
        runCatching {
            if (out.mediaItemCount > into.mediaItemCount) {
                val extra = ArrayList<MediaItem>(out.mediaItemCount - into.mediaItemCount)
                for (i in into.mediaItemCount until out.mediaItemCount) {
                    extra.add(out.getMediaItemAt(i))
                }
                into.addMediaItems(extra)
            }
        }
    }

    private fun finishTransition() {
        val out = outgoing
        val into = incoming
        if (!handedOff && out != null && into != null) {
            handedOff = true
            reconcileTailQueue(out, into)
            onHandoff(out, into)
        }
        out?.let(::resetStandby)
        into?.let { setPlayerGain(it, 1f, 16f) }
        clearRefs()
    }

    private fun cancelTransition() {
        Log.d(TAG, "CANCEL phase=$phase handedOff=$handedOff next=$armedNextMediaId")
        val out = outgoing
        val into = incoming
        if (handedOff) {
            out?.let(::resetStandby)
            into?.let { setPlayerGain(it, 1f, 16f) }
        } else {
            into?.let(::resetStandby)
            out?.let { setPlayerGain(it, 1f, 16f) }
        }
        clearRefs()
    }

    private fun resetStandby(player: ExoPlayer) {
        runCatching {
            player.pause()
            setPlayerGain(player, 1f, 0f)
            player.volume = 1f
            player.clearMediaItems()
        }
    }

    private fun clearRefs() {
        outgoing = null
        incoming = null
        armedNextMediaId = null
        handedOff = false
        fadeStartedAtMs = 0L
        activeFadeMs = 0L
        phase = Phase.IDLE
    }

    private companion object {
        const val TAG = "CrossfadeEngine"
        const val WATCH_TICK_MS = 120L
        const val FADING_TICK_MS = 32L
        const val ARM_LEAD_MS = 2_800L
        const val MIN_TRACK_MARGIN_MS = 4_000L
        const val MIN_START_REMAINING_MS = 500L
        const val FORCE_START_MS = 1_200L
        const val MIN_EFFECTIVE_FADE_MS = 400L
        const val HANDOFF_PROGRESS = 0.5f
    }
}
