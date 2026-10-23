package com.aura.ui.redesign.components // TODO: change to your project's package

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraDims

/** Soft tinted glyph tile. Flat on purpose – gradients and borders are reserved for glass and primary actions. */
@Composable
fun AuraIconTile(glyph: AuraGlyph, modifier: Modifier = Modifier, tileSize: Dp = 40.dp) {
    val c = Aura.colors
    Box(
        modifier.size(tileSize).clip(RoundedCornerShape(tileSize * 0.28f)).background(c.selectedFill),
        contentAlignment = Alignment.Center,
    ) { AuraIcon(glyph, tint = c.accentText, iconSize = tileSize * 0.52f) }
}

/** A settings row is its own panel normally, and a flat hairline-separated row inside an [AuraGroup]. */
@Composable
internal fun AuraRowSurface(
    modifier: Modifier,
    dividerInset: Dp,
    inner: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (LocalAuraGroup.current) {
        Box(modifier.fillMaxWidth().auraRowDivider(dividerInset).then(inner), content = content)
    } else {
        GlassSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM), inner = inner, content = content)
    }
}

/** Navigation row: icon · title · description · optional state · chevron. */
@Composable
fun AuraSettingsRow(
    icon: AuraGlyph,
    title: String,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    status: StatusKind? = null,
) {
    val c = Aura.colors
    AuraRowSurface(modifier, dividerInset = 66.dp, inner = Modifier.auraClickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIconTile(icon, tileSize = 36.dp)
            Column(Modifier.weight(1f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                if (description != null) AuraText(description, style = Aura.type.caption, color = c.textSecondary)
            }
            if (value != null) {
                AuraText(value, style = Aura.type.caption, color = status?.color() ?: c.textSecondary, align = TextAlign.End)
            }
            AuraIcon(AuraGlyph.Chevron, tint = c.textMuted, iconSize = 16.dp)
        }
    }
}

/** Row whose whole surface toggles; the switch inside is visual only (single TalkBack node). */
@Composable
fun AuraToggleRow(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: AuraGlyph? = null,
    enabled: Boolean = true,
) {
    val c = Aura.colors
    AuraRowSurface(
        modifier,
        dividerInset = if (icon != null) 66.dp else 14.dp,
        inner = Modifier.auraToggleable(checked, enabled, Role.Switch, onCheckedChange),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) AuraIconTile(icon, tileSize = 36.dp)
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.6f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                if (description != null) AuraText(description, style = Aura.type.caption, color = c.textSecondary)
            }
            AuraSwitch(checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

/**
 * Permission row. [statusText] is what the row says about the REAL state; the action button is shown only
 * when there is something the user can actually do.
 */
@Composable
fun AuraPermissionRow(
    icon: AuraGlyph,
    title: String,
    description: String,
    tag: String?,
    statusText: String,
    statusKind: StatusKind,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    GlassSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIconTile(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AuraText(title, style = Aura.type.bodyStrong, modifier = Modifier.weight(1f, fill = false))
                    if (tag != null) {
                        Spacer(Modifier.width(8.dp))
                        AuraText(tag, style = Aura.type.caption, color = c.textMuted)
                    }
                }
                AuraText(description, style = Aura.type.caption, color = c.textSecondary)
                Spacer(Modifier.size(4.dp))
                StatusPill(statusText, statusKind)
            }
            if (actionLabel != null) {
                AuraButton(actionLabel, onAction, Modifier.heightIn(min = 44.dp), style = AuraButtonStyle.Secondary)
            }
        }
    }
}

/** Single-select option (activation mode). Disabled options say why instead of silently greying out. */
@Composable
fun AuraActivationOption(
    icon: AuraGlyph,
    title: String,
    description: String,
    note: String?,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    unavailableText: String = "Not available on this device",
) {
    val c = Aura.colors
    GlassSurface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AuraDims.radiusM),
        selected = selected,
        inner = Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraIconTile(icon, Modifier.alpha(if (enabled) 1f else 0.5f))
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.7f)) {
                AuraText(title, style = Aura.type.bodyStrong)
                AuraText(description, style = Aura.type.caption, color = c.textSecondary)
                if (!enabled) AuraText(unavailableText, style = Aura.type.caption, color = c.warning)
                else if (note != null) AuraText(note, style = Aura.type.caption, color = c.textMuted)
            }
            AuraRadio(selected)
        }
    }
}

/** Pill-style segmented control (theme: System / Light / Dark, text size, …). */
@Composable
fun AuraSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aura.colors
    GlassSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(AuraDims.radiusM)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { i, label ->
                val sel = i == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (sel) Modifier.background(c.accentBrush) else Modifier)
                        .selectable(selected = sel, role = Role.RadioButton, onClick = { onSelect(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    AuraText(label, style = Aura.type.label, color = if (sel) c.onAccent else c.textSecondary, align = TextAlign.Center)
                }
            }
        }
    }
}
