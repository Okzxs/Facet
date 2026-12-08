package com.facet.music.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.facet.music.data.repository.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class PlayerSheetAnchor {
    HIDDEN,
    COLLAPSED,
    EXPANDED,
}

internal val SpotifyInHardEasing = CubicBezierEasing(0.3f, 0f, 0f, 1f)

internal val YandexSheetEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

internal fun playerSheetAnimationSpec(
    transitionStyle: String,
    fromGesture: Boolean = false,
): AnimationSpec<Float> = when {
    transitionStyle == AppSettings.TRANSITION_SPOTIFY && fromGesture ->
        spring(dampingRatio = 0.72f, stiffness = 1500f)
    transitionStyle == AppSettings.TRANSITION_SPOTIFY ->
        tween(durationMillis = 480, easing = SpotifyInHardEasing)
    fromGesture ->
        spring(dampingRatio = 0.82f, stiffness = 620f)
    else ->
        tween(durationMillis = 300, easing = YandexSheetEasing)
}

internal fun resolveTargetSheetAnchor(
    offsetPx: Float,
    velocityY: Float,
    collapsedOffsetPx: Float,
    hiddenOffsetPx: Float,
): PlayerSheetAnchor {
    if (hiddenOffsetPx <= 0f) return PlayerSheetAnchor.HIDDEN
    val fastUp = velocityY < -900f
    val fastDown = velocityY > 900f
    val veryFastDown = velocityY > 2100f

    if (veryFastDown) return PlayerSheetAnchor.HIDDEN
    if (fastUp) {
        return if (offsetPx > collapsedOffsetPx + 24f) {
            PlayerSheetAnchor.COLLAPSED
        } else {
            PlayerSheetAnchor.EXPANDED
        }
    }
    if (fastDown) {
        return if (offsetPx < collapsedOffsetPx * 0.75f) {
            PlayerSheetAnchor.COLLAPSED
        } else {
            PlayerSheetAnchor.HIDDEN
        }
    }

    val expandedDist = abs(offsetPx)
    val collapsedDist = abs(offsetPx - collapsedOffsetPx)
    val hiddenDist = abs(offsetPx - hiddenOffsetPx)
    return when {
        expandedDist <= collapsedDist && expandedDist <= hiddenDist -> PlayerSheetAnchor.EXPANDED
        collapsedDist <= hiddenDist -> PlayerSheetAnchor.COLLAPSED
        else -> PlayerSheetAnchor.HIDDEN
    }
}

@Stable
class PlayerSheetState(
    private val scope: CoroutineScope,
    initialAnchor: PlayerSheetAnchor = PlayerSheetAnchor.HIDDEN,
) {
    var currentAnchor by mutableStateOf(initialAnchor)
        private set

    var containerHeightPx by mutableFloatStateOf(0f)
        private set

    var isDragging by mutableStateOf(false)
        private set

    private val animatable = Animatable(if (initialAnchor == PlayerSheetAnchor.HIDDEN) 10_000f else 0f)
    private var settleJob: Job? = null

    val collapsedOffsetPx: Float
        get() = containerHeightPx * COLLAPSED_OFFSET_FRACTION

    val offsetPx: Float
        get() = if (containerHeightPx <= 0f) {
            if (currentAnchor == PlayerSheetAnchor.HIDDEN) 10000f else 0f
        } else {
            animatable.value.coerceIn(0f, containerHeightPx)
        }

    val expandProgress: Float
        get() {
            val h = containerHeightPx
            if (h <= 0f) return if (currentAnchor == PlayerSheetAnchor.HIDDEN) 0f else 1f
            return (1f - (offsetPx / h)).coerceIn(0f, 1f)
        }

    val isVisible: Boolean
        get() = currentAnchor != PlayerSheetAnchor.HIDDEN || expandProgress > 0.005f || isDragging

    fun offsetFor(anchor: PlayerSheetAnchor): Float = when (anchor) {
        PlayerSheetAnchor.EXPANDED -> 0f
        PlayerSheetAnchor.COLLAPSED -> collapsedOffsetPx
        PlayerSheetAnchor.HIDDEN -> containerHeightPx
    }

    fun updateHeight(heightPx: Float) {
        if (heightPx <= 0f || heightPx == containerHeightPx) return
        val wasUninitialized = containerHeightPx <= 0f
        containerHeightPx = heightPx
        if (wasUninitialized || !isDragging) {
            val target = offsetFor(currentAnchor)
            settleJob?.cancel()
            scope.launch { animatable.snapTo(target) }
        }
    }

    fun beginDrag() {
        settleJob?.cancel()
        isDragging = true
    }

    fun beginPullFromHidden() {
        val h = containerHeightPx
        if (h <= 0f) return
        settleJob?.cancel()
        isDragging = true
        scope.launch { animatable.snapTo(h) }
    }

    fun dragBy(deltaY: Float) {
        val h = containerHeightPx
        if (h <= 0f) return
        val next = (animatable.value + deltaY).coerceIn(0f, h)
        scope.launch { animatable.snapTo(next) }
    }

    fun dragToFraction(fractionFromTop: Float) {
        val h = containerHeightPx
        if (h <= 0f) return
        val next = (fractionFromTop * h).coerceIn(0f, h)
        scope.launch { animatable.snapTo(next) }
    }

    fun settle(
        velocityY: Float,
        transitionStyle: String,
        onAnchorReached: (PlayerSheetAnchor) -> Unit = {},
    ) {
        isDragging = false
        val target = resolveTargetSheetAnchor(
            offsetPx = offsetPx,
            velocityY = velocityY,
            collapsedOffsetPx = collapsedOffsetPx,
            hiddenOffsetPx = containerHeightPx,
        )
        animateTo(
            anchor = target,
            transitionStyle = transitionStyle,
            fromGesture = true,
            initialVelocity = velocityY,
            onDone = { onAnchorReached(target) },
        )
    }

    fun animateTo(
        anchor: PlayerSheetAnchor,
        transitionStyle: String,
        fromGesture: Boolean = false,
        initialVelocity: Float = 0f,
        onDone: () -> Unit = {},
    ) {
        currentAnchor = anchor
        val h = containerHeightPx
        if (h <= 0f) {
            onDone()
            return
        }
        val target = offsetFor(anchor)
        settleJob?.cancel()
        settleJob = scope.launch {
            animatable.animateTo(
                targetValue = target,
                animationSpec = playerSheetAnimationSpec(transitionStyle, fromGesture),
                initialVelocity = initialVelocity,
            )
            onDone()
        }
    }

    companion object {
        const val COLLAPSED_OFFSET_FRACTION = 0.38f
    }
}

@Composable
fun rememberPlayerSheetState(
    initialAnchor: PlayerSheetAnchor = PlayerSheetAnchor.HIDDEN,
): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PlayerSheetState(scope, initialAnchor) }
}

@Composable
fun AnchoredPlayerSheetHost(
    sheetState: PlayerSheetState,
    transitionStyle: String,
    isOpen: Boolean,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
    canDragDown: () -> Boolean = { true },
    content: @Composable BoxScope.() -> Unit,
) {
    LaunchedEffect(isOpen, sheetState.containerHeightPx) {
        if (sheetState.containerHeightPx <= 0f) return@LaunchedEffect
        if (isOpen && sheetState.currentAnchor == PlayerSheetAnchor.HIDDEN) {
            sheetState.animateTo(PlayerSheetAnchor.EXPANDED, transitionStyle)
        } else if (!isOpen && sheetState.currentAnchor != PlayerSheetAnchor.HIDDEN) {
            sheetState.animateTo(PlayerSheetAnchor.HIDDEN, transitionStyle)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.height > 0) sheetState.updateHeight(size.height.toFloat())
            },
    ) {
        if (sheetState.isVisible) {
            val scrimAlpha = (sheetState.expandProgress * 0.52f).coerceIn(0f, 0.52f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        sheetState.animateTo(
                            anchor = PlayerSheetAnchor.HIDDEN,
                            transitionStyle = transitionStyle,
                            onDone = onDismissed,
                        )
                    },
            )

            val cornerProgress = (1f - ((sheetState.expandProgress - 0.88f) / 0.12f)).coerceIn(0f, 1f)
            val topCornerRadius = (28f * cornerProgress).dp
            val contentRevealAlpha = ((sheetState.expandProgress - 0.08f) / 0.34f).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = sheetState.offsetPx
                        alpha = contentRevealAlpha
                    }
                    .clip(RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius))
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(transitionStyle) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            val height = sheetState.containerHeightPx
                            val inBottomControlZone = height > 0f && down.position.y > height * 0.64f
                            if (inBottomControlZone && sheetState.currentAnchor == PlayerSheetAnchor.EXPANDED) {
                                return@awaitEachGesture
                            }
                            var dragStarted = false
                            var totalDx = 0f
                            var totalDy = 0f
                            val velocityTracker = VelocityTracker()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.changedToUpIgnoreConsumed()) {
                                        if (dragStarted) change.consume()
                                        break
                                    }
                                    if (!change.pressed) break
                                    val delta = change.positionChange()
                                    totalDx += delta.x
                                    totalDy += delta.y
                                    if (!dragStarted) {
                                        val slop = viewConfiguration.touchSlop
                                        if (abs(totalDy) < slop && abs(totalDx) < slop) continue
                                        if (abs(totalDx) > abs(totalDy)) {
                                            return@awaitEachGesture
                                        }
                                        if (sheetState.currentAnchor == PlayerSheetAnchor.EXPANDED && totalDy < 0f) {
                                            return@awaitEachGesture
                                        }
                                        if (sheetState.currentAnchor == PlayerSheetAnchor.EXPANDED && totalDy > 0f && !canDragDown()) {
                                            return@awaitEachGesture
                                        }
                                        dragStarted = true
                                        sheetState.beginDrag()
                                        sheetState.dragBy(totalDy)
                                    } else {
                                        sheetState.dragBy(delta.y)
                                    }
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    change.consume()
                                }
                                if (dragStarted) {
                                    val vy = velocityTracker.calculateVelocity().y
                                    sheetState.settle(vy, transitionStyle) { reached ->
                                        if (reached == PlayerSheetAnchor.HIDDEN) onDismissed()
                                    }
                                }
                            } finally {
                                if (dragStarted && sheetState.isDragging) {
                                    sheetState.settle(0f, transitionStyle) { reached ->
                                        if (reached == PlayerSheetAnchor.HIDDEN) onDismissed()
                                    }
                                }
                            }
                        }
                    },
                content = content,
            )
        }
    }
}
