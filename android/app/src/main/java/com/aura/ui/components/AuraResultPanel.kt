package com.aura.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.ui.state.AuraConfirmation
import com.aura.ui.state.AuraFileInfo
import com.aura.ui.state.AuraFileKind
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraResult
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.LocalAuraText
import com.aura.ui.theme.rememberAuraTime

/** Primary = filled spectrum gradient. Ghost = faint wash. Both have a 48dp minimum height. */
@Composable
fun AuraActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val shape = RoundedCornerShape(24.dp)
    val bg = if (primary) {
        Modifier.background(Brush.horizontalGradient(listOf(colors.primaryFrom, colors.primaryTo)), shape)
    } else {
        Modifier.background(colors.wash, shape)
    }
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = styles.button.copy(color = if (primary) colors.onPrimary else colors.ink),
            maxLines = 1,
        )
    }
}

/** Summary, key points, expandable details and follow-ups. Caller wraps in a scroll container. */
@Composable
fun AuraResultPanel(
    result: AuraResult,
    onFollowUp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val reduce = LocalAuraReduceMotion.current
    var expanded by remember(result) { mutableStateOf(false) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        result.title?.let {
            BasicText(it, style = styles.body.copy(color = colors.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
        }
        BasicText(result.summary, style = styles.body.copy(color = colors.ink))

        if (result.keyPoints.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                result.keyPoints.forEach { point ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .padding(top = 8.dp, end = 12.dp)
                                .size(5.dp)
                                .rotate(45f)
                                .background(colors.gold),
                        )
                        BasicText(point, style = styles.body.copy(color = colors.inkDim))
                    }
                }
            }
        }

        result.details?.let { details ->
            val toggleLabel = if (expanded) "Hide details" else "Show details"
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { contentDescription = toggleLabel },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText("Details", style = styles.button.copy(color = colors.rose))
                Spacer(Modifier.width(6.dp))
                AuraIcon(AuraIconKind.CHEVRON, colors.rose, Modifier.size(18.dp).rotate(if (expanded) 180f else 0f))
            }
            if (reduce) {
                if (expanded) BasicText(details, style = styles.body.copy(color = colors.inkDim))
            } else {
                AnimatedVisibility(visible = expanded) {
                    BasicText(details, style = styles.body.copy(color = colors.inkDim))
                }
            }
        }

        if (result.followUps.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                result.followUps.forEach { q -> AuraFollowUpChip(q) { onFollowUp(q) } }
            }
        }
    }
}

@Composable
private fun AuraFollowUpChip(text: String, onClick: () -> Unit) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    // 48dp hit area, ~38dp visual chip
    Box(
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text,
            modifier = Modifier
                .background(colors.wash, RoundedCornerShape(19.dp))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            style = styles.caption.copy(color = colors.ink),
            maxLines = 1,
        )
    }
}

/** CONFIRMING: calm, stable, two clear choices. */
@Composable
fun AuraConfirmPanel(
    confirmation: AuraConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(confirmation.title, style = styles.body.copy(color = colors.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
        confirmation.description?.let { BasicText(it, style = styles.caption.copy(color = colors.inkDim)) }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AuraActionButton(confirmation.cancelLabel, onCancel, Modifier.weight(1f))
            AuraActionButton(confirmation.confirmLabel, onConfirm, Modifier.weight(1f), primary = true)
        }
    }
}

/** SUCCESS / ERROR / OFFLINE message with an optional single action. */
@Composable
fun AuraNoticePanel(
    notice: AuraNotice,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(notice.message, style = styles.body.copy(color = colors.ink))
        notice.hint?.let { BasicText(it, style = styles.caption.copy(color = colors.inkDim)) }
        notice.actionLabel?.let { AuraTextButton(it, onAction, Modifier.padding(start = 0.dp)) }
    }
}

/** UNDERSTANDING_FILE: identity (name, type, size) plus a thin analysis track. */
@Composable
fun AuraFileChip(file: AuraFileInfo, progress: Float?, modifier: Modifier = Modifier) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val reduce = LocalAuraReduceMotion.current
    val time by rememberAuraTime(running = progress == null && !reduce)
    val meta = listOfNotNull(file.typeLabel, file.sizeLabel).joinToString(", ")

    Column(
        modifier.fillMaxWidth().semantics { contentDescription = "File ${file.name}, $meta" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).background(colors.wash, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AuraIcon(
                    if (file.kind == AuraFileKind.IMAGE) AuraIconKind.IMAGE else AuraIconKind.FILE,
                    colors.gold,
                    Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BasicText(file.name, style = styles.body.copy(color = colors.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(meta, style = styles.caption.copy(color = colors.inkDim), maxLines = 1)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val w = size.width
            val cy = size.height / 2f
            val sw = size.height
            drawLine(colors.orchid.copy(alpha = 0.25f), Offset(0f, cy), Offset(w, cy), sw, StrokeCap.Round)
            if (progress != null) {
                val end = w * progress.coerceIn(0f, 1f)
                if (end > 1f) {
                    drawLine(
                        Brush.horizontalGradient(listOf(colors.gold, colors.rose, colors.orchid), startX = 0f, endX = w),
                        Offset(0f, cy), Offset(end, cy), sw, StrokeCap.Round,
                    )
                }
            } else {
                val seg = w * 0.32f
                val head = if (reduce) w * 0.5f else (-seg + (w + seg) * ((time * 0.6f) % 1f)) + seg
                val a = (head - seg).coerceAtLeast(0f)
                val b = head.coerceAtMost(w)
                if (b - a > 1f) {
                    drawLine(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, colors.gold, colors.rose),
                            startX = head - seg, endX = head,
                        ),
                        Offset(a, cy), Offset(b, cy), sw, StrokeCap.Round,
                    )
                }
            }
        }
    }
}
