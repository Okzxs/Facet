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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val ROUNDED_RECT_SDF_AGSL = """
float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 clamped = max(cornerCoord, 0.0);
        float len = length(clamped);
        return len > 1e-5 ? sign(coord) * (clamped / len) : float2(0.0);
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

private const val LIQUID_GLASS_DISPERSION_AGSL = """
uniform shader content;
uniform float2 size;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;

$ROUNDED_RECT_SDF_AGSL

float circleMap(float x) {
    return 1.0 - sqrt(max(0.0, 1.0 - x * x));
}

half4 main(float2 coord) {
    float2 safeSize = max(size, float2(2.0));
    float2 halfSize = safeSize * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight || refractionHeight <= 0.5) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(clamp(1.0 - (-sd / refractionHeight), 0.0, 1.0)) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float centerLen = length(centeredCoord);
    float2 centerDir = centerLen > 1e-5 ? (centeredCoord / centerLen) : float2(0.0);
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + 0.15 * centerDir;
    float gradLen = length(rawGrad);
    float2 grad = gradLen > 1e-5 ? (rawGrad / gradLen) : float2(0.0);

    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0));
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

private const val LIQUID_GLASS_HIGHLIGHT_AGSL = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

$ROUNDED_RECT_SDF_AGSL

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(abs(d), falloff);
    return color * intensity;
}
"""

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
    val highlight = Color.White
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

fun Modifier.liquidGlassDispersionLens(
    enabled: Boolean,
    refractionHeightDp: Dp = 13.dp,
    refractionAmountDp: Dp = 15.dp,
    chromaticAberration: Float = 1.15f,
): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return@composed this
    }
    val shader = remember {
        runCatching { RuntimeShader(LIQUID_GLASS_DISPERSION_AGSL) }.getOrNull()
    } ?: return@composed this

    this.graphicsLayer {
        if (size.width <= 4f || size.height <= 4f) return@graphicsLayer
        val maxRadius = minOf(size.width, size.height) * 0.5f
        val rHeight = refractionHeightDp.toPx().coerceIn(0f, maxRadius)
        val rAmount = refractionAmountDp.toPx()
        if (rHeight <= 0.5f || rAmount <= 0.5f) {
            renderEffect = null
            return@graphicsLayer
        }
        runCatching {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("cornerRadii", floatArrayOf(maxRadius, maxRadius, maxRadius, maxRadius))
            shader.setFloatUniform("refractionHeight", rHeight)
            shader.setFloatUniform("refractionAmount", -rAmount)
            shader.setFloatUniform("chromaticAberration", chromaticAberration)
            renderEffect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
        }
    }
}

fun Modifier.liquidGlassHighlightRim(
    alpha: Float,
    strokeWidthDp: Dp = 1.2.dp,
    cornerRadiusDp: Dp? = null,
): Modifier = composed {
    if (alpha <= 0.01f) return@composed this
    val shader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_HIGHLIGHT_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    this.drawWithContent {
        drawContent()
        val maxRadius = minOf(size.width, size.height) * 0.5f
        val radius = cornerRadiusDp?.toPx()?.coerceAtMost(maxRadius) ?: maxRadius
        val strokePx = strokeWidthDp.toPx()
        if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("cornerRadii", floatArrayOf(radius, radius, radius, radius))
                shader.setColorUniform("color", Color.White.copy(alpha = (0.58f * alpha).coerceIn(0f, 1f)).toArgb())
                shader.setFloatUniform("angle", (Math.PI / 4.0).toFloat())
                shader.setFloatUniform("falloff", 1.1f)
                drawRoundRect(
                    brush = ShaderBrush(shader),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = strokePx),
                    blendMode = BlendMode.Plus,
                )
            }
        } else {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f * alpha),
                        Color.White.copy(alpha = 0.08f * alpha),
                        Color.White.copy(alpha = 0.35f * alpha),
                    ),
                ),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = strokePx),
            )
        }
    }
}

private fun Color.luminanceApprox(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
