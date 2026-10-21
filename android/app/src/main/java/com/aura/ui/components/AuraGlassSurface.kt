package com.aura.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.theme.AuraColors
import com.aura.ui.theme.AuraStrands
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraTime
import kotlin.math.cos
import kotlin.math.sin

/**
 * The glass. There is no border and no rounded-rect outline: the body is a translucent scrim
 * with drifting light fields, then an alpha mask fades every edge to nothing ("feathering").
 * The mask is two multiplied gradients, so corners dissolve more than edges, which gives an
 * organic, cloud-like silhouette that is cheap and works on API 23.
 *
 * Real background blur is not possible from inside a window below API 31, and window-level
 * blur-behind would reintroduce a hard rectangle, so legibility comes from [AuraColors.scrimAlpha].
 *
 * Content must be padded inside the feather (use [contentPadding] >= [feather]).
 */
@Composable
fun AuraGlassSurface(
    strands: AuraStrands,
    modifier: Modifier = Modifier,
    feather: Dp = 22.dp,
    glow: Float = 1f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalAuraColors.current
    val time = LocalAuraTime.current
    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawGlassBody(colors, strands, time.value, glow)
                drawContent()
                drawFeatherMask(feather.toPx())
            }
            .padding(contentPadding),
        content = content,
    )
}

private fun DrawScope.drawGlassBody(c: AuraColors, s: AuraStrands, t: Float, glow: Float) {
    val w = size.width
    val h = size.height

    // 1. frosted scrim: the legibility guarantee over arbitrary backgrounds
    drawRect(
        Brush.verticalGradient(
            listOf(
                c.scrim.copy(alpha = c.scrimAlpha),
                c.scrim.copy(alpha = c.scrimAlpha * 0.92f),
            ),
        ),
    )

    // 2. slow aurora fields (parallax drift)
    val p1 = Offset(w * (0.16f + 0.06f * sin(t * 0.21f)), h * (0.20f + 0.07f * cos(t * 0.17f)))
    val p2 = Offset(w * (0.86f + 0.05f * cos(t * 0.19f)), h * (0.86f + 0.06f * sin(t * 0.23f)))
    val p3 = Offset(w * (0.90f + 0.03f * sin(t * 0.13f)), h * 0.08f)
    drawRect(Brush.radialGradient(listOf(s.a.copy(alpha = 0.30f * glow), Color.Transparent), p1, w * 0.70f))
    drawRect(Brush.radialGradient(listOf(s.b.copy(alpha = 0.24f * glow), Color.Transparent), p2, w * 0.72f))
    drawRect(Brush.radialGradient(listOf(s.c.copy(alpha = 0.18f * glow), Color.Transparent), p3, w * 0.45f))

    // 3. top sheen + soft floor glow (depth without edges)
    drawRect(
        Brush.verticalGradient(
            listOf(c.sheen.copy(alpha = if (c.isDark) 0.10f else 0.45f), Color.Transparent),
            startY = 0f,
            endY = h * 0.35f,
        ),
    )
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, s.a.copy(alpha = 0.10f * glow)),
            startY = h * 0.70f,
            endY = h,
        ),
    )
}

private fun DrawScope.drawFeatherMask(featherPx: Float) {
    val fx = (featherPx / size.width).coerceIn(0.02f, 0.45f)
    val fy = (featherPx / size.height).coerceIn(0.02f, 0.45f)
    drawRect(Brush.verticalGradient(*featherStops(fy)), blendMode = BlendMode.DstIn)
    drawRect(Brush.horizontalGradient(*featherStops(fx)), blendMode = BlendMode.DstIn)
}

private fun featherStops(f: Float): Array<Pair<Float, Color>> {
    val k = Color.Black
    return arrayOf(
        0f to k.copy(alpha = 0f),
        f * 0.35f to k.copy(alpha = 0.10f),
        f * 0.70f to k.copy(alpha = 0.55f),
        f to k,
        1f - f to k,
        1f - f * 0.70f to k.copy(alpha = 0.55f),
        1f - f * 0.35f to k.copy(alpha = 0.10f),
        1f to k.copy(alpha = 0f),
    )
}
