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
            appTheme = settings.appTheme,
        ).sanitized()

        fun parse(value: String): ThemeProfile? = runCatching {
            json.decodeFromString(serializer(), value).sanitized()
        }.getOrNull()

        fun defaults(theme: ThemeFamily): ThemeProfile = when (theme) {
            ThemeFamily.CLASSIC -> ThemeProfile(
                themeMode = ThemeMode.LIGHT.name,
                paletteMode = "NIGHT_JAZZ",
                shapeStyle = "SOFT",
                homeHeroStyle = AppSettings.HERO_MINIMAL,
                homeSectionOrder = listOf(
                    AppSettings.SECTION_HERO,
                    AppSettings.SECTION_RECENT,
                    AppSettings.SECTION_CHARTS,
                    AppSettings.SECTION_NEW_RELEASES,
                    AppSettings.SECTION_GENRES,
                    AppSettings.SECTION_RECOMMENDATIONS,
                    AppSettings.SECTION_FORGOTTEN,
                    AppSettings.SECTION_FRESH_LIKES,
                    AppSettings.SECTION_MEMORIES,
                ),
                playerLayout = AppSettings.LAYOUT_SIDE,
                playerBackdrop = AppSettings.BACKDROP_SOLID,
                glassLevel = GlassLevel.OFF.key,
                appTheme = ThemeFamily.CLASSIC.key,
            ).sanitized()

            ThemeFamily.CLOUD -> ThemeProfile(
                themeMode = ThemeMode.SYSTEM.name,
                paletteMode = "SIGNATURE",
                shapeStyle = "DEFAULT",
                homeHeroStyle = AppSettings.HERO_MINIMAL,
                glassLevel = GlassLevel.OFF.key,
                appTheme = ThemeFamily.CLOUD.key,
            ).sanitized()

            ThemeFamily.FLOW -> ThemeProfile(
                themeMode = ThemeMode.LIGHT.name,
                paletteMode = "DYNAMIC",
                shapeStyle = "ROUND",
                dockStyle = AppSettings.DOCK_ATTACHED,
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
                glassLevel = GlassLevel.OFF.key,
                appTheme = ThemeFamily.FLOW.key,
            ).sanitized()
        }
    }
}

suspend fun SettingsRepository.applyThemeProfile(profile: ThemeProfile) {
    val safe = profile.sanitized()
    setThemeMode(ThemeMode.entries.firstOrNull { it.name == safe.themeMode } ?: ThemeMode.SYSTEM)
    setPaletteMode(safe.paletteMode)
    setCustomAccentColor(safe.customAccentColor)
    setAccentEnabled(safe.accentEnabled)
    setAmoledBlack(safe.amoledBlack)
    setSerifDisplay(safe.serifDisplay)
    setTextScale(safe.textScale)
    setShapeStyle(safe.shapeStyle)
    setDockStyle(safe.dockStyle)
    setDockLabels(safe.dockLabels)
    setHomeHeroStyle(safe.homeHeroStyle)
    setHomeShowWavePromo(safe.homeShowWavePromo)
    setPlayerLayout(safe.playerLayout)
    setCoverShape(safe.coverShape)
    setCoverSize(safe.coverSize)
    setPlayerBackdrop(safe.playerBackdrop)
    setProgressStyle(safe.progressStyle)
    setLyricScale(safe.lyricScale)
    setLyricBold(safe.lyricBold)
    setLyricBlur(safe.lyricBlur)
    setMiniPlayerClose(safe.miniPlayerClose)
    setMiniPlayerProgress(safe.miniPlayerProgress)
    setTabOrder(safe.tabOrder)
    setHiddenTabs(safe.hiddenTabs)
    setHomeSectionOrder(safe.homeSectionOrder)
    setHiddenHomeSections(safe.hiddenHomeSections)
    setLibraryPlaylistLayout(safe.libraryPlaylistLayout)
    setGlassLevel(safe.glassLevel)
    setAppTheme(safe.appTheme)
}
