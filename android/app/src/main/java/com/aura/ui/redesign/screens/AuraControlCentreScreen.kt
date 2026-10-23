package com.aura.ui.redesign.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.AuraAppIcon
import com.aura.ui.redesign.components.AuraBackground
import com.aura.ui.redesign.components.AuraGlass
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraGroup
import com.aura.ui.redesign.components.AuraIcon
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

/** Settings tab. One grouped surface per section; the same destinations and callbacks as before. */
private val SettingsSections = listOf(
    SectionDef("Voice & assistant", listOf(
        RowDef(AuraDestination.VoiceActivation, AuraGlyph.Hotword, "Voice & Activation", "Hotword and Tap to Talk"),
        RowDef(AuraDestination.Companion, AuraGlyph.Companion, "Companion Mode", "Keep Aura listening and ready"),
    )),
    SectionDef("Tasks & memory", listOf(
        RowDef(AuraDestination.FollowThrough, AuraGlyph.Check, "Tasks", "Review and follow through on saved tasks"),
        RowDef(AuraDestination.CompletedTasks, AuraGlyph.History, "Completed tasks", "Tasks you have finished"),
        RowDef(AuraDestination.Memory, AuraGlyph.Memory, "Memory & Context", "Personalization and history"),
        RowDef(AuraDestination.Automations, AuraGlyph.Bolt, "Automations", "Routines and smart triggers"),
    )),
    SectionDef("Privacy & access", listOf(
        RowDef(AuraDestination.Overlay, AuraGlyph.Overlay, "Display over other apps", "Show Aura over your current screen"),
        RowDef(AuraDestination.Accessibility, AuraGlyph.Access, "Accessibility Service", "Screen reading and accessibility features"),
        RowDef(AuraDestination.Permissions, AuraGlyph.Shield, "Privacy & Permissions", "Microphone, access and privacy controls"),
        RowDef(AuraDestination.UsageFocus, AuraGlyph.History, "Usage & Focus", "Usage access and focus-mode nudges"),
    )),
    SectionDef("Appearance", listOf(
        RowDef(AuraDestination.Appearance, AuraGlyph.Display, "Display & Appearance", "Theme, transparency, edge glow, text size"),
    )),
    SectionDef("About", listOf(
        RowDef(AuraDestination.About, AuraGlyph.Info, "About & Support", "Version and product information"),
        RowDef(AuraDestination.LlmSettings, AuraGlyph.Wave, "AI model", "Choose your preferred AI model", planned = true),
    )),
)

/** Home tab "at a glance" rows – a subset of the settings destinations, no new behaviour. */
private val GlanceRows = listOf(
    RowDef(AuraDestination.FollowThrough, AuraGlyph.Check, "Tasks", "Review and follow through on saved tasks"),
    RowDef(AuraDestination.Companion, AuraGlyph.Companion, "Companion Mode", "Keep Aura listening and ready"),
    RowDef(AuraDestination.Memory, AuraGlyph.Memory, "Memory & Context", "Personalization and history"),
)

private enum class HomeTab { Home, Settings }

/**
 * Aura home. Tap to Talk is the single obvious action; a floating glass bar switches Home / Tasks / Settings.
 * Content stays on solid, readable surfaces – glass is used only for the navigation bar.
 * Same signature and callbacks as before: onStartListening is the production activation entry point.
 */
@Composable
fun AuraControlCentreScreen(
    state: AuraControlCentreState,
    onStartListening: () -> Unit,
    onNavigate: (AuraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.Home) }
    val c = Aura.colors
    AuraBackground(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(AuraDims.m),
        ) {
            HomeHeader(state)
            if (tab == HomeTab.Home) {
                if (state.readiness == AuraReadiness.NeedsSetup) SetupBanner(state) { onNavigate(AuraDestination.Permissions) }
                TalkHero(state, onStartListening)
                AuraSectionLabel("At a glance")
                AuraGroup { GlanceRows.forEach { row(it, state, onNavigate) } }
            } else {
                SettingsSections.forEach { section ->
                    val visible = section.rows.filter { state.rows[it.dest]?.visible != false }
                    if (visible.isNotEmpty()) {
                        AuraSectionLabel(section.title)
                        AuraGroup { visible.forEach { row(it, state, onNavigate) } }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }

        // keep list content readable where it scrolls under the floating bar
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(132.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.bgBottom.copy(alpha = 0.94f)))),
        )
        AuraGlassNavBar(
            selected = tab,
            onHome = { tab = HomeTab.Home },
            onTasks = { onNavigate(AuraDestination.FollowThrough) },
            onSettings = { tab = HomeTab.Settings },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun row(def: RowDef, state: AuraControlCentreState, onNavigate: (AuraDestination) -> Unit) {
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

@Composable
private fun HomeHeader(state: AuraControlCentreState) {
    val c = Aura.colors
    val (label, kind) = when (state.readiness) {
        AuraReadiness.Ready -> "Ready" to StatusKind.Positive
        AuraReadiness.NeedsSetup -> "Setup needed" to StatusKind.Warning
        AuraReadiness.Paused -> "Paused" to StatusKind.Neutral
    }
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AuraAppIcon(size = 44.dp)
        Column(Modifier.weight(1f)) {
            AuraText("Aura", style = Aura.type.largeTitle)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // The dot and word only ever reflect the real readiness the host computed.
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (kind == StatusKind.Neutral) c.textMuted else kind.color()))
                AuraText(label, style = Aura.type.caption, color = c.textPrimary)
            }
            // Real runtime detail from the host (e.g. what the wake word is doing). Setup problems get their own banner.
            if (state.readiness != AuraReadiness.NeedsSetup && state.readinessDetail.isNotBlank()) {
                AuraText(state.readinessDetail, style = Aura.type.caption, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun SetupBanner(state: AuraControlCentreState, onReview: () -> Unit) {
    val c = Aura.colors
    GlassSurface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusM),
        inner = Modifier.auraClickable(role = Role.Button, onClick = onReview),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIcon(AuraGlyph.Alert, tint = c.warning, iconSize = 22.dp)
            Column(Modifier.weight(1f)) {
                AuraText("Finish setup", style = Aura.type.bodyStrong)
                AuraText(state.readinessDetail, style = Aura.type.caption, color = c.textSecondary)
            }
            AuraIcon(AuraGlyph.Chevron, tint = c.textMuted, iconSize = 16.dp)
        }
    }
}

/** The one primary action. A confident pill, not a giant orb; works for every readiness state because the host decides what happens. */
@Composable
private fun TalkHero(state: AuraControlCentreState, onStartListening: () -> Unit) {
    val c = Aura.colors
    val shape = RoundedCornerShape(AuraDims.radiusXL)
    val activation = state.rows[AuraDestination.VoiceActivation]?.value
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .heightIn(min = 64.dp)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(c.cyan, c.blue)))
                .drawBehind {
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent), endY = size.height * 0.55f))
                }
                .auraClickable(role = Role.Button, onClick = onStartListening)
                .semantics { contentDescription = "Tap to Talk. Start a voice command" }
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AuraIcon(AuraGlyph.Mic, tint = c.onAccent, iconSize = 24.dp, strokeWidth = 2f)
            Spacer(Modifier.size(10.dp))
            AuraText("Tap to Talk", style = Aura.type.button, color = c.onAccent)
        }
        if (!activation.isNullOrBlank()) {
            AuraText("Activation: $activation", style = Aura.type.caption, color = c.textSecondary, align = TextAlign.Center)
        }
    }
}

/** Floating glass navigation: Home · Tasks · Settings. 52dp-tall targets, labels always visible, selected state announced. */
@Composable
private fun AuraGlassNavBar(
    selected: HomeTab,
    onHome: () -> Unit,
    onTasks: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuraGlass(modifier, shape = RoundedCornerShape(AuraDims.radiusXL + 4.dp)) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NavItem("Home", AuraGlyph.Wave, selected == HomeTab.Home, onHome)
            NavItem("Tasks", AuraGlyph.Check, false, onTasks)
            NavItem("Settings", AuraGlyph.Gear, selected == HomeTab.Settings, onSettings)
        }
    }
}

@Composable
private fun NavItem(label: String, glyph: AuraGlyph, selected: Boolean, onClick: () -> Unit) {
    val c = Aura.colors
    val tint = if (selected) c.accentText else c.textSecondary
    Column(
        Modifier
            .widthIn(min = 88.dp)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(AuraDims.radiusL))
            .background(if (selected) c.selectedFill else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AuraIcon(glyph, tint = tint, iconSize = 22.dp)
        AuraText(label, style = Aura.type.caption, color = tint, maxLines = 1)
    }
}
