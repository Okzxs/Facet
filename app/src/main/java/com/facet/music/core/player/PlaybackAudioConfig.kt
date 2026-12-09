package com.facet.music.core.player

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playBufferMs: Int,
    val rebufferMs: Int,
)

data class CrossfadeGains(
    val outgoing: Float,
    val incoming: Float,
)

object PlaybackAudioConfig {

    const val FADE_OFF = 0
    const val FADE_SHORT = 1_500
    const val FADE_MEDIUM = 3_000
    const val FADE_LONG = 6_000
    const val FADE_MAX_MS = 12_000
    const val FADE_MAX_SECONDS = 12

    val FADE_OPTIONS = listOf(FADE_OFF, FADE_SHORT, FADE_MEDIUM, FADE_LONG)

    fun sanitizeFade(ms: Int): Int {
        if (ms <= 0) return FADE_OFF
        val clamped = ms.coerceIn(0, FADE_MAX_MS)
        return ((clamped + 250) / 500) * 500
    }

    fun equalPowerGains(progress: Float): CrossfadeGains {
        if (RustAudioDsp.isAvailable) {
            val nativeGains = RustAudioDsp.nativeEqualPowerGains(progress)
            if (nativeGains != null && nativeGains.size >= 2) {
                return CrossfadeGains(
                    outgoing = nativeGains[0].coerceIn(0f, 1f),
                    incoming = nativeGains[1].coerceIn(0f, 1f),
                )
            }
        }
        val p = progress.coerceIn(0f, 1f)
        val angle = p * (PI.toFloat() / 2f)
        val outRaw = cos(angle).coerceIn(0f, 1f)
        val inRaw = sin(angle).coerceIn(0f, 1f)
        val sum = (outRaw + inRaw).coerceAtLeast(1f)
        val headroom = 1f / sqrt(sum)
        return CrossfadeGains(
            outgoing = (outRaw * headroom).coerceIn(0f, 1f),
            incoming = (inRaw * headroom).coerceIn(0f, 1f),
        )
    }

    fun bufferProfile(name: String): BufferProfile = when (name.uppercase()) {
        "SMALL" -> BufferProfile(
            minBufferMs = 15_000,
            maxBufferMs = 30_000,
            playBufferMs = 1_000,
            rebufferMs = 3_000,
        )
        "LARGE" -> BufferProfile(
            minBufferMs = 60_000,
            maxBufferMs = 120_000,
            playBufferMs = 1_500,
            rebufferMs = 8_000,
        )
        else -> BufferProfile(
            minBufferMs = 50_000,
            maxBufferMs = 50_000,
            playBufferMs = 1_000,
            rebufferMs = 5_000,
        )
    }

    fun fadeVolume(
        positionMs: Long,
        durationMs: Long,
        fadeMs: Int,
        hasNext: Boolean,
    ): Float {
        if (fadeMs <= 0 || durationMs <= 0L) return 1f
        val fade = fadeMs.toLong()
        val fadeIn = (positionMs.toFloat() / fade).coerceIn(0f, 1f)
        val fadeOut = if (hasNext) {
            ((durationMs - positionMs).toFloat() / fade).coerceIn(0f, 1f)
        } else {
            1f
        }
        return minOf(fadeIn, fadeOut)
    }
}
