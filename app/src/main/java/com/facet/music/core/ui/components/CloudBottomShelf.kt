package com.facet.music.core.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.facet.music.core.ui.theme.GlassLevel
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.glassSurfaceColor
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.data.model.Track
import com.facet.music.navigation.BottomNavItem
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

@OptIn(ExperimentalHazeApi::class)
@Composable
fun CloudBottomShelf(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
    labels: DockLabels,
    showDock: Boolean,
    showMiniPlayer: Boolean,
    track: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onExpandClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCloseClick: () -> Unit,
    currentFraction: () -> Float,
    coverModifier: Modifier,
    showClose: Boolean,
    showProgress: Boolean,
    attached: Boolean,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onPullExpandStart: () -> Unit = {},
    onPullExpandDelta: (Float) -> Unit = {},
    onPullExpandEnd: (Float) -> Unit = {},
) {
    if (!showDock && !showMiniPlayer) return
    val style = LocalFacetStyle.current
    val family = style.family
    val glassLevel = style.effectiveGlassLevel
    val intensity = style.glassIntensity.coerceIn(0.5f, 1.5f)
    val isClassicM3 = family == ThemeFamily.CLASSIC
    val isSeparateFloating = !attached && !isClassicM3

    if (isClassicM3 && attached) {
        Column(modifier = modifier.fillMaxWidth()) {
            if (showMiniPlayer && track != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp,
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                ) {
                    FloatingMiniPlayer(
                        track = track,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        onExpandClick = onExpandClick,
                        onPlayPauseClick = onPlayPauseClick,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onCloseClick = onCloseClick,
                        currentFraction = currentFraction,
                        coverModifier = coverModifier,
                        showClose = showClose,
                        showProgress = showProgress,
                        embedded = true,
                        onPullExpandStart = onPullExpandStart,
                        onPullExpandDelta = onPullExpandDelta,
                        onPullExpandEnd = onPullExpandEnd,
                    )
                }
            }
            if (showDock) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        ExpressiveBottomDock(
                            items = items,
                            selectedRoute = selectedRoute,
                            onSelect = onSelect,
                            labels = labels,
                        )
                    }
                }
            } else {
                Spacer(Modifier.navigationBarsPadding())
            }
        }
        return
    }

    if (isSeparateFloating) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (showMiniPlayer && track != null) {
                val miniRadius = if (family == ThemeFamily.FLOW) 24.dp else 22.dp
                val miniShape = RoundedCornerShape(miniRadius)
                GlassShelfSurface(
                    shape = miniShape,
                    glassLevel = glassLevel,
                    intensity = intensity,
                    hazeState = hazeState,
                    base = MaterialTheme.colorScheme.surfaceContainerHigh,
                    cornerRadiusDp = miniRadius,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FloatingMiniPlayer(
                        track = track,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        onExpandClick = onExpandClick,
                        onPlayPauseClick = onPlayPauseClick,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onCloseClick = onCloseClick,
                        currentFraction = currentFraction,
                        coverModifier = coverModifier,
                        showClose = showClose,
                        showProgress = showProgress,
                        embedded = true,
                        onPullExpandStart = onPullExpandStart,
                        onPullExpandDelta = onPullExpandDelta,
                        onPullExpandEnd = onPullExpandEnd,
                    )
                }
                if (showDock) {
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (showDock) {
                val dockShape = RoundedCornerShape(percent = 50)
                ExpressiveBottomDock(
                    items = items,
                    selectedRoute = selectedRoute,
                    onSelect = onSelect,
                    labels = labels,
                    modifier = Modifier.fillMaxWidth(),
                    barBackground = { bgModifier ->
                        GlassShelfSurface(
                            shape = dockShape,
                            glassLevel = glassLevel,
                            intensity = intensity,
                            hazeState = hazeState,
                            base = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = bgModifier,
                        ) {}
                    },
                )
            }
        }
        return
    }

    val shape = if (attached) {
        RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    } else {
        MaterialTheme.shapes.extraLarge
    }
    val positionedModifier = if (attached) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    }
    GlassShelfSurface(
        shape = shape,
        glassLevel = glassLevel,
        intensity = intensity,
        hazeState = hazeState,
        base = MaterialTheme.colorScheme.surfaceContainerHigh,
        floatingShadow = !attached,
        cornerRadiusDp = 28.dp,
        modifier = positionedModifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = Motion.spatialDefault())
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            if (showMiniPlayer && track != null) {
                FloatingMiniPlayer(
                    track = track,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onExpandClick = onExpandClick,
                    onPlayPauseClick = onPlayPauseClick,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onCloseClick = onCloseClick,
                    currentFraction = currentFraction,
                    coverModifier = coverModifier,
                    showClose = showClose,
                    showProgress = showProgress,
                    embedded = true,
                    onPullExpandStart = onPullExpandStart,
                    onPullExpandDelta = onPullExpandDelta,
                    onPullExpandEnd = onPullExpandEnd,
                )
                if (showDock) {
                    Spacer(Modifier.height(4.dp))
                }
            }
            if (showDock) {
                ExpressiveBottomDock(
                    items = items,
                    selectedRoute = selectedRoute,
                    onSelect = onSelect,
                    labels = labels,
                )
            }
        }
    }
}

@OptIn(ExperimentalHazeApi::class)
@Composable
private fun GlassShelfSurface(
    shape: Shape,
    glassLevel: GlassLevel,
    intensity: Float,
    hazeState: HazeState?,
    base: Color,
    modifier: Modifier = Modifier,
    floatingShadow: Boolean = true,
    cornerRadiusDp: Dp? = null,
    content: @Composable () -> Unit,
) {
    val blurred = glassLevel.usesBlur && hazeState != null
    val surfaceColor = if (blurred) Color.Transparent else glassSurfaceColor(base)
    val hazeStyle = if (blurred) {
        val baseAlpha = if (glassLevel == GlassLevel.LIQUID) 0.42f else 0.58f
        val alpha = (baseAlpha - (intensity - 1f) * 0.10f).coerceIn(0.24f, 0.74f)
        val radius = ((if (glassLevel == GlassLevel.LIQUID) 22f else 16f) * intensity)
            .coerceIn(10f, 28f).dp
        HazeStyle(
            backgroundColor = base,
            tints = listOf(HazeTint(base.copy(alpha = alpha))),
            blurRadius = radius,
            noiseFactor = 0.018f,
            fallbackTint = HazeTint(base),
        )
    } else {
        HazeStyle.Unspecified
    }
    val surfaceModifier = if (blurred) {
        modifier
            .clip(shape)
            .hazeEffect(hazeState, style = hazeStyle) {
                inputScale = HazeInputScale.Fixed(0.33f)
            }
            .then(
                if (glassLevel.usesLiquidLens) {
                    Modifier.liquidGlassHighlightRim(
                        alpha = (0.72f * intensity).coerceIn(0.4f, 1f),
                        strokeWidthDp = 1.1.dp,
                        cornerRadiusDp = cornerRadiusDp,
                    )
                } else {
                    Modifier
                },
            )
    } else {
        modifier
    }
    val border = glassRimBorder(glassLevel, intensity) ?: BorderStroke(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    )
    Surface(
        modifier = surfaceModifier,
        shape = shape,
        color = surfaceColor,
        tonalElevation = if (blurred) 0.dp else 2.dp,
        shadowElevation = if (floatingShadow) (if (blurred) 10.dp else 4.dp) else 0.dp,
        border = border,
        content = content,
    )
}
