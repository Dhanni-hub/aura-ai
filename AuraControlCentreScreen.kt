package com.aura.ui.screens // TODO: change to your project's package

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
import com.aura.ui.components.AuraBackground
import com.aura.ui.components.AuraGlyph
import com.aura.ui.components.AuraIcon
import com.aura.ui.components.AuraIconTile
import com.aura.ui.components.AuraLogo
import com.aura.ui.components.AuraSectionLabel
import com.aura.ui.components.AuraSettingsRow
import com.aura.ui.components.AuraText
import com.aura.ui.components.GlassSurface
import com.aura.ui.components.StatusKind
import com.aura.ui.components.auraClickable
import com.aura.ui.components.color
import com.aura.ui.model.AuraControlCentreState
import com.aura.ui.model.AuraDestination
import com.aura.ui.model.AuraReadiness
import com.aura.ui.theme.Aura
import com.aura.ui.theme.AuraDims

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
        RowDef(AuraDestination.VoiceActivation, AuraGlyph.Hotword, "Voice & Activation", "Hotword, Tap to Talk, Volume"),
    )),
    SectionDef("Display & appearance", listOf(
        RowDef(AuraDestination.Appearance, AuraGlyph.Display, "Display & Appearance", "Theme, transparency, edge glow, text size"),
    )),
    SectionDef("Privacy & permissions", listOf(
        RowDef(AuraDestination.Overlay, AuraGlyph.Overlay, "Display over other apps", "Show Aura over your current screen"),
        RowDef(AuraDestination.Accessibility, AuraGlyph.Access, "Accessibility Service", "Screen reading and volume activation"),
        RowDef(AuraDestination.Permissions, AuraGlyph.Shield, "Privacy & Permissions", "Microphone, access and privacy controls"),
    )),
    SectionDef("Companion", listOf(
        RowDef(AuraDestination.Companion, AuraGlyph.Companion, "Companion Mode", "Keep Aura listening and ready"),
    )),
    SectionDef("Memory & automations", listOf(
        RowDef(AuraDestination.Memory, AuraGlyph.Memory, "Memory & Context", "Personalization and history"),
        RowDef(AuraDestination.Automations, AuraGlyph.Bolt, "Automations", "Routines and smart triggers"),
    )),
    SectionDef("About & support", listOf(
        RowDef(AuraDestination.About, AuraGlyph.Info, "About & Support", "Version, help, privacy policy"),
    )),
    SectionDef("Coming later", listOf(
        RowDef(AuraDestination.LlmSettings, AuraGlyph.Wave, "AI model", "Choose your preferred AI model", planned = true),
    )),
)

/**
 * Main app screen. Intentionally has NO talk button: summoning happens through the user's chosen
 * activation method, and conversation happens in the overlay.
 */
@Composable
fun AuraControlCentreScreen(
    state: AuraControlCentreState,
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
                AuraLogo(size = 40.dp, glow = false)
                Column {
                    AuraText("AURA", style = Aura.type.wordmarkSmall)
                    AuraText("Local AI. Private. Always.", style = Aura.type.caption, color = c.textSecondary)
                }
            }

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
