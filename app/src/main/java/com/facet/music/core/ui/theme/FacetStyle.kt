package com.facet.music.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class GlassLevel(val key: String) {
    OFF("OFF"),
    TINT("TINT"),
    BLUR("BLUR"),
    LIQUID("LIQUID");

    val usesBlur: Boolean get() = this == BLUR || this == LIQUID

    companion object {
        fun fromName(value: String?): GlassLevel =
            entries.firstOrNull { it.key == value } ?: OFF
    }
}

data class FacetStyle(
    val family: ThemeFamily = ThemeFamily.CLOUD,
    val glassLevel: GlassLevel = GlassLevel.OFF,
)

val LocalFacetStyle = staticCompositionLocalOf { FacetStyle() }

@Composable
fun glassSurfaceColor(base: Color): Color =
    if (LocalFacetStyle.current.glassLevel != GlassLevel.OFF) {
        base.copy(alpha = 0.82f)
    } else {
        base
    }
