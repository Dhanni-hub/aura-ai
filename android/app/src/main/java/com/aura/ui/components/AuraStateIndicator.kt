package com.aura.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.LocalAuraText
import com.aura.ui.theme.LocalAuraTime
import com.aura.ui.theme.strandsFor
import kotlin.math.sin

/** Short, professional status wording. Hosts can override per interaction via statusOverride. */
fun AuraUiState.defaultLabel(): String = when (this) {
    AuraUiState.DORMANT -> "Aura"
    AuraUiState.ACTIVATING -> "Getting ready"
    AuraUiState.LISTENING -> "Listening"
    AuraUiState.THINKING -> "Thinking…"
    AuraUiState.READING -> "Reading screen…"
    AuraUiState.UNDERSTANDING_FILE -> "Analyzing file…"
    AuraUiState.RESULT -> "Here's what I found"
    AuraUiState.CONFIRMING -> "Confirm to continue"
    AuraUiState.EXECUTING -> "Working on it…"
    AuraUiState.SUCCESS -> "Done"
    AuraUiState.ERROR -> "Needs attention"
    AuraUiState.OFFLINE -> "Offline"
    AuraUiState.SPEAKING -> "Speaking"
}

/**
 * Glyph + label. Announces changes politely to TalkBack. The glyph shape (not just colour)
 * differs for error / offline / success / confirm, so state is never conveyed by colour alone.
 */
@Composable
fun AuraStateIndicator(
    state: AuraUiState,
    statusOverride: String?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val strands = colors.strandsFor(state)
    val label = statusOverride ?: state.defaultLabel()
    Row(
        modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            contentDescription = label
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            AuraUiState.ERROR -> AuraIcon(AuraIconKind.ALERT, colors.sand, Modifier.size(18.dp))
            AuraUiState.OFFLINE -> AuraIcon(AuraIconKind.OFFLINE, colors.slate, Modifier.size(18.dp))
            AuraUiState.SUCCESS -> AuraIcon(AuraIconKind.CHECK, colors.mint, Modifier.size(18.dp))
            AuraUiState.CONFIRMING -> AuraIcon(AuraIconKind.SPARK, colors.gold, Modifier.size(16.dp))
            else -> AuraPulseDot(strands.b, pulsing = state == AuraUiState.LISTENING, Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = label,
            style = styles.status.copy(color = colors.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AuraPulseDot(color: Color, pulsing: Boolean, modifier: Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val time = LocalAuraTime.current
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val k = if (pulsing && !reduce) 1f + 0.35f * sin(time.value * 4f) else 1f
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.45f), Color.Transparent), c, size.width / 2f * k),
            radius = size.width / 2f * k,
            center = c,
        )
        drawCircle(color, 3.5f.dp.toPx(), c)
    }
}

/** Header badge shown when the network is down but Aura is still in another state. */
@Composable
fun AuraOfflineBadge(modifier: Modifier = Modifier) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Offline" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuraIcon(AuraIconKind.OFFLINE, colors.slate, Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        BasicText("Offline", style = styles.caption.copy(color = colors.slate))
    }
}
