package com.aura.ui.overlay

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.ui.audio.AuraAudioBus
import com.aura.ui.components.AuraConfirmPanel
import com.aura.ui.components.AuraConversation
import com.aura.ui.components.AuraFileChip
import com.aura.ui.components.AuraIconButton
import com.aura.ui.components.AuraIconKind
import com.aura.ui.components.AuraInputBar
import com.aura.ui.components.AuraLiveTranscript
import com.aura.ui.components.AuraNoticePanel
import com.aura.ui.components.AuraOfflineBadge
import com.aura.ui.components.AuraResultPanel
import com.aura.ui.components.AuraSettingsButton
import com.aura.ui.components.AuraStateIndicator
import com.aura.ui.components.AuraTextButton
import com.aura.ui.components.AuraVisual
import com.aura.ui.state.AuraAuthor
import com.aura.ui.state.AuraCallbacks
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraPresentation
import com.aura.ui.state.AuraUiModel
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.AuraSettings
import com.aura.ui.theme.AuraTheme
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.LocalAuraText
import com.aura.ui.theme.LocalAuraTime
import com.aura.ui.theme.animateStrands
import com.aura.ui.theme.rememberAuraTime
import com.aura.ui.theme.strandsFor
import com.auraai.app.tools.AuraResponseCopy

/**
 * The whole Aura presentation layer. A pure function of [model]: no WindowManager, no
 * permissions, no backend. Host it in a window (see host/AuraOverlayWindow) or in any Compose screen.
 *
 * The production host supplies a full-screen window. Only the header and bottom controls accept
 * touches while Aura is listening, leaving the current app visible and interactive through center.
 */
@Composable
fun AuraOverlay(
    model: AuraUiModel,
    audio: AuraAudioBus,
    callbacks: AuraCallbacks,
    modifier: Modifier = Modifier,
    settings: AuraSettings = AuraSettings(),
    onCenterInteractionChanged: (Boolean) -> Unit = {},
    layer: AuraOverlayLayer = AuraOverlayLayer.FULL,
    onPresentationChanged: (AuraPresentation) -> Unit = {},
) {
    AuraTheme(settings) {
        val reduce = LocalAuraReduceMotion.current
        val time = rememberAuraTime(running = model.state != AuraUiState.DORMANT && !reduce)
        CompositionLocalProvider(LocalAuraTime provides time) {
            val centerInteractive = model.presentation != AuraPresentation.MINIMIZED && (
                model.confirmation != null ||
                model.result != null ||
                model.state == AuraUiState.CONFIRMING ||
                model.state == AuraUiState.RESULT
            )
            SideEffect {
                if (layer == AuraOverlayLayer.VISUAL) {
                    onCenterInteractionChanged(centerInteractive)
                    onPresentationChanged(model.presentation)
                }
            }
            AuraMainSurface(model, audio, callbacks, modifier, settings.showDormantPresence, layer)
        }
    }
}

// ───────────────────────────── main surface ─────────────────────────────

enum class AuraOverlayLayer { FULL, VISUAL, HEADER, INPUT, CENTER }

@Composable
private fun AuraMainSurface(
    model: AuraUiModel,
    audio: AuraAudioBus,
    callbacks: AuraCallbacks,
    modifier: Modifier,
    showDormantPresence: Boolean,
    layer: AuraOverlayLayer,
) {
    when (layer) {
        AuraOverlayLayer.FULL -> AuraFullSurface(model, audio, callbacks, modifier, showDormantPresence)
        AuraOverlayLayer.VISUAL -> AuraVisualLayer(model, audio, callbacks, modifier, showDormantPresence)
        AuraOverlayLayer.HEADER -> Box(modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AuraHeader(
                    model,
                    callbacks,
                    minimized = model.presentation == AuraPresentation.MINIMIZED,
                    dragEnabled = false,
                )
            }
        }
        AuraOverlayLayer.INPUT -> if (model.presentation != AuraPresentation.MINIMIZED) {
            Box(
                modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AuraInputBar(
                    state = model.state,
                    onSend = callbacks::onSendText,
                    onAttach = callbacks::onAttachFile,
                    onMicClick = {
                        if (model.state == AuraUiState.LISTENING) callbacks.onStopListening()
                        else callbacks.onStartListening()
                    },
                    onFocusChanged = callbacks::onInputFocusChanged,
                )
            }
        }
        AuraOverlayLayer.CENTER -> Box(
            modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .wrapContentHeight()
                .padding(12.dp),
        ) {
            AuraBody(model, callbacks)
        }
    }
}

@Composable
private fun AuraVisualLayer(
    model: AuraUiModel,
    audio: AuraAudioBus,
    callbacks: AuraCallbacks,
    modifier: Modifier,
    showDormantPresence: Boolean,
) {
    Box(modifier.fillMaxSize().semantics { paneTitle = "Aura assistant" }) {
        AuraBackdrop(model.state)
        if (model.presentation != AuraPresentation.MINIMIZED) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AuraVisual(state = model.state, progress = model.progress, audio = audio, height = 168.dp)
                Spacer(Modifier.height(18.dp))
                AuraStateIndicator(model.state, model.statusOverride)
                Spacer(Modifier.height(12.dp))
                if (model.state != AuraUiState.DORMANT || showDormantPresence) AuraBody(model, callbacks)
            }
        }
    }
}

@Composable
private fun AuraFullSurface(
    model: AuraUiModel,
    audio: AuraAudioBus,
    callbacks: AuraCallbacks,
    modifier: Modifier,
    showDormantPresence: Boolean,
) {
    val reduce = LocalAuraReduceMotion.current
    val expanded = model.presentation == AuraPresentation.EXPANDED
    val state = model.state

    Box(
        modifier = modifier.fillMaxSize().semantics { paneTitle = "Aura assistant" },
    ) {
        AuraBackdrop(state)
        if (model.presentation == AuraPresentation.MINIMIZED) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AuraHeader(model, callbacks, minimized = true)
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                AuraHeader(model, callbacks)
                Spacer(Modifier.weight(1f))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(2f)
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(animationSpec = if (reduce) snap() else tween(240)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AuraVisual(state = state, progress = model.progress, audio = audio, height = 168.dp)
                    Spacer(Modifier.height(18.dp))
                    AuraStateIndicator(state, model.statusOverride)
                    Spacer(Modifier.height(12.dp))
                    if (model.state != AuraUiState.DORMANT || showDormantPresence) {
                        AuraBody(model, callbacks)
                    }
                    if (expanded && model.messages.isNotEmpty()) {
                        AuraConversation(model.messages, Modifier.heightIn(max = 190.dp).padding(top = 16.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .drawBehind {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.09f), Color.Black.copy(alpha = 0.24f))
                                ),
                                cornerRadius = CornerRadius(28.dp.toPx()),
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    AuraInputBar(
                        state = state,
                        onSend = { callbacks.onSendText(it) },
                        onAttach = { callbacks.onAttachFile() },
                        onMicClick = {
                            if (state == AuraUiState.LISTENING) callbacks.onStopListening()
                            else callbacks.onStartListening()
                        },
                        onFocusChanged = { callbacks.onInputFocusChanged(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AuraBackdrop(state: AuraUiState) {
    val colors = LocalAuraColors.current
    val strands = animateStrands(colors.strandsFor(state))
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.20f),
                0.14f to Color.Transparent,
                0.66f to Color.Transparent,
                0.84f to strands.c.copy(alpha = 0.06f),
                1f to Color.Black.copy(alpha = 0.56f),
            )
        )
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.28f),
                0.13f to Color.Transparent,
                0.87f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.28f),
            )
        )
        drawCircle(
            Brush.radialGradient(
                listOf(strands.b.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.93f),
                radius = size.width * 0.86f,
            ),
            radius = size.width * 0.86f,
            center = Offset(size.width * 0.5f, size.height * 0.93f),
        )
    }
}

private enum class BodyKind { LIVE, REQUEST, FILE, RESULT, CONFIRM, REPLY, NOTICE }

private fun bodyKindOf(state: AuraUiState): BodyKind = when (state) {
    AuraUiState.LISTENING, AuraUiState.ACTIVATING, AuraUiState.DORMANT -> BodyKind.LIVE
    AuraUiState.THINKING, AuraUiState.READING, AuraUiState.EXECUTING -> BodyKind.REQUEST
    AuraUiState.UNDERSTANDING_FILE -> BodyKind.FILE
    AuraUiState.RESULT -> BodyKind.RESULT
    AuraUiState.CONFIRMING -> BodyKind.CONFIRM
    AuraUiState.SPEAKING -> BodyKind.REPLY
    AuraUiState.SUCCESS, AuraUiState.ERROR, AuraUiState.OFFLINE -> BodyKind.NOTICE
}

/** Fallback copy used only when the host did not supply an [AuraNotice]. */
private fun defaultNotice(state: AuraUiState) = when (state) {
    AuraUiState.SUCCESS -> AuraNotice(AuraResponseCopy.SUCCESS)
    AuraUiState.OFFLINE -> AuraNotice(
        "You're offline. Aura is running on this device only.",
        "Online features resume when you reconnect.",
    )
    else -> AuraNotice(AuraResponseCopy.EXECUTION_FAILED, null, "Try again")
}

@Composable
private fun AuraBody(model: AuraUiModel, callbacks: AuraCallbacks) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val reduce = LocalAuraReduceMotion.current

    Crossfade(
        targetState = if (model.confirmation != null) BodyKind.CONFIRM else bodyKindOf(model.state),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        animationSpec = tween(if (reduce) 0 else 200),
        label = "auraBody",
    ) { kind ->
        when (kind) {
            BodyKind.LIVE -> AuraLiveTranscript(
                stable = model.transcriptStable,
                partial = model.transcriptPartial,
                placeholder = if (model.state == AuraUiState.ACTIVATING) "Getting ready" else "Go ahead, I'm listening.",
            )
            BodyKind.REQUEST -> {
                val request = model.transcriptStable.ifBlank {
                    model.messages.lastOrNull { it.author == AuraAuthor.USER }?.text.orEmpty()
                }
                BasicText(
                    text = request,
                    modifier = Modifier.fillMaxWidth(),
                    style = styles.voice.copy(color = colors.inkDim),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BodyKind.FILE -> model.file?.let { AuraFileChip(it, model.progress) }
            BodyKind.RESULT -> model.result?.let { r ->
                Box(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    AuraResultPanel(r, onFollowUp = { callbacks.onFollowUp(it) })
                }
            }
            BodyKind.CONFIRM -> model.confirmation?.let {
                AuraConfirmPanel(it, onConfirm = { callbacks.onConfirm() }, onCancel = { callbacks.onCancel() })
            }
            BodyKind.REPLY -> BasicText(
                text = model.messages.lastOrNull { it.author == AuraAuthor.AURA }?.text.orEmpty(),
                modifier = Modifier.fillMaxWidth(),
                style = styles.body.copy(color = colors.ink),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            BodyKind.NOTICE -> AuraNoticePanel(
                notice = model.notice ?: defaultNotice(model.state),
                onAction = { callbacks.onRetry() },
            )
        }
    }
}

// ───────────────────────────── header ─────────────────────────────

@Composable
private fun AuraHeader(
    model: AuraUiModel,
    callbacks: AuraCallbacks,
    minimized: Boolean = false,
    dragEnabled: Boolean = true,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().let { base ->
                if (dragEnabled) base.auraDragHandle { dx, dy -> callbacks.onDragBy(dx, dy) } else base
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "Aura",
                modifier = Modifier.semantics { contentDescription = "Aura" },
                style = styles.brand.copy(brush = Brush.horizontalGradient(listOf(colors.gold, colors.rose, colors.orchid))),
            )
            Spacer(Modifier.weight(1f))
            if (!model.companionModeActive && !minimized) {
                AuraTextButton("Companion", { callbacks.onStartCompanion() })
            }
            if (!model.isOnline && model.state != AuraUiState.OFFLINE) {
                AuraOfflineBadge()
            }
            AuraSettingsButton({ callbacks.onSettings() })
            if (minimized) {
                AuraTextButton("Restore", { callbacks.onRestore() })
            } else {
                AuraIconButton(AuraIconKind.MINIMIZE, "Minimize Aura", { callbacks.onMinimize() })
            }
            AuraIconButton(AuraIconKind.CLOSE, "Close Aura", { callbacks.onDismiss() })
        }
        if (model.companionModeActive) {
            Row(
                Modifier.fillMaxWidth().padding(start = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = if (model.companionModePaused) "Companion • Paused" else "Companion • Active",
                    style = styles.caption.copy(color = colors.mint),
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                AuraTextButton(
                    if (model.companionModePaused) "Resume" else "Pause",
                    { if (model.companionModePaused) callbacks.onResumeCompanion() else callbacks.onPauseCompanion() },
                )
                AuraTextButton("End", { callbacks.onEndCompanion() })
            }
        }
    }
}

/**
 * Drag handle that reports screen-space deltas. Because the window itself moves under the finger,
 * deltas are computed from (window screen position + local pointer position), not from local
 * deltas alone. A little lag on very slow GPUs is normal; see integration notes.
 */
private fun Modifier.auraDragHandle(onDragBy: (Float, Float) -> Unit): Modifier = composed {
    val view = LocalView.current
    val loc = remember { IntArray(2) }
    val last = remember { floatArrayOf(0f, 0f) }
    val current = rememberUpdatedState(onDragBy)
    pointerInput(Unit) {
        detectDragGestures(
            onDragStart = { o ->
                view.getLocationOnScreen(loc)
                last[0] = loc[0] + o.x
                last[1] = loc[1] + o.y
            },
            onDrag = { change, _ ->
                view.getLocationOnScreen(loc)
                val nx = loc[0] + change.position.x
                val ny = loc[1] + change.position.y
                current.value(nx - last[0], ny - last[1])
                last[0] = nx
                last[1] = ny
                change.consume()
            },
        )
    }
}
