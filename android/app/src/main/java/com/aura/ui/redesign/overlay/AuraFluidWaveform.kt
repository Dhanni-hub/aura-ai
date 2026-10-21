package com.aura.ui.redesign.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.rememberAuraReducedMotion
import com.aura.ui.redesign.theme.Aura
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

// Centre-line of the Aura mark (same 36 traced points as AuraLogo). Its y-profile is the hero contour,
// so the waveform keeps the brand silhouette (one tall peak, one deep trough, a small hump each side).
private val MarkPts = floatArrayOf(
    7.7f, 57.0f, 12.2f, 55.5f, 17.9f, 50.4f, 20.7f, 57.6f, 22.3f, 61.7f, 23.8f, 67.6f,
    27.4f, 73.9f, 31.6f, 68.0f, 33.4f, 61.6f, 34.9f, 56.7f, 36.4f, 50.7f, 37.9f, 45.3f,
    39.6f, 39.0f, 40.8f, 34.1f, 42.3f, 28.2f, 44.5f, 22.4f, 47.9f, 18.1f, 51.8f, 23.4f,
    53.9f, 31.4f, 54.8f, 35.5f, 56.0f, 41.9f, 56.8f, 45.4f, 58.6f, 54.6f, 60.0f, 58.0f,
    61.3f, 65.5f, 62.5f, 69.7f, 65.3f, 80.8f, 69.7f, 80.6f, 71.6f, 74.2f, 73.1f, 69.2f,
    74.5f, 62.9f, 76.0f, 57.1f, 79.1f, 49.3f, 81.4f, 49.1f, 87.7f, 55.9f, 92.3f, 56.4f,
)

/** Mark profile sampled at uniform x: peak ≈ +1, trough ≈ −0.66, tails ≈ 0. */
private val Profile: FloatArray = buildProfile(64)

private fun buildProfile(n: Int): FloatArray {
    val pc = MarkPts.size / 2
    fun px(i: Int) = MarkPts[2 * i.coerceIn(0, pc - 1)]
    fun py(i: Int) = MarkPts[2 * i.coerceIn(0, pc - 1) + 1]
    val per = 12
    val dx = FloatArray((pc - 1) * per + 1)
    val dy = FloatArray(dx.size)
    dx[0] = px(0); dy[0] = py(0)
    var k = 1
    for (i in 0 until pc - 1) {
        val c1x = px(i) + (px(i + 1) - px(i - 1)) / 6f
        val c1y = py(i) + (py(i + 1) - py(i - 1)) / 6f
        val c2x = px(i + 1) - (px(i + 2) - px(i)) / 6f
        val c2y = py(i + 1) - (py(i + 2) - py(i)) / 6f
        for (s in 1..per) {
            val t = s / per.toFloat()
            val u = 1f - t
            val a = u * u * u
            val b = 3f * u * u * t
            val c = 3f * u * t * t
            val d = t * t * t
            dx[k] = a * px(i) + b * c1x + c * c2x + d * px(i + 1)
            dy[k] = a * py(i) + b * c1y + c * c2y + d * py(i + 1)
            k++
        }
    }
    val out = FloatArray(n)
    val x0 = dx[0]
    val x1 = dx[dx.size - 1]
    var j = 0
    for (i in 0 until n) {
        val x = x0 + (x1 - x0) * i / (n - 1f)
        while (j < dx.size - 2 && dx[j + 1] < x) j++
        val span = (dx[j + 1] - dx[j]).coerceAtLeast(1e-4f)
        val u = ((x - dx[j]) / span).coerceIn(0f, 1f)
        out[i] = (56.5f - (dy[j] + (dy[j + 1] - dy[j]) * u)) / 38f
    }
    return out
}

private fun profileAt(p: Float): Float {
    val f = p.coerceIn(0f, 1f) * (Profile.size - 1)
    val i = f.toInt().coerceAtMost(Profile.size - 2)
    return Profile[i] + (Profile[i + 1] - Profile[i]) * (f - i)
}

/** Newest sample at the centre, older samples toward the edges → speech seems to radiate outward. */
private fun historyAt(levels: FloatArray, p: Float): Float {
    val d = abs(p - 0.5f) * 2f
    val f = (1f - d) * (levels.size - 1)
    val i = f.toInt().coerceIn(0, levels.size - 1)
    val j = (i + 1).coerceAtMost(levels.size - 1)
    return (levels[i] + (levels[j] - levels[i]) * (f - i)).coerceIn(0f, 1f)
}

private const val TWO_PI = (2.0 * PI).toFloat()

/** Deliberate speaking cadence. NOT a measurement of TTS output – it only signals "speaking". */
private fun speakingEnvelope(t: Float): Float {
    val syll = 0.5f + 0.5f * sin(TWO_PI * 2.6f * t)
    val phrase = 0.55f + 0.45f * sin(TWO_PI * 0.45f * t + 1f)
    return (0.42f + 0.22f * syll * phrase + 0.06f * sin(TWO_PI * 5.3f * t)).coerceIn(0f, 1f)
}

private class WaveSim {
    var lastT = 0f
    var phase = 0f
    val follower = AuraFollower(attack = 16f, release = 5f)
    val xs = FloatArray(48)
    val ys = FloatArray(48)
}

/**
 * The central visual. Free-floating – no disc, ring, card or badge behind it.
 *
 * Layers: a hero contour that follows the Aura-mark silhouette (scaled by level) plus three morphing
 * contours of light (blue, violet, cyan trace). Listening uses [levels] (real, measured). With no levels
 * the shape rests at a calm ambient size – amplitude is never invented. Thinking = slow flowing light,
 * Speaking = deliberate cadence, Idle = quiet. All phases accumulate, so mode changes glide.
 *
 * [compact] draws only the hero contour (used by the minimized presence).
 */
@Composable
fun AuraFluidWaveform(
    mode: AuraWaveMode,
    levels: FloatArray?,
    clock: State<Float>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val c = Aura.colors
    val reduced = rememberAuraReducedMotion()
    val liveMode by rememberUpdatedState(mode)
    val liveLevels by rememberUpdatedState(levels)
    val sim = remember { WaveSim() }
    val paths = remember { Array(4) { Path() } }

    val heroBrush = remember(c.cyan, c.blue, c.violet) {
        Brush.horizontalGradient(listOf(c.cyan.copy(alpha = 0f), c.cyan, c.blue, c.violet, c.violet.copy(alpha = 0f)))
    }
    val blueBrush = remember(c.blue, c.violet) {
        Brush.horizontalGradient(listOf(c.blue.copy(alpha = 0f), c.blue, c.violet, c.violet.copy(alpha = 0f)))
    }
    val violetBrush = remember(c.violet, c.magenta) {
        Brush.horizontalGradient(listOf(c.violet.copy(alpha = 0f), c.violet, c.magenta, c.magenta.copy(alpha = 0f)))
    }
    val traceBrush = remember(c.cyan, c.blue) {
        Brush.horizontalGradient(listOf(c.cyan.copy(alpha = 0f), c.cyan, c.blue, c.blue.copy(alpha = 0f)))
    }

    Canvas(modifier.fillMaxWidth().height(if (compact) 26.dp else 150.dp)) {
        val t = clock.value
        val dt = (t - sim.lastT).coerceIn(0f, 0.1f)
        sim.lastT = t
        val m = liveMode
        val lv = liveLevels

        sim.phase += dt * when (m) {
            AuraWaveMode.Idle -> 0.55f
            AuraWaveMode.Listening -> 1f
            AuraWaveMode.Thinking -> 0.8f
            AuraWaveMode.Speaking -> 1.15f
        }
        val ph = sim.phase

        val target = when (m) {
            AuraWaveMode.Listening -> if (lv != null && lv.isNotEmpty()) lv[lv.size - 1] else 0f
            AuraWaveMode.Thinking -> 0.30f + 0.08f * sin(TWO_PI * 0.35f * t)
            AuraWaveMode.Speaking -> speakingEnvelope(t)
            AuraWaveMode.Idle -> 0.08f
        }.coerceIn(0f, 1f)
        val lvl = if (reduced) sim.follower.snap(target) else sim.follower.step(target, dt)

        val w = size.width
        val h = size.height
        val n = if (compact) 24 else 44
        val padX = if (compact) 0f else w * 0.04f
        val usable = w - 2f * padX
        val half = h / 2f
        val amp = h * (if (compact) 0.42f else 0.46f) * (0.30f + 0.62f * lvl)
        val useHistory = m == AuraWaveMode.Listening && lv != null && lv.isNotEmpty()
        val layers = if (compact) 1 else 4

        for (layer in 0 until layers) {
            val xs = sim.xs
            val ys = sim.ys
            for (i in 0 until n) {
                val p = i / (n - 1f)
                val env = sin(PI.toFloat() * p).coerceAtLeast(0f).pow(1.2f)
                xs[i] = padX + usable * p
                if (layer == 0) {
                    val ripple = 0.10f * sin(TWO_PI * (1.7f * p - 0.12f * ph)) + 0.05f * sin(TWO_PI * (3.3f * p + 0.2f * ph))
                    ys[i] = half - (profileAt(p) + ripple * env) * amp
                } else {
                    val freq = 0.9f + 0.7f * layer
                    val dir = if (layer % 2 == 0) -1f else 1f
                    val th = TWO_PI * (freq * p + dir * (0.10f + 0.05f * layer) * ph) + layer * 1.7f
                    val morph = 0.5f + 0.5f * sin(TWO_PI * 0.07f * ph + layer)
                    val wave = sin(th) * (1f - morph) + sin(2f * th + 1.3f) * morph * 0.6f
                    val local = if (useHistory) historyAt(lv!!, p) else lvl
                    val gain = (0.30f + 0.85f * (0.5f * local + 0.5f * lvl)) * (0.62f - 0.12f * layer)
                    ys[i] = half - wave * amp * gain * env + (layer - 2) * h * 0.035f
                }
            }
            val path = paths[layer]
            path.reset()
            path.moveTo(xs[0], ys[0])
            for (i in 1 until n - 1) {
                path.quadraticBezierTo(xs[i], ys[i], (xs[i] + xs[i + 1]) / 2f, (ys[i] + ys[i + 1]) / 2f)
            }
            path.lineTo(xs[n - 1], ys[n - 1])
        }

        fun stroke(wDp: Float) = Stroke(width = wDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val gs = c.glowStrength

        if (compact) {
            drawPath(paths[0], heroBrush, alpha = 0.30f * gs, style = stroke(6f))
            drawPath(paths[0], heroBrush, style = stroke(2f))
            return@Canvas
        }

        // legibility halo so the hero stays readable over bright wallpapers (theme-aware colour)
        drawPath(paths[0], c.scrim, alpha = 0.18f, style = stroke(16f))
        // hero: bloom → body → core → highlight
        drawPath(paths[0], heroBrush, alpha = 0.16f * gs, style = stroke(13f))
        drawPath(paths[0], heroBrush, alpha = 0.30f * gs, style = stroke(6.5f))
        drawPath(paths[0], heroBrush, style = stroke(2.6f))
        drawPath(paths[0], Color.White, alpha = 0.45f, style = stroke(1f))
        // morphing layers of light
        drawPath(paths[1], blueBrush, alpha = 0.14f * gs, style = stroke(8f))
        drawPath(paths[1], blueBrush, alpha = 0.75f, style = stroke(2f))
        drawPath(paths[2], violetBrush, alpha = 0.60f, style = stroke(1.6f))
        drawPath(paths[3], traceBrush, alpha = 0.50f, style = stroke(1f))
    }
}
