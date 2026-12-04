package com.facet.music.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class FacetStyle(
    val family: ThemeFamily = ThemeFamily.CLOUD,
    val glassEnabled: Boolean = false,
)

val LocalFacetStyle = staticCompositionLocalOf { FacetStyle() }

@Composable
fun glassSurfaceColor(base: Color): Color =
    if (LocalFacetStyle.current.glassEnabled) base.copy(alpha = 0.82f) else base
