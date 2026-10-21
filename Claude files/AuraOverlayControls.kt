package com.aura.ui.overlay // TODO: change to your project's package

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.components.AuraGlyph
import com.aura.ui.components.AuraIcon
import com.aura.ui.components.AuraText
import com.aura.ui.components.auraClickable
import com.aura.ui.model.AuraOverlayActions
import com.aura.ui.model.AuraState
import com.aura.ui.theme.Aura

// ───────────────────────── copy (chrome only – response text always comes from the state) ─────────────────────────

internal fun AuraState.statusLabel(): String = when (this) {
    is AuraState.Activating -> "Starting"
    is AuraState.Listening -> "Listening"
    is AuraState.Thinking -> "Thinking"
    is AuraState.ReadingScreen -> if (targetApp != null) "Reading $targetApp" else "Reading screen"
    is AuraState.ProcessingFile -> if (fileName != null) "Processing $fileName" else "Processing file"
    is AuraState.Confirming -> "Confirm"
    is AuraState.Executing -> if (step != null) "Working: $step" else "Working on it"
    is AuraState.Speaking -> "Speaking"
    is AuraState.Success -> "Done"
    is AuraState.Error -> "Something went wrong"
    is AuraState.Offline -> "Offline"
    // Only emitted by the host when the runtime confirms Companion Mode is running – so "active" is truthful.
    is AuraState.CompanionActive -> if (paused) "Companion paused" else "Companion active"
}

internal fun AuraState.messageText(): String? = when (this) {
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

@Composable
private fun AuraState.dotColor(): Color {
    val c = Aura.colors
    return when (this) {
        is AuraState.CompanionActive -> if (paused) c.warning else c.success
        is AuraState.Listening, is AuraState.Activating -> c.cyan
        is AuraState.Speaking -> c.blue
        is AuraState.Confirming -> c.warning
        is AuraState.Success -> c.success
        is AuraState.Error -> c.error
        is AuraState.Offline -> c.textMuted
        else -> c.violet
    }
}

/** Legible on any wallpaper without a card: a soft halo in the theme's scrim colour. */
@Composable
private fun TextStyle.halo(): TextStyle =
    copy(shadow = Shadow(color = Aura.colors.scrim.copy(alpha = 0.65f), offset = Offset(0f, 1f), blurRadius = 6f))

// ───────────────────────── small controls ─────────────────────────

/** Compact visible glyph, generous touch area (default 48dp). */
@Composable
fun AuraCompactIconButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Aura.colors.textPrimary,
    visibleSize: Dp = 34.dp,
    touchSize: Dp = 48.dp,
    glyph: AuraGlyph? = null,
    custom: (@Composable () -> Unit)? = null,
) {
    val c = Aura.colors
    Box(
        modifier
            .size(touchSize)
            .auraClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(visibleSize).clip(CircleShape).background(c.glassStrong.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            if (glyph != null) AuraIcon(glyph, tint = tint, iconSize = 17.dp, strokeWidth = 1.8f)
            custom?.invoke()
        }
    }
}

@Composable
private fun PlayGlyph(tint: Color) {
    Canvas(Modifier.size(16.dp)) {
        val p = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.16f)
            lineTo(size.width * 0.84f, size.height * 0.5f)
            lineTo(size.width * 0.28f, size.height * 0.84f)
            close()
        }
        drawPath(p, tint)
    }
}

@Composable
private fun CompactTextButton(label: String, onClick: () -> Unit, primary: Boolean, modifier: Modifier = Modifier) {
    val c = Aura.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .then(
                if (primary) Modifier.background(c.accentBrush)
                else Modifier.background(c.glassStrong.copy(alpha = 0.55f)).border(1.dp, c.glassBorder, shape)
            )
            .auraClickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        AuraText(label, style = Aura.type.label, color = if (primary) c.onAccent else c.accentText)
    }
}

// ───────────────────────── top cluster ─────────────────────────

/** Settings · minimise · dismiss. Small glyphs, 48dp touch areas, no labels, no branding. */
@Composable
fun AuraOverlayTopControls(actions: AuraOverlayActions, modifier: Modifier = Modifier) {
    Row(modifier.padding(end = 4.dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        AuraCompactIconButton("Open Aura settings", actions.onOpenSettings, glyph = AuraGlyph.Gear)
        AuraCompactIconButton("Minimize Aura", actions.onMinimize, glyph = AuraGlyph.Minimize)
        AuraCompactIconButton("Dismiss Aura", actions.onDismiss, glyph = AuraGlyph.Close)
    }
}

// ───────────────────────── dock: status, message, input ─────────────────────────

/**
 * Everything interactive at the bottom, drawn directly on the screen – no card.
 * [onInputActive] is the hook for the host window: true = the user is about to type (make the window
 * focusable and show the keyboard), false = done (restore the non-focusable flags).
 */
@Composable
fun AuraOverlayDock(
    state: AuraState,
    actions: AuraOverlayActions,
    modifier: Modifier = Modifier,
    onInputActive: (Boolean) -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusRow(state, actions)
        MessageBlock(state, actions)
        AuraOverlayInputBar(state, actions, onInputActive)
    }
}

@Composable
private fun StatusRow(state: AuraState, actions: AuraOverlayActions) {
    val c = Aura.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(state.dotColor()))
            AuraText(
                state.statusLabel(),
                style = Aura.type.caption.halo(),
                color = c.textPrimary,
                maxLines = 1,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        when (state) {
            is AuraState.CompanionActive -> {
                if (state.paused) {
                    AuraCompactIconButton("Resume Companion Mode", actions.onResumeCompanion, custom = { PlayGlyph(c.textPrimary) })
                } else {
                    AuraCompactIconButton("Pause Companion Mode", actions.onPauseCompanion, glyph = AuraGlyph.Pause)
                }
                AuraCompactIconButton("End Companion Mode", actions.onEndCompanion, tint = c.error, glyph = AuraGlyph.Stop)
            }
            else -> state.cancelLabel()?.let { CompactTextButton(it, actions.onCancel, primary = false) }
        }
    }
}

@Composable
private fun MessageBlock(state: AuraState, actions: AuraOverlayActions) {
    val c = Aura.colors
    val text = state.messageText()
    val listeningHint = text == null && (state is AuraState.Listening || (state is AuraState.CompanionActive && !state.paused))
    if (text == null && !listeningHint && state !is AuraState.Confirming) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (text != null) {
            Box(Modifier.heightIn(max = 132.dp).verticalScroll(rememberScrollState())) {
                AuraText(
                    text,
                    style = Aura.type.body.halo(),
                    color = when (state) {
                        is AuraState.Error -> c.error
                        is AuraState.Success -> c.success
                        else -> c.textPrimary
                    },
                    align = TextAlign.Center,
                )
            }
        } else if (listeningHint) {
            // A hint, not a transcript – dimmer so it can't be mistaken for recognised speech.
            AuraText("How can I help you today?", style = Aura.type.body.halo(), color = c.textSecondary, align = TextAlign.Center)
        }
        when (state) {
            is AuraState.Confirming -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactTextButton(state.declineLabel, actions.onDecline, primary = false)
                CompactTextButton(state.confirmLabel, actions.onConfirm, primary = true)
            }
            is AuraState.Error -> if (state.retryable) CompactTextButton("Try again", actions.onRetry, primary = false)
            else -> Unit
        }
    }
}

// ───────────────────────── input bar ─────────────────────────

/** Same pill, same four controls and callbacks as before – just lighter: smaller targets, readable hint, no extra card. */
@Composable
fun AuraOverlayInputBar(
    state: AuraState,
    actions: AuraOverlayActions,
    onInputActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var text by remember { mutableStateOf("") }
    val canSend = text.isNotBlank()
    fun send() {
        val t = text.trim()
        if (t.isNotEmpty()) { actions.onSendText(t); text = ""; onInputActive(false) }
    }
    val micOn = state.waveMode() == AuraWaveMode.Listening
    val shape = RoundedCornerShape(26.dp)
    val inputActive by rememberUpdatedState(onInputActive)

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(c.glass)
            .border(1.dp, c.glassBorder, shape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuraCompactIconButton("Attach a file", actions.onAttach, tint = c.accentText, visibleSize = 30.dp, touchSize = 44.dp, glyph = AuraGlyph.Plus)
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                // Observe (never consume) the press so the text field still receives it; the host needs to know
                // the user is about to type so it can make the window focusable before the keyboard is requested.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed && !it.previousPressed }) inputActive(true)
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            if (text.isEmpty()) AuraText("Type a message…", style = Aura.type.body, color = c.textSecondary)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = Aura.type.body.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.cyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Message" },
            )
        }
        AuraCompactIconButton(
            if (micOn) "Stop listening" else "Speak",
            actions.onMicClick,
            tint = if (micOn) c.cyan else c.textSecondary,
            visibleSize = 30.dp, touchSize = 44.dp, glyph = AuraGlyph.Mic,
        )
        Box(
            Modifier
                .padding(end = 6.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(if (canSend) c.accentBrush else SolidColor(c.inputFill))
                .auraClickable(enabled = canSend, role = Role.Button, onClick = { send() })
                .semantics { contentDescription = "Send message" },
            contentAlignment = Alignment.Center,
        ) { AuraIcon(AuraGlyph.Send, tint = if (canSend) c.onAccent else c.textMuted, iconSize = 17.dp) }
    }
}
