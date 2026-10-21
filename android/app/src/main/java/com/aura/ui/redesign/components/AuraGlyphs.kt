package com.aura.ui.redesign.components // TODO: change to your project's package

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.theme.Aura
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AuraGlyph {
    Mic, Wave, Overlay, Access, Shield, Lock, Tap, Volume, Hotword, Companion, Memory, Bolt, Gear,
    Display, Back, Chevron, Check, Close, Plus, Send, Clip, Minimize, Keyboard, More, Eye, Globe, Help,
    Doc, Mail, History, Stop, Pause, Info, Alert,
}

/** Thin-stroke icon on a 24-unit grid. Decorative by default – put semantics on the parent. */
@Composable
fun AuraIcon(
    glyph: AuraGlyph,
    modifier: Modifier = Modifier,
    tint: Color = Aura.colors.textPrimary,
    iconSize: Dp = 22.dp,
    strokeWidth: Float = 1.7f,
) {
    Canvas(modifier.size(iconSize)) {
        val u = this.size.minDimension / 24f
        val sw = strokeWidth * u
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, o(x1, y1), o(x2, y2), sw, StrokeCap.Round)
        fun dot(x: Float, y: Float, r: Float = 1.5f) = drawCircle(tint, r * u, o(x, y))
        fun ring(x: Float, y: Float, r: Float) = drawCircle(tint, r * u, o(x, y), style = st)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
            drawRoundRect(tint, o(x, y), Size(w * u, h * u), CornerRadius(r * u), style = st)
        fun arc(x: Float, y: Float, d: Float, from: Float, sweep: Float) =
            drawArc(tint, from, sweep, false, o(x, y), Size(d * u, d * u), style = st)
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.cu(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) =
            cubicTo(x1 * u, y1 * u, x2 * u, y2 * u, x3 * u, y3 * u)
        fun poly(vararg p: Float, closed: Boolean = false) {
            val path = Path().apply {
                m(p[0], p[1])
                var i = 2
                while (i < p.size) { l(p[i], p[i + 1]); i += 2 }
                if (closed) close()
            }
            drawPath(path, tint, style = st)
        }

        when (glyph) {
            AuraGlyph.Mic -> { box(9f, 3f, 6f, 10f, 3f); arc(5f, 5f, 14f, 0f, 180f); ln(12f, 19f, 12f, 21.5f); ln(9f, 21.5f, 15f, 21.5f) }
            AuraGlyph.Wave -> { ln(4f, 10f, 4f, 14f); ln(8f, 7f, 8f, 17f); ln(12f, 3f, 12f, 21f); ln(16f, 8f, 16f, 16f); ln(20f, 10f, 20f, 14f) }
            AuraGlyph.Overlay -> { box(3f, 4f, 13f, 11f); box(8f, 9f, 13f, 11f) }
            AuraGlyph.Access -> { ring(12f, 5f, 1.8f); ln(5f, 9f, 19f, 9f); ln(12f, 9f, 12f, 15f); ln(12f, 15f, 8.5f, 21f); ln(12f, 15f, 15.5f, 21f) }
            AuraGlyph.Shield -> drawPath(Path().apply {
                m(12f, 3f); l(19f, 6f); l(19f, 12f); cu(19f, 16.5f, 15.5f, 19.5f, 12f, 21f)
                cu(8.5f, 19.5f, 5f, 16.5f, 5f, 12f); l(5f, 6f); close()
            }, tint, style = st)
            AuraGlyph.Lock -> { box(5f, 11f, 14f, 10f); arc(8f, 4f, 8f, 180f, 180f); ln(8f, 8f, 8f, 11f); ln(16f, 8f, 16f, 11f) }
            AuraGlyph.Tap -> { ring(12f, 12f, 3.2f); ring(12f, 12f, 8f) }
            AuraGlyph.Volume -> {
                poly(4f, 9f, 8f, 9f, 13f, 5f, 13f, 19f, 8f, 15f, 4f, 15f, closed = true)
                arc(9f, 8f, 8f, -50f, 100f); arc(6f, 5f, 14f, -50f, 100f)
            }
            AuraGlyph.Hotword -> { box(3f, 4f, 18f, 13f, 3f); poly(8f, 17f, 8f, 21f, 12f, 17f); ln(8f, 9f, 8f, 12f); ln(12f, 7.5f, 12f, 13.5f); ln(16f, 9f, 16f, 12f) }
            AuraGlyph.Companion -> { arc(5f, 4f, 14f, 180f, 180f); box(3.5f, 11f, 3.5f, 6f, 1.5f); box(17f, 11f, 3.5f, 6f, 1.5f); poly(18.8f, 17f, 18.8f, 19f, 14f, 20f) }
            AuraGlyph.Memory -> {
                box(6f, 6f, 12f, 12f); dot(12f, 12f, 1.6f)
                ln(9f, 3f, 9f, 6f); ln(15f, 3f, 15f, 6f); ln(9f, 18f, 9f, 21f); ln(15f, 18f, 15f, 21f)
                ln(3f, 9f, 6f, 9f); ln(3f, 15f, 6f, 15f); ln(18f, 9f, 21f, 9f); ln(18f, 15f, 21f, 15f)
            }
            AuraGlyph.Bolt -> poly(13f, 3f, 5f, 13.5f, 11f, 13.5f, 10f, 21f, 19f, 10.5f, 13f, 10.5f, closed = true)
            AuraGlyph.Gear -> {
                ring(12f, 12f, 3.2f); ring(12f, 12f, 7f)
                for (i in 0 until 8) {
                    val a = i * 45f * (PI.toFloat() / 180f)
                    ln(12f + 8.2f * cos(a), 12f + 8.2f * sin(a), 12f + 10.2f * cos(a), 12f + 10.2f * sin(a))
                }
            }
            AuraGlyph.Display -> { box(3f, 4f, 18f, 12f); ln(9f, 20f, 15f, 20f); ln(12f, 16f, 12f, 20f) }
            AuraGlyph.Back -> { ln(19f, 12f, 5f, 12f); poly(11f, 6f, 5f, 12f, 11f, 18f) }
            AuraGlyph.Chevron -> poly(9f, 6f, 15f, 12f, 9f, 18f)
            AuraGlyph.Check -> poly(5f, 12.5f, 10f, 17.5f, 19f, 7f)
            AuraGlyph.Close -> { ln(6f, 6f, 18f, 18f); ln(18f, 6f, 6f, 18f) }
            AuraGlyph.Plus -> { ln(12f, 5f, 12f, 19f); ln(5f, 12f, 19f, 12f) }
            AuraGlyph.Send -> { poly(3f, 11f, 21f, 3f, 14f, 21f, 11f, 13f, closed = true); ln(11f, 13f, 21f, 3f) }
            AuraGlyph.Clip -> rotate(45f, o(12f, 12f)) { box(9f, 3f, 6f, 18f, 3f); ln(12f, 8f, 12f, 15f) }
            AuraGlyph.Minimize -> poly(6f, 9f, 12f, 15f, 18f, 9f)
            AuraGlyph.Keyboard -> {
                box(3f, 5f, 18f, 14f, 2f)
                dot(7f, 9f, 0.8f); dot(12f, 9f, 0.8f); dot(17f, 9f, 0.8f)
                dot(7f, 13f, 0.8f); dot(12f, 13f, 0.8f); dot(17f, 13f, 0.8f)
                ln(8f, 16f, 16f, 16f)
            }
            AuraGlyph.More -> { dot(5f, 12f, 1.7f); dot(12f, 12f, 1.7f); dot(19f, 12f, 1.7f) }
            AuraGlyph.Eye -> {
                drawPath(Path().apply { m(2f, 12f); cu(6f, 6f, 18f, 6f, 22f, 12f); cu(18f, 18f, 6f, 18f, 2f, 12f); close() }, tint, style = st)
                ring(12f, 12f, 3f)
            }
            AuraGlyph.Globe -> { ring(12f, 12f, 9f); box(8.5f, 3f, 7f, 18f, 3.5f); ln(3f, 12f, 21f, 12f) }
            AuraGlyph.Help -> { ring(12f, 12f, 9f); arc(9.5f, 7.5f, 5f, 180f, 220f); ln(12f, 12.8f, 12f, 14f); dot(12f, 16.8f, 1.1f) }
            AuraGlyph.Doc -> { box(5f, 3f, 14f, 18f); ln(9f, 9f, 15f, 9f); ln(9f, 13f, 15f, 13f); ln(9f, 17f, 13f, 17f) }
            AuraGlyph.Mail -> { box(3f, 5f, 18f, 14f); poly(3.5f, 7f, 12f, 13f, 20.5f, 7f) }
            AuraGlyph.History -> { ring(12f, 12f, 9f); poly(12f, 7f, 12f, 12f, 15.5f, 14f) }
            AuraGlyph.Stop -> box(6f, 6f, 12f, 12f, 2.5f)
            AuraGlyph.Pause -> { ln(9f, 6f, 9f, 18f); ln(15f, 6f, 15f, 18f) }
            AuraGlyph.Info -> { ring(12f, 12f, 9f); ln(12f, 11f, 12f, 17f); dot(12f, 7.5f, 1.2f) }
            AuraGlyph.Alert -> { poly(12f, 3.5f, 21f, 19.5f, 3f, 19.5f, closed = true); ln(12f, 9.5f, 12f, 14f); dot(12f, 17f, 1.1f) }
        }
    }
}
