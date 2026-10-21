package com.aura.ui.components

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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** Icons are drawn with Canvas so no material-icons dependency is needed (saves ~MBs of dex). */
enum class AuraIconKind {
    PLUS, MIC, STOP, SEND, TUNE, MINIMIZE, CLOSE, CHECK, ALERT, OFFLINE, FILE, IMAGE, CHEVRON, SPARK
}

/** Decorative by default: put the content description on the clickable parent. */
@Composable
fun AuraIcon(kind: AuraIconKind, tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier.clearAndSetSemantics { }) { drawAuraIcon(kind, tint) }
}

fun DrawScope.drawAuraIcon(kind: AuraIconKind, c: Color) {
    val u = size.minDimension / 24f // everything below is on a 24 x 24 grid
    val stroke = Stroke(width = 1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun o(x: Float, y: Float) = Offset(x * u, y * u)

    when (kind) {
        AuraIconKind.PLUS -> {
            drawLine(c, o(12f, 5f), o(12f, 19f), stroke.width, StrokeCap.Round)
            drawLine(c, o(5f, 12f), o(19f, 12f), stroke.width, StrokeCap.Round)
        }
        AuraIconKind.MIC -> {
            drawRoundRect(c, o(9f, 3f), Size(6f * u, 11f * u), CornerRadius(3f * u), style = stroke)
            drawArc(c, 0f, 180f, false, o(6f, 7f), Size(12f * u, 10f * u), style = stroke)
            drawLine(c, o(12f, 17f), o(12f, 20.5f), stroke.width, StrokeCap.Round)
        }
        AuraIconKind.STOP ->
            drawRoundRect(c, o(7f, 7f), Size(10f * u, 10f * u), CornerRadius(2.5f * u), style = Fill)
        AuraIconKind.SEND -> {
            drawLine(c, o(12f, 19f), o(12f, 6f), stroke.width, StrokeCap.Round)
            val p = Path().apply { moveTo(6.5f * u, 11.5f * u); lineTo(12f * u, 6f * u); lineTo(17.5f * u, 11.5f * u) }
            drawPath(p, c, style = stroke)
        }
        AuraIconKind.TUNE -> {
            drawLine(c, o(4f, 7f), o(20f, 7f), stroke.width, StrokeCap.Round)
            drawLine(c, o(4f, 12f), o(20f, 12f), stroke.width, StrokeCap.Round)
            drawLine(c, o(4f, 17f), o(20f, 17f), stroke.width, StrokeCap.Round)
            drawCircle(c, 2.4f * u, o(9f, 7f))
            drawCircle(c, 2.4f * u, o(15f, 12f))
            drawCircle(c, 2.4f * u, o(8f, 17f))
        }
        AuraIconKind.MINIMIZE -> drawLine(c, o(6f, 16f), o(18f, 16f), stroke.width, StrokeCap.Round)
        AuraIconKind.CLOSE -> {
            drawLine(c, o(6.5f, 6.5f), o(17.5f, 17.5f), stroke.width, StrokeCap.Round)
            drawLine(c, o(17.5f, 6.5f), o(6.5f, 17.5f), stroke.width, StrokeCap.Round)
        }
        AuraIconKind.CHECK -> {
            val p = Path().apply { moveTo(5.5f * u, 12.5f * u); lineTo(10f * u, 17f * u); lineTo(18.5f * u, 7.5f * u) }
            drawPath(p, c, style = stroke)
        }
        AuraIconKind.ALERT -> {
            drawCircle(c, 9f * u, o(12f, 12f), style = stroke)
            drawLine(c, o(12f, 7.5f), o(12f, 13f), stroke.width, StrokeCap.Round)
            drawCircle(c, 1f * u, o(12f, 16.4f))
        }
        AuraIconKind.OFFLINE -> {
            for (r in floatArrayOf(4f, 8f, 12f)) {
                drawArc(c, 225f, 90f, false, o(12f - r, 19f - r), Size(2f * r * u, 2f * r * u), style = stroke)
            }
            drawCircle(c, 1.1f * u, o(12f, 19f))
            drawLine(c, o(4f, 4f), o(20f, 20f), stroke.width, StrokeCap.Round)
        }
        AuraIconKind.FILE -> {
            val p = Path().apply {
                moveTo(6f * u, 3f * u); lineTo(14f * u, 3f * u); lineTo(19f * u, 8f * u)
                lineTo(19f * u, 21f * u); lineTo(6f * u, 21f * u); close()
            }
            drawPath(p, c, style = stroke)
            val fold = Path().apply { moveTo(14f * u, 3f * u); lineTo(14f * u, 8f * u); lineTo(19f * u, 8f * u) }
            drawPath(fold, c, style = stroke)
            drawLine(c, o(9f, 13f), o(16f, 13f), stroke.width, StrokeCap.Round)
            drawLine(c, o(9f, 17f), o(14f, 17f), stroke.width, StrokeCap.Round)
        }
        AuraIconKind.IMAGE -> {
            drawRoundRect(c, o(4f, 5f), Size(16f * u, 14f * u), CornerRadius(2.5f * u), style = stroke)
            val p = Path().apply {
                moveTo(4f * u, 16f * u); lineTo(9f * u, 11.5f * u); lineTo(13f * u, 15.5f * u)
                lineTo(15.5f * u, 13f * u); lineTo(20f * u, 17f * u)
            }
            drawPath(p, c, style = stroke)
            drawCircle(c, 1.3f * u, o(16f, 9.5f))
        }
        AuraIconKind.CHEVRON -> {
            val p = Path().apply { moveTo(7f * u, 10f * u); lineTo(12f * u, 15f * u); lineTo(17f * u, 10f * u) }
            drawPath(p, c, style = stroke)
        }
        AuraIconKind.SPARK -> {
            val p = Path().apply {
                moveTo(12f * u, 3f * u)
                quadraticBezierTo(12f * u, 12f * u, 21f * u, 12f * u)
                quadraticBezierTo(12f * u, 12f * u, 12f * u, 21f * u)
                quadraticBezierTo(12f * u, 12f * u, 3f * u, 12f * u)
                quadraticBezierTo(12f * u, 12f * u, 12f * u, 3f * u)
                close()
            }
            drawPath(p, c, style = Fill)
        }
    }
}
