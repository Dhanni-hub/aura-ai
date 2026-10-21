package com.aura.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.aura.ui.audio.AuraAudioBus
import com.aura.ui.theme.AuraStrands
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.rememberAuraTime
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

enum class AuraWaveMode {
    /** Driven by [AuraAudioBus.mic]. Used in LISTENING. */
    MIC,

    /**
     * Driven by [AuraAudioBus.tts]. If no TTS level data has been submitted for the current
     * utterance, it falls back to a gentle fluid pulse (see integration notes: stock
     * TextToSpeech on API 23 does not expose audio levels).
     */
    TTS,

    /** Procedural, slow, no audio. Used for THINKING and calm states. */
    FLUID,
}

private const val HISTORY = 48
private const val POINTS = 56
private const val TAU = 6.2831855f

/**
 * Aura's signature: three chromatically-split strands of light (one filament that has been
 * pulled apart by a prism). In MIC/TTS mode each point's amplitude is the *measured* level from
 * the audio history, with the newest sample at the centre so speech radiates outward.
 */
@Composable
fun AuraWaveform(
    mode: AuraWaveMode,
    audio: AuraAudioBus?,
    strands: AuraStrands,
    modifier: Modifier = Modifier,
    fluidSpeed: Float = 0.35f,
    fluidAmount: Float = 0.5f,
) {
    val reduce = LocalAuraReduceMotion.current
    val time by rememberAuraTime(running = mode != AuraWaveMode.FLUID || !reduce)
    val target = remember { FloatArray(HISTORY) }
    val shown = remember { FloatArray(HISTORY) }
    val path = remember { Path() }
    val colors = remember(strands) { arrayOf(strands.a, strands.b, strands.c) }

    Canvas(modifier.clearAndSetSemantics { }) {
        val t = time
        val w = size.width
        val h = size.height
        val cy = h / 2f

        val live = audio != null && (mode == AuraWaveMode.MIC || (mode == AuraWaveMode.TTS && audio.tts.hasData))
        if (live) {
            val track = if (mode == AuraWaveMode.MIC) audio!!.mic else audio!!.tts
            track.copyLatest(target)
            for (i in 0 until HISTORY) shown[i] += (target[i] - shown[i]) * 0.55f
        } else {
            for (i in 0 until HISTORY) shown[i] *= 0.8f
        }

        // resting hairline (always visible, so silence still reads as "alive and waiting")
        drawLine(
            brush = fadeBrush(strands.b, 0.35f, w),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 1.dp.toPx(),
        )

        val ttsFallback = mode == AuraWaveMode.TTS && !live
        for (k in 0 until 3) {
            path.reset()
            val phase = k * 2.1f
            val speed: Float
            val freq: Float
            if (live) {
                speed = if (reduce) 0f else 5.2f + k * 1.3f
                freq = 2.2f + k * 0.55f
            } else {
                val fs = if (ttsFallback) 0.9f else fluidSpeed
                speed = fs * (1.1f + k * 0.35f)
                freq = 1.4f + k * 0.4f
            }
            val strandScale = 1f - k * 0.17f
            var px = 0f
            var py = 0f
            for (i in 0..POINTS) {
                val u = i / POINTS.toFloat()
                val d = abs(u - 0.5f) * 2f
                val taper = (1f - d * d * d).coerceAtLeast(0f)
                val y: Float
                if (live) {
                    // echo strands read slightly older audio => chromatic lag
                    val lvl = levelAt(min(1f, d + 0.07f * k), shown)
                    val amp = h * 0.46f * strandScale * lvl.pow(0.85f) + h * 0.010f
                    y = cy + amp * taper * sin(d * TAU * freq - t * speed + phase)
                } else {
                    val breathe = 0.65f + 0.35f * sin(t * fluidSpeed * 2f + u * 4f + k)
                    val amount = if (ttsFallback) 0.42f else fluidAmount
                    val amp = h * 0.34f * amount * strandScale * breathe
                    y = cy + amp * taper * sin(u * TAU * freq - t * speed + phase)
                }
                val x = u * w
                if (i == 0) {
                    path.moveTo(x, y)
                } else {
                    path.quadraticBezierTo(px, py, (px + x) / 2f, (py + y) / 2f)
                }
                px = x
                py = y
            }
            path.lineTo(px, py)

            val brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                0.16f to colors[k],
                0.84f to colors[k],
                1f to Color.Transparent,
                startX = 0f,
                endX = w,
            )
            drawPath(path, brush, alpha = 0.16f, style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
            drawPath(path, brush, alpha = 0.95f - k * 0.18f, style = Stroke(width = (2.3f - k * 0.45f).dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** d = 0 is the centre (newest sample); d = 1 is the edge (oldest). */
private fun levelAt(d: Float, shown: FloatArray): Float {
    val pos = (1f - d) * (HISTORY - 1)
    val i0 = floor(pos).toInt().coerceIn(0, HISTORY - 1)
    val i1 = min(i0 + 1, HISTORY - 1)
    val f = pos - i0
    return shown[i0] * (1f - f) + shown[i1] * f
}

internal fun fadeBrush(color: Color, alpha: Float, width: Float): Brush =
    Brush.horizontalGradient(
        listOf(Color.Transparent, color.copy(alpha = alpha), Color.Transparent),
        startX = 0f,
        endX = width,
    )
