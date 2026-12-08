package com.facet.music.core.ui.theme

import com.facet.music.data.repository.AppSettings
import com.facet.music.data.repository.SettingsRepository
import com.facet.music.data.repository.ThemeMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeFamily(val key: String) {
    CLASSIC("CLASSIC"),
    CLOUD("CLOUD"),
    FLOW("FLOW");

    companion object {
        fun fromName(value: String?): ThemeFamily =
            entries.firstOrNull { it.key == value } ?: CLOUD
    }
}

@Serializable
data class ThemeProfile(
    val themeMode: String = ThemeMode.SYSTEM.name,
    val paletteMode: String = "SIGNATURE",
    val customAccentColor: Int? = null,
    val accentEnabled: Boolean = false,
    val amoledBlack: Boolean = false,
    val serifDisplay: Boolean = false,
    val textScale: Float = 1f,
    val shapeStyle: String = "DEFAULT",
    val dockStyle: String = AppSettings.DOCK_FLOATING,
    val dockLabels: String = AppSettings.LABELS_ALWAYS,
    val homeHeroStyle: String = AppSettings.HERO_EDITORIAL,
    val homeShowWavePromo: Boolean = true,
    val playerLayout: String = AppSettings.LAYOUT_ARTWORK,
    val coverShape: String = AppSettings.COVER_AUTO,
    val coverSize: String = AppSettings.COVER_LARGE,
    val playerBackdrop: String = AppSettings.BACKDROP_COVER,
    val progressStyle: String = AppSettings.PROGRESS_WAVE,
    val lyricScale: Float = 1f,
    val lyricBold: Boolean = true,
    val lyricBlur: Boolean = true,
    val miniPlayerClose: Boolean = true,
    val miniPlayerProgress: Boolean = true,
    val tabOrder: List<String> = AppSettings.DEFAULT_TAB_ORDER,
    val hiddenTabs: Set<String> = emptySet(),
    val homeSectionOrder: List<String> = AppSettings.DEFAULT_HOME_SECTION_ORDER,
    val hiddenHomeSections: Set<String> = emptySet(),
    val libraryPlaylistLayout: String = AppSettings.LIBRARY_LIST,
    val glassLevel: String = GlassLevel.OFF.key,
    val glassIntensity: Float = 1f,
    val contentDensity: String = AppSettings.DENSITY_NORMAL,
    val transitionStyle: String = AppSettings.TRANSITION_YANDEX,
    val appTheme: String = ThemeFamily.CLOUD.key,
) {
    fun sanitized(): ThemeProfile = copy(
        themeMode = themeMode.takeIf { value -> ThemeMode.entries.any { it.name == value } }
            ?: ThemeMode.SYSTEM.name,
        paletteMode = paletteMode.takeIf {
            it in setOf("DYNAMIC", "SIGNATURE", "NIGHT_JAZZ", "PAPER", "MONO")
        } ?: "SIGNATURE",
        textScale = textScale.coerceIn(0.85f, 1.3f),
        shapeStyle = shapeStyle.takeIf { it in setOf("SOFT", "DEFAULT", "ROUND") } ?: "DEFAULT",
        dockStyle = dockStyle.takeIf { it in AppSettings.DOCK_STYLES } ?: AppSettings.DOCK_FLOATING,
        dockLabels = dockLabels.takeIf { it in AppSettings.DOCK_LABEL_MODES } ?: AppSettings.LABELS_ALWAYS,
        homeHeroStyle = homeHeroStyle.takeIf { it in AppSettings.HERO_STYLES } ?: AppSettings.HERO_EDITORIAL,
        playerLayout = playerLayout.takeIf { it in AppSettings.PLAYER_LAYOUTS } ?: AppSettings.LAYOUT_ARTWORK,
        coverShape = coverShape.takeIf { it in AppSettings.COVER_SHAPES } ?: AppSettings.COVER_AUTO,
        coverSize = coverSize.takeIf { it in AppSettings.COVER_SIZES } ?: AppSettings.COVER_LARGE,
        playerBackdrop = playerBackdrop.takeIf { it in AppSettings.PLAYER_BACKDROPS } ?: AppSettings.BACKDROP_COVER,
        progressStyle = progressStyle.takeIf { it in AppSettings.PROGRESS_STYLES } ?: AppSettings.PROGRESS_WAVE,
        lyricScale = lyricScale.coerceIn(0.85f, 1.25f),
        tabOrder = tabOrder.filter { it in AppSettings.DEFAULT_TAB_ORDER }.distinct()
            .ifEmpty { AppSettings.DEFAULT_TAB_ORDER },
        hiddenTabs = hiddenTabs.filter { it in AppSettings.DEFAULT_TAB_ORDER }.toSet(),
        homeSectionOrder = homeSectionOrder
            .filter { it in AppSettings.DEFAULT_HOME_SECTION_ORDER }
            .distinct()
            .ifEmpty { AppSettings.DEFAULT_HOME_SECTION_ORDER },
        hiddenHomeSections = hiddenHomeSections
            .filter { it in AppSettings.DEFAULT_HOME_SECTION_ORDER }
            .toSet(),
        libraryPlaylistLayout = libraryPlaylistLayout
            .takeIf { it in AppSettings.LIBRARY_LAYOUTS }
            ?: AppSettings.LIBRARY_LIST,
        glassLevel = GlassLevel.fromName(glassLevel).key,
        glassIntensity = glassIntensity.coerceIn(0.5f, 1.5f),
        contentDensity = contentDensity.takeIf { it in AppSettings.CONTENT_DENSITIES }
            ?: AppSettings.DENSITY_NORMAL,
        transitionStyle = transitionStyle.takeIf { it in AppSettings.TRANSITION_STYLES }
            ?: AppSettings.TRANSITION_YANDEX,
        appTheme = ThemeFamily.fromName(appTheme).key,
    )

    fun toJson(): String = json.encodeToString(serializer(), sanitized())

    companion object {
        private val json = Json {
            prettyPrint = false
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun from(settings: AppSettings): ThemeProfile = ThemeProfile(
            themeMode = settings.themeMode.name,
            paletteMode = settings.paletteMode,
            customAccentColor = settings.customAccentColor,
            accentEnabled = settings.accentEnabled,
            amoledBlack = settings.amoledBlack,
            serifDisplay = settings.serifDisplay,
            textScale = settings.textScale,
            shapeStyle = settings.shapeStyle,
            dockStyle = settings.dockStyle,
            dockLabels = settings.dockLabels,
            homeHeroStyle = settings.homeHeroStyle,
            homeShowWavePromo = settings.homeShowWavePromo,
            playerLayout = settings.playerLayout,
            coverShape = settings.coverShape,
            coverSize = settings.coverSize,
            playerBackdrop = settings.playerBackdrop,
            progressStyle = settings.progressStyle,
            lyricScale = settings.lyricScale,
            lyricBold = settings.lyricBold,
            lyricBlur = settings.lyricBlur,
            miniPlayerClose = settings.miniPlayerClose,
            miniPlayerProgress = settings.miniPlayerProgress,
            tabOrder = settings.orderedTabs(),
            hiddenTabs = settings.hiddenTabs,
            homeSectionOrder = settings.orderedHomeSections(),
            hiddenHomeSections = settings.hiddenHomeSections,
            libraryPlaylistLayout = settings.libraryPlaylistLayout,
            glassLevel = settings.glassLevel,
            glassIntensity = settings.glassIntensity,
            contentDensity = settings.contentDensity,
            transitionStyle = settings.transitionStyle,
            appTheme = settings.appTheme,
        ).sanitized()

        fun parse(value: String): ThemeProfile? = runCatching {
            json.decodeFromString(serializer(), value).sanitized()
        }.getOrNull()

        fun defaults(theme: ThemeFamily): ThemeProfile = when (theme) {
            ThemeFamily.CLASSIC -> ThemeProfile(
                themeMode = ThemeMode.SYSTEM.name,
                paletteMode = "SIGNATURE",
                shapeStyle = "DEFAULT",
                dockStyle = AppSettings.DOCK_ATTACHED,
                homeHeroStyle = AppSettings.HERO_MINIMAL,
                homeSectionOrder = listOf(
                    AppSettings.SECTION_HERO,
                    AppSettings.SECTION_RECENT,
                    AppSettings.SECTION_RECOMMENDATIONS,
                    AppSettings.SECTION_CHARTS,
                    AppSettings.SECTION_NEW_RELEASES,
                    AppSettings.SECTION_GENRES,
                    AppSettings.SECTION_FORGOTTEN,
                    AppSettings.SECTION_FRESH_LIKES,
                    AppSettings.SECTION_MEMORIES,
                ),
                playerLayout = AppSettings.LAYOUT_ARTWORK,
                playerBackdrop = AppSettings.BACKDROP_SOLID,
                glassLevel = GlassLevel.OFF.key,
                transitionStyle = AppSettings.TRANSITION_SPOTIFY,
                appTheme = ThemeFamily.CLASSIC.key,
            ).sanitized()

            ThemeFamily.CLOUD -> ThemeProfile(
                themeMode = ThemeMode.SYSTEM.name,
                paletteMode = "DYNAMIC",
                shapeStyle = "DEFAULT",
                dockStyle = AppSettings.DOCK_FLOATING,
                homeHeroStyle = AppSettings.HERO_MINIMAL,
                playerLayout = AppSettings.LAYOUT_ARTWORK,
                playerBackdrop = AppSettings.BACKDROP_COVER,
                glassLevel = GlassLevel.TINT.key,
                transitionStyle = AppSettings.TRANSITION_CLOUD,
                appTheme = ThemeFamily.CLOUD.key,
            ).sanitized()

            ThemeFamily.FLOW -> ThemeProfile(
                themeMode = ThemeMode.SYSTEM.name,
                paletteMode = "DYNAMIC",
                shapeStyle = "ROUND",
                dockStyle = AppSettings.DOCK_FLOATING,
                homeHeroStyle = AppSettings.HERO_MINIMAL,
                homeSectionOrder = listOf(
                    AppSettings.SECTION_RECOMMENDATIONS,
                    AppSettings.SECTION_CHARTS,
                    AppSettings.SECTION_NEW_RELEASES,
                    AppSettings.SECTION_GENRES,
                    AppSettings.SECTION_RECENT,
                    AppSettings.SECTION_FORGOTTEN,
                    AppSettings.SECTION_FRESH_LIKES,
                    AppSettings.SECTION_MEMORIES,
                ),
                playerLayout = AppSettings.LAYOUT_IMMERSIVE,
                playerBackdrop = AppSettings.BACKDROP_COVER,
                progressStyle = AppSettings.PROGRESS_WAVE,
                glassLevel = GlassLevel.LIQUID.key,
                glassIntensity = 1.0f,
                transitionStyle = AppSettings.TRANSITION_YANDEX,
                appTheme = ThemeFamily.FLOW.key,
            ).sanitized()
        }
    }
}

suspend fun SettingsRepository.applyThemeProfile(
    profile: ThemeProfile,
    preserveGlobals: Boolean = true,
) {
    val safe = profile.sanitized()
    applyAppearanceBatch { current ->
        current.copy(
            themeMode = ThemeMode.entries.firstOrNull { it.name == safe.themeMode } ?: ThemeMode.SYSTEM,
            paletteMode = safe.paletteMode,
            customAccentColor = safe.customAccentColor,
            accentEnabled = safe.accentEnabled,
            amoledBlack = safe.amoledBlack,
            serifDisplay = safe.serifDisplay,
            textScale = if (preserveGlobals) current.textScale else safe.textScale,
            shapeStyle = safe.shapeStyle,
            dockStyle = safe.dockStyle,
            dockLabels = safe.dockLabels,
            homeHeroStyle = safe.homeHeroStyle,
            homeShowWavePromo = safe.homeShowWavePromo,
            playerLayout = safe.playerLayout,
            coverShape = safe.coverShape,
            coverSize = safe.coverSize,
            playerBackdrop = safe.playerBackdrop,
            progressStyle = safe.progressStyle,
            lyricScale = safe.lyricScale,
            lyricBold = safe.lyricBold,
            lyricBlur = safe.lyricBlur,
            miniPlayerClose = safe.miniPlayerClose,
            miniPlayerProgress = safe.miniPlayerProgress,
            tabOrder = if (preserveGlobals) current.tabOrder else safe.tabOrder,
            hiddenTabs = if (preserveGlobals) current.hiddenTabs else safe.hiddenTabs,
            homeSectionOrder = safe.homeSectionOrder,
            hiddenHomeSections = safe.hiddenHomeSections,
            libraryPlaylistLayout = safe.libraryPlaylistLayout,
            glassLevel = safe.glassLevel,
            glassIntensity = safe.glassIntensity,
            contentDensity = safe.contentDensity,
            transitionStyle = safe.transitionStyle,
            appTheme = safe.appTheme,
        )
    }
}
