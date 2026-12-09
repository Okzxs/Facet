package com.facet.music.core.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CrossfadeEngineTest {

    private fun mockPlayer(
        items: List<MediaItem>,
        durationMs: Long = 180_000L,
        positionMs: () -> Long,
        playing: () -> Boolean,
        state: () -> Int = { Player.STATE_READY },
        nextIndex: () -> Int = { if (items.size > 1) 1 else C.INDEX_UNSET },
    ): ExoPlayer {
        val player = mockk<ExoPlayer>(relaxed = true)
        every { player.isPlaying } answers { playing() }
        every { player.playbackState } answers { state() }
        every { player.repeatMode } returns Player.REPEAT_MODE_OFF
        every { player.playbackParameters } returns PlaybackParameters.DEFAULT
        every { player.duration } returns durationMs
        every { player.currentPosition } answers { positionMs() }
        every { player.mediaItemCount } returns items.size
        every { player.nextMediaItemIndex } answers { nextIndex() }
        every { player.getMediaItemAt(any()) } answers { items[firstArg()] }
        return player
    }

    @Test
    fun `arms fades hands off at midpoint and resets outgoing player`() {
        val items = listOf(
            MediaItem.Builder().setMediaId("a").build(),
            MediaItem.Builder().setMediaId("b").build(),
        )
        var now = 1_000L
        var outPos = 175_000L
        var outPlaying = true
        var intoPlaying = false
        val outgoing = mockPlayer(items, positionMs = { outPos }, playing = { outPlaying })
        val incoming = mockPlayer(items, positionMs = { 0L }, playing = { intoPlaying }, nextIndex = { C.INDEX_UNSET })
        every { incoming.play() } answers { intoPlaying = true }
        var active: ExoPlayer = outgoing
        val handoffs = mutableListOf<Pair<ExoPlayer, ExoPlayer>>()
        val gains = mutableMapOf<ExoPlayer, Float>()

        val engine = CrossfadeEngine(
            scope = TestScope(),
            activePlayer = { active },
            acquireStandby = { incoming },
            fadeDurationMs = { 4_000 },
            onHandoff = { out, into ->
                handoffs += out to into
                active = into
            },
            setPlayerGain = { p, g, _ -> gains[p] = g },
            elapsedMs = { now },
        )

        engine.tickNow()
        verify(exactly = 1) { incoming.prepare() }

        outPos = 176_500L
        engine.tickNow()
        verify(exactly = 1) { incoming.play() }

        now += 2_000L
        engine.tickNow()
        assertEquals(1, handoffs.size)
        assertTrue(handoffs.first().first === outgoing && handoffs.first().second === incoming)

        now += 2_500L
        engine.tickNow()
        verify(atLeast = 1) { outgoing.pause() }
        verify(atLeast = 1) { outgoing.clearMediaItems() }
        assertEquals(1f, gains[incoming] ?: 0f, 0.001f)
    }

    @Test
    fun `user seek while armed cancels transition and resets standby`() {
        val items = listOf(
            MediaItem.Builder().setMediaId("a").build(),
            MediaItem.Builder().setMediaId("b").build(),
        )
        val outgoing = mockPlayer(items, positionMs = { 175_000L }, playing = { true })
        val incoming = mockPlayer(items, positionMs = { 0L }, playing = { false }, nextIndex = { C.INDEX_UNSET })
        val gains = mutableMapOf<ExoPlayer, Float>()

        val engine = CrossfadeEngine(
            scope = TestScope(),
            activePlayer = { outgoing },
            acquireStandby = { incoming },
            fadeDurationMs = { 4_000 },
            onHandoff = { _, _ -> },
            setPlayerGain = { p, g, _ -> gains[p] = g },
            elapsedMs = { 1_000L },
        )

        engine.tickNow()
        verify(exactly = 1) { incoming.prepare() }

        engine.onUserSeekOrSkip()
        verify(atLeast = 1) { incoming.clearMediaItems() }
        assertEquals(1f, gains[outgoing] ?: 0f, 0.001f)
    }

    @Test
    fun `disabled crossfade never arms standby and keeps active gain at unity`() {
        val items = listOf(
            MediaItem.Builder().setMediaId("a").build(),
            MediaItem.Builder().setMediaId("b").build(),
        )
        val outgoing = mockPlayer(items, positionMs = { 177_000L }, playing = { true })
        var standbyCalls = 0
        val gains = mutableMapOf<ExoPlayer, Float>()

        val engine = CrossfadeEngine(
            scope = TestScope(),
            activePlayer = { outgoing },
            acquireStandby = {
                standbyCalls++
                mockk(relaxed = true)
            },
            fadeDurationMs = { 0 },
            onHandoff = { _, _ -> },
            setPlayerGain = { p, g, _ -> gains[p] = g },
            elapsedMs = { 1_000L },
        )

        engine.tickNow()
        assertEquals(0, standbyCalls)
        assertEquals(1f, gains[outgoing] ?: 0f, 0.001f)
    }
}
