package com.aura.ui.redesign.screens // TODO: change to your project's package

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aura.ui.redesign.components.AuraActivationOption
import com.aura.ui.redesign.components.AuraButton
import com.aura.ui.redesign.components.AuraButtonStyle
import com.aura.ui.redesign.components.AuraChoiceDialog
import com.aura.ui.redesign.components.AuraGlowEdge
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraIcon
import com.aura.ui.redesign.components.AuraIconTile
import com.aura.ui.redesign.components.AuraOverlayDiagram
import com.aura.ui.redesign.components.AuraRadioRow
import com.aura.ui.redesign.components.AuraScreen
import com.aura.ui.redesign.components.AuraSectionLabel
import com.aura.ui.redesign.components.AuraSegmentedControl
import com.aura.ui.redesign.components.AuraSettingsRow
import com.aura.ui.redesign.components.AuraSlider
import com.aura.ui.redesign.components.AuraText
import com.aura.ui.redesign.components.AuraTextButton
import com.aura.ui.redesign.components.AuraTextField
import com.aura.ui.redesign.components.AuraToggleRow
import com.aura.ui.redesign.components.AuraValueRow
import com.aura.ui.redesign.components.AuraWaveform
import com.aura.ui.redesign.components.GlassSurface
import com.aura.ui.redesign.components.StatusKind
import com.aura.ui.redesign.components.StatusPill
import com.aura.ui.redesign.components.WaveStyle
import com.aura.ui.redesign.model.AccessibilityServiceState
import com.aura.ui.redesign.model.ActivationMethod
import com.aura.ui.redesign.model.AuraAccessibilityActions
import com.aura.ui.redesign.model.AuraAccessibilityState
import com.aura.ui.redesign.model.AuraCompanionActions
import com.aura.ui.redesign.model.AuraCompanionState
import com.aura.ui.redesign.model.AuraVoiceActions
import com.aura.ui.redesign.model.AuraVoiceSettingsState
import com.aura.ui.redesign.model.AuraUsageFocusActions
import com.aura.ui.redesign.model.AuraUsageFocusState
import com.aura.ui.redesign.model.CompanionRuntime
import com.aura.ui.redesign.model.CompanionTimeout
import com.aura.ui.redesign.model.DEFAULT_END_PHRASE
import com.aura.ui.redesign.model.HotwordStatus
import com.aura.ui.redesign.model.PermissionId
import com.aura.ui.redesign.model.PermissionItem
import com.aura.ui.redesign.model.PermissionStatus
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraAppearance
import com.aura.ui.redesign.theme.AuraDims
import com.aura.ui.redesign.theme.AuraThemeMode

// ───────────────────────── Voice & Activation ─────────────────────────

@Composable
fun AuraVoiceActivationScreen(
    state: AuraVoiceSettingsState,
    actions: AuraVoiceActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var dialog by remember { mutableStateOf<String?>(null) }
    val has = state.availableMethods

    AuraScreen(
        title = "Voice & Activation",
        subtitle = "Choose how you want to activate Aura and manage your voice experience.",
        onBack = onBack,
        modifier = modifier,
    ) {
        AuraSectionLabel("Activation method")
        AuraActivationOption(
            AuraGlyph.Hotword, "Hey Aura", "Use your voice (hotword)", null,
            state.activeMethod == ActivationMethod.Hotword, ActivationMethod.Hotword in has,
            { actions.onSelectMethod(ActivationMethod.Hotword) },
        )
        AuraActivationOption(
            AuraGlyph.Tap, "Tap to Talk", "Tap the Aura button to start listening", null,
            state.activeMethod == ActivationMethod.TapToTalk, ActivationMethod.TapToTalk in has,
            { actions.onSelectMethod(ActivationMethod.TapToTalk) },
        )
        AuraSectionLabel("Hotword")
        AuraToggleRow(
            title = "Hotword enabled",
            description = "Uses Android speech recognition for the wake phrase. It may use network audio and is not a guaranteed offline wake-word engine.",
            checked = state.hotwordEnabled,
            onCheckedChange = actions.onHotwordEnabled,
            enabled = ActivationMethod.Hotword in has,
        )
        AuraSectionLabel("Android assistant")
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuraText("Default assistant", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                StatusPill(
                    if (state.defaultAssistantActive) "Selected" else "Not selected",
                    if (state.defaultAssistantActive) StatusKind.Positive else StatusKind.Neutral,
                )
            }
        }
        AuraText(
            state.defaultAssistantUnavailableReason
                ?: "Android confirms the selection. Aura only starts listening after you invoke it and grant microphone access.",
            style = Aura.type.caption,
            color = c.textSecondary,
        )
        AuraButton(
            "Choose Aura as assistant",
            actions.onRequestDefaultAssistant,
            Modifier.fillMaxWidth(),
            AuraButtonStyle.Secondary,
            enabled = state.canRequestDefaultAssistant && !state.defaultAssistantActive,
        )
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AuraText("Listening status", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                when (state.hotwordStatus) {
                    HotwordStatus.Listening -> StatusPill("Listening", StatusKind.Positive)
                    HotwordStatus.NotListening -> StatusPill("Not listening", StatusKind.Neutral)
                    HotwordStatus.Unavailable -> StatusPill("Unavailable", StatusKind.Negative)
                }
            }
        }
        if (state.wakePhrase != null) AuraValueRow("Wake phrase", state.wakePhrase, onClick = actions.onEditWakePhrase)

        AuraSectionLabel("Voice")
        if (state.voiceResponseOptions.isNotEmpty()) {
            AuraValueRow("Voice response", state.voiceResponseOptions.getOrElse(state.voiceResponseIndex) { "—" }, onClick = { dialog = "voice" })
        }
        if (state.languageOptions.isNotEmpty()) {
            AuraValueRow("Language", state.languageOptions.getOrElse(state.languageIndex) { "—" }, onClick = { dialog = "language" })
        }
        val lp = state.longPressMillis
        if (lp != null) {
            val range = state.longPressRangeMillis
            val span = (range.last - range.first).coerceAtLeast(1)
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        AuraText("Long-press duration", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                        AuraText("$lp ms", style = Aura.type.caption, color = c.accentText)
                    }
                    AuraSlider(
                        value = ((lp - range.first).toFloat() / span).coerceIn(0f, 1f),
                        onValueChange = { actions.onLongPressMillis(range.first + (it * span).toInt()) },
                        description = "Long-press duration",
                        startLabel = "${range.first} ms", endLabel = "${range.last} ms",
                    )
                }
            }
        }
        AuraButton("Test voice", actions.onTestVoice, Modifier.fillMaxWidth(), AuraButtonStyle.Secondary, enabled = state.canTestVoice)
    }

    if (dialog == "voice") AuraChoiceDialog("Voice response", state.voiceResponseOptions, state.voiceResponseIndex, actions.onVoiceResponse) { dialog = null }
    if (dialog == "language") AuraChoiceDialog("Language", state.languageOptions, state.languageIndex, actions.onLanguage) { dialog = null }
}

// ───────────────────────── Companion Mode ─────────────────────────

@Composable
fun AuraCompanionScreen(
    state: AuraCompanionState,
    actions: AuraCompanionActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var draft by remember(state.endPhrase) { mutableStateOf(state.endPhrase) }
    val live = state.runtime != CompanionRuntime.Inactive

    AuraScreen(
        title = "Companion Mode",
        subtitle = "Keep Aura listening and ready for your next request.",
        onBack = onBack,
        modifier = modifier,
    ) {
        AuraToggleRow("Companion Mode", "Turn the feature on or off.", state.enabled, actions.onEnabled, icon = AuraGlyph.Companion)
        // Preference ≠ runtime: this row only ever reflects what the coordinator is really doing.
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM), selected = state.runtime == CompanionRuntime.Active) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AuraText("Right now", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                when (state.runtime) {
                    CompanionRuntime.Active -> StatusPill("Active", StatusKind.Positive)
                    CompanionRuntime.Paused -> StatusPill("Paused", StatusKind.Warning)
                    CompanionRuntime.Inactive -> StatusPill("Not running", StatusKind.Neutral)
                }
            }
        }

        AuraSectionLabel("Inactivity timeout")
        CompanionTimeout.values().forEach { t ->
            AuraRadioRow(t.label, state.timeout == t, onSelect = { actions.onTimeout(t) })
        }

        AuraSectionLabel("Ending phrase")
        AuraTextField(draft, { draft = it }, description = "Ending phrase", placeholder = DEFAULT_END_PHRASE)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AuraButton(
                "Save phrase", { actions.onEndPhrase(draft.trim()) }, Modifier.weight(1f), AuraButtonStyle.Secondary,
                enabled = draft.isNotBlank() && draft.trim() != state.endPhrase,
            )
            if (state.endPhrase != DEFAULT_END_PHRASE) AuraTextButton("Reset to default", { actions.onEndPhrase(DEFAULT_END_PHRASE) })
        }

        AuraSectionLabel("Controls")
        if (state.runtime == CompanionRuntime.Inactive && state.enabled) {
            AuraButton("Start Companion Mode", actions.onStart, Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.runtime == CompanionRuntime.Paused) {
                AuraButton("Resume", actions.onResume, Modifier.weight(1f))
            } else {
                AuraButton("Pause", actions.onPause, Modifier.weight(1f), AuraButtonStyle.Secondary, enabled = state.runtime == CompanionRuntime.Active)
            }
            AuraButton("End", actions.onEnd, Modifier.weight(1f), AuraButtonStyle.Danger, enabled = live)
        }
        if (!live) AuraText("Pause, Resume and End are available while Companion Mode is running.", style = Aura.type.caption, color = c.textMuted, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

// ───────────────────────── Appearance ─────────────────────────

private fun textSizeIndex(scale: Float) = when {
    scale >= 1.25f -> 2
    scale >= 1.08f -> 1
    else -> 0
}

private val TextScales = floatArrayOf(1f, 1.15f, 1.3f)

/** [appearance] is the persisted state; every change is reported through [onChange] and applied app-wide by AuraTheme. */
@Composable
fun AuraAppearanceScreen(
    appearance: AuraAppearance,
    onChange: (AuraAppearance) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuraScreen(title = "Appearance", subtitle = "Customize how Aura looks and feels.", onBack = onBack, modifier = modifier) {
        AuraSectionLabel("Theme")
        AuraSegmentedControl(
            options = listOf("System", "Light", "Dark"),
            selectedIndex = appearance.themeMode.ordinal,
            onSelect = { onChange(appearance.copy(themeMode = AuraThemeMode.values()[it])) },
        )

        AuraSectionLabel("Preview")
        AppearancePreview(appearance)

        AuraSectionLabel("Edge glow intensity")
        AuraSlider(
            appearance.edgeGlow, { onChange(appearance.copy(edgeGlow = it)) }, "Edge glow intensity",
            startLabel = "Subtle", endLabel = "Bright",
        )
        AuraSectionLabel("Overlay transparency")
        AuraSlider(
            appearance.overlayTransparency, { onChange(appearance.copy(overlayTransparency = it)) }, "Overlay transparency",
            startLabel = "More opaque", endLabel = "More transparent",
        )

        AuraSectionLabel("Text size")
        AuraSegmentedControl(
            options = listOf("Normal", "Large", "Extra Large"),
            selectedIndex = textSizeIndex(appearance.textScale),
            onSelect = { onChange(appearance.copy(textScale = TextScales[it])) },
        )

        AuraSectionLabel("Accessibility")
        AuraToggleRow("Reduced motion", "Stops decorative animation.", appearance.reducedMotion, { onChange(appearance.copy(reducedMotion = it)) })
        AuraToggleRow("High contrast", "Stronger text and borders.", appearance.highContrast, { onChange(appearance.copy(highContrast = it)) })
    }
}

/** Miniature overlay that reflects the CURRENT settings (glow, transparency, text size, theme). */
@Composable
private fun AppearancePreview(appearance: AuraAppearance) {
    val c = Aura.colors
    val scrimAlpha = 0.80f - 0.52f * appearance.overlayTransparency.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(AuraDims.radiusL)
    val previewHeight = (190f + (appearance.textScale - 1f).coerceAtLeast(0f) * 120f).dp
    BoxWithConstraints {
        val previewCardWidth = (maxWidth - 24.dp).coerceAtLeast(0.dp).coerceAtMost(420.dp)
        Box(Modifier.fillMaxWidth().heightIn(min = previewHeight).clip(shape).background(c.surfaceHigh)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { // stand-in for the app underneath
                repeat(3) { Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(8.dp)).background(c.surface)) }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.scrim.copy(alpha = scrimAlpha * 0.85f), c.scrim.copy(alpha = scrimAlpha * 0.45f), c.scrim.copy(alpha = scrimAlpha)))))
            AuraGlowEdge(active = false)
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GlassSurface(
                    Modifier.widthIn(max = previewCardWidth).fillMaxWidth(),
                    shape = RoundedCornerShape(AuraDims.radiusM),
                    strong = true,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AuraText(
                            "How can I help you today?",
                            style = Aura.type.body,
                            align = TextAlign.Start,
                        )
                        AuraWaveform(style = WaveStyle.Flat)
                    }
                }
            }
        }
    }
}

// ───────────────────────── Accessibility ─────────────────────────

@Composable
fun AuraAccessibilityScreen(
    state: AuraAccessibilityState,
    actions: AuraAccessibilityActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var showDisclosure by remember { mutableStateOf(false) }
    val ready = state.service == AccessibilityServiceState.Enabled
    val (pill, kind, message) = when (state.service) {
        AccessibilityServiceState.Enabled -> Triple("Enabled", StatusKind.Positive, null)
        AccessibilityServiceState.EnabledDisconnected -> Triple(
            "Enabled, not connected", StatusKind.Warning,
            "The service is on but isn't connected right now. If this continues, turn it off and on again in Accessibility settings.",
        )
        AccessibilityServiceState.Disabled -> Triple("Not enabled", StatusKind.Neutral, "Turn on Aura's Accessibility Service to use the features below.")
        AccessibilityServiceState.DisabledBySystem -> Triple(
            "Turned off by Android", StatusKind.Warning,
            "Android turned this service off. Enable it again to use screen reading.",
        )
        AccessibilityServiceState.Unavailable -> Triple("Unavailable on this device", StatusKind.Negative, "This device doesn't support Aura's Accessibility Service.")
    }
    val canOpen = state.service != AccessibilityServiceState.Enabled && state.service != AccessibilityServiceState.Unavailable

    AuraScreen(
        title = "Accessibility Service",
        subtitle = "Needed to read content from other apps.",
        onBack = onBack,
        modifier = modifier,
    ) {
        GlassSurface(Modifier.fillMaxWidth(), selected = ready) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuraIconTile(AuraGlyph.Access)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AuraText("Aura Accessibility Service", style = Aura.type.bodyStrong)
                        StatusPill(pill, kind)
                    }
                }
                if (message != null) AuraText(message, style = Aura.type.caption, color = c.textSecondary)
                // Only offered when there is something to fix – never repeated once the service is healthy.
                if (canOpen) {
                    AuraButton("Open Accessibility settings", { showDisclosure = true }, Modifier.fillMaxWidth())
                }
            }
        }

        AuraSectionLabel("What screen reading accesses")
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AuraText(
                    "When you explicitly ask Aura to read a screen, it may retrieve visible text, labels, and content descriptions exposed by the current app. Password-marked fields are skipped. Aura uses the content for the current on-device summary and does not write it to Aura storage or send it to an Aura cloud/AI provider. If spoken output is enabled, the resulting summary is passed to Android's selected text-to-speech engine. Reading does not run automatically; some apps expose little or no readable text.",
                    style = Aura.type.caption,
                    color = c.textSecondary,
                )
            }
        }

        AuraSectionLabel("Features")
        FeatureStatusRow("Screen reading", "Understand what's on your screen", ready)
        if (state.advancedActionsAvailable) FeatureStatusRow("Advanced actions", "More control and automation", ready)

        val learn = actions.onLearnMore
        if (learn != null) AuraTextButton("Learn more", learn, Modifier.align(Alignment.CenterHorizontally))
    }

    if (showDisclosure) {
        Dialog(
            onDismissRequest = { showDisclosure = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 24.dp), strong = true) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuraText("Before enabling screen reading", style = Aura.type.title)
                    AuraText(
                        "Aura can inspect accessible text and descriptions in other apps only after you explicitly ask it to read the current screen. Aura uses the content for the current on-device summary and does not write it to Aura storage or send it to an Aura cloud/AI provider. If spoken output is enabled, the resulting summary is passed to Android's selected text-to-speech engine. Password-marked fields are skipped, and some apps may not expose readable content.",
                        style = Aura.type.body,
                        color = c.textSecondary,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AuraTextButton("Cancel", { showDisclosure = false })
                        AuraButton("Continue to Settings", {
                            showDisclosure = false
                            actions.onOpenSystemSettings()
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureStatusRow(title: String, description: String, ready: Boolean) {
    val c = Aura.colors
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIcon(if (ready) AuraGlyph.Check else AuraGlyph.Lock, tint = if (ready) c.success else c.textMuted, iconSize = 22.dp)
            Column(Modifier.weight(1f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                AuraText(description, style = Aura.type.caption, color = c.textSecondary)
            }
            StatusPill(if (ready) "Ready" else "Needs service", if (ready) StatusKind.Positive else StatusKind.Neutral)
        }
    }
}

// ───────────────────────── Display over other apps ─────────────────────────

@Composable
fun AuraOverlayPermissionScreen(
    status: PermissionStatus,
    onGrant: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    overlayEnabled: Boolean = false,
    onOverlayEnabledChange: (Boolean) -> Unit = {},
    onLearnMore: (() -> Unit)? = null,
) {
    val c = Aura.colors
    val (pill, kind) = when (status) {
        PermissionStatus.Granted -> "Granted" to StatusKind.Positive
        PermissionStatus.NotGranted -> "Not granted" to StatusKind.Neutral
        PermissionStatus.NeedsAttention -> "Needs attention" to StatusKind.Warning
        PermissionStatus.Unavailable -> "Unavailable on this device" to StatusKind.Negative
    }
    val canGrant = status == PermissionStatus.NotGranted || status == PermissionStatus.NeedsAttention
    AuraScreen(
        title = "Display over other apps",
        subtitle = "Allow Aura to show its interface on top of other apps.",
        onBack = onBack,
        modifier = modifier,
        footer = {
            if (canGrant) AuraButton("Grant permission", onGrant, Modifier.fillMaxWidth())
            if (onLearnMore != null) AuraTextButton("Learn more", onLearnMore, Modifier.align(Alignment.CenterHorizontally))
        },
    ) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                AuraText("Permission status", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                StatusPill(pill, kind)
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp))
            AuraOverlayDiagram()
            AuraText("Aura appears over the app you're using.", style = Aura.type.caption, color = c.textSecondary, align = TextAlign.Center)
        }
        AuraText(
            "Required for the full-screen Aura experience and the floating button.",
            style = Aura.type.body, color = c.textSecondary, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        AuraToggleRow(
            "Keep Aura overlay available",
            "Keep the overlay service available while this setting is on.",
            overlayEnabled,
            onOverlayEnabledChange,
            icon = AuraGlyph.Overlay,
        )
        if (canGrant) {
            AuraText(
                "Android will open a system screen. When you're done, press Back to return to Aura.",
                style = Aura.type.caption, color = c.textMuted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun AuraUsageFocusScreen(
    state: AuraUsageFocusState,
    actions: AuraUsageFocusActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var start by remember(state.startTime) { mutableStateOf(state.startTime) }
    var end by remember(state.endTime) { mutableStateOf(state.endTime) }
    val (accessLabel, accessKind) = when (state.usageAccess) {
        PermissionStatus.Granted -> "Enabled" to StatusKind.Positive
        PermissionStatus.NotGranted -> "Not enabled" to StatusKind.Neutral
        PermissionStatus.NeedsAttention -> "Needs attention" to StatusKind.Warning
        PermissionStatus.Unavailable -> "Unavailable" to StatusKind.Negative
    }

    AuraScreen(
        title = "Usage & Focus",
        subtitle = "Configure screen-time access and focus nudges.",
        onBack = onBack,
        modifier = modifier,
    ) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AuraText("Usage access", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                    StatusPill(accessLabel, accessKind)
                }
                AuraText(
                    "Allows Aura's screen-time summaries, reports, limits, and focus nudges.",
                    style = Aura.type.caption,
                    color = c.textSecondary,
                )
                AuraButton(
                    "Open Usage Access settings",
                    actions.onOpenUsageAccess,
                    Modifier.fillMaxWidth(),
                    AuraButtonStyle.Secondary,
                )
            }
        }

        AuraSectionLabel("Focus mode")
        AuraToggleRow(
            "Usage-limit nudges",
            "Enable focus nudges during your configured daily window.",
            state.focusModeEnabled,
            actions.onFocusModeEnabled,
            icon = AuraGlyph.History,
        )
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AuraText("Current status", style = Aura.type.bodyStrong, modifier = Modifier.weight(1f))
                    StatusPill(
                        if (!state.focusModeEnabled) "Off" else if (state.focusModeActive) "Active now" else "Outside window",
                        if (!state.focusModeEnabled) StatusKind.Neutral else if (state.focusModeActive) StatusKind.Positive else StatusKind.Info,
                    )
                }
                AuraText("Optional daily window · 24-hour time", style = Aura.type.caption, color = c.textSecondary)
                AuraTextField(start, { start = it }, "Focus window start", placeholder = "09:00")
                AuraTextField(end, { end = it }, "Focus window end", placeholder = "17:00")
                AuraButton(
                    "Save focus window",
                    { actions.onSaveWindow(start, end) },
                    Modifier.fillMaxWidth(),
                    AuraButtonStyle.Secondary,
                )
            }
        }
    }
}

// ───────────────────────── Privacy & Permissions ─────────────────────────

@Composable
fun AuraPrivacyPermissionsScreen(
    permissions: List<PermissionItem>,
    onOpen: (PermissionId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onPrivacyControls: (() -> Unit)? = null,
    onPermissionLog: (() -> Unit)? = null,
) {
    AuraScreen(title = "Privacy & Permissions", subtitle = "Manage your data and permissions.", onBack = onBack, modifier = modifier) {
        permissions.forEach { p ->
            val s = p.id.spec()
            val (label, kind) = when (p.status) {
                PermissionStatus.Granted -> "Enabled" to StatusKind.Positive
                PermissionStatus.NotGranted -> "Not enabled" to StatusKind.Neutral
                PermissionStatus.NeedsAttention -> "Needs attention" to StatusKind.Warning
                PermissionStatus.Unavailable -> "Unavailable" to StatusKind.Negative
            }
            AuraSettingsRow(s.glyph, s.title, s.why, onClick = { onOpen(p.id) }, value = label, status = kind)
        }
        if (onPrivacyControls != null) AuraSettingsRow(AuraGlyph.Lock, "Data & Privacy", "Manage your data", onClick = onPrivacyControls)
        if (onPermissionLog != null) AuraSettingsRow(AuraGlyph.History, "Permissions log", "View access history", onClick = onPermissionLog)
    }
}
