package com.facet.music.core.ui.theme

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.facet.music.data.repository.AppSettings

enum class GlassLevel(val key: String) {
    OFF("OFF"),
    TINT("TINT"),
    BLUR("BLUR"),
    LIQUID("LIQUID");

    val usesBlur: Boolean get() = this == BLUR || this == LIQUID

    val usesLiquidLens: Boolean get() = this == LIQUID

    companion object {
        fun fromName(value: String?): GlassLevel =
            entries.firstOrNull { it.key == value } ?: OFF
    }
}

data class FacetStyle(
    val family: ThemeFamily = ThemeFamily.CLOUD,
    val glassLevel: GlassLevel = GlassLevel.OFF,
    val glassIntensity: Float = 1f,
    val contentDensity: String = AppSettings.DENSITY_NORMAL,
    val transitionStyle: String = AppSettings.TRANSITION_YANDEX,
    val powerSaveMode: Boolean = false,
) {
    val effectiveGlassLevel: GlassLevel
        get() = when {
            glassLevel == GlassLevel.OFF -> GlassLevel.OFF
            powerSaveMode -> GlassLevel.TINT
            glassLevel == GlassLevel.LIQUID && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> GlassLevel.BLUR
            else -> glassLevel
        }

    val densityScale: Float
        get() = when (contentDensity) {
            AppSettings.DENSITY_COMPACT -> 0.78f
            AppSettings.DENSITY_AIRY -> 1.22f
            else -> 1f
        }
}

val LocalFacetStyle = staticCompositionLocalOf { FacetStyle() }

@Composable
fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
        }.getOrDefault(false)
    }
}

@Composable
fun glassSurfaceColor(base: Color): Color {
    val style = LocalFacetStyle.current
    return when (style.effectiveGlassLevel) {
        GlassLevel.OFF -> base
        GlassLevel.TINT -> base.copy(alpha = (0.86f - (style.glassIntensity - 1f) * 0.12f).coerceIn(0.68f, 0.92f))
        GlassLevel.BLUR -> base.copy(alpha = (0.64f - (style.glassIntensity - 1f) * 0.14f).coerceIn(0.45f, 0.78f))
        GlassLevel.LIQUID -> base.copy(alpha = (0.50f - (style.glassIntensity - 1f) * 0.14f).coerceIn(0.32f, 0.68f))
    }
}
