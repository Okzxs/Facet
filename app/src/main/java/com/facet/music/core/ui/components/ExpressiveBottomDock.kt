package com.facet.music.core.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.facet.music.core.ui.theme.GlassLevel
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import com.facet.music.core.ui.theme.liquidGlassDispersionLens
import com.facet.music.core.ui.theme.liquidGlassHighlightRim
import com.facet.music.navigation.BottomNavItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DockLabels {
    ALWAYS,
    SELECTED,
    NEVER,
}

private const val LARGE_FONT_SCALE = 1.6f
private val PILL_GROW_HEIGHT = 14.dp
private const val PILL_MAX_STRETCH = 0.14f

private class DockGlassPillMotion(
    private val scope: CoroutineScope,
    initialIndex: Int,
) {
    private val positionAnim = Animatable(initialIndex.toFloat())
    private val liftAnim = Animatable(0f)
    private val stretchAnim = Animatable(0f)
    private var motionJob: Job? = null

    val position: Float get() = positionAnim.value
    val lift: Float get() = liftAnim.value
    val stretch: Float get() = stretchAnim.value
    val isFlat: Boolean get() = !dragging && liftAnim.value < 0.015f

    var dragging by mutableStateOf(false)
        private set

    fun snapTo(index: Int) {
        motionJob?.cancel()
        dragging = false
        scope.launch {
            positionAnim.snapTo(index.toFloat())
            liftAnim.snapTo(0f)
            stretchAnim.snapTo(0f)
        }
    }

    fun animateTo(index: Int) {
        if (dragging) return
        val target = index.toFloat()
        if (abs(positionAnim.value - target) < 0.01f) return
        motionJob?.cancel()
        motionJob = scope.launch {
            coroutineScope {
                launch {
                    liftAnim.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 560f))
                    liftAnim.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 320f))
                }
                launch {
                    stretchAnim.animateTo(1f, tween(110))
                    stretchAnim.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 340f))
                }
                launch {
                    positionAnim.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
        }
    }

    fun startHold() {
        motionJob?.cancel()
        dragging = true
        scope.launch {
            liftAnim.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 460f))
        }
    }

    fun dragTo(targetPos: Float, velocityFactor: Float) {
        scope.launch {
            positionAnim.snapTo(targetPos)
            stretchAnim.snapTo(velocityFactor.coerceIn(0f, 1f))
        }
    }

    fun release(targetIndex: Int) {
        dragging = false
        motionJob?.cancel()
        motionJob = scope.launch {
            coroutineScope {
                launch {
                    positionAnim.animateTo(
                        targetValue = targetIndex.toFloat(),
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
                launch {
                    liftAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 340f))
                }
                launch {
                    stretchAnim.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 360f))
                }
            }
        }
    }
}

@Composable
fun ExpressiveBottomDock(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    labels: DockLabels = DockLabels.ALWAYS,
    barBackground: (@Composable (Modifier) -> Unit)? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    val effectiveLabels = if (fontScale >= LARGE_FONT_SCALE) DockLabels.NEVER else labels
    val style = LocalFacetStyle.current
    val isClassicM3 = style.family == ThemeFamily.CLASSIC

    if (isClassicM3) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = item.screen.route == selectedRoute
                ClassicM3NavItem(
                    item = item,
                    selected = selected,
                    onClick = { onSelect(item) },
                    labels = effectiveLabels,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        return
    }

    LiquidGlassDockBar(
        items = items,
        selectedRoute = selectedRoute,
        onSelect = onSelect,
        labels = effectiveLabels,
        barBackground = barBackground,
        modifier = modifier,
    )
}

@Composable
private fun LiquidGlassDockBar(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
    labels: DockLabels,
    barBackground: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val style = LocalFacetStyle.current
    val effectiveGlass = style.effectiveGlassLevel
    val isFlow = style.family == ThemeFamily.FLOW
    val darkSurface = isSystemInDarkTheme()
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val selectedIndex = items.indexOfFirst { it.screen.route == selectedRoute }.coerceAtLeast(0)
    val motion = remember(items.size) { DockGlassPillMotion(scope, selectedIndex) }
    val barBackdropLayer = rememberGraphicsLayer()

    var barSize by remember { mutableStateOf(IntSize.Zero) }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    var lastHapticIndex by remember { mutableIntStateOf(selectedIndex) }
    var hasLaidOut by remember { mutableStateOf(false) }

    val currentItems by rememberUpdatedState(items)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val currentRowWidth by rememberUpdatedState(rowSize.width.toFloat())

    LaunchedEffect(selectedIndex) {
        if (!hasLaidOut) {
            motion.snapTo(selectedIndex)
            hasLaidOut = true
        } else if (!motion.dragging) {
            motion.animateTo(selectedIndex)
        }
        hoveredIndex = selectedIndex
        lastHapticIndex = selectedIndex
    }

    val padHorizontalPx = with(density) { 6.dp.toPx() }
    val padVerticalPx = with(density) { 4.dp.toPx() }
    val tabWidthPx = if (rowSize.width > 0) rowSize.width.toFloat() / items.size else 0f
    val rowHeightPx = rowSize.height.toFloat()
    val pillShape = RoundedCornerShape(percent = 50)
    val lift = motion.lift
    val stretch = motion.stretch
    val useOpticalLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && effectiveGlass.usesLiquidLens
    val lensActive = useOpticalLens && !motion.isFlat && barSize.width > 0 && barSize.height > 0 && tabWidthPx > 0f

    val restFillColor = when {
        isFlow && effectiveGlass == GlassLevel.LIQUID ->
            MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkSurface) 0.14f else 0.09f)
        effectiveGlass == GlassLevel.LIQUID ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (darkSurface) 0.44f else 0.56f)
        effectiveGlass == GlassLevel.BLUR ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.82f)
    }

    val touchSlopPx = with(density) { 8.dp.toPx() }
    var dragActive by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { clip = false },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { barSize = it }
                .drawWithContent {
                    if (lensActive) {
                        barBackdropLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(barBackdropLayer)
                    } else {
                        drawContent()
                    }
                },
        ) {
            barBackground?.invoke(Modifier.matchParentSize())

            if (tabWidthPx > 0f && rowHeightPx > 0f && (!useOpticalLens || lift < 0.75f)) {
                val flatAlpha = if (useOpticalLens) (1f - lift * 1.4f).coerceIn(0f, 1f) else 1f
                val visualPos = motion.position.coerceIn(-0.14f, (items.size - 1) + 0.14f)
                val xPx = padHorizontalPx + if (isRtl) {
                    (items.size - 1 - visualPos) * tabWidthPx
                } else {
                    visualPos * tabWidthPx
                }
                Box(
                    modifier = Modifier
                        .width(with(density) { tabWidthPx.toDp() })
                        .height(with(density) { rowHeightPx.toDp() })
                        .graphicsLayer {
                            translationX = xPx
                            translationY = padVerticalPx
                            alpha = flatAlpha
                        }
                        .clip(pillShape)
                        .background(restFillColor),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .selectableGroup()
                    .onSizeChanged { rowSize = it }
                    .pointerInput(items.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val width = currentRowWidth
                            val list = currentItems
                            if (width <= 0f || list.isEmpty()) return@awaitEachGesture
                            val step = width / list.size
                            val downTab = indexForX(down.position.x, step, list.size, currentIsRtl)
                            val startedOnSelected = downTab == currentSelectedIndex
                            var isDraggingLens = false
                            var movedDistance = 0f
                            var dragPosition = downTab.toFloat()

                            if (startedOnSelected) {
                                motion.startHold()
                            }

                            var pointerUp = false
                            while (!pointerUp) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    pointerUp = true
                                    break
                                }
                                val delta = change.positionChange()
                                movedDistance += abs(delta.x)
                                if (!isDraggingLens && movedDistance > touchSlopPx && abs(delta.x) > abs(delta.y) * 0.75f) {
                                    isDraggingLens = true
                                    dragActive = true
                                    if (!startedOnSelected) {
                                        motion.startHold()
                                    }
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                if (isDraggingLens) {
                                    change.consume()
                                    val raw = rawIndexForX(change.position.x, step, list.size, currentIsRtl)
                                    val clamped = rubberBand(raw, 0f, list.lastIndex.toFloat())
                                    val vel = (abs(delta.x) / (step * 0.35f)).coerceIn(0f, 1f)
                                    dragPosition = clamped
                                    motion.dragTo(clamped, vel)
                                    val approx = clamped.roundToInt().coerceIn(0, list.lastIndex)
                                    hoveredIndex = approx
                                    if (approx != lastHapticIndex) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastHapticIndex = approx
                                    }
                                }
                            }

                            if (isDraggingLens) {
                                dragActive = false
                                val targetIndex = dragPosition.roundToInt().coerceIn(0, list.lastIndex)
                                motion.release(targetIndex)
                                hoveredIndex = targetIndex
                                if (targetIndex != currentSelectedIndex) {
                                    currentOnSelect(list[targetIndex])
                                }
                            } else if (startedOnSelected) {
                                motion.release(currentSelectedIndex)
                            }
                        }
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = if (dragActive) {
                        index == hoveredIndex
                    } else {
                        item.screen.route == selectedRoute
                    }
                    ExpressiveDockItem(
                        item = item,
                        selected = isSelected,
                        onClick = { onSelect(item) },
                        labels = labels,
                        isFlow = isFlow,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (lensActive) {
            val growPx = with(density) { PILL_GROW_HEIGHT.toPx() }
            val liftedHeightPx = barSize.height.toFloat() + growPx
            val liftedWidthPx = if (rowHeightPx > 0f) {
                (liftedHeightPx * tabWidthPx / rowHeightPx).coerceAtLeast(tabWidthPx * 1.12f)
            } else {
                tabWidthPx * 1.12f
            }
            val baseW = tabWidthPx + (liftedWidthPx - tabWidthPx) * lift
            val baseH = rowHeightPx + (liftedHeightPx - rowHeightPx) * lift
            val lensW = baseW * (1f + PILL_MAX_STRETCH * stretch)
            val lensH = baseH * (1f - PILL_MAX_STRETCH * 0.35f * stretch)

            val visualPos = motion.position.coerceIn(-0.18f, (items.size - 1) + 0.18f)
            val centerInRowX = visualPos * tabWidthPx + tabWidthPx * 0.5f
            val centerX = padHorizontalPx + if (isRtl) rowSize.width - centerInRowX else centerInRowX
            val centerY = barSize.height * 0.5f

            RefractingGlassSelectionLens(
                backdropLayer = barBackdropLayer,
                center = Offset(centerX, centerY),
                widthPx = lensW,
                heightPx = lensH,
                lift = lift,
                useOpticalLens = useOpticalLens,
                intensity = style.glassIntensity,
                darkSurface = darkSurface,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun RefractingGlassSelectionLens(
    backdropLayer: GraphicsLayer,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    lift: Float,
    useOpticalLens: Boolean,
    intensity: Float,
    darkSurface: Boolean,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(percent = 50)
    val leftPx = center.x - widthPx * 0.5f
    val topPx = center.y - heightPx * 0.5f
    val rimAlpha = ((lift - 0.15f) / 0.85f).coerceIn(0f, 1f)
    val glassPower = (lift * intensity.coerceIn(0.75f, 1.4f)).coerceIn(0f, 1.4f)

    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val w = widthPx.roundToInt().coerceAtLeast(2)
                val h = heightPx.roundToInt().coerceAtLeast(2)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(constraints.minWidth, constraints.minHeight) {
                    placeable.place(leftPx.roundToInt(), topPx.roundToInt())
                }
            }
            .graphicsLayer {
                shadowElevation = 18f * rimAlpha
                shape = pillShape
                clip = true
            }
            .liquidGlassDispersionLens(
                enabled = useOpticalLens && lift > 0.04f,
                refractionHeightDp = 16.dp * lift,
                refractionAmountDp = 24.dp * glassPower,
                chromaticAberration = 1.45f * lift,
            )
            .drawBehind {
                translate(left = -leftPx, top = -topPx) {
                    drawLayer(backdropLayer)
                }
                drawRect(
                    color = Color.White.copy(
                        alpha = (if (darkSurface) 0.03f else 0.08f) * lift,
                    ),
                )
            }
            .liquidGlassHighlightRim(
                alpha = rimAlpha,
                strokeWidthDp = 1.35.dp,
            ),
    )
}

private fun rawIndexForX(x: Float, step: Float, count: Int, isRtl: Boolean): Float {
    val logical = (x / step) - 0.5f
    return if (isRtl) (count - 1) - logical else logical
}

private fun indexForX(x: Float, step: Float, count: Int, isRtl: Boolean): Int {
    val idx = (x / step).toInt().coerceIn(0, count - 1)
    return if (isRtl) (count - 1 - idx) else idx
}

private fun rubberBand(value: Float, min: Float, max: Float): Float = when {
    value < min -> min - (min - value) * 0.22f
    value > max -> max + (value - max) * 0.22f
    else -> value
}

@Composable
private fun ClassicM3NavItem(
    item: BottomNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    labels: DockLabels,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val showLabel = when (labels) {
        DockLabels.ALWAYS -> true
        DockLabels.SELECTED -> selected
        DockLabels.NEVER -> false
    }
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 64.dp else 0.dp,
        animationSpec = Motion.spatialFast(),
        label = "m3IndicatorWidth",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = Motion.effectsFast(),
        label = "m3IndicatorColor",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = Motion.effectsFast(),
        label = "m3IconColor",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = Motion.effectsFast(),
        label = "m3LabelColor",
    )

    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(indicatorWidth)
                    .height(32.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(indicatorColor),
            )
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = if (!showLabel) stringResource(item.labelRes) else null,
                tint = iconColor,
                modifier = Modifier.size(23.dp),
            )
        }
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(item.labelRes),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ExpressiveDockItem(
    item: BottomNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    labels: DockLabels,
    isFlow: Boolean,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val iconColor by animateColorAsState(
        targetValue = if (selected) {
            if (isFlow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = Motion.spatialFast(),
        label = "dockIconColor",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            if (isFlow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = Motion.spatialFast(),
        label = "dockLabelColor",
    )
    val showLabel = when (labels) {
        DockLabels.ALWAYS -> true
        DockLabels.SELECTED -> selected
        DockLabels.NEVER -> false
    }
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = Motion.spatialFast(),
        label = "dockIconScale",
    )

    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 26.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = if (!showLabel) stringResource(item.labelRes) else null,
                tint = iconColor,
                modifier = Modifier.size(22.dp),
            )
        }
        AnimatedVisibility(
            visible = showLabel,
            enter = expandVertically(animationSpec = Motion.spatialFast()),
            exit = shrinkVertically(animationSpec = Motion.spatialFast()),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(item.labelRes),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = labelColor,
                    maxLines = 1,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
