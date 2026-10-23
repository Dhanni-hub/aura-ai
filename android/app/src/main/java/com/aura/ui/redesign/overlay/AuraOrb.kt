package com.aura.ui.redesign.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.aura.ui.redesign.theme.Aura
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

// Deep indigo body: the orb is a luminous object on BOTH Pearl and Midnight, so its glass body is always dark.
private val BodyLight = Color(0xFF22348A)
private val BodyDark = Color(0xFF070E2B)

private val OrbitRadius = floatArrayOf(0.34f, 0.28f, 0.40f, 0.24f)
private val OrbitSpeed = floatArrayOf(1.00f, -0.70f, 0.55f, -1.30f)
private val OrbitStart = floatArrayOf(0.0f, 1.7f, 3.3f, 4.8f)
private val BlobSize = floatArrayOf(0.95f, 0.85f, 0.80f, 0.70f)

/** Deliberate speaking cadence. NOT a measurement of TTS output – it only signals "speaking". */
private fun speakingCadence(t: Float): Float {
    val syllable = 0.5f + 0.5f * sin(TWO_PI * 2.6f * t)
    val phrase = 0.55f + 0.45f * sin(TWO_PI * 0.45f * t + 1f)
    return (0.40f + 0.22f * syllable * phrase).coerceIn(0f, 1f)
}

private class OrbSim {
    var lastT = 0f
    var phase = 0f
    val follower = AuraFollower(attack = 14f, release = 4f)
    val body = Path()
}

/**
 * Aura's floating assistant orb – a small, glossy, Siri-style sphere of flowing colour. It replaces the waveform in the
 * overlay and the minimized state.
 *
 * Construction (API 23 safe, no blur / RenderEffect / bitmaps): an outer soft glow, a clipped dark glass body, four
 * additive colour blobs orbiting inside it, a specular highlight and a thin specular rim. About eight small draws per
 * tick on a ~100dp canvas – far cheaper than a full-width waveform.
 *
 * State is honest: [AuraWaveMode.Listening] scales and brightens with REAL microphone [levels]. With no levels it only
 * breathes calmly (decoration, not a measurement). Thinking swirls faster, Speaking pulses with a fixed cadence
 * (not measured TTS), Idle drifts slowly. [accent] re-tints the whole orb for error / offline / paused. With reduced
 * motion the clock never ticks, so the orb is drawn once, static.
 *
 * The orb occupies about 62% of the canvas; the rest is room for the glow, so give it a square canvas.
 */
@Composable
fun AuraOrb(
    mode: AuraWaveMode,
    levels: FloatArray?,
    clock: State<Float>,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    val c = Aura.colors
    val reduced = Aura.appearance.reducedMotion
    val liveMode by rememberUpdatedState(mode)
    val liveLevels by rememberUpdatedState(levels)
    val liveAccent by rememberUpdatedState(accent)
    val sim = remember { OrbSim() }

    Canvas(modifier) {
        val t = clock.value
        val dt = (t - sim.lastT).coerceIn(0f, 0.1f)
        sim.lastT = t
        val m = liveMode
        val lv = liveLevels
        val tint = liveAccent

        val target = when (m) {
            AuraWaveMode.Listening ->
                if (lv != null && lv.isNotEmpty()) lv[lv.size - 1]
                else 0.14f + 0.06f * sin(TWO_PI * 0.5f * t) // no mic data: calm breathing only
            AuraWaveMode.Thinking -> 0.30f + 0.08f * sin(TWO_PI * 0.35f * t)
            AuraWaveMode.Speaking -> speakingCadence(t)
            AuraWaveMode.Idle -> 0.06f
        }.coerceIn(0f, 1f)
        val lvl = if (reduced) sim.follower.snap(target) else sim.follower.step(target, dt)
        sim.phase += dt * when (m) {
            AuraWaveMode.Idle -> 0.10f
            AuraWaveMode.Listening -> 0.18f + 0.45f * lvl
            AuraWaveMode.Thinking -> 0.55f
            AuraWaveMode.Speaking -> 0.30f + 0.35f * lvl
        }

        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val r = size.minDimension / 2f * 0.62f * (1f + 0.10f * lvl)
        val gs = c.glowStrength
        val palette = if (tint != null) listOf(tint, tint.copy(alpha = 0.85f), tint, tint.copy(alpha = 0.7f))
        else listOf(c.cyan, c.blue, c.violet, c.magenta)

        // 1 · outer glow
        val glowA = (0.32f + 0.30f * lvl) * gs
        drawCircle(
            Brush.radialGradient(
                listOf(palette[0].copy(alpha = glowA), palette[2].copy(alpha = glowA * 0.40f), Color.Transparent),
                center = center, radius = r * 1.75f,
            ),
            radius = r * 1.75f, center = center,
        )

        // 2 · glass body with orbiting additive colour
        sim.body.reset()
        sim.body.addOval(Rect(center, r))
        clipPath(sim.body) {
            drawCircle(
                Brush.radialGradient(listOf(BodyLight, BodyDark), center = Offset(cx - r * 0.25f, cy - r * 0.30f), radius = r * 1.5f),
                radius = r, center = center,
            )
            for (i in 0 until 4) {
                val ang = TWO_PI * (sim.phase * OrbitSpeed[i]) + OrbitStart[i]
                val orbit = r * OrbitRadius[i] * (1f + 0.25f * lvl * sin(ang * 2f))
                val p = Offset(cx + cos(ang) * orbit, cy + sin(ang) * orbit)
                val br = r * BlobSize[i]
                val col = palette[i]
                drawCircle(
                    Brush.radialGradient(listOf(col.copy(alpha = 0.78f + 0.22f * lvl), col.copy(alpha = 0f)), center = p, radius = br),
                    radius = br, center = p, blendMode = BlendMode.Plus,
                )
            }
            // soft inner shade at the bottom + specular highlight at the top-left
            drawCircle(
                Brush.radialGradient(listOf(Color.Transparent, Color(0x66000000)), center = Offset(cx, cy - r * 0.35f), radius = r * 1.4f),
                radius = r, center = center,
            )
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.34f), Color.Transparent), center = Offset(cx - r * 0.34f, cy - r * 0.46f), radius = r * 0.62f),
                radius = r * 0.62f, center = Offset(cx - r * 0.34f, cy - r * 0.46f),
            )
        }

        // 3 · specular rim
        drawCircle(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.70f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.38f)),
                start = Offset(cx - r, cy - r), end = Offset(cx + r, cy + r),
            ),
            radius = r, center = center, style = Stroke(width = (r * 0.035f).coerceAtLeast(1f)),
        )
    }
}
