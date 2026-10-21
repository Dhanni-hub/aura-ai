package com.aura.ui.screens // TODO: change to your project's package

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.components.AuraButton
import com.aura.ui.components.AuraButtonStyle
import com.aura.ui.components.AuraGlowEdge
import com.aura.ui.components.AuraGlyph
import com.aura.ui.components.AuraIcon
import com.aura.ui.components.AuraIconButton
import com.aura.ui.components.AuraLabeledRoundButton
import com.aura.ui.components.AuraLogo
import com.aura.ui.components.AuraResponseCard
import com.aura.ui.components.AuraResponseKind
import com.aura.ui.components.AuraText
import com.aura.ui.components.AuraTextButton
import com.aura.ui.components.AuraWaveform
import com.aura.ui.components.AuraWordmark
import com.aura.ui.components.GlassSurface
import com.aura.ui.components.StatusKind
import com.aura.ui.components.StatusPill
import com.aura.ui.components.WaveStyle
import com.aura.ui.components.auraClickable
import com.aura.ui.components.rememberAuraPhase
import com.aura.ui.model.AuraOverlayActions
import com.aura.ui.model.AuraState
import com.aura.ui.theme.Aura
import kotlin.math.PI
import kotlin.math.sin

/**
 * The summoned Aura. Not a card: scrim + edge light + a glowing core, with the host app still visible
 * through the centre. Host it in your existing overlay window; this composable owns no audio/runtime.
 *
 * Window requirements (in your existing overlay host, not here):
 *  • FLAG_NOT_FOCUSABLE must be cleared while the text field needs the keyboard, and
 *    softInputMode = SOFT_INPUT_ADJUST_RESIZE so imePadding() receives the keyboard inset.
 */
@Composable
fun AuraOverlayScreen(
    state: AuraState,
    actions: AuraOverlayActions,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    val scrimAlpha = 0.80f - 0.52f * Aura.appearance.overlayTransparency.coerceIn(0f, 1f) // 0.80 → 0.28
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        c.scrim.copy(alpha = scrimAlpha * 0.85f),
                        c.scrim.copy(alpha = scrimAlpha * 0.45f), // fades toward the centre so the host app stays recognisable
                        c.scrim.copy(alpha = scrimAlpha),
                    )
                )
            ),
    ) {
        AuraGlowEdge(active = state.isAlive())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            OverlayTopBar(actions)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val core = minOf(maxWidth, maxHeight * 0.5f).times(0.6f).coerceIn(104.dp, 190.dp)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AuraCore(state, core)
                    AuraText(
                        state.headline(),
                        style = Aura.type.display,
                        align = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    state.subtitle()?.let {
                        AuraText(it, style = Aura.type.body, color = c.textSecondary, align = TextAlign.Center)
                    }
                    StatePanel(state, actions)
                    OverlayControls(state, actions)
                }
            }
            AuraInputBar(state, actions)
        }
    }
}

// ───────────────────────── State → presentation (chrome copy only) ─────────────────────────
// Response text itself always comes from the state. Move these strings to strings.xml when localising.

private fun AuraState.isAlive(): Boolean = this !is AuraState.Success && this !is AuraState.Error && this !is AuraState.Offline

private fun AuraState.isCapturingAudio(): Boolean =
    this is AuraState.Listening || (this is AuraState.CompanionActive && !paused)

private fun AuraState.headline(): String = when (this) {
    is AuraState.Activating -> "Getting ready…"
    is AuraState.Listening -> "Listening…"
    is AuraState.Thinking -> "Thinking…"
    is AuraState.ReadingScreen -> "Reading screen…"
    is AuraState.ProcessingFile -> "Processing file…"
    is AuraState.Confirming -> "Confirm"
    is AuraState.Executing -> "Working on it…"
    is AuraState.Speaking -> "Speaking…"
    is AuraState.Success -> "Done"
    is AuraState.Error -> "Something went wrong"
    is AuraState.Offline -> "Offline"
    is AuraState.CompanionActive -> if (paused) "Companion paused" else "Companion Mode"
}

private fun AuraState.subtitle(): String? = when (this) {
    is AuraState.Listening -> if (partialTranscript.isBlank()) "Speak or type your message" else null
    is AuraState.ReadingScreen -> targetApp?.let { "Looking at $it" }
    is AuraState.ProcessingFile -> fileName
    is AuraState.Executing -> step
    else -> null
}

private fun AuraState.panelText(): String? = when (this) {
    is AuraState.Listening -> partialTranscript.ifBlank { null }
    is AuraState.CompanionActive -> partialTranscript.ifBlank { null }
    is AuraState.Speaking -> text.ifBlank { null }
    is AuraState.Confirming -> prompt
    is AuraState.Success -> message.ifBlank { null }
    is AuraState.Error -> message
    is AuraState.Offline -> message?.ifBlank { null }
    else -> null
}

private fun AuraState.cancelLabel(): String? = when (this) {
    is AuraState.Listening, is AuraState.Thinking, is AuraState.ReadingScreen,
    is AuraState.ProcessingFile, is AuraState.Executing -> "Cancel"
    is AuraState.Speaking -> "Stop"
    else -> null
}

// ───────────────────────── Top bar ─────────────────────────

@Composable
private fun OverlayTopBar(actions: AuraOverlayActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassSurface(shape = RoundedCornerShape(24.dp), strong = true) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AuraLogo(size = 22.dp, glow = false)
                AuraWordmark(text = "AURA", small = true)
            }
        }
        Spacer(Modifier.weight(1f))
        AuraIconButton(AuraGlyph.Gear, "Open Aura settings", actions.onOpenSettings)
    }
}

// ───────────────────────── Cancel / Minimize / End ─────────────────────────

@Composable
private fun OverlayControls(state: AuraState, actions: AuraOverlayActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
        state.cancelLabel()?.let { AuraLabeledRoundButton(AuraGlyph.Close, it, actions.onCancel) }
        AuraLabeledRoundButton(AuraGlyph.Minimize, "Minimize", actions.onMinimize)
        AuraLabeledRoundButton(AuraGlyph.Stop, "End", actions.onDismiss, tint = Aura.colors.error)
    }
}

// ───────────────────────── Core (ring + logo) ─────────────────────────

@Composable
private fun AuraCore(state: AuraState, size: Dp) {
    val c = Aura.colors
    val spin = state is AuraState.Thinking || state is AuraState.ReadingScreen ||
        state is AuraState.ProcessingFile || state is AuraState.Executing || state is AuraState.Activating
    val phase = rememberAuraPhase(3000, running = state.isAlive() && !(state is AuraState.CompanionActive && state.paused))
    val accent: Color? = when (state) {
        is AuraState.Success -> c.success
        is AuraState.Error -> c.error
        is AuraState.Offline -> c.textMuted
        else -> null
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p = phase.value
            val r = this.size.minDimension / 2f
            val pulse = 1f + 0.03f * sin(p * 2f * PI.toFloat())
            val halo = (accent ?: c.cyan)
            drawCircle(
                Brush.radialGradient(
                    listOf(halo.copy(alpha = 0.32f * c.glowStrength), (accent ?: c.violet).copy(alpha = 0.14f * c.glowStrength), Color.Transparent),
                    center = center, radius = r,
                ),
                radius = r, center = center,
            )
            drawCircle(c.glassStrong, radius = r * 0.78f * pulse, center = center)
            val ring: Brush = if (accent != null) SolidColor(accent) else Brush.sweepGradient(listOf(c.cyan, c.blue, c.violet, c.magenta, c.cyan), center = center)
            rotate(if (spin) p * 360f else -90f, center) {
                drawCircle(ring, radius = r * 0.78f * pulse, center = center, style = Stroke(3.dp.toPx()))
            }
        }
        when (state) {
            is AuraState.Success -> AuraIcon(AuraGlyph.Check, tint = c.success, iconSize = size * 0.36f, strokeWidth = 2.2f)
            is AuraState.Error -> AuraIcon(AuraGlyph.Alert, tint = c.error, iconSize = size * 0.36f, strokeWidth = 2f)
            is AuraState.Offline -> AuraIcon(AuraGlyph.Wave, tint = c.textMuted, iconSize = size * 0.36f, strokeWidth = 2f)
            else -> AuraLogo(size = size * 0.46f)
        }
    }
}

// ───────────────────────── Transcript / state panel ─────────────────────────

@Composable
private fun StatePanel(state: AuraState, actions: AuraOverlayActions) {
    val c = Aura.colors
    val text = state.panelText()
    val wave: WaveStyle? = when (state) {
        is AuraState.Listening -> WaveStyle.Live
        is AuraState.CompanionActive -> if (state.paused) WaveStyle.Flat else WaveStyle.Live
        is AuraState.Speaking, is AuraState.Thinking, is AuraState.ReadingScreen,
        is AuraState.ProcessingFile, is AuraState.Executing -> WaveStyle.Ambient
        else -> null
    }
    val levels = (state as? AuraState.Listening)?.levels ?: (state as? AuraState.CompanionActive)?.levels
    val hasActions = state is AuraState.Confirming || state is AuraState.CompanionActive || (state is AuraState.Error && state.retryable)
    if (text == null && wave == null && !hasActions) return

    GlassSurface(Modifier.fillMaxWidth().widthIn(max = 480.dp), strong = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state is AuraState.CompanionActive) {
                StatusPill(if (state.paused) "Paused" else "Active", if (state.paused) StatusKind.Warning else StatusKind.Positive)
            }
            if (text != null) {
                when (state) {
                    is AuraState.Success -> AuraResponseCard(AuraResponseKind.Success, text)
                    is AuraState.Error -> AuraResponseCard(AuraResponseKind.Error, text)
                    is AuraState.Offline -> AuraResponseCard(AuraResponseKind.Warning, text)
                    is AuraState.Confirming -> AuraResponseCard(AuraResponseKind.Confirmation, text)
                    else -> AuraText(text, style = Aura.type.body)
                }
            } else if (state.isCapturingAudio()) {
                // Hint, not a transcript – styled muted so it can't be mistaken for recognised speech.
                AuraText("How can I help you today?", style = Aura.type.body, color = c.textMuted)
            }
            if (wave != null) AuraWaveform(style = wave, levels = levels)
            when (state) {
                is AuraState.Confirming -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuraButton(state.declineLabel, actions.onDecline, Modifier.weight(1f), AuraButtonStyle.Secondary)
                    AuraButton(state.confirmLabel, actions.onConfirm, Modifier.weight(1f))
                }
                is AuraState.Error -> if (state.retryable) AuraButton("Try again", actions.onRetry, Modifier.fillMaxWidth())
                is AuraState.CompanionActive -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuraButton(
                        if (state.paused) "Resume" else "Pause",
                        if (state.paused) actions.onResumeCompanion else actions.onPauseCompanion,
                        Modifier.weight(1f), AuraButtonStyle.Secondary,
                    )
                    AuraButton("End", actions.onEndCompanion, Modifier.weight(1f), AuraButtonStyle.Danger)
                }
                else -> Unit
            }
        }
    }
}

// ───────────────────────── Input bar ─────────────────────────

@Composable
private fun AuraInputBar(state: AuraState, actions: AuraOverlayActions) {
    val c = Aura.colors
    var text by remember { mutableStateOf("") }
    val canSend = text.isNotBlank()
    fun send() {
        val t = text.trim()
        if (t.isNotEmpty()) { actions.onSendText(t); text = "" }
    }
    val micOn = state.isCapturingAudio()
    GlassSurface(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(30.dp),
        strong = true,
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(AuraGlyph.Plus, "Attach a file", actions.onAttach, tint = c.accentText)
            Box(Modifier.weight(1f).heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) AuraText("Type a message…", style = Aura.type.body, color = c.textMuted)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = Aura.type.body.copy(color = c.textPrimary),
                    cursorBrush = SolidColor(c.cyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Message" },
                )
            }
            AuraIconButton(
                AuraGlyph.Mic,
                if (micOn) "Stop listening" else "Speak",
                actions.onMicClick,
                tint = if (micOn) c.cyan else c.textSecondary,
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (canSend) c.accentBrush else SolidColor(c.inputFill))
                    .auraClickable(enabled = canSend, role = Role.Button, onClick = { send() })
                    .semantics { contentDescription = "Send message" },
                contentAlignment = Alignment.Center,
            ) { AuraIcon(AuraGlyph.Send, tint = if (canSend) c.onAccent else c.textMuted, iconSize = 20.dp) }
        }
    }
}
