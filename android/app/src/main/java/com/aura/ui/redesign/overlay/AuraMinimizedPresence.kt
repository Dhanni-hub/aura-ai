package com.aura.ui.redesign.overlay

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.AuraGlass
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraIcon
import com.aura.ui.redesign.components.AuraText
import com.aura.ui.redesign.components.auraClickable
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.theme.Aura
import kotlinx.coroutines.delay

enum class AuraDockSide { Start, End }

/**
 * Minimized Aura: just the Siri-style orb, docked at a screen edge. No capsule, no wordmark, no waveform.
 *
 *  • Tap the orb → expand.            • Long-press → a "Dismiss" chip appears for 3.5 s.
 *  • TalkBack: the orb exposes Expand as its click action and "Dismiss Aura" as a custom action.
 *  • The 76dp window is the touch target (orb body ~47dp + glow), above the 48dp guideline.
 * Dragging is done by the host window with raw screen coordinates, so this composable stays purely visual.
 * Animation: ~20 fps, only while Aura is active; otherwise it draws once and stops.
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
    val clock = rememberAuraClock(running = state.isAnimated(), minFrameMillis = 50)
    var showClose by remember { mutableStateOf(false) }
    LaunchedEffect(showClose) {
        if (showClose) {
            delay(3500)
            showClose = false
        }
    }
    val accent: Color? = when (state) {
        is AuraState.Error -> c.error
        is AuraState.Offline -> c.textMuted
        is AuraState.CompanionActive -> if (state.paused) c.warning else null
        else -> null
    }
    val description = "Aura, ${state.statusLabel()}. Double tap to expand."

    @Composable
    fun orb() {
        AuraOrbBox(
            state = state, clock = clock, accent = accent, description = description,
            onExpand = onExpand, onLongPress = { showClose = true }, onDismiss = onDismiss,
        )
    }

    @Composable
    fun closeChip() {
        AuraGlass(
            shape = RoundedCornerShape(24.dp),
            floating = true,
            inner = Modifier.auraClickable(role = Role.Button) { showClose = false; onDismiss() },
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AuraIcon(AuraGlyph.Close, tint = c.textPrimary, iconSize = 16.dp, strokeWidth = 1.9f)
                AuraText("Dismiss", style = Aura.type.label)
            }
        }
    }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (dockSide == AuraDockSide.End) {
            if (showClose) closeChip()
            orb()
        } else {
            orb()
            if (showClose) closeChip()
        }
    }
}

@Composable
private fun AuraOrbBox(
    state: AuraState,
    clock: androidx.compose.runtime.State<Float>,
    accent: Color?,
    description: String,
    onExpand: () -> Unit,
    onLongPress: () -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.foundation.layout.Box(
        Modifier
            .size(76.dp)
            .pointerInput(Unit) { detectTapGestures(onTap = { onExpand() }, onLongPress = { onLongPress() }) }
            .semantics {
                contentDescription = description
                role = Role.Button
                onClick(label = "Expand Aura") { onExpand(); true }
                customActions = listOf(CustomAccessibilityAction("Dismiss Aura") { onDismiss(); true })
            },
    ) {
        AuraOrb(
            mode = state.waveMode(),
            levels = state.micLevels(),
            clock = clock,
            modifier = Modifier.fillMaxSize(),
            accent = accent,
        )
    }
}
