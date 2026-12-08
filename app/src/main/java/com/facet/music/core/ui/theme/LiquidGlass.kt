package com.facet.music.core.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val LIQUID_LENS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float intensity;
uniform float cornerRadius;
uniform float isDark;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 safeSize = max(size, float2(2.0));
    float2 halfSize = safeSize * 0.5;
    float2 p = coord - halfSize;
    float r = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y));
    float d = sdRoundedBox(p, halfSize, r);

    float bevel = max(6.0, min(halfSize.x, halfSize.y) * 0.42);
    float edgeFactor = smoothstep(-bevel, 0.0, d);

    float eps = 1.5;
    float gx = sdRoundedBox(p + float2(eps, 0.0), halfSize, r) - sdRoundedBox(p - float2(eps, 0.0), halfSize, r);
    float gy = sdRoundedBox(p + float2(0.0, eps), halfSize, r) - sdRoundedBox(p - float2(0.0, eps), halfSize, r);
    float2 n = normalize(float2(gx, gy) + float2(0.0001));

    float refractPx = edgeFactor * edgeFactor * 5.2 * intensity;
    float chromaPx = edgeFactor * 1.45 * intensity;

    float2 baseCoord = clamp(coord - n * refractPx, float2(0.0), safeSize - float2(1.0));
    float2 rCoord = clamp(baseCoord + n * chromaPx, float2(0.0), safeSize - float2(1.0));
    float2 bCoord = clamp(baseCoord - n * chromaPx, float2(0.0), safeSize - float2(1.0));

    half4 cR = content.eval(rCoord);
    half4 cG = content.eval(baseCoord);
    half4 cB = content.eval(bCoord);
    half4 color = half4(cR.r, cG.g, cB.b, cG.a);

    float2 lightDir = normalize(float2(-0.55, -0.83));
    float rim = smoothstep(-bevel * 0.55, 0.0, d) * (1.0 - smoothstep(0.0, 1.5, d));
    float specTop = pow(max(dot(-n, lightDir), 0.0), 2.4) * rim;
    float specBottom = pow(max(dot(n, lightDir), 0.0), 3.0) * rim * 0.45;

    float specStrength = mix(0.28, 0.22, isDark) * intensity;
    color.rgb += half3(specTop * specStrength + specBottom * specStrength * 0.6);

    float innerGlow = (1.0 - edgeFactor) * 0.04 * intensity;
    color.rgb += half3(innerGlow);

    return color;
}
"""

@Composable
fun glassRimBorder(
    glassLevel: GlassLevel,
    intensity: Float = 1f,
): BorderStroke? {
    if (glassLevel == GlassLevel.OFF) return null
    val dark = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.luminanceApprox() < 0.5f
    val clamped = intensity.coerceIn(0.5f, 1.5f)
    val topAlpha = when (glassLevel) {
        GlassLevel.LIQUID -> if (dark) 0.46f else 0.72f
        GlassLevel.BLUR -> if (dark) 0.28f else 0.52f
        GlassLevel.TINT -> if (dark) 0.18f else 0.30f
        GlassLevel.OFF -> 0f
    } * clamped.coerceAtMost(1.25f)
    val bottomAlpha = topAlpha * 0.25f
    val width: Dp = if (glassLevel == GlassLevel.LIQUID) 1.dp else 0.5.dp
    val highlight = if (dark) Color.White else Color.White
    val shadowEdge = MaterialTheme.colorScheme.onSurface
    return BorderStroke(
        width = width,
        brush = Brush.verticalGradient(
            colors = listOf(
                highlight.copy(alpha = topAlpha.coerceIn(0f, 0.9f)),
                shadowEdge.copy(alpha = bottomAlpha.coerceIn(0f, 0.45f)),
            ),
        ),
    )
}

fun Modifier.liquidLens(
    enabled: Boolean,
    intensity: Float = 1f,
    cornerRadiusDp: Dp = 24.dp,
    isDark: Boolean = false,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    val shader = remember {
        runCatching { RuntimeShader(LIQUID_LENS_AGSL) }.getOrNull()
    } ?: return@composed this

    this.graphicsLayer {
        if (size.width <= 2f || size.height <= 2f) return@graphicsLayer
        val radiusPx = (cornerRadiusDp.toPx()).coerceAtMost(minOf(size.width, size.height) * 0.5f)
        runCatching {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("intensity", intensity.coerceIn(0.5f, 1.5f))
            shader.setFloatUniform("cornerRadius", radiusPx)
            shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}

private fun Color.luminanceApprox(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
