package com.aura.ui.redesign.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.components.rememberAuraReducedMotion
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Light that flows AROUND the screen edge. Deliberately made of soft gradients only:
 *  • four feathered edge bands (bottom a little stronger so the controls stay easy to find);
 *  • three soft coloured lights (cyan / violet / blue) drifting slowly along the perimeter;
 *  • no strokes, no outline rectangle, nothing that rotates.
 *
 * Strength = the user's Edge glow setting, lifted a little by [energy] (real mic level while listening).
 * Cost: ~7 gradient fills per tick; drawn at the shared clock rate. With reduced motion it is static.
 */
@Composable
fun AuraEdgeLight(
    clock: State<Float>,
    energy: Float,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    val userGlow = Aura.appearance.edgeGlow.coerceIn(0f, 1f)
    val liveEnergy by rememberUpdatedState(energy)
    val follower = remember { AuraFollower(attack = 10f, release = 3f) }
    val last = remember { floatArrayOf(0f) }
    val reduced = rememberAuraReducedMotion()

    Canvas(modifier.fillMaxSize()) {
        val t = clock.value
        val dt = (t - last[0]).coerceIn(0f, 0.1f)
        last[0] = t
        val e = if (reduced) follower.snap(liveEnergy) else follower.step(liveEnergy, dt)

        val w = size.width
        val h = size.height
        val m = minOf(w, h)
        val base = (0.30f + 0.70f * userGlow) * c.glowStrength
        val a = (base * (0.80f + 0.30f * e + 0.05f * sin(2f * PI.toFloat() * t / 7f))).coerceIn(0f, 1f)

        // ── feathered bands ──
        val band = m * 0.20f
        drawRect(
            Brush.verticalGradient(listOf(c.violet.copy(alpha = a * 0.55f), c.violet.copy(alpha = 0f)), startY = 0f, endY = band),
            size = Size(w, band),
        )
        drawRect(
            Brush.verticalGradient(listOf(c.cyan.copy(alpha = 0f), c.cyan.copy(alpha = a * 0.20f), c.blue.copy(alpha = a * 0.75f)), startY = h - band * 1.15f, endY = h),
            topLeft = Offset(0f, h - band * 1.15f), size = Size(w, band * 1.15f),
        )
        drawRect(
            Brush.horizontalGradient(listOf(c.cyan.copy(alpha = a * 0.60f), c.cyan.copy(alpha = 0f)), startX = 0f, endX = band),
            size = Size(band, h),
        )
        drawRect(
            Brush.horizontalGradient(listOf(c.violet.copy(alpha = 0f), c.violet.copy(alpha = a * 0.60f)), startX = w - band, endX = w),
            topLeft = Offset(w - band, 0f), size = Size(band, h),
        )

        // ── slow lights drifting along the perimeter (soft radial fills centred ON the edge) ──
        val r = m * 0.38f
        fun perimeter(s: Float): Offset {
            val d = (s - floor(s)) * 2f * (w + h)
            return when {
                d < w -> Offset(d, 0f)
                d < w + h -> Offset(w, d - w)
                d < 2f * w + h -> Offset(w - (d - w - h), h)
                else -> Offset(0f, h - (d - 2f * w - h))
            }
        }
        fun light(color: androidx.compose.ui.graphics.Color, s: Float, strength: Float) {
            val p = perimeter(s)
            drawRect(
                Brush.radialGradient(
                    listOf(color.copy(alpha = a * strength), color.copy(alpha = a * strength * 0.35f), color.copy(alpha = 0f)),
                    center = p, radius = r,
                ),
                topLeft = Offset(p.x - r, p.y - r), size = Size(2f * r, 2f * r),
            )
        }
        light(c.cyan, t / 18f + 0.05f, 0.55f)
        light(c.violet, -t / 24f + 0.45f, 0.55f)
        light(c.blue, t / 31f + 0.75f, 0.45f)
    }
}
