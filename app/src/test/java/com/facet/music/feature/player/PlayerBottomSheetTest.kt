package com.facet.music.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerBottomSheetTest {

    private val hidden = 2000f
    private val collapsed = hidden * PlayerSheetState.COLLAPSED_OFFSET_FRACTION

    @Test
    fun `fast upward fling from near bottom settles to collapsed`() {
        val target = resolveTargetSheetAnchor(
            offsetPx = 1500f,
            velocityY = -1200f,
            collapsedOffsetPx = collapsed,
            hiddenOffsetPx = hidden,
        )
        assertEquals(PlayerSheetAnchor.COLLAPSED, target)
    }

    @Test
    fun `fast upward fling from collapsed settles to expanded`() {
        val target = resolveTargetSheetAnchor(
            offsetPx = collapsed,
            velocityY = -1200f,
            collapsedOffsetPx = collapsed,
            hiddenOffsetPx = hidden,
        )
        assertEquals(PlayerSheetAnchor.EXPANDED, target)
    }

    @Test
    fun `moderate downward fling from expanded settles to collapsed`() {
        val target = resolveTargetSheetAnchor(
            offsetPx = 180f,
            velocityY = 1200f,
            collapsedOffsetPx = collapsed,
            hiddenOffsetPx = hidden,
        )
        assertEquals(PlayerSheetAnchor.COLLAPSED, target)
    }

    @Test
    fun `very fast downward fling dismisses straight to hidden`() {
        val target = resolveTargetSheetAnchor(
            offsetPx = 150f,
            velocityY = 2500f,
            collapsedOffsetPx = collapsed,
            hiddenOffsetPx = hidden,
        )
        assertEquals(PlayerSheetAnchor.HIDDEN, target)
    }

    @Test
    fun `slow release picks nearest anchor`() {
        assertEquals(
            PlayerSheetAnchor.EXPANDED,
            resolveTargetSheetAnchor(120f, 0f, collapsed, hidden),
        )
        assertEquals(
            PlayerSheetAnchor.COLLAPSED,
            resolveTargetSheetAnchor(collapsed + 40f, 0f, collapsed, hidden),
        )
        assertEquals(
            PlayerSheetAnchor.HIDDEN,
            resolveTargetSheetAnchor(1700f, 0f, collapsed, hidden),
        )
    }
}
