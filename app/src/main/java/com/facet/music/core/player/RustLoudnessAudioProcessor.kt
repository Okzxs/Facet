package com.facet.music.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@UnstableApi
class RustLoudnessAudioProcessor(
    private val targetLufs: Float = DEFAULT_TARGET_LUFS,
) : BaseAudioProcessor() {

    private val enabledFlag = AtomicBoolean(false)
    private val eqEnabledFlag = AtomicBoolean(false)
    private val eqLock = Any()
    private var eqBands = FloatArray(EqualizerCurve.BAND_CENTERS_HZ.size)
    private val eqVersion = AtomicInteger(0)
    private var appliedEqVersion = -1

    private val crossfadeLock = Any()
    private var crossfadeTargetGain = 1f
    private var crossfadeRampMs = 0f
    private val crossfadeVersion = AtomicInteger(0)
    private var appliedCrossfadeVersion = -1

    private var nativeHandle: Long = 0L
    private var activeEncoding: Int = C.ENCODING_INVALID
    private var lastAppliedEnabled: Boolean = false

    fun setEnabled(enabled: Boolean) {
        enabledFlag.set(enabled)
    }

    fun isEnabled(): Boolean = enabledFlag.get()

    fun setEqualizer(enabled: Boolean, bandsDb: FloatArray) {
        synchronized(eqLock) {
            eqEnabledFlag.set(enabled)
            val copy = FloatArray(EqualizerCurve.BAND_CENTERS_HZ.size)
            val limit = minOf(copy.size, bandsDb.size)
            for (i in 0 until limit) {
                copy[i] = bandsDb[i].coerceIn(-12f, 12f)
            }
            eqBands = copy
            eqVersion.incrementAndGet()
        }
    }

    fun setCrossfadeGain(targetGain: Float, rampMs: Float = 0f) {
        synchronized(crossfadeLock) {
            crossfadeTargetGain = targetGain.coerceIn(0f, 1f)
            crossfadeRampMs = rampMs.coerceAtLeast(0f)
            crossfadeVersion.incrementAndGet()
        }
    }

    fun measuredLufs(): Float {
        val handle = nativeHandle
        if (handle == 0L || !RustAudioDsp.isAvailable) return targetLufs
        return RustAudioDsp.nativeMeasuredLufs(handle)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported || inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            activeEncoding = C.ENCODING_INVALID
            return AudioFormat.NOT_SET
        }
        activeEncoding = inputAudioFormat.encoding
        if (RustAudioDsp.isAvailable) {
            if (nativeHandle == 0L) {
                nativeHandle = RustAudioDsp.nativeCreate(
                    inputAudioFormat.sampleRate,
                    inputAudioFormat.channelCount,
                    targetLufs,
                )
            } else {
                RustAudioDsp.nativeReconfigure(
                    nativeHandle,
                    inputAudioFormat.sampleRate,
                    inputAudioFormat.channelCount,
                )
            }
            syncNativeParams(nativeHandle, force = true)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()

        val handle = nativeHandle
        if (handle != 0L && RustAudioDsp.isAvailable) {
            syncNativeParams(handle, force = false)
            val xfadeActive = synchronized(crossfadeLock) {
                crossfadeTargetGain < 0.999f || crossfadeRampMs > 0f
            }
            val shouldProcess = enabledFlag.get() || eqEnabledFlag.get() || xfadeActive
            if (shouldProcess && out.isDirect) {
                when (activeEncoding) {
                    C.ENCODING_PCM_16BIT -> RustAudioDsp.nativeProcessPcm16(handle, out, 0, remaining)
                    C.ENCODING_PCM_FLOAT -> RustAudioDsp.nativeProcessFloat(handle, out, 0, remaining)
                }
            }
            if (xfadeActive) {
                synchronized(crossfadeLock) {
                    if (crossfadeTargetGain >= 0.999f && crossfadeRampMs > 0f) {
                        crossfadeRampMs = 0f
                    }
                }
            }
        }
    }

    private fun syncNativeParams(handle: Long, force: Boolean) {
        val nowEnabled = enabledFlag.get()
        if (force || nowEnabled != lastAppliedEnabled) {
            RustAudioDsp.nativeSetEnabled(handle, nowEnabled)
            lastAppliedEnabled = nowEnabled
        }
        val currentEqVersion = eqVersion.get()
        if (force || currentEqVersion != appliedEqVersion) {
            val eqOn: Boolean
            val bandsCopy: FloatArray
            synchronized(eqLock) {
                eqOn = eqEnabledFlag.get()
                bandsCopy = eqBands.copyOf()
            }
            RustAudioDsp.nativeSetEqualizer(handle, eqOn, bandsCopy)
            appliedEqVersion = currentEqVersion
        }
        val currentXfadeVersion = crossfadeVersion.get()
        if (force || currentXfadeVersion != appliedCrossfadeVersion) {
            val gain: Float
            val ramp: Float
            synchronized(crossfadeLock) {
                gain = crossfadeTargetGain
                ramp = crossfadeRampMs
            }
            RustAudioDsp.nativeSetCrossfadeGain(handle, gain, ramp)
            appliedCrossfadeVersion = currentXfadeVersion
        }
    }

    @Deprecated("Deprecated in Media3 BaseAudioProcessor")
    override fun onFlush() {
        val handle = nativeHandle
        if (handle != 0L && RustAudioDsp.isAvailable) {
            RustAudioDsp.nativeResetFilters(handle)
            syncNativeParams(handle, force = true)
        }
    }

    override fun onReset() {
        val handle = nativeHandle
        nativeHandle = 0L
        activeEncoding = C.ENCODING_INVALID
        appliedEqVersion = -1
        appliedCrossfadeVersion = -1
        if (handle != 0L && RustAudioDsp.isAvailable) {
            RustAudioDsp.nativeDestroy(handle)
        }
    }

    companion object {
        const val DEFAULT_TARGET_LUFS = -14.0f
    }
}
