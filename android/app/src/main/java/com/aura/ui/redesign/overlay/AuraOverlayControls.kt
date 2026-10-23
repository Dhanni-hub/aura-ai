package com.aura.ui.redesign.overlay

import com.aura.ui.redesign.components.AuraGlass
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraIcon
import com.aura.ui.redesign.components.AuraText
import com.aura.ui.redesign.components.auraClickable
import com.aura.ui.redesign.model.AuraOverlayActions
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.state.AuraAttachmentPreview

// ───────────────────────── copy (chrome only – response text always comes from the state) ─────────────────────────

internal fun AuraState.statusLabel(): String = when (this) {
    is AuraState.Ready -> "Ready"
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
        Box(
            Modifier
                .size(visibleSize)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(c.glass, c.glassStrong)))
                .border(1.dp, c.glassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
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
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(
                if (primary) Modifier.background(Brush.horizontalGradient(listOf(c.cyan, c.blue))).drawBehind {
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), endY = size.height * 0.55f))
                }
                else Modifier.background(Brush.verticalGradient(listOf(c.glass, c.glassStrong))).border(1.dp, c.glassBorder, shape)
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
    attachment: AuraAttachmentPreview? = null,
    attachmentResult: String? = null,
) {
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusRow(state, actions)
        MessageBlock(state, actions)
        attachmentResult?.let { result ->
            Box(
                Modifier.fillMaxWidth().heightIn(max = 120.dp).clip(RoundedCornerShape(14.dp))
                    .background(Aura.colors.glass.copy(alpha = 0.58f))
                    .padding(10.dp).verticalScroll(rememberScrollState()),
            ) {
                AuraText(result, style = Aura.type.caption.halo(), color = Aura.colors.textPrimary)
            }
        }
        AuraOverlayInputBar(state, actions, onInputActive, attachment = attachment)
    }
}

@Composable
private fun AttachmentPreview(attachment: AuraAttachmentPreview, actions: AuraOverlayActions) {
    val c = Aura.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(c.glass.copy(alpha = 0.62f))
            .border(1.dp, c.glassBorder, RoundedCornerShape(16.dp))
            .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AuraIcon(AuraGlyph.Doc, tint = c.accentText, iconSize = 18.dp)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                AuraText(attachment.name, style = Aura.type.caption, color = c.textPrimary, maxLines = 2)
                AuraText("${attachment.typeLabel} · ${attachment.statusLabel}", style = Aura.type.caption, color = c.textSecondary, maxLines = 2)
            }
            AuraCompactIconButton(
                "Remove attachment",
                actions.onRemoveAttachment,
                tint = c.textSecondary,
                visibleSize = 28.dp,
                touchSize = 44.dp,
                glyph = AuraGlyph.Close,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (attachment.canShowText) {
                CompactTextButton("Show text", actions.onShowAttachmentText, primary = false)
            }
            CompactTextButton("Basic extract", actions.onSummarizeAttachment, primary = false)
        }
    }
}

@Composable
private fun StatusRow(state: AuraState, actions: AuraOverlayActions) {
    val c = Aura.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            AuraGlass(shape = RoundedCornerShape(18.dp), floating = true) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(state.dotColor()))
                    AuraText(
                        state.statusLabel(),
                        style = Aura.type.caption,
                        color = c.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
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
            AuraGlass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), floating = true) {
              Box(
                  Modifier.fillMaxWidth()
                      .heightIn(max = (132f * Aura.appearance.textScale).coerceIn(132f, 220f).dp)
                      .verticalScroll(rememberScrollState())
                      .padding(horizontal = 16.dp, vertical = 12.dp),
              ) {
                AuraText(
                    text,
                    style = Aura.type.body,
                    color = when (state) {
                        is AuraState.Error -> c.error
                        is AuraState.Success -> c.success
                        else -> c.textPrimary
                    },
                    align = TextAlign.Start,
                )
              }
            }
        } else if (listeningHint) {
            // A hint, not a transcript – dimmer so it can't be mistaken for recognised speech.
            AuraGlass(shape = RoundedCornerShape(18.dp), floating = true) {
                AuraText("How can I help you today?", style = Aura.type.body, color = c.textSecondary, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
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

/** Collapsible text composer; voice activation remains independently available in the control row. */
@Composable
fun AuraOverlayInputBar(
    state: AuraState,
    actions: AuraOverlayActions,
    onInputActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    attachment: AuraAttachmentPreview? = null,
) {
    val c = Aura.colors
    var text by remember { mutableStateOf("") }
    var composerExpanded by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val canSend = text.isNotBlank() || (attachment != null && attachment.isReady)
    fun send() {
        val t = text.trim()
        if (t.isNotEmpty() || (attachment != null && attachment.isReady)) {
            actions.onSendText(t)
            text = ""
            composerExpanded = false
        }
    }
    val micOn = state.waveMode() == AuraWaveMode.Listening
    val shape = RoundedCornerShape(26.dp)
    val inputActive by rememberUpdatedState(onInputActive)

    LaunchedEffect(composerExpanded) {
        if (composerExpanded) {
            inputActive(true)
            focusRequester.requestFocus()
            keyboardController?.show()
        } else {
            keyboardController?.hide()
            inputActive(false)
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AnimatedVisibility(
            visible = composerExpanded && attachment != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            attachment?.let { AttachmentPreview(it, actions) }
        }
        AuraGlass(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), floating = true) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (composerExpanded) {
                    AuraCompactIconButton(
                        "Attach a file",
                        actions.onAttach,
                        tint = c.accentText,
                        visibleSize = 32.dp,
                        touchSize = 48.dp,
                        glyph = AuraGlyph.Clip,
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            // Observe without consuming the press so the host can make this window focusable.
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .semantics { contentDescription = "Message" },
                        )
                    }
                    AuraCompactIconButton(
                        "Collapse message composer",
                        { composerExpanded = false },
                        tint = c.textSecondary,
                        visibleSize = 32.dp,
                        touchSize = 48.dp,
                        glyph = AuraGlyph.Minimize,
                    )
                } else {
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .auraClickable(role = Role.Button) { composerExpanded = true }
                            .semantics { contentDescription = "Open message composer" }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AuraIcon(AuraGlyph.Keyboard, tint = c.accentText, iconSize = 20.dp)
                        AuraText("Message Aura", style = Aura.type.body, color = c.textSecondary, maxLines = 1)
                    }
                }
                // Tap to Talk stays one tap away in every composer state; with a typed message it becomes Send.
                if (composerExpanded && canSend) {
                    AuraRoundAction("Send message", AuraGlyph.Send) { send() }
                } else if (composerExpanded) {
                    AuraRoundAction(if (micOn) "Stop listening" else "Tap to talk", if (micOn) AuraGlyph.Stop else AuraGlyph.Mic, actions.onMicClick)
                } else {
                    AuraTalkPill(listening = micOn, onClick = actions.onMicClick)
                }
            }
        }
    }
}

/** Labelled primary action for the collapsed composer: the obvious, always-visible way to start talking. */
@Composable
private fun AuraTalkPill(listening: Boolean, onClick: () -> Unit) {
    val c = Aura.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(c.cyan, c.blue)))
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), endY = size.height * 0.55f))
            }
            .auraClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (listening) "Stop listening" else "Tap to talk" }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AuraIcon(if (listening) AuraGlyph.Stop else AuraGlyph.Mic, tint = c.onAccent, iconSize = 20.dp, strokeWidth = 2f)
        AuraText(if (listening) "Stop" else "Talk", style = Aura.type.button, color = c.onAccent)
    }
}

/** Compact circular primary action (Send / Mic) for the expanded composer. 48dp target, 40dp visible. */
@Composable
private fun AuraRoundAction(description: String, glyph: AuraGlyph, onClick: () -> Unit) {
    val c = Aura.colors
    Box(
        Modifier
            .size(48.dp)
            .auraClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(c.cyan, c.blue)))
                .drawBehind {
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), endY = size.height * 0.55f))
                },
            contentAlignment = Alignment.Center,
        ) { AuraIcon(glyph, tint = c.onAccent, iconSize = 19.dp, strokeWidth = 2f) }
    }
}
