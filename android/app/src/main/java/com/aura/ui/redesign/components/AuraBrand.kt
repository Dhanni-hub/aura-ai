package com.aura.ui.redesign.components // TODO: change to your project's package

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraBrand
import kotlin.math.PI
import kotlin.math.sin

// ───────────────────────── Logo ─────────────────────────

// Centre-line of the Aura waveform on a 100×100 grid, traced from the supplied logo image
// (36 points, Catmull-Rom smoothed below; stroke width 6.85 units). Fit overlap with the original: ~94%.
// Note: the original's two tail tips taper slightly; this version keeps a constant stroke width.
private val LogoPts = floatArrayOf(
    7.7f, 57.0f, 12.2f, 55.5f, 17.9f, 50.4f, 20.7f, 57.6f, 22.3f, 61.7f, 23.8f, 67.6f,
    27.4f, 73.9f, 31.6f, 68.0f, 33.4f, 61.6f, 34.9f, 56.7f, 36.4f, 50.7f, 37.9f, 45.3f,
    39.6f, 39.0f, 40.8f, 34.1f, 42.3f, 28.2f, 44.5f, 22.4f, 47.9f, 18.1f, 51.8f, 23.4f,
    53.9f, 31.4f, 54.8f, 35.5f, 56.0f, 41.9f, 56.8f, 45.4f, 58.6f, 54.6f, 60.0f, 58.0f,
    61.3f, 65.5f, 62.5f, 69.7f, 65.3f, 80.8f, 69.7f, 80.6f, 71.6f, 74.2f, 73.1f, 69.2f,
    74.5f, 62.9f, 76.0f, 57.1f, 79.1f, 49.3f, 81.4f, 49.1f, 87.7f, 55.9f, 92.3f, 56.4f,
)

private fun waveformPath(u: Float): Path {
    val n = LogoPts.size / 2
    fun x(i: Int) = LogoPts[2 * i.coerceIn(0, n - 1)] * u
    fun y(i: Int) = LogoPts[2 * i.coerceIn(0, n - 1) + 1] * u
    return Path().apply {
        moveTo(x(0), y(0))
        for (i in 0 until n - 1) {
            cubicTo(
                x(i) + (x(i + 1) - x(i - 1)) / 6f, y(i) + (y(i + 1) - y(i - 1)) / 6f,
                x(i + 1) - (x(i + 2) - x(i)) / 6f, y(i + 1) - (y(i + 2) - y(i)) / 6f,
                x(i + 1), y(i + 1),
            )
        }
    }
}

/** The Aura waveform mark. Four cheap strokes fake the neon bloom – no blur, safe on API 23. */
@Composable
fun AuraLogo(modifier: Modifier = Modifier, size: Dp = 96.dp, glow: Boolean = true) {
    val c = Aura.colors
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 100f
        val path = waveformPath(u)
        val brush = Brush.horizontalGradient(
            0.00f to AuraBrand.LogoLavender,
            0.12f to AuraBrand.LogoPeriwinkle,
            0.35f to AuraBrand.LogoSky,
            0.50f to AuraBrand.LogoCyan,
            1.00f to AuraBrand.LogoCyan,
            startX = 7f * u, endX = 93f * u,
        )
        val core = 6.85f * u
        fun s(w: Float) = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (glow) {
            drawPath(path, brush, alpha = 0.10f * c.glowStrength, style = s(core * 3.2f))
            drawPath(path, brush, alpha = 0.22f * c.glowStrength, style = s(core * 2.2f))
        }
        drawPath(path, brush, style = s(core))
        drawPath(path, Color.White.copy(alpha = 0.30f), style = s(core * 0.22f))
    }
}

/** App-screen brand mark, kept distinct from the generated launcher icon. */
@Composable
fun AuraAppIcon(modifier: Modifier = Modifier, size: Dp = 120.dp) {
    AuraLogo(modifier = modifier, size = size * 0.765f)
}

@Composable
fun AuraWordmark(modifier: Modifier = Modifier, text: String = "AURA AI", small: Boolean = false) {
    AuraText(
        text = text,
        modifier = modifier,
        style = if (small) Aura.type.wordmarkSmall else Aura.type.wordmark,
        color = Aura.colors.textPrimary,
        align = TextAlign.Center,
    )
}

// ───────────────────────── Waveform ─────────────────────────

enum class WaveStyle {
    /** Bars follow [levels] exactly. With no levels they sit flat – amplitude is NEVER synthesised. */
    Live,
    /** Restrained decorative motion. Not a measurement. */
    Ambient,
    Thinking,
    Scanning,
    Processing,
    Executing,
    Speaking,
    Offline,
    /** Static idle line. */
    Flat,
}

@Composable
fun AuraWaveform(
    modifier: Modifier = Modifier,
    style: WaveStyle,
    /** Measured microphone amplitude 0f..1f, oldest→newest. Only read when [style] is [WaveStyle.Live]. */
    levels: FloatArray? = null,
    barCount: Int = 31,
) {
    val c = Aura.colors
    val animated = style != WaveStyle.Live && style != WaveStyle.Flat
    val period = when (style) {
        WaveStyle.Thinking -> 3600
        WaveStyle.Scanning -> 2500
        WaveStyle.Processing -> 1900
        WaveStyle.Executing -> 1500
        WaveStyle.Speaking -> 1100
        WaveStyle.Offline -> 4200
        else -> 2200
    }
    val phase = rememberAuraPhase(periodMillis = period, running = animated)
    Canvas(modifier.fillMaxWidth().height(48.dp)) {
        val w = this.size.width
        val h = this.size.height
        val step = w / barCount
        val barW = (step * 0.46f).coerceAtLeast(2f)
        val colors = if (style == WaveStyle.Offline) {
            listOf(c.textMuted.copy(alpha = 0.7f), c.blue.copy(alpha = 0.55f), c.textMuted.copy(alpha = 0.7f))
        } else {
            listOf(c.cyan, c.blue, c.violet)
        }
        val brush = Brush.horizontalGradient(colors, startX = 0f, endX = w)
        val mid = h / 2f
        val minHalf = h * 0.04f
        for (i in 0 until barCount) {
            val pos = i / (barCount - 1f)
            val d = (pos - 0.5f) * 2f
            val env = 1f - d * d * 0.75f
            val amp = when (style) {
                WaveStyle.Live ->
                    if (levels == null || levels.isEmpty()) 0f
                    else levels[(i * levels.size / barCount).coerceAtMost(levels.size - 1)].coerceIn(0f, 1f)
                WaveStyle.Ambient, WaveStyle.Thinking, WaveStyle.Scanning,
                WaveStyle.Processing, WaveStyle.Executing, WaveStyle.Speaking,
                WaveStyle.Offline -> {
                    val amount = when (style) {
                        WaveStyle.Thinking -> 0.20f
                        WaveStyle.Scanning -> 0.34f
                        WaveStyle.Processing -> 0.42f
                        WaveStyle.Executing -> 0.48f
                        WaveStyle.Speaking -> 0.55f
                        WaveStyle.Offline -> 0.12f
                        else -> 0.30f
                    }
                    0.12f + amount * (0.5f + 0.5f * sin(phase.value * 2f * PI.toFloat() + i * 0.5f))
                }
                WaveStyle.Flat -> 0f
            }
            val half = (minHalf + (mid - minHalf) * amp * env).coerceAtLeast(minHalf)
            val x = step * (i + 0.5f)
            drawLine(brush, Offset(x, mid - half), Offset(x, mid + half), strokeWidth = barW, cap = StrokeCap.Round)
        }
    }
}
