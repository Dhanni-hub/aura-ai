package com.aura.ui.redesign.screens // TODO: change to your project's package

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.components.AuraActivationOption
import com.aura.ui.redesign.components.AuraAppIcon
import com.aura.ui.redesign.components.AuraBackground
import com.aura.ui.redesign.components.AuraButton
import com.aura.ui.redesign.components.AuraGlyph
import com.aura.ui.redesign.components.AuraIconTile
import com.aura.ui.redesign.components.AuraPermissionRow
import com.aura.ui.redesign.components.AuraScreen
import com.aura.ui.redesign.components.AuraSettingsRow
import com.aura.ui.redesign.components.AuraText
import com.aura.ui.redesign.components.AuraTextButton
import com.aura.ui.redesign.components.AuraWordmark
import com.aura.ui.redesign.components.AuraWaveform
import com.aura.ui.redesign.components.GlassSurface
import com.aura.ui.redesign.components.StatusKind
import com.aura.ui.redesign.components.WaveStyle
import com.aura.ui.redesign.components.rememberAuraReducedMotion
import com.aura.ui.redesign.model.ActivationMethod
import com.aura.ui.redesign.model.AuraDocument
import com.aura.ui.redesign.model.PermissionId
import com.aura.ui.redesign.model.PermissionItem
import com.aura.ui.redesign.model.PermissionStatus
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraDims

// Product copy lives here so it can be reviewed in one place and moved to strings.xml.
// VERIFY every claim against real behaviour before shipping – especially "stays on your device"
// once any cloud model provider exists (see the LLM Settings page, which is design-only for now).
private object Copy {
    const val TAGLINE = "Your AI companion.\nAlways with you."
    const val INTRO = "Meet Aura, your personal AI companion for voice interaction, screen understanding, personal knowledge, and everyday assistance."
}

// ───────────────────────── Splash ─────────────────────────

/** Show for as long as app init really takes – do not add an artificial delay. */
@Composable
fun AuraSplashScreen(modifier: Modifier = Modifier) {
    val reduced = rememberAuraReducedMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, if (reduced) snap<Float>() else tween<Float>(450))
    AuraBackground(modifier) {
        Column(
            Modifier.fillMaxSize().alpha(a),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AuraAppIcon(size = 112.dp)
            Spacer(Modifier.height(24.dp))
            AuraWordmark(text = "AURA")
            Spacer(Modifier.height(8.dp))
            AuraText("Local AI. Private. Always.", style = Aura.type.body, color = Aura.colors.textSecondary)
        }
    }
}

// ───────────────────────── Welcome ─────────────────────────

@Composable
fun AuraWelcomeScreen(
    onGetStarted: () -> Unit,
    onOpenDocument: (AuraDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    AuraBackground(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp))
                AuraAppIcon(size = 96.dp)
                Spacer(Modifier.height(12.dp))
                AuraWordmark()
                Spacer(Modifier.height(12.dp))
                AuraText("Local AI. Private. Always.", style = Aura.type.caption, color = c.textMuted)
                Spacer(Modifier.height(8.dp))
                AuraText(Copy.TAGLINE, style = Aura.type.display, align = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                AuraText(Copy.INTRO, style = Aura.type.body, color = c.textSecondary, align = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                AuraWaveform(style = WaveStyle.Ambient, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CapabilityRow(AuraGlyph.Mic, "Voice & text", "Talk or type – whichever suits the moment")
                    CapabilityRow(AuraGlyph.Eye, "Understands your screen", "Get help with what you're looking at")
                    CapabilityRow(AuraGlyph.Memory, "Memory & automations", "Remember what matters and handle routines")
                    CapabilityRow(AuraGlyph.Shield, "Privacy first", "You choose what Aura can access")
                }
                Spacer(Modifier.height(16.dp))
                AuraText("Aura documentation", style = Aura.type.heading, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                DocumentationRow(
                    AuraGlyph.Info, "About Aura AI", "What Aura does and how to get started",
                    onClick = { onOpenDocument(AuraDocument.AboutAura) },
                )
                DocumentationRow(
                    AuraGlyph.Doc, "Developer Documentation / README", "Project overview and implementation notes",
                    onClick = { onOpenDocument(AuraDocument.DeveloperDocumentation) },
                )
                DocumentationRow(
                    AuraGlyph.Shield, "Privacy Policy", "Open the policy when it is included",
                    onClick = { onOpenDocument(AuraDocument.PrivacyPolicy) },
                )
                DocumentationRow(
                    AuraGlyph.Doc, "Terms of Service", "Open the terms when they are included",
                    onClick = { onOpenDocument(AuraDocument.TermsOfService) },
                )
            }
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AuraButton("Continue to Aura Settings", onGetStarted, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun DocumentationRow(
    icon: AuraGlyph,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    AuraSettingsRow(icon, title, description, onClick)
}

@Composable
private fun CapabilityRow(icon: AuraGlyph, title: String, description: String) {
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AuraIconTile(icon, tileSize = 40.dp)
            Column(Modifier.weight(1f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                AuraText(description, style = Aura.type.caption, color = Aura.colors.textSecondary)
            }
        }
    }
}

// ───────────────────────── Permission setup ─────────────────────────

internal class PermissionSpec(
    val glyph: AuraGlyph,
    val title: String,
    val why: String,
    val required: Boolean,
    val allowLabel: String,
)

internal fun PermissionId.spec() = when (this) {
    PermissionId.Microphone -> PermissionSpec(AuraGlyph.Mic, "Microphone", "For voice commands and conversation.", true, "Allow")
    PermissionId.Overlay -> PermissionSpec(AuraGlyph.Overlay, "Display over other apps", "Show Aura over your current screen.", true, "Allow")
    PermissionId.Accessibility -> PermissionSpec(AuraGlyph.Access, "Accessibility Service", "Read supported on-screen content and enable supported accessibility shortcuts.", false, "Enable")
    PermissionId.UsageAccess -> PermissionSpec(AuraGlyph.History, "Usage access", "Only for features that need to know which app is open.", false, "Enable")
}

/**
 * [permissions] must reflect Android's REAL state, re-read when the user returns from system settings
 * (e.g. on ON_RESUME). Nothing here assumes a grant succeeded.
 * "Required" vs "Optional" is set in [spec] above – adjust if your feature set differs.
 */
@Composable
fun AuraPermissionSetupScreen(
    permissions: List<PermissionItem>,
    onRequest: (PermissionId) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    val missingRequired = permissions.any { it.id.spec().required && it.status != PermissionStatus.Granted }
    AuraScreen(
        title = "Permissions",
        subtitle = "To give you the best experience, Aura needs a few permissions. You can change these anytime in Settings.",
        onBack = onBack,
        modifier = modifier,
        footer = {
            if (missingRequired) {
                AuraText(
                    "Some required permissions are not enabled yet.",
                    style = Aura.type.caption, color = c.warning, align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
            }
            AuraButton("Continue", onContinue, Modifier.fillMaxWidth())
            AuraTextButton("Skip for now", onSkip, Modifier.align(Alignment.CenterHorizontally))
        },
    ) {
        permissions.forEach { item ->
            val s = item.id.spec()
            val (statusText, kind, action) = when (item.status) {
                PermissionStatus.Granted -> Triple("Enabled", StatusKind.Positive, null)
                PermissionStatus.NotGranted -> Triple("Not enabled", StatusKind.Neutral, s.allowLabel)
                PermissionStatus.NeedsAttention -> Triple("Needs attention", StatusKind.Warning, "Review")
                PermissionStatus.Unavailable -> Triple("Unavailable on this device", StatusKind.Negative, null)
            }
            AuraPermissionRow(
                icon = s.glyph,
                title = s.title,
                description = s.why,
                tag = if (s.required) "Required" else "Optional",
                statusText = statusText,
                statusKind = kind,
                actionLabel = action,
                onAction = { onRequest(item.id) },
            )
        }
    }
}

// ───────────────────────── Activation mode ─────────────────────────

/**
 * [available] = the methods your build can truly deliver. Anything missing renders as unavailable,
 * so the UI never offers an activation path the runtime can't honour.
 */
@Composable
fun AuraActivationModeScreen(
    selected: ActivationMethod?,
    available: Set<ActivationMethod>,
    onSelect: (ActivationMethod) -> Unit,
    onContinue: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    AuraScreen(
        title = "Choose your mode",
        subtitle = "How would you like to activate Aura?",
        onBack = onBack,
        modifier = modifier,
        footer = {
            AuraButton("Continue", onContinue, Modifier.fillMaxWidth(), enabled = selected != null)
            AuraText(
                "You can change this anytime in Settings.",
                style = Aura.type.caption, color = Aura.colors.textMuted, align = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        },
    ) {
        AuraActivationOption(
            icon = AuraGlyph.Hotword, title = "Hey Aura", description = "Use your voice (hotword)",
            note = "Listens for the wake phrase using the microphone.",
            selected = selected == ActivationMethod.Hotword, enabled = ActivationMethod.Hotword in available,
            onSelect = { onSelect(ActivationMethod.Hotword) },
        )
        AuraActivationOption(
            icon = AuraGlyph.Tap, title = "Tap to Talk", description = "Press the floating button",
            note = "Needs Display over other apps.",
            selected = selected == ActivationMethod.TapToTalk, enabled = ActivationMethod.TapToTalk in available,
            onSelect = { onSelect(ActivationMethod.TapToTalk) },
        )
    }
}
