package com.aura.ui.redesign.components // TODO: change to your project's package

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraDims

// ───────────────────────── Slider ─────────────────────────

/** value is 0f..1f. Drag, tap and accessibility "set progress" are all supported. */
@Composable
fun AuraSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    startLabel: String? = null,
    endLabel: String? = null,
) {
    val c = Aura.colors
    val latest by rememberUpdatedState(onValueChange)
    var widthPx by remember { mutableStateOf(0) }
    fun update(x: Float) { if (enabled && widthPx > 0) latest((x / widthPx).coerceIn(0f, 1f)) }
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .onSizeChanged { widthPx = it.width }
                .pointerInput(enabled) { detectTapGestures { update(it.x) } }
                .pointerInput(enabled) {
                    detectHorizontalDragGestures(onDragStart = { update(it.x) }) { change, _ ->
                        update(change.position.x)
                        change.consume()
                    }
                }
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                    setProgress { v -> if (enabled) latest(v.coerceIn(0f, 1f)); enabled }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = 11.dp.toPx()
                val y = size.height / 2f
                val x0 = r
                val x1 = size.width - r
                val x = x0 + (x1 - x0) * value.coerceIn(0f, 1f)
                drawLine(c.controlOff, Offset(x0, y), Offset(x1, y), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(c.cyan, c.blue), startX = x0, endX = x1), Offset(x0, y), Offset(x, y), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(Color.White, r, Offset(x, y))
                drawCircle(c.cyan, r, Offset(x, y), style = Stroke(2.dp.toPx()))
            }
        }
        if (startLabel != null || endLabel != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                AuraText(startLabel ?: "", style = Aura.type.caption, color = c.textMuted)
                AuraText(endLabel ?: "", style = Aura.type.caption, color = c.textMuted)
            }
        }
    }
}

// ───────────────────────── Text field ─────────────────────────

@Composable
fun AuraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
) {
    val c = Aura.colors
    GlassSurface(modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f), shape = RoundedCornerShape(AuraDims.radiusM)) {
        Box(Modifier.fillMaxWidth().background(c.inputFill).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) AuraText(placeholder, style = Aura.type.body, color = c.textMuted)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = singleLine,
                textStyle = Aura.type.body.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.cyan),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            )
        }
    }
}

// ───────────────────────── Rows ─────────────────────────

@Composable
fun AuraRadioRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    val c = Aura.colors
    GlassSurface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusM),
        selected = selected,
        inner = Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp).alpha(if (enabled) 1f else 0.6f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                if (description != null) AuraText(description, style = Aura.type.caption, color = c.textSecondary)
            }
            AuraRadio(selected)
        }
    }
}

/** "Label ······ value ›" row for pickers and read-only values. */
@Composable
fun AuraValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val c = Aura.colors
    GlassSurface(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f),
        shape = RoundedCornerShape(AuraDims.radiusM),
        inner = if (onClick != null && enabled) Modifier.auraClickable(role = Role.Button, onClick = onClick) else Modifier,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AuraText(title, style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
            AuraText(value, style = Aura.type.caption, color = c.accentText, align = TextAlign.End)
            if (onClick != null) AuraIcon(AuraGlyph.Chevron, tint = c.textMuted, iconSize = 18.dp)
        }
    }
}

// ───────────────────────── Dialog & menu (no Material) ─────────────────────────

@Composable
fun AuraChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Aura.colors
    val shape = RoundedCornerShape(AuraDims.radiusL)
    Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth().background(c.surface, shape)) {
            GlassSurface(Modifier.fillMaxWidth(), shape = shape, strong = true) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuraText(title, style = Aura.type.heading)
                    options.forEachIndexed { i, option ->
                        AuraRadioRow(option, i == selectedIndex, onSelect = { onSelect(i); onDismiss() })
                    }
                    AuraTextButton("Cancel", onDismiss, Modifier.align(Alignment.End))
                }
            }
        }
    }
}

@Composable
fun AuraOverflowMenu(actions: List<AuraMenuAction>, modifier: Modifier = Modifier, description: String = "More options") {
    val c = Aura.colors
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        AuraIconButton(AuraGlyph.More, description, { open = true })
        if (open) {
            val shape = RoundedCornerShape(AuraDims.radiusM)
            Popup(alignment = Alignment.TopEnd, onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                Box(Modifier.widthIn(min = 180.dp).background(c.surface, shape).border(1.dp, c.glassBorder, shape)) {
                    Column {
                        actions.forEach { a ->
                            AuraText(
                                a.label,
                                style = Aura.type.body,
                                color = if (a.destructive) c.error else c.textPrimary,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .auraClickable(role = Role.Button) { open = false; a.onClick() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

class AuraMenuAction(val label: String, val destructive: Boolean = false, val onClick: () -> Unit)

// ───────────────────────── Messages ─────────────────────────

/** Empty / loading / error placeholder with an optional single action. */
@Composable
fun AuraStateMessage(
    glyph: AuraGlyph,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    kind: StatusKind = StatusKind.Neutral,
) {
    val c = Aura.colors
    GlassSurface(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AuraIcon(glyph, tint = if (kind == StatusKind.Neutral) c.accentText else kind.color(), iconSize = 32.dp)
            AuraText(title, style = Aura.type.heading, align = TextAlign.Center)
            if (body != null) AuraText(body, style = Aura.type.body, color = c.textSecondary, align = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                AuraButton(actionLabel, onAction, style = AuraButtonStyle.Secondary)
            }
        }
    }
}

enum class AuraResponseKind { Info, Confirmation, Success, Warning, Error }

/** Theme-aware treatment for Aura's short responses. The text always comes from the pipeline. */
@Composable
fun AuraResponseCard(kind: AuraResponseKind, text: String, modifier: Modifier = Modifier) {
    val c = Aura.colors
    val (glyph, label, col) = when (kind) {
        AuraResponseKind.Info -> Triple(AuraGlyph.Info, "Info", c.info)
        AuraResponseKind.Confirmation -> Triple(AuraGlyph.Help, "Confirm", c.accentText)
        AuraResponseKind.Success -> Triple(AuraGlyph.Check, "Done", c.success)
        AuraResponseKind.Warning -> Triple(AuraGlyph.Lock, "Needs attention", c.warning)
        AuraResponseKind.Error -> Triple(AuraGlyph.Alert, "Error", c.error)
    }
    val shape = RoundedCornerShape(AuraDims.radiusM)
    Row(
        modifier.fillMaxWidth().clip(shape).background(col.copy(alpha = 0.12f)).border(1.dp, col.copy(alpha = 0.5f), shape).padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AuraIcon(glyph, tint = col, iconSize = 22.dp)
        Column(Modifier.weight(1f)) {
            AuraText(label, style = Aura.type.caption, color = col)
            AuraText(text, style = Aura.type.body)
        }
    }
}

// ───────────────────────── Overlay controls & diagram ─────────────────────────

@Composable
fun AuraLabeledRoundButton(
    glyph: AuraGlyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Aura.colors.textPrimary,
) {
    val c = Aura.colors
    Column(
        modifier.widthIn(min = 64.dp).heightIn(min = AuraDims.touchTarget).auraClickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(c.glassStrong).border(1.dp, c.glassBorder, CircleShape), contentAlignment = Alignment.Center) {
            AuraIcon(glyph, tint = tint, iconSize = 22.dp)
        }
        AuraText(label, style = Aura.type.caption, color = c.textPrimary, align = TextAlign.Center)
    }
}

/** Static illustration: Aura appearing over another app. Used on the overlay-permission page. */
@Composable
fun AuraOverlayDiagram(modifier: Modifier = Modifier) {
    val c = Aura.colors
    Canvas(modifier.size(width = 150.dp, height = 210.dp)) {
        val w = size.width
        val h = size.height
        val round = CornerRadius(22.dp.toPx())
        val pad = 14.dp.toPx()
        drawRoundRect(c.surface, cornerRadius = round)
        // the "other app"
        drawRoundRect(c.surfaceHigh, Offset(pad, pad * 1.6f), Size(w * 0.55f, 10.dp.toPx()), CornerRadius(5.dp.toPx()))
        for (i in 0 until 3) {
            drawRoundRect(c.surfaceHigh, Offset(pad, pad * 1.6f + 24.dp.toPx() + i * 46.dp.toPx()), Size(w - 2 * pad, 36.dp.toPx()), CornerRadius(10.dp.toPx()))
        }
        // Aura layer: tinted edges + glass panel with a tiny waveform
        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent, c.violet.copy(alpha = 0.25f), c.cyan.copy(alpha = 0.35f))), cornerRadius = round)
        val panelTop = h - 58.dp.toPx()
        drawRoundRect(c.glassStrong, Offset(pad, panelTop), Size(w - 2 * pad, 38.dp.toPx()), CornerRadius(19.dp.toPx()))
        drawRoundRect(c.spectrumBrush, Offset(pad, panelTop), Size(w - 2 * pad, 38.dp.toPx()), CornerRadius(19.dp.toPx()), style = Stroke(1.5.dp.toPx()))
        val heights = floatArrayOf(4f, 8f, 13f, 18f, 13f, 8f, 4f)
        for (i in heights.indices) {
            val x = w / 2f + (i - 3) * 8.dp.toPx()
            val half = heights[i].dp.toPx() / 1.6f
            drawLine(c.cyan, Offset(x, panelTop + 19.dp.toPx() - half), Offset(x, panelTop + 19.dp.toPx() + half), 2.5.dp.toPx(), StrokeCap.Round)
        }
        drawRoundRect(c.spectrumBrush, cornerRadius = round, style = Stroke(2.dp.toPx()))
    }
}
