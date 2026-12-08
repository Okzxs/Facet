package com.facet.music.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAudioConfigTest {

    @Test
    fun `fade is disabled at zero`() {
        assertEquals(1f, PlaybackAudioConfig.fadeVolume(5_000, 200_000, 0, true), 0.001f)
    }

    @Test
    fun `fade in ramps up`() {
        assertEquals(0f, PlaybackAudioConfig.fadeVolume(0, 200_000, 3_000, true), 0.001f)
        assertEquals(0.5f, PlaybackAudioConfig.fadeVolume(1_500, 200_000, 3_000, true), 0.01f)
        assertEquals(1f, PlaybackAudioConfig.fadeVolume(10_000, 200_000, 3_000, true), 0.001f)
    }

    @Test
    fun `fade out only before the next track`() {
        assertEquals(0.5f, PlaybackAudioConfig.fadeVolume(198_500, 200_000, 3_000, true), 0.01f)
        assertEquals(1f, PlaybackAudioConfig.fadeVolume(198_500, 200_000, 3_000, false), 0.001f)
    }

    @Test
    fun `fade never exceeds one`() {
        val value = PlaybackAudioConfig.fadeVolume(100_000, 200_000, 3_000, true)
        assertTrue(value in 0f..1f)
    }

    @Test
    fun `fade duration sanitizes continuously up to 12 seconds`() {
        assertEquals(0, PlaybackAudioConfig.sanitizeFade(-500))
        assertEquals(0, PlaybackAudioConfig.sanitizeFade(0))
        assertEquals(1_000, PlaybackAudioConfig.sanitizeFade(1_234))
        assertEquals(3_000, PlaybackAudioConfig.sanitizeFade(3_000))
        assertEquals(9_000, PlaybackAudioConfig.sanitizeFade(9_000))
        assertEquals(12_000, PlaybackAudioConfig.sanitizeFade(20_000))
    }

    @Test
    fun `equal power crossfade gains hold smooth energy without clipping`() {
        val start = PlaybackAudioConfig.equalPowerGains(0f)
        assertEquals(1f, start.outgoing, 0.001f)
        assertEquals(0f, start.incoming, 0.001f)

        val mid = PlaybackAudioConfig.equalPowerGains(0.5f)
        assertEquals(mid.outgoing, mid.incoming, 0.001f)
        assertTrue(mid.outgoing in 0.55f..0.65f)
        assertTrue(mid.outgoing + mid.incoming <= 1.25f)

        val end = PlaybackAudioConfig.equalPowerGains(1f)
        assertEquals(0f, end.outgoing, 0.001f)
        assertEquals(1f, end.incoming, 0.001f)
    }

    @Test
    fun `buffer profiles grow from small to large`() {
        val small = PlaybackAudioConfig.bufferProfile("SMALL")
        val medium = PlaybackAudioConfig.bufferProfile("MEDIUM")
        val large = PlaybackAudioConfig.bufferProfile("LARGE")

        assertTrue(small.maxBufferMs < medium.maxBufferMs)
        assertTrue(medium.maxBufferMs < large.maxBufferMs)
        assertTrue(small.minBufferMs < large.minBufferMs)
        assertEquals(medium, PlaybackAudioConfig.bufferProfile("unknown"))
    }
}
