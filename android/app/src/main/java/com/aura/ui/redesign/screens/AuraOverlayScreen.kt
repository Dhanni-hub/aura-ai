package com.aura.ui.redesign.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.model.AuraOverlayActions
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.overlay.AuraEdgeLight
import com.aura.ui.redesign.overlay.AuraOrb
import com.aura.ui.redesign.overlay.AuraOverlayDock
import com.aura.ui.redesign.overlay.AuraOverlayTopControls
import com.aura.ui.redesign.overlay.isAnimated
import com.aura.ui.redesign.overlay.micLevels
import com.aura.ui.redesign.overlay.rememberAuraClock
import com.aura.ui.redesign.overlay.waveMode
import com.aura.ui.redesign.theme.Aura

/**
 * NON-INTERACTIVE visual layer of the maximised overlay: atmosphere, edge light and the compact
 * Siri-style orb. Contains no controls and no text, so the host can put it in a FLAG_NOT_TOUCHABLE window and the
 * app underneath stays fully usable.
 *
 * Centre stays transparent; the dim/scrim follows the user's "Overlay transparency" setting and is
 * deliberately light (this is not a navy sheet). A feathered scrim at the bottom keeps the controls and text
 * readable over any wallpaper.
 */
@Composable
fun AuraOverlayVisualLayer(state: AuraState, modifier: Modifier = Modifier) {
    val c = Aura.colors
    val transparency = Aura.appearance.overlayTransparency.coerceIn(0f, 1f)
    val dim = 0.20f - 0.16f * transparency            // 0.20 → 0.04
    val bottomScrim = 0.70f - 0.30f * transparency    // 0.70 → 0.40
    val clock = rememberAuraClock(running = state.isAnimated())
    val levels = state.micLevels()
    val energy = levels?.lastOrNull() ?: when (state) {
        is AuraState.Speaking -> 0.35f
        is AuraState.Thinking, is AuraState.ReadingScreen, is AuraState.ProcessingFile, is AuraState.Executing -> 0.20f
        else -> 0f
    }

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(c.scrim.copy(alpha = dim))
            val topH = size.height * 0.18f
            drawRect(
                Brush.verticalGradient(listOf(c.scrim.copy(alpha = 0.28f), c.scrim.copy(alpha = 0f)), startY = 0f, endY = topH),
                size = Size(size.width, topH),
            )
            val y0 = size.height * 0.50f
            drawRect(
                Brush.verticalGradient(listOf(c.scrim.copy(alpha = 0f), c.scrim.copy(alpha = bottomScrim)), startY = y0, endY = size.height),
                topLeft = Offset(0f, y0), size = Size(size.width, size.height - y0),
            )
        }
        AuraEdgeLight(clock = clock, energy = energy)
        // The assistant's presence: one compact Siri-style orb (no waveform, no ring, no card).
        AuraOrb(
            mode = state.waveMode(),
            levels = levels,
            clock = clock,
            modifier = Modifier.align(BiasAlignment(0f, -0.28f)).size(200.dp),
            accent = when (state) {
                is AuraState.Error -> c.error
                is AuraState.Offline -> c.textMuted
                is AuraState.CompanionActive -> if (state.paused) c.warning else null
                else -> null
            },
        )
    }
}

/**
 * Single-window fallback / preview host: visual layer + top icons + bottom dock in ONE composition.
 * Because it is one window, the whole screen is touchable. For real use prefer AuraOverlayWindows (separate
 * touch-through visual window and compact interactive windows). Callback contract is unchanged:
 * AuraState + AuraOverlayActions.
 */
@Composable
fun AuraOverlayScreen(
    state: AuraState,
    actions: AuraOverlayActions,
    modifier: Modifier = Modifier,
    onInputActive: (Boolean) -> Unit = {},
) {
    Box(modifier.fillMaxSize()) {
        AuraOverlayVisualLayer(state)
        AuraOverlayTopControls(actions, Modifier.align(Alignment.TopEnd).statusBarsPadding())
        AuraOverlayDock(state, actions, Modifier.align(Alignment.BottomCenter).imePadding(), onInputActive)
    }
}
