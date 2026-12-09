package com.facet.music.core.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

@UnstableApi
class RustLoudnessAudioProcessor(
    private val targetLufs: Float = DEFAULT_TARGET_LUFS,
) : BaseAudioProcessor() {

    private val enabledFlag = AtomicBoolean(false)
    private var nativeHandle: Long = 0L
    private var activeEncoding: Int = C.ENCODING_INVALID
    private var lastAppliedEnabled: Boolean = false

    fun setEnabled(enabled: Boolean) {
        enabledFlag.set(enabled)
    }

    fun isEnabled(): Boolean = enabledFlag.get()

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
            val nowEnabled = enabledFlag.get()
            RustAudioDsp.nativeSetEnabled(nativeHandle, nowEnabled)
            lastAppliedEnabled = nowEnabled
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
            val nowEnabled = enabledFlag.get()
            if (nowEnabled != lastAppliedEnabled) {
                RustAudioDsp.nativeSetEnabled(handle, nowEnabled)
                lastAppliedEnabled = nowEnabled
            }
            if (nowEnabled && out.isDirect) {
                when (activeEncoding) {
                    C.ENCODING_PCM_16BIT -> RustAudioDsp.nativeProcessPcm16(handle, out, 0, remaining)
                    C.ENCODING_PCM_FLOAT -> RustAudioDsp.nativeProcessFloat(handle, out, 0, remaining)
                }
            }
        }
    }

    override fun onFlush() {
        val handle = nativeHandle
        if (handle != 0L && RustAudioDsp.isAvailable) {
            RustAudioDsp.nativeReset(handle)
        }
    }

    override fun onReset() {
        val handle = nativeHandle
        nativeHandle = 0L
        activeEncoding = C.ENCODING_INVALID
        if (handle != 0L && RustAudioDsp.isAvailable) {
            RustAudioDsp.nativeDestroy(handle)
        }
    }

    companion object {
        const val DEFAULT_TARGET_LUFS = -14.0f
    }
}
