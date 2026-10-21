package com.aura.ui.redesign.screens // TODO: change to your project's package

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.AuraBackground
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraAppIcon
import com.aura.ui.redesign.components.AuraIcon
import com.aura.ui.redesign.components.AuraIconTile
import com.aura.ui.redesign.components.AuraSectionLabel
import com.aura.ui.redesign.components.AuraSettingsRow
import com.aura.ui.redesign.components.AuraText
import com.aura.ui.redesign.components.GlassSurface
import com.aura.ui.redesign.components.StatusKind
import com.aura.ui.redesign.components.auraClickable
import com.aura.ui.redesign.components.color
import com.aura.ui.redesign.model.AuraControlCentreState
import com.aura.ui.redesign.model.AuraDestination
import com.aura.ui.redesign.model.AuraReadiness
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraDims

private class RowDef(
    val dest: AuraDestination,
    val glyph: AuraGlyph,
    val title: String,
    val description: String,
    val planned: Boolean = false,
)

private class SectionDef(val title: String, val rows: List<RowDef>)

private val Sections = listOf(
    SectionDef("Voice & activation", listOf(
        RowDef(AuraDestination.VoiceActivation, AuraGlyph.Hotword, "Voice & Activation", "Hotword and Tap to Talk"),
    )),
    SectionDef("Display & appearance", listOf(
        RowDef(AuraDestination.Appearance, AuraGlyph.Display, "Display & Appearance", "Theme, transparency, edge glow, text size"),
    )),
    SectionDef("Privacy & permissions", listOf(
        RowDef(AuraDestination.Overlay, AuraGlyph.Overlay, "Display over other apps", "Show Aura over your current screen"),
        RowDef(AuraDestination.Accessibility, AuraGlyph.Access, "Accessibility Service", "Screen reading and accessibility features"),
        RowDef(AuraDestination.Permissions, AuraGlyph.Shield, "Privacy & Permissions", "Microphone, access and privacy controls"),
    )),
    SectionDef("Usage & focus", listOf(
        RowDef(AuraDestination.UsageFocus, AuraGlyph.History, "Usage & Focus", "Usage access and focus-mode nudges"),
    )),
    SectionDef("Follow-through", listOf(
        RowDef(AuraDestination.FollowThrough, AuraGlyph.History, "Tasks", "Review and follow through on saved tasks"),
        RowDef(AuraDestination.CompletedTasks, AuraGlyph.History, "Completed tasks", "Review tasks you have completed"),
    )),
    SectionDef("Companion", listOf(
        RowDef(AuraDestination.Companion, AuraGlyph.Companion, "Companion Mode", "Keep Aura listening and ready"),
    )),
    SectionDef("Memory & automations", listOf(
        RowDef(AuraDestination.Memory, AuraGlyph.Memory, "Memory & Context", "Personalization and history"),
        RowDef(AuraDestination.Automations, AuraGlyph.Bolt, "Automations", "Routines and smart triggers"),
    )),
    SectionDef("About & support", listOf(
        RowDef(AuraDestination.About, AuraGlyph.Info, "About & Support", "Version and product information"),
    )),
    SectionDef("Coming later", listOf(
        RowDef(AuraDestination.LlmSettings, AuraGlyph.Wave, "AI model", "Choose your preferred AI model", planned = true),
    )),
)

/**
 * Main app screen with a compact Tap to Talk entry point into the production activation pipeline.
 */
@Composable
fun AuraControlCentreScreen(
    state: AuraControlCentreState,
    onStartListening: () -> Unit,
    onNavigate: (AuraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    AuraBackground(modifier) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(AuraDims.m),
        ) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AuraAppIcon(size = 48.dp)
                Column {
                    AuraText("AURA", style = Aura.type.wordmarkSmall)
                    AuraText("Local AI. Private. Always.", style = Aura.type.caption, color = c.textSecondary)
                }
            }

            TalkToAuraCard(onStartListening)
            ReadinessCard(state, onNavigate)

            Sections.forEach { section ->
                val visible = section.rows.filter { state.rows[it.dest]?.visible != false }
                if (visible.isNotEmpty()) {
                    AuraSectionLabel(section.title)
                    visible.forEach { def ->
                        val info = state.rows[def.dest]
                        AuraSettingsRow(
                            icon = def.glyph,
                            title = def.title,
                            description = def.description,
                            onClick = { onNavigate(def.dest) },
                            value = if (def.planned) "Planned" else info?.value,
                            status = when {
                                def.planned -> StatusKind.Info
                                info?.statusPositive == true -> StatusKind.Positive
                                info?.statusPositive == false -> StatusKind.Warning
                                else -> null
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun TalkToAuraCard(onStartListening: () -> Unit) {
    val c = Aura.colors
    GlassSurface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusL),
        strong = true,
        selected = true,
        inner = Modifier.auraClickable(role = Role.Button, onClick = onStartListening),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIconTile(AuraGlyph.Mic)
            Column(Modifier.weight(1f)) {
                AuraText("Tap to Talk", style = Aura.type.bodyStrong, color = c.accentText)
                AuraText("Start a voice command", style = Aura.type.caption, color = c.textSecondary)
            }
            AuraIcon(AuraGlyph.Chevron, tint = c.accentText, iconSize = 18.dp)
        }
    }
}

@Composable
private fun ReadinessCard(state: AuraControlCentreState, onNavigate: (AuraDestination) -> Unit) {
    val c = Aura.colors
    val (title, kind) = when (state.readiness) {
        AuraReadiness.Ready -> "Aura is ready" to StatusKind.Positive
        AuraReadiness.NeedsSetup -> "Setup needed" to StatusKind.Warning
        AuraReadiness.Paused -> "Aura is paused" to StatusKind.Neutral
    }
    val tappable = state.readiness == AuraReadiness.NeedsSetup
    GlassSurface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusL),
        strong = true,
        selected = state.readiness == AuraReadiness.Ready,
        inner = if (tappable) Modifier.auraClickable(role = Role.Button) { onNavigate(AuraDestination.Permissions) } else Modifier,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIconTile(AuraGlyph.Wave)
            Column(Modifier.weight(1f)) {
                AuraText(title, style = Aura.type.heading, color = if (kind == StatusKind.Neutral) c.textPrimary else kind.color())
                AuraText(state.readinessDetail, style = Aura.type.caption, color = c.textSecondary)
            }
            if (tappable) AuraIcon(AuraGlyph.Chevron, tint = c.textMuted, iconSize = 18.dp)
        }
    }
}
