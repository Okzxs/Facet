package com.facet.music.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlin.math.roundToInt

@Stable
class PlayerDockState {
    private var hostCoords by mutableStateOf<LayoutCoordinates?>(null)
    private var miniCoords by mutableStateOf<LayoutCoordinates?>(null)
    private var heroCoords by mutableStateOf<LayoutCoordinates?>(null)
    var miniArtCorner: Dp by mutableStateOf(12.dp)
        private set
    var heroArtCorner: Dp by mutableStateOf(24.dp)
        private set

    var progressProvider: () -> Float by mutableStateOf({ 0f })
    var sheetOffsetProvider: () -> Float by mutableStateOf({ 0f })

    private var cachedHeroRect: Rect? = null
    private var cachedMiniRect: Rect? = null

    fun reportHost(coords: LayoutCoordinates) {
        hostCoords = coords
    }

    fun reportMiniArt(coords: LayoutCoordinates, corner: Dp) {
        miniCoords = coords
        miniArtCorner = corner
        if (openFraction() <= 0.02f) {
            val host = hostCoords?.takeIf { it.isAttached } ?: return
            if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
                val topLeft = host.localPositionOf(coords, Offset.Zero)
                cachedMiniRect = Rect(
                    offset = topLeft,
                    size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                )
            }
        }
    }

    fun releaseMiniArt(coords: LayoutCoordinates) {
        if (miniCoords === coords) miniCoords = null
    }

    fun reportHeroArt(coords: LayoutCoordinates, corner: Dp) {
        heroCoords = coords
        heroArtCorner = corner
        val host = hostCoords?.takeIf { it.isAttached } ?: return
        if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0 && openFraction() >= 0.96f) {
            val pos = host.localPositionOf(coords, Offset.Zero)
            cachedHeroRect = Rect(
                offset = pos,
                size = Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
            )
        }
    }

    fun releaseHeroArt(coords: LayoutCoordinates) {
        if (heroCoords === coords) heroCoords = null
    }

    fun openFraction(): Float = progressProvider().coerceIn(0f, 1f)

    fun hasMiniArt(): Boolean =
        (miniCoords?.isAttached == true || cachedMiniRect != null) && hostCoords?.isAttached == true

    fun miniRectInHost(): Rect? {
        if (openFraction() > 0.02f) {
            cachedMiniRect?.let { return it }
        }
        val host = hostCoords?.takeIf { it.isAttached } ?: return cachedMiniRect
        val mini = miniCoords?.takeIf { it.isAttached } ?: return cachedMiniRect
        if (mini.size.width <= 0 || mini.size.height <= 0) return cachedMiniRect
        val topLeft = host.localPositionOf(mini, Offset.Zero)
        val bottomRight = host.localPositionOf(
            mini,
            Offset(mini.size.width.toFloat(), mini.size.height.toFloat()),
        )
        return Rect(topLeft, bottomRight).also {
            if (openFraction() <= 0.02f) cachedMiniRect = it
        }
    }

    fun heroRectInHost(hostWidthPx: Float, hostHeightPx: Float): Rect {
        cachedHeroRect?.let { return it }
        val host = hostCoords?.takeIf { it.isAttached }
        val hero = heroCoords?.takeIf { it.isAttached }
        if (host != null && hero != null && hero.size.width > 0 && hero.size.height > 0) {
            val offset = sheetOffsetProvider()
            val pos = host.localPositionOf(hero, Offset.Zero)
            val rect = Rect(
                offset = Offset(pos.x, pos.y - offset * 0.72f),
                size = Size(hero.size.width.toFloat(), hero.size.height.toFloat()),
            )
            cachedHeroRect = rect
            return rect
        }
        val side = (hostWidthPx - hostWidthPx * 0.14f).coerceAtLeast(120f)
        val left = (hostWidthPx - side) / 2f
        val top = hostHeightPx * 0.13f
        return Rect(Offset(left, top), Size(side, side))
    }

    val isMorphing: Boolean by derivedStateOf {
        val t = openFraction()
        hasMiniArt() && t > 0.008f && t < 0.992f
    }

    val coversMiniArt: Boolean by derivedStateOf {
        hasMiniArt() && openFraction() > 0.008f
    }

    val coversHeroArt: Boolean by derivedStateOf {
        hasMiniArt() && openFraction() < 0.992f
    }
}

val LocalPlayerDockState = staticCompositionLocalOf<PlayerDockState?> { null }

@Composable
fun Modifier.registerMiniPlayerArt(
    dock: PlayerDockState?,
    corner: Dp = 12.dp,
): Modifier {
    if (dock == null) return this
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(dock) {
        onDispose { placed[0]?.let(dock::releaseMiniArt) }
    }
    return this
        .onPlaced { coords ->
            placed[0] = coords
            dock.reportMiniArt(coords, corner)
        }
        .graphicsLayer {
            alpha = if (dock.coversMiniArt) 0f else 1f
        }
}

@Composable
fun Modifier.registerHeroPlayerArt(
    dock: PlayerDockState?,
    corner: Dp = 24.dp,
): Modifier {
    if (dock == null) return this
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    DisposableEffect(dock) {
        onDispose { placed[0]?.let(dock::releaseHeroArt) }
    }
    return this
        .onPlaced { coords ->
            placed[0] = coords
            dock.reportHeroArt(coords, corner)
        }
        .graphicsLayer {
            alpha = if (dock.coversHeroArt) 0f else 1f
        }
}

@Composable
fun PlayerMorphArtOverlay(
    dock: PlayerDockState,
    artworkUrl: String?,
    modifier: Modifier = Modifier,
) {
    if (!dock.isMorphing) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val t = dock.openFraction()
                    val mini = dock.miniRectInHost()
                    val hostW = constraints.maxWidth.toFloat()
                    val hostH = constraints.maxHeight.toFloat()
                    val hero = dock.heroRectInHost(hostW, hostH)
                    val targetRect = if (mini != null) lerp(mini, hero, t) else hero
                    val w = targetRect.width.roundToInt().coerceAtLeast(1)
                    val h = targetRect.height.roundToInt().coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(
                            x = targetRect.left.roundToInt(),
                            y = targetRect.top.roundToInt(),
                        )
                    }
                }
                .graphicsLayer {
                    val t = dock.openFraction()
                    val cornerDp = lerp(dock.miniArtCorner, dock.heroArtCorner, t)
                    shape = RoundedCornerShape(cornerDp)
                    clip = true
                    shadowElevation = with(density) { (18f * t).dp.toPx() }
                }
                .background(surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                val request = remember(artworkUrl) {
                    ImageRequest.Builder(context)
                        .data(artworkUrl)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}
