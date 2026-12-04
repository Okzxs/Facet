package com.facet.music.core.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.facet.music.core.ui.theme.GlassLevel
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.glassSurfaceColor
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import com.facet.music.data.model.Track
import com.facet.music.navigation.BottomNavItem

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
) {
    if (!showDock && !showMiniPlayer) return
    val shape = if (attached) {
        RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    } else {
        MaterialTheme.shapes.extraLarge
    }
    val glassLevel = LocalFacetStyle.current.glassLevel
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val blurred = glassLevel.usesBlur && hazeState != null
    val surfaceColor = if (blurred) Color.Transparent else glassSurfaceColor(base)
    val hazeStyle = if (blurred) {
        val alpha = if (glassLevel == GlassLevel.LIQUID) 0.42f else 0.58f
        HazeStyle(
            backgroundColor = base,
            tints = listOf(HazeTint(base.copy(alpha = alpha))),
            blurRadius = if (glassLevel == GlassLevel.LIQUID) 22.dp else 16.dp,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(base),
        )
    } else {
        HazeStyle.Unspecified
    }
    val glassModifier = if (blurred) {
        modifier.clip(shape).hazeEffect(hazeState, style = hazeStyle) {
            inputScale = HazeInputScale.Fixed(0.33f)
        }
    } else {
        modifier
    }
    Surface(
        modifier = if (attached) {
            glassModifier.fillMaxWidth()
        } else {
            glassModifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        },
        shape = shape,
        color = surfaceColor,
        tonalElevation = 0.dp,
        border = if (glassLevel != GlassLevel.OFF) {
            BorderStroke(
                if (glassLevel == GlassLevel.LIQUID) 1.dp else 0.5.dp,
                if (glassLevel == GlassLevel.LIQUID) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
                },
            )
        } else {
            null
        },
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
