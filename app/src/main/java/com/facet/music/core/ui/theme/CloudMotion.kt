package com.facet.music.core.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object CloudSpacing {
    val Screen: Dp = 16.dp
    val Section: Dp = 24.dp
    val Item: Dp = 12.dp
    val Card: Dp = 16.dp
    val CardWide: Dp = 20.dp
    val Header: Dp = 28.dp
}

@Composable
fun Modifier.cloudPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.90f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.press(),
        label = "cloudPressScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = Motion.press(),
        label = "cloudPressAlpha",
    )
    if (scale == 1f && alpha == 1f) return this
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

fun Modifier.springItemEntrance(
    key: Any = Unit,
    index: Int = 0,
    offsetDp: Dp = 36.dp,
    initialScale: Float = 0.92f,
    staggerMs: Int = 42,
): Modifier = composed {
    val progress = remember(key) { Animatable(0f) }
    val alpha = remember(key) { Animatable(if (index == 0) 0.4f else 0f) }
    val offsetPx = with(LocalDensity.current) { offsetDp.toPx() }
    LaunchedEffect(key) {
        val wait = (index.coerceIn(0, 10) * staggerMs).toLong()
        if (wait > 0L) delay(wait)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = Motion.EmphasizedDecelerate),
            )
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = Motion.expressiveEnter(),
        )
    }
    this.graphicsLayer {
        val p = progress.value
        val s = initialScale + (1f - initialScale) * p
        scaleX = s
        scaleY = s
        translationY = offsetPx * (1f - p)
        this.alpha = alpha.value
        transformOrigin = TransformOrigin(0.5f, 0.25f)
    }
}

@Composable
private fun rememberScrollScale(
    state: LazyListState,
    key: Any,
    minScale: Float,
) = remember(state, key) {
    derivedStateOf {
        val layout = state.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == key }
            ?: return@derivedStateOf 1f
        val viewport = (layout.viewportEndOffset - layout.viewportStartOffset)
            .toFloat()
            .coerceAtLeast(1f)
        val center = item.offset + item.size / 2f
        val viewportCenter = layout.viewportStartOffset + viewport / 2f
        val distance = abs(center - viewportCenter) / (viewport / 2f)
        (1f - distance * (1f - minScale)).coerceIn(minScale, 1f)
    }
}

@Composable
fun Modifier.cloudScrollScale(
    state: LazyListState,
    key: Any,
    minScale: Float = 0.92f,
): Modifier {
    val scale = rememberScrollScale(state, key, minScale)
    return graphicsLayer {
        val value = scale.value
        scaleX = value
        scaleY = value
    }
}

@Composable
fun Modifier.cloudCardMotion(
    interactionSource: MutableInteractionSource,
    state: LazyListState,
    key: Any,
    pressedScale: Float = 0.90f,
    minScale: Float = 0.92f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.press(),
        label = "cloudCardPress",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = Motion.press(),
        label = "cloudCardAlpha",
    )
    val scroll = rememberScrollScale(state, key, minScale)
    return graphicsLayer {
        val value = scroll.value * press
        scaleX = value
        scaleY = value
        this.alpha = alpha
    }
}

@Composable
fun CloudReveal(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val alpha = remember { Animatable(if (index == 0) 0.35f else 0f) }
    val offsetPx = with(LocalDensity.current) {
        (if (index == 0) 26.dp else 46.dp).toPx()
    }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 12) * 52).toLong()
        if (delayMs > 0L) delay(delayMs)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 260,
                    easing = Motion.EmphasizedDecelerate,
                ),
            )
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = Motion.expressiveEnter(),
        )
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            val initialScale = if (index == 0) 0.94f else 0.91f
            val s = initialScale + (1f - initialScale) * p
            scaleX = s
            scaleY = s
            translationY = offsetPx * (1f - p)
            this.alpha = alpha.value
            transformOrigin = TransformOrigin(0.5f, 0.2f)
        },
    ) {
        content()
    }
}
