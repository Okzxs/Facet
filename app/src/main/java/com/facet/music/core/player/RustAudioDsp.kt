package com.facet.music.core.player

import java.nio.ByteBuffer

object RustAudioDsp {

    val isAvailable: Boolean = runCatching {
        System.loadLibrary("facet_audio_dsp")
        true
    }.getOrDefault(false)

    @JvmStatic
    external fun nativeCreate(sampleRate: Int, channels: Int, targetLufs: Float): Long

    @JvmStatic
    external fun nativeDestroy(handle: Long)

    @JvmStatic
    external fun nativeReset(handle: Long)

    @JvmStatic
    external fun nativeResetFilters(handle: Long)

    @JvmStatic
    external fun nativeReconfigure(handle: Long, sampleRate: Int, channels: Int)

    @JvmStatic
    external fun nativeSetEnabled(handle: Long, enabled: Boolean)

    @JvmStatic
    external fun nativeSetEqualizer(handle: Long, enabled: Boolean, bandsDb: FloatArray)

    @JvmStatic
    external fun nativeSetCrossfadeGain(handle: Long, targetGain: Float, rampMs: Float)

    @JvmStatic
    external fun nativeEqualPowerGains(progress: Float): FloatArray?

    @JvmStatic
    external fun nativeProcessPcm16(handle: Long, buffer: ByteBuffer, offset: Int, length: Int)

    @JvmStatic
    external fun nativeProcessFloat(handle: Long, buffer: ByteBuffer, offset: Int, length: Int)

    @JvmStatic
    external fun nativeMeasuredLufs(handle: Long): Float
}
