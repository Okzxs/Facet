package com.facet.music.core.ui.theme

import com.facet.music.data.repository.AppSettings
import com.facet.music.data.repository.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeProfileTest {

    @Test
    fun `profile round trips through json`() {
        val original = ThemeProfile(
            themeMode = ThemeMode.DARK.name,
            paletteMode = "NIGHT_JAZZ",
            customAccentColor = 0xFF5B63D6.toInt(),
            accentEnabled = true,
            amoledBlack = true,
            shapeStyle = "ROUND",
            dockStyle = AppSettings.DOCK_ATTACHED,
            dockLabels = AppSettings.LABELS_SELECTED,
            homeHeroStyle = AppSettings.HERO_MINIMAL,
            playerLayout = AppSettings.LAYOUT_IMMERSIVE,
            coverShape = AppSettings.COVER_CIRCLE,
            coverSize = AppSettings.COVER_MEDIUM,
            playerBackdrop = AppSettings.BACKDROP_SOLID,
            progressStyle = AppSettings.PROGRESS_LINE,
            miniPlayerClose = false,
            miniPlayerProgress = false,
            tabOrder = listOf("wave", "home", "search", "library"),
            hiddenTabs = setOf("library"),
            homeSectionOrder = listOf(
                AppSettings.SECTION_RECOMMENDATIONS,
                AppSettings.SECTION_HERO,
            ),
            hiddenHomeSections = setOf(AppSettings.SECTION_CHARTS),
            libraryPlaylistLayout = AppSettings.LIBRARY_LIST,
            glassLevel = GlassLevel.LIQUID.key,
            appTheme = ThemeFamily.FLOW.key,
        ).sanitized()

        val parsed = ThemeProfile.parse(original.toJson())

        assertEquals(original, parsed)
    }

    @Test
    fun `each theme has its own defaults`() {
        val classic = ThemeProfile.defaults(ThemeFamily.CLASSIC)
        val cloud = ThemeProfile.defaults(ThemeFamily.CLOUD)
        val flow = ThemeProfile.defaults(ThemeFamily.FLOW)

        assertEquals(ThemeFamily.CLASSIC.key, classic.appTheme)
        assertEquals(ThemeFamily.CLOUD.key, cloud.appTheme)
        assertEquals(ThemeFamily.FLOW.key, flow.appTheme)
        assertEquals("SIGNATURE", classic.paletteMode)
        assertEquals("DYNAMIC", cloud.paletteMode)
        assertEquals("DYNAMIC", flow.paletteMode)
        assertEquals(GlassLevel.OFF.key, classic.glassLevel)
        assertEquals(GlassLevel.TINT.key, cloud.glassLevel)
        assertEquals(GlassLevel.LIQUID.key, flow.glassLevel)
        assertEquals(AppSettings.DOCK_ATTACHED, classic.dockStyle)
        assertEquals(AppSettings.DOCK_FLOATING, cloud.dockStyle)
        assertEquals(AppSettings.DOCK_FLOATING, flow.dockStyle)
        assertEquals(AppSettings.LIBRARY_LIST, flow.libraryPlaylistLayout)
        assertEquals(AppSettings.TRANSITION_YANDEX, flow.transitionStyle)
        assertEquals(AppSettings.TRANSITION_CLOUD, cloud.transitionStyle)
        assertEquals(AppSettings.TRANSITION_SPOTIFY, classic.transitionStyle)
    }

    @Test
    fun `new glass intensity density and transition survive json round trip`() {
        val original = ThemeProfile(
            glassLevel = GlassLevel.LIQUID.key,
            glassIntensity = 1.35f,
            contentDensity = AppSettings.DENSITY_AIRY,
            transitionStyle = AppSettings.TRANSITION_SPOTIFY,
            appTheme = ThemeFamily.FLOW.key,
        ).sanitized()

        val parsed = ThemeProfile.parse(original.toJson())

        assertEquals(original, parsed)
        assertEquals(1.35f, parsed?.glassIntensity)
        assertEquals(AppSettings.DENSITY_AIRY, parsed?.contentDensity)
        assertEquals(AppSettings.TRANSITION_SPOTIFY, parsed?.transitionStyle)
    }

    @Test
    fun `theme settings keep user overrides`() {
        val settings = AppSettings(
            appTheme = ThemeFamily.FLOW.key,
            glassLevel = GlassLevel.LIQUID.key,
            paletteMode = "MONO",
            shapeStyle = "ROUND",
            libraryPlaylistLayout = AppSettings.LIBRARY_LIST,
        )

        val profile = ThemeProfile.from(settings)

        assertEquals(ThemeFamily.FLOW.key, profile.appTheme)
        assertEquals(GlassLevel.LIQUID.key, profile.glassLevel)
        assertEquals("MONO", profile.paletteMode)
        assertEquals("ROUND", profile.shapeStyle)
        assertNotNull(ThemeProfile.parse(profile.toJson()))
    }
}
