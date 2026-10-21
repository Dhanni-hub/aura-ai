package com.aura.ui.redesign.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraIcon
import com.aura.ui.redesign.components.auraClickable
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.theme.Aura

enum class AuraDockSide { Start, End }

/**
 * Compact, edge-docked presence: a small animated light trace and a dismiss ✕. No wordmark, no logo badge,
 * no card, no controls beyond expand (tap the trace) and dismiss.
 *
 * Window drag is handled by the host window (raw screen coordinates – see AuraOverlayWindows), so this
 * composable stays purely visual. Its animation costs almost nothing: ~15 fps and only while Aura is
 * actually active; otherwise it draws once and stops.
 */
@Composable
fun AuraMinimizedPresence(
    state: AuraState,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dockSide: AuraDockSide = AuraDockSide.End,
) {
    val c = Aura.colors
    val clock = rememberAuraClock(running = state.isAnimated(), minFrameMillis = 66)
    val outer = 24.dp
    val shape = if (dockSide == AuraDockSide.End)
        RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = 0.dp, bottomEnd = 0.dp)
    else
        RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = outer, bottomEnd = outer)

    val dot: Color? = when (state) {
        is AuraState.CompanionActive -> if (state.paused) c.warning else c.success
        is AuraState.Error -> c.error
        is AuraState.Confirming -> c.warning
        else -> null
    }

    @Composable
    fun trace(modifier: Modifier) {
        Box(
            modifier
                .height(48.dp)
                .width(56.dp)
                .auraClickable(role = Role.Button, onClick = onExpand)
                .semantics { contentDescription = "Aura, ${state.statusLabel()}. Expand" },
            contentAlignment = Alignment.Center,
        ) {
            AuraFluidWaveform(
                mode = state.waveMode(),
                levels = state.micLevels(),
                clock = clock,
                modifier = Modifier.width(34.dp),
                compact = true,
            )
            if (dot != null) Box(Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 8.dp).size(7.dp).clip(CircleShape).background(dot))
        }
    }

    @Composable
    fun close(modifier: Modifier) {
        Box(
            modifier
                .height(48.dp)
                .width(48.dp)
                .auraClickable(role = Role.Button, onClick = onDismiss)
                .semantics { contentDescription = "Dismiss Aura" },
            contentAlignment = Alignment.Center,
        ) { AuraIcon(AuraGlyph.Close, tint = c.textSecondary, iconSize = 14.dp, strokeWidth = 1.8f) }
    }

    // A soft glow spills 16dp toward the screen interior (the window includes that padding). No border or outline.
    val spill = 16.dp
    val atEnd = dockSide == AuraDockSide.End
    Box(
        modifier.drawBehind {
            val g = spill.toPx()
            val a = 0.22f * c.glowStrength
            if (atEnd) {
                drawRect(
                    Brush.horizontalGradient(listOf(c.cyan.copy(alpha = 0f), c.cyan.copy(alpha = a)), startX = 0f, endX = g),
                    size = Size(g, size.height),
                )
            } else {
                drawRect(
                    Brush.horizontalGradient(listOf(c.violet.copy(alpha = a), c.violet.copy(alpha = 0f)), startX = size.width - g, endX = size.width),
                    topLeft = Offset(size.width - g, 0f), size = Size(g, size.height),
                )
            }
        },
    ) {
        Row(
            Modifier
                .padding(start = if (atEnd) spill else 0.dp, end = if (atEnd) 0.dp else spill)
                .height(48.dp)
                .clip(shape)
                .background(c.glassStrong.copy(alpha = 0.84f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (atEnd) { close(Modifier); trace(Modifier) } else { trace(Modifier); close(Modifier) }
        }
    }
}
