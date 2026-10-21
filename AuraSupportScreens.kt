package com.aura.ui.screens // TODO: change to your project's package

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aura.ui.components.AuraButton
import com.aura.ui.components.AuraButtonStyle
import com.aura.ui.components.AuraGlyph
import com.aura.ui.components.AuraIconButton
import com.aura.ui.components.AuraLogo
import com.aura.ui.components.AuraMenuAction
import com.aura.ui.components.AuraOverflowMenu
import com.aura.ui.components.AuraRadioRow
import com.aura.ui.components.AuraScreen
import com.aura.ui.components.AuraSectionLabel
import com.aura.ui.components.AuraSettingsRow
import com.aura.ui.components.AuraSlider
import com.aura.ui.components.AuraStateMessage
import com.aura.ui.components.AuraSwitch
import com.aura.ui.components.AuraText
import com.aura.ui.components.AuraTextField
import com.aura.ui.components.AuraValueRow
import com.aura.ui.components.AuraWaveform
import com.aura.ui.components.AuraWordmark
import com.aura.ui.components.GlassSurface
import com.aura.ui.components.StatusKind
import com.aura.ui.components.StatusPill
import com.aura.ui.components.WaveStyle
import com.aura.ui.components.auraClickable
import com.aura.ui.model.AuraAboutActions
import com.aura.ui.model.AuraAboutState
import com.aura.ui.model.AuraAutomationsHubState
import com.aura.ui.model.AuraDestination
import com.aura.ui.model.AuraListActions
import com.aura.ui.model.AuraListItem
import com.aura.ui.model.AuraListState
import com.aura.ui.model.AuraMemoryHubState
import com.aura.ui.model.AuraScreenReadingActions
import com.aura.ui.model.AuraScreenReadingState
import com.aura.ui.model.ScreenReadAction
import com.aura.ui.model.ScreenReadStatus
import com.aura.ui.theme.Aura
import com.aura.ui.theme.AuraDims
import androidx.compose.ui.semantics.Role

// ───────────────────────── About & Support ─────────────────────────

@Composable
fun AuraAboutScreen(
    state: AuraAboutState,
    actions: AuraAboutActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    AuraScreen(title = "About & Support", onBack = onBack, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AuraLogo(size = 88.dp)
            AuraWordmark()
            if (state.versionName != null) AuraText("Version ${state.versionName}", style = Aura.type.caption, color = c.textSecondary)
            AuraText("Local AI. Private. Always.", style = Aura.type.caption, color = c.textMuted)
        }
        // A row appears only when its destination really exists – no invented links or contacts.
        actions.onAbout?.let { AuraSettingsRow(AuraGlyph.Info, "About Aura", null, it) }
        actions.onHelp?.let { AuraSettingsRow(AuraGlyph.Help, "Help & FAQ", null, it) }
        actions.onContact?.let { AuraSettingsRow(AuraGlyph.Mail, "Contact Support", null, it) }
        actions.onTerms?.let { AuraSettingsRow(AuraGlyph.Doc, "Terms of Service", null, it) }
        actions.onPrivacyPolicy?.let { AuraSettingsRow(AuraGlyph.Shield, "Privacy Policy", null, it) }
        actions.onFeedback?.let { AuraSettingsRow(AuraGlyph.Send, "Send Feedback", null, it) }
    }
}

// ───────────────────────── LLM settings (design-only, planned) ─────────────────────────

/**
 * Future feature. Everything on this page is disabled on purpose: no provider is connected,
 * no request is made, and there is nowhere to enter a key. It only fixes the layout and look.
 */
@Composable
fun AuraLlmSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = Aura.colors
    AuraScreen(
        title = "LLM Settings",
        subtitle = "Choose your preferred AI model and configure advanced options.",
        onBack = onBack,
        modifier = modifier,
    ) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM), selected = true) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Coming later", StatusKind.Info)
                AuraText("Provider selection isn't available yet. This page previews where it will live. No provider is connected.", style = Aura.type.caption, color = c.textSecondary)
            }
        }
        AuraSectionLabel("Model provider")
        listOf("Claude", "OpenAI", "Gemini", "Local LLM").forEach {
            AuraRadioRow(it, selected = false, onSelect = {}, description = "Planned", enabled = false)
        }

        AuraSectionLabel("Model settings")
        AuraValueRow("Model version", "Not configured", enabled = false)
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AuraText("Temperature", style = Aura.type.bodyStrong)
                AuraSlider(0.5f, {}, "Temperature (planned)", enabled = false, startLabel = "Precise", endLabel = "Creative")
            }
        }
        AuraValueRow("Max response length", "Not configured", enabled = false)
        AuraTextField("", {}, description = "System prompt (planned)", placeholder = "System prompt", enabled = false, singleLine = false)

        AuraSectionLabel("Planned options")
        AuraValueRow("Local or cloud", "Not configured", enabled = false)
        AuraValueRow("Fallback behavior", "Not configured", enabled = false)
        AuraValueRow("Data transfer preference", "Not configured", enabled = false)
        AuraButton("Test connection", {}, Modifier.fillMaxWidth(), AuraButtonStyle.Secondary, enabled = false)
    }
}

// ───────────────────────── Screen reading ─────────────────────────

@Composable
fun AuraScreenReadingScreen(
    state: AuraScreenReadingState,
    actions: AuraScreenReadingActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    var followUp by remember { mutableStateOf("") }
    val (pill, kind) = when (state.status) {
        ScreenReadStatus.Idle -> "Idle" to StatusKind.Neutral
        ScreenReadStatus.Reading -> "Reading…" to StatusKind.Info
        ScreenReadStatus.Ready -> "Ready" to StatusKind.Positive
        ScreenReadStatus.Unavailable -> "Unavailable" to StatusKind.Negative
        ScreenReadStatus.Blocked -> "Not read" to StatusKind.Warning
    }
    val ready = state.status == ScreenReadStatus.Ready && state.busyAction == null

    AuraScreen(
        title = "Screen Reading",
        subtitle = if (state.status == ScreenReadStatus.Reading) "Reading the current screen…" else null,
        onBack = onBack,
        modifier = modifier,
        footer = {
            if (state.status == ScreenReadStatus.Reading) {
                AuraButton("Stop", actions.onStop, Modifier.fillMaxWidth(), AuraButtonStyle.Secondary)
            } else if (state.status == ScreenReadStatus.Ready) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuraTextField(followUp, { followUp = it }, "Follow-up question", Modifier.weight(1f), placeholder = "Ask a follow-up…")
                    AuraIconButton(AuraGlyph.Send, "Send follow-up", { val t = followUp.trim(); if (t.isNotEmpty()) { actions.onFollowUp(t); followUp = "" } }, tint = c.accentText)
                }
            }
        },
    ) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        AuraText("Target app", style = Aura.type.caption, color = c.textSecondary)
                        AuraText(state.targetApp ?: "Unknown", style = Aura.type.bodyStrong)
                    }
                    StatusPill(pill, kind)
                }
                if (state.status == ScreenReadStatus.Reading) AuraWaveform(style = WaveStyle.Ambient)
                state.windowCount?.let { AuraText("Windows found: $it", style = Aura.type.caption, color = c.textSecondary) }
                state.elementCount?.let { AuraText("Text elements extracted: $it", style = Aura.type.caption, color = c.textSecondary) }
            }
        }

        if (state.status == ScreenReadStatus.Unavailable || state.status == ScreenReadStatus.Blocked) {
            AuraStateMessage(
                glyph = if (state.status == ScreenReadStatus.Blocked) AuraGlyph.Lock else AuraGlyph.Eye,
                title = if (state.status == ScreenReadStatus.Blocked) "This screen wasn't read" else "Screen content unavailable",
                body = state.detail,
                kind = if (state.status == ScreenReadStatus.Blocked) StatusKind.Warning else StatusKind.Negative,
            )
        }

        state.preview?.let { preview ->
            AuraSectionLabel("Extracted content")
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
                AuraText(preview, style = Aura.type.caption, color = c.textSecondary, maxLines = 8, modifier = Modifier.padding(14.dp))
            }
        }

        if (state.status == ScreenReadStatus.Ready || state.busyAction != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScreenReadAction.values().forEach { a ->
                    AuraButton(a.label, { actions.onAction(a) }, Modifier.weight(1f), AuraButtonStyle.Secondary, enabled = ready)
                }
            }
        }
        if (state.busyAction != null) AuraText("Working on “${state.busyAction.label}”…", style = Aura.type.caption, color = c.textSecondary)

        state.summary?.let { summary ->
            AuraSectionLabel("Result")
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM), selected = true) {
                AuraText(summary, style = Aura.type.body, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

// ───────────────────────── Generic list (memory, history, automations, privacy toggles) ─────────────────────────

@Composable
fun AuraListScreen(
    title: String,
    subtitle: String?,
    state: AuraListState,
    actions: AuraListActions,
    onBack: () -> Unit,
    emptyGlyph: AuraGlyph,
    modifier: Modifier = Modifier,
) {
    val canAdd = actions.onAdd != null && actions.addLabel != null && (state is AuraListState.Items || state is AuraListState.Empty)
    val addFooter: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        AuraButton(actions.addLabel ?: "Add", { actions.onAdd?.invoke() }, Modifier.fillMaxWidth())
    }
    AuraScreen(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        modifier = modifier,
        footer = if (canAdd) addFooter else null,
    ) {
        when (state) {
            is AuraListState.Loading -> AuraStateMessage(AuraGlyph.Wave, "Loading…")
            is AuraListState.Empty -> AuraStateMessage(emptyGlyph, "Nothing here yet", body = state.message)
            is AuraListState.Error -> AuraStateMessage(
                AuraGlyph.Alert, "Couldn't load this", body = state.message,
                actionLabel = "Try again", onAction = actions.onRetry, kind = StatusKind.Negative,
            )
            is AuraListState.Items -> state.items.forEach { AuraListItemRow(it, actions) }
        }
    }
}

@Composable
private fun AuraListItemRow(item: AuraListItem, actions: AuraListActions) {
    val c = Aura.colors
    val click = actions.onItemClick
    GlassSurface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusM),
        inner = if (click != null) Modifier.auraClickable(role = Role.Button) { click(item.id) } else Modifier,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                AuraText(item.title, style = Aura.type.bodyStrong)
                if (item.subtitle != null) AuraText(item.subtitle, style = Aura.type.caption, color = c.textSecondary)
                if (item.meta != null) AuraText(item.meta, style = Aura.type.caption, color = c.textMuted)
            }
            val toggle = actions.onToggle
            if (item.enabled != null && toggle != null) {
                AuraSwitch(item.enabled, onCheckedChange = { toggle(item.id, it) })
            }
            if (actions.menu.isNotEmpty()) {
                AuraOverflowMenu(actions.menu.map { m -> AuraMenuAction(m.label, m.destructive) { m.onClick(item.id) } })
            }
        }
    }
}

// ───────────────────────── Memory & Context hub ─────────────────────────

@Composable
fun AuraMemoryScreen(
    state: AuraMemoryHubState,
    onNavigate: (AuraDestination) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuraScreen(title = "Memory & Context", subtitle = "Aura remembers what matters (for your privacy and control).", onBack = onBack, modifier = modifier) {
        AuraSettingsRow(AuraGlyph.Access, "Personal Context", "Your preferences and goals", { onNavigate(AuraDestination.MemoryPersonalContext) }, value = state.personalContext)
        AuraSettingsRow(AuraGlyph.History, "Conversation History", "Keep recent chat history", { onNavigate(AuraDestination.MemoryHistory) }, value = state.history)
        AuraSettingsRow(AuraGlyph.Doc, "Saved Information", "Notes, facts and details", { onNavigate(AuraDestination.MemorySaved) }, value = state.saved)
        AuraSettingsRow(AuraGlyph.Lock, "Privacy Controls", "Manage what Aura remembers", { onNavigate(AuraDestination.MemoryPrivacy) }, value = state.privacy)
    }
}

// ───────────────────────── Automations hub ─────────────────────────

@Composable
fun AuraAutomationsScreen(
    state: AuraAutomationsHubState,
    onNavigate: (AuraDestination) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuraScreen(title = "Automations", subtitle = "Let Aura do more for you.", onBack = onBack, modifier = modifier) {
        AuraSettingsRow(AuraGlyph.Bolt, "Smart Triggers", "Time, location, device state", { onNavigate(AuraDestination.AutomationTriggers) }, value = state.triggers)
        AuraSettingsRow(AuraGlyph.Wave, "Custom Routines", "Multi-step actions", { onNavigate(AuraDestination.AutomationRoutines) }, value = state.routines)
        if (state.integrationsSupported) {
            AuraSettingsRow(AuraGlyph.Overlay, "App Integrations", "Connect your favorite apps", { onNavigate(AuraDestination.AutomationIntegrations) }, value = state.integrations)
        }
        AuraSettingsRow(AuraGlyph.History, "Automation History", "View recent activity", { onNavigate(AuraDestination.AutomationHistory) }, value = state.history)
    }
}
