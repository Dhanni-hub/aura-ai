package com.aura.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.audio.AuraAudioBus
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.AuraStrands
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.rememberAuraTime
import com.aura.ui.theme.strandsFor
import kotlin.math.abs
import kotlin.math.exp

/**
 * The centre of Aura. One filament, many behaviours:
 *  listening = vibrates with the real mic level      thinking  = slow braid
 *  reading   = beam sweeps and lights lines          executing = light travels a track
 *  success   = filament draws a check                error     = quiet amber line with a dip
 *  offline   = line breaks into dashes               confirm   = held taut and still
 */
@Composable
fun AuraVisual(
    state: AuraUiState,
    progress: Float?,
    audio: AuraAudioBus,
    modifier: Modifier = Modifier,
    height: Dp = 84.dp,
) {
    val colors = LocalAuraColors.current
    val reduce = LocalAuraReduceMotion.current
    Crossfade(
        targetState = state,
        modifier = modifier.fillMaxWidth().height(height),
        animationSpec = tween(if (reduce) 0 else 260),
        label = "auraVisual",
    ) { s ->
        val strands = colors.strandsFor(s)
        val m = Modifier.fillMaxSize()
        when (s) {
            AuraUiState.DORMANT -> Spacer(m)
            AuraUiState.ACTIVATING -> AuraActivationField(strands, m)
            AuraUiState.LISTENING -> AuraWaveform(AuraWaveMode.MIC, audio, strands, m)
            AuraUiState.SPEAKING -> AuraWaveform(AuraWaveMode.TTS, audio, strands, m)
            AuraUiState.THINKING -> AuraWaveform(AuraWaveMode.FLUID, null, strands, m, fluidSpeed = 0.45f, fluidAmount = 0.62f)
            AuraUiState.UNDERSTANDING_FILE -> AuraWaveform(AuraWaveMode.FLUID, null, strands, m, fluidSpeed = 0.6f, fluidAmount = 0.40f)
            AuraUiState.RESULT -> AuraWaveform(AuraWaveMode.FLUID, null, strands, m, fluidSpeed = 0.12f, fluidAmount = 0.16f)
            AuraUiState.CONFIRMING -> AuraWaveform(AuraWaveMode.FLUID, null, strands, m, fluidSpeed = 0.05f, fluidAmount = 0.08f)
            AuraUiState.READING -> AuraScanField(strands, m)
            AuraUiState.EXECUTING -> AuraProgressTrack(strands, progress, m)
            AuraUiState.SUCCESS -> AuraSuccessMark(strands, m)
            AuraUiState.ERROR -> AuraRestrainedLine(strands, m)
            AuraUiState.OFFLINE -> AuraOfflineLine(strands, m)
        }
    }
}

/** Three strands start split apart and coalesce into one line as it widens from the centre. */
@Composable
private fun AuraActivationField(strands: AuraStrands, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) p.animateTo(1f, tween(720, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.clearAndSetSemantics { }) {
        val pr = p.value
        val w = size.width
        val cy = size.height / 2f
        val half = w / 2f * pr
        val split = (1f - pr) * 9.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                listOf(strands.b.copy(alpha = 0.26f * (1f - pr * 0.4f)), Color.Transparent),
                center = Offset(w / 2f, cy),
                radius = w * 0.5f * pr + 1f,
            ),
            radius = w * 0.5f * pr + 1f,
            center = Offset(w / 2f, cy),
        )
        if (half > 2f) {
            val cols = arrayOf(strands.a, strands.b, strands.c)
            for (k in 0 until 3) {
                val y = cy + (k - 1) * split
                val brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, cols[k], Color.Transparent),
                    startX = w / 2f - half,
                    endX = w / 2f + half,
                )
                drawLine(brush, Offset(w / 2f - half, y), Offset(w / 2f + half, y), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** READING: a beam sweeps across, lighting pseudo text lines it has passed. Static when motion is reduced. */
@Composable
private fun AuraScanField(strands: AuraStrands, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val time by rememberAuraTime(running = !reduce)
    val lens = remember { floatArrayOf(0.86f, 0.64f, 0.78f, 0.50f, 0.70f) }
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val x = if (reduce) 0.55f else pingPong(time * 0.5f)
        val beamX = w * (0.06f + 0.88f * x)

        for (r in lens.indices) {
            val y = h * (0.16f + r * 0.17f)
            val x0 = w * 0.08f
            val x1 = x0 + w * 0.84f * lens[r]
            drawLine(strands.c.copy(alpha = 0.18f), Offset(x0, y), Offset(x1, y), 2.dp.toPx(), StrokeCap.Round)
            val lit = minOf(x1, beamX)
            if (lit > x0) {
                drawLine(strands.a.copy(alpha = 0.80f), Offset(x0, y), Offset(lit, y), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        val band = 36.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, strands.b.copy(alpha = 0.34f), Color.Transparent),
                startX = beamX - band,
                endX = beamX + band,
            ),
            topLeft = Offset(beamX - band, 0f),
            size = Size(band * 2f, h),
        )
        drawLine(strands.b.copy(alpha = 0.22f), Offset(beamX, h * 0.05f), Offset(beamX, h * 0.95f), 8.dp.toPx(), StrokeCap.Round)
        drawLine(strands.b.copy(alpha = 0.95f), Offset(beamX, h * 0.08f), Offset(beamX, h * 0.92f), 2.dp.toPx(), StrokeCap.Round)
    }
}

/** EXECUTING: determinate fill if [progress] != null, otherwise a comet travelling a track. */
@Composable
private fun AuraProgressTrack(strands: AuraStrands, progress: Float?, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val time by rememberAuraTime(running = !reduce && progress == null)
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val cy = size.height / 2f
        val pad = 20.dp.toPx()
        val len = w - 2f * pad
        drawLine(strands.c.copy(alpha = 0.28f), Offset(pad, cy), Offset(w - pad, cy), 2.dp.toPx(), StrokeCap.Round)

        if (progress != null) {
            val end = pad + len * progress.coerceIn(0f, 1f)
            if (end > pad + 1f) {
                val brush = Brush.horizontalGradient(listOf(strands.a, strands.b, strands.c), startX = pad, endX = w - pad)
                drawLine(brush, Offset(pad, cy), Offset(end, cy), 3.dp.toPx(), StrokeCap.Round)
                drawCircle(strands.b.copy(alpha = 0.30f), 10.dp.toPx(), Offset(end, cy))
                drawCircle(strands.b, 3.5f.dp.toPx(), Offset(end, cy))
            }
        } else {
            val head = pad + len * (if (reduce) 0.5f else (time * 0.55f) % 1f)
            val trail = 110.dp.toPx()
            val tail = maxOf(pad, head - trail)
            if (head - tail > 2f) {
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, strands.a, strands.b), startX = tail, endX = head),
                    Offset(tail, cy), Offset(head, cy), 3.dp.toPx(), StrokeCap.Round,
                )
            }
            drawCircle(strands.b.copy(alpha = 0.30f), 11.dp.toPx(), Offset(head, cy))
            drawCircle(strands.b, 3.5f.dp.toPx(), Offset(head, cy))
        }
    }
}

/** SUCCESS: one soft ripple, then the filament draws a check. */
@Composable
private fun AuraSuccessMark(strands: AuraStrands, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) p.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
    }
    val check = remember {
        Path().apply { moveTo(-13f, 1f); lineTo(-4f, 10f); lineTo(14f, -11f) }
    }
    val dest = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier.clearAndSetSemantics { }) {
        val pr = p.value
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ripple = (pr / 0.8f).coerceIn(0f, 1f)
        if (ripple < 1f) {
            drawOval(
                color = strands.a.copy(alpha = 0.35f * (1f - ripple)),
                topLeft = Offset(cx - size.width * 0.42f * ripple, cy - size.height * 0.45f * ripple),
                size = Size(size.width * 0.84f * ripple, size.height * 0.90f * ripple),
                style = Stroke(1.5f.dp.toPx()),
            )
        }
        drawCircle(
            brush = Brush.radialGradient(listOf(strands.a.copy(alpha = 0.28f), Color.Transparent), Offset(cx, cy), size.height * 0.8f),
            radius = size.height * 0.8f,
            center = Offset(cx, cy),
        )
        val checkP = ((pr - 0.15f) / 0.7f).coerceIn(0f, 1f)
        measure.setPath(check, false)
        dest.reset()
        measure.getSegment(0f, measure.length * checkP, dest, true)
        val s = density * 1.15f
        withTransform({
            translate(cx, cy)
            scale(s, s, Offset.Zero)
        }) {
            drawPath(dest, strands.a.copy(alpha = 0.16f), style = Stroke(width = 9f, cap = StrokeCap.Round))
            drawPath(dest, strands.a.copy(alpha = 0.40f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
            drawPath(dest, strands.c, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
        }
    }
}

/** ERROR: deliberately quiet. A still amber line with one soft dip. No flashing, no red. */
@Composable
private fun AuraRestrainedLine(strands: AuraStrands, modifier: Modifier) {
    val path = remember { Path() }
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val cy = size.height / 2f
        val dip = 9.dp.toPx()
        val pad = 16.dp.toPx()
        path.reset()
        path.moveTo(pad, cy)
        path.lineTo(w * 0.42f, cy)
        path.cubicTo(w * 0.46f, cy, w * 0.47f, cy + dip, w * 0.50f, cy + dip)
        path.cubicTo(w * 0.53f, cy + dip, w * 0.54f, cy, w * 0.58f, cy)
        path.lineTo(w - pad, cy)
        val brush = fadeBrush(strands.a, 0.9f, w)
        drawPath(path, brush, alpha = 0.14f, style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, brush, alpha = 0.85f, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(
            brush = Brush.radialGradient(listOf(strands.a.copy(alpha = 0.16f), Color.Transparent), Offset(w / 2f, cy + dip), 40.dp.toPx()),
            radius = 40.dp.toPx(),
            center = Offset(w / 2f, cy + dip),
        )
    }
}

/** OFFLINE: the same line, broken into slowly drifting dashes. */
@Composable
private fun AuraOfflineLine(strands: AuraStrands, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val time by rememberAuraTime(running = !reduce)
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val cy = size.height / 2f
        val effect = PathEffect.dashPathEffect(
            floatArrayOf(2.dp.toPx(), 12.dp.toPx()),
            phase = if (reduce) 0f else time * 10.dp.toPx(),
        )
        drawLine(
            brush = fadeBrush(strands.a, 0.95f, w),
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = effect,
        )
    }
}

private fun pingPong(x: Float): Float = 1f - abs((x % 2f + 2f) % 2f - 1f)

@Suppress("unused")
private fun gauss(x: Float, s: Float): Float = exp(-(x * x) / (2f * s * s))
