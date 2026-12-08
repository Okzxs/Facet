package com.facet.music.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.facet.music.core.ui.theme.GlassLevel
import com.facet.music.core.ui.theme.LocalFacetStyle
import com.facet.music.core.ui.theme.Motion
import com.facet.music.core.ui.theme.ThemeFamily
import com.facet.music.core.ui.theme.cloudPress
import com.facet.music.core.ui.theme.glassRimBorder
import com.facet.music.core.ui.theme.liquidLens
import com.facet.music.navigation.BottomNavItem

enum class DockLabels {
    ALWAYS,
    SELECTED,
    NEVER,
}

private const val LARGE_FONT_SCALE = 1.6f

@Composable
fun ExpressiveBottomDock(
    items: List<BottomNavItem>,
    selectedRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    labels: DockLabels = DockLabels.ALWAYS,
) {
    val fontScale = LocalDensity.current.fontScale
    val effectiveLabels = if (fontScale >= LARGE_FONT_SCALE) DockLabels.NEVER else labels
    val style = LocalFacetStyle.current
    val isClassicM3 = style.family == ThemeFamily.CLASSIC

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .padding(
                horizontal = if (isClassicM3) 4.dp else 6.dp,
                vertical = if (isClassicM3) 6.dp else 4.dp,
            ),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val selected = item.screen.route == selectedRoute
            if (isClassicM3) {
                ClassicM3NavItem(
                    item = item,
                    selected = selected,
                    onClick = { onSelect(item) },
                    labels = effectiveLabels,
                    modifier = Modifier.weight(1f),
                )
            } else {
                ExpressiveDockItem(
                    item = item,
                    selected = selected,
                    onClick = { onSelect(item) },
                    labels = effectiveLabels,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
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
                modifier = Modifier.size(24.dp),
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
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val style = LocalFacetStyle.current
    val effectiveGlass = style.effectiveGlassLevel
    val isFlow = style.family == ThemeFamily.FLOW
    val useLens = selected && effectiveGlass.usesLiquidLens
    val darkSurface = isSystemInDarkTheme()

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
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = Motion.spatialFast(),
        label = "dockSelectionScale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            when {
                isFlow && effectiveGlass == GlassLevel.LIQUID ->
                    MaterialTheme.colorScheme.primary.copy(alpha = if (darkSurface) 0.22f else 0.14f)
                effectiveGlass == GlassLevel.LIQUID ->
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.62f)
                effectiveGlass == GlassLevel.BLUR ->
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
                effectiveGlass == GlassLevel.TINT ->
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f)
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
        } else {
            Color.Transparent
        },
        animationSpec = Motion.spatialFast(),
        label = "dockContainer",
    )
    val pillShape = RoundedCornerShape(percent = 50)
    val pillBorder = if (selected && effectiveGlass != GlassLevel.OFF) {
        glassRimBorder(effectiveGlass, style.glassIntensity)
    } else {
        null
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = selectionScale
                scaleY = selectionScale
            }
            .clip(pillShape)
            .liquidLens(
                enabled = useLens,
                intensity = style.glassIntensity,
                cornerRadiusDp = 28.dp,
                isDark = darkSurface,
            )
            .background(containerColor)
            .then(
                if (pillBorder != null) Modifier.border(pillBorder, pillShape) else Modifier,
            )
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            )
            .cloudPress(interactionSource)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(width = 44.dp, height = 26.dp),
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
