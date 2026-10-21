package com.aura.ui.redesign.components // TODO: change to your project's package

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.theme.Aura
import com.aura.ui.redesign.theme.AuraDims
import kotlin.math.PI
import kotlin.math.sin

// ───────────────────────── Text (foundation only – no Material dependency) ─────────────────────────

@Composable
fun AuraText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Aura.type.body,
    color: Color = Aura.colors.textPrimary,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = align ?: TextAlign.Unspecified),
        maxLines = maxLines,
    )
}

// ───────────────────────── Motion ─────────────────────────

/**
 * 0f..1f looping phase. Returns a constant 0f (no running animation at all) when [running] is false
 * or the user enabled reduced motion. Read `.value` inside a draw lambda to avoid recomposition.
 */
@Composable
fun rememberAuraReducedMotion(): Boolean {
    val context = LocalContext.current
    val systemReducedMotion = remember(context) {
        val resolver = context.contentResolver
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f ||
            Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
    }
    return Aura.appearance.reducedMotion || systemReducedMotion
}

@Composable
fun rememberAuraPhase(periodMillis: Int, running: Boolean = true): State<Float> {
    val reduced = rememberAuraReducedMotion()
    if (!running || reduced) return remember { mutableStateOf(0f) }
    val t = rememberInfiniteTransition()
    return t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing)),
    )
}

// ───────────────────────── Press feedback ─────────────────────────

fun Modifier.auraClickable(enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val tint = Aura.colors.accentText.copy(alpha = 0.12f)
    Modifier
        .drawWithContent { drawContent(); if (pressed) drawRect(tint) }
        .clickable(interactionSource = src, indication = null, enabled = enabled, role = role, onClick = onClick)
}

fun Modifier.auraToggleable(value: Boolean, enabled: Boolean = true, role: Role = Role.Switch, onValueChange: (Boolean) -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val tint = Aura.colors.accentText.copy(alpha = 0.12f)
    Modifier
        .drawWithContent { drawContent(); if (pressed) drawRect(tint) }
        .toggleable(value = value, interactionSource = src, indication = null, enabled = enabled, role = role, onValueChange = onValueChange)
}

// ───────────────────────── Background / glass / edge glow ─────────────────────────

@Composable
fun AuraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Aura.colors
    val a = (if (c.isDark) 0.30f else 0.14f)
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom)))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(c.violet.copy(alpha = a), Color.Transparent), center = Offset(size.width * 0.5f, 0f), radius = size.width * 0.95f))
                drawRect(Brush.radialGradient(listOf(c.cyan.copy(alpha = a * 0.7f), Color.Transparent), center = Offset(size.width * 0.5f, size.height), radius = size.width * 0.95f))
            },
        content = content,
    )
}

/**
 * Translucent glass panel. [inner] is applied INSIDE the clip, so press feedback respects the rounded shape.
 * Opaque enough (see colour tokens) that text on it stays readable over any background.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AuraDims.radiusL),
    strong: Boolean = false,
    selected: Boolean = false,
    inner: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Aura.colors
    val borderBrush: Brush = if (selected) Brush.linearGradient(listOf(c.cyan, c.blue, c.violet)) else SolidColor(c.glassBorder)
    val elevated = if (c.isDark) Modifier else Modifier.shadow(5.dp, shape, ambientColor = c.shadow, spotColor = c.shadow)
    Box(
        modifier
            .then(elevated)
            .clip(shape)
            .background(if (strong) c.glassStrong else c.glass)
            .then(if (selected) Modifier.background(c.selectedFill) else Modifier)
            .border(if (selected) 1.5.dp else 1.dp, borderBrush, shape)
            .then(inner),
        content = content,
    )
}

/** Edge light for the summoned overlay. Strength comes from the user's Edge glow setting. */
@Composable
fun AuraGlowEdge(modifier: Modifier = Modifier, active: Boolean = true, state: AuraState? = null) {
    val c = Aura.colors
    val intensity = Aura.appearance.edgeGlow.coerceIn(0f, 1f)
    val phase = rememberAuraPhase(3600, running = active)
    val listening = state is AuraState.Listening ||
        (state is AuraState.CompanionActive && !state.paused)
    val audioLevel = when (state) {
        is AuraState.Listening -> state.levels?.maxOrNull() ?: 0f
        is AuraState.CompanionActive -> if (state.paused) 0f else state.levels?.maxOrNull() ?: 0f
        else -> 0f
    }
    val error = state is AuraState.Error
    val speaking = state is AuraState.Speaking
    val thinking = state is AuraState.Thinking || state is AuraState.ReadingScreen ||
        state is AuraState.ProcessingFile || state is AuraState.Executing
    val accent = when {
        error -> c.error
        speaking -> c.violet
        thinking -> c.blue
    state is AuraState.Offline -> c.textMuted
    else -> c.cyan
    }
    Canvas(modifier.fillMaxSize()) {
        val breathe = if (active) 0.82f + 0.18f * sin(phase.value * 2f * PI.toFloat()) else 0.82f
        val stateGain = when {
            error -> 0.45f
            listening -> 1.35f
            speaking -> 1.2f
            state is AuraState.Offline -> 0.55f
            state is AuraState.CompanionActive -> 0.9f
            thinking -> 0.9f
            else -> 0.8f
        }
        val a = (intensity * c.glowStrength * stateGain * (breathe + audioLevel * 0.35f)).coerceIn(0f, 1f)
        val w = size.width
        val h = size.height
        val edge = minOf(w, h) * 0.22f
        drawRect(Brush.verticalGradient(listOf(c.violet.copy(alpha = a * 0.55f), Color.Transparent), startY = 0f, endY = edge), size = Size(w, edge))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = a * 0.80f)), startY = h - edge, endY = h), topLeft = Offset(0f, h - edge), size = Size(w, edge))
        drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = a * 0.60f), Color.Transparent), startX = 0f, endX = edge), size = Size(edge, h))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, c.violet.copy(alpha = a * 0.60f)), startX = w - edge, endX = w), topLeft = Offset(w - edge, 0f), size = Size(edge, h))
        rotate(phase.value * 360f, center) {
            drawRoundRect(
                brush = Brush.sweepGradient(listOf(accent, c.blue, c.violet, c.cyan, accent), center),
                cornerRadius = CornerRadius(28.dp.toPx()),
                alpha = ((0.25f + 0.75f * intensity) * breathe * c.glowStrength * stateGain).coerceIn(0f, 1f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

// ───────────────────────── Buttons ─────────────────────────

enum class AuraButtonStyle { Primary, Secondary, Danger }

@Composable
fun AuraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AuraButtonStyle = AuraButtonStyle.Primary,
    enabled: Boolean = true,
) {
    val c = Aura.colors
    val shape = RoundedCornerShape(26.dp)
    val look: Modifier
    val textColor: Color
    when (style) {
        AuraButtonStyle.Primary -> { look = Modifier.background(c.accentBrush); textColor = c.onAccent }
        AuraButtonStyle.Secondary -> { look = Modifier.background(c.glass).border(1.dp, c.glassBorder, shape); textColor = c.accentText }
        AuraButtonStyle.Danger -> { look = Modifier.background(c.error.copy(alpha = 0.16f)).border(1.dp, c.error, shape); textColor = c.error }
    }
    Box(
        modifier
            .heightIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .then(look)
            .auraClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { AuraText(text, style = Aura.type.button, color = textColor, align = TextAlign.Center) }
}

@Composable
fun AuraTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = AuraDims.touchTarget).auraClickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { AuraText(text, style = Aura.type.bodyStrong, color = Aura.colors.accentText) }
}

@Composable
fun AuraIconButton(
    glyph: AuraGlyph,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Aura.colors.textSecondary,
) {
    Box(
        modifier
            .size(AuraDims.touchTarget)
            .clip(CircleShape)
            .auraClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { AuraIcon(glyph, tint = tint, iconSize = 22.dp) }
}

// ───────────────────────── Switch / radio ─────────────────────────

/** Pass `onCheckedChange = null` to render a purely visual switch inside a row that is already toggleable. */
@Composable
fun AuraSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Aura.colors
    val reduced = Aura.appearance.reducedMotion
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, if (reduced) snap<Dp>() else tween<Dp>(160))
    val track: Brush = if (checked) c.accentBrush else SolidColor(c.controlOff)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .size(50.dp, 30.dp)
            .clip(CircleShape)
            .background(track)
            .then(if (onCheckedChange != null) Modifier.auraToggleable(checked, enabled, Role.Switch, onCheckedChange) else Modifier),
    ) {
        Box(
            Modifier
                .offset(x = x, y = 3.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked || !c.isDark) Color.White else c.textSecondary)
        )
    }
}

@Composable
fun AuraRadio(selected: Boolean, modifier: Modifier = Modifier) {
    val c = Aura.colors
    val ring: Brush = if (selected) c.accentBrush else SolidColor(c.textMuted)
    Box(modifier.size(24.dp).border(2.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
        if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(c.accentBrush))
    }
}

// ───────────────────────── Status ─────────────────────────

enum class StatusKind { Positive, Neutral, Warning, Negative, Info }

@Composable
fun StatusKind.color(): Color {
    val c = Aura.colors
    return when (this) {
        StatusKind.Positive -> c.success
        StatusKind.Neutral -> c.textSecondary
        StatusKind.Warning -> c.warning
        StatusKind.Negative -> c.error
        StatusKind.Info -> c.info
    }
}

/** Always text + dot – state is never communicated by colour alone. */
@Composable
fun StatusPill(text: String, kind: StatusKind, modifier: Modifier = Modifier) {
    val col = kind.color()
    Row(
        modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(col))
        Spacer(Modifier.width(6.dp))
        AuraText(text, style = Aura.type.caption, color = col)
    }
}

@Composable
fun AuraSectionLabel(text: String, modifier: Modifier = Modifier) {
    AuraText(
        text,
        modifier = modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
        style = Aura.type.label,
        color = Aura.colors.textSecondary,
    )
}

// ───────────────────────── Screen scaffold ─────────────────────────

/**
 * Standard settings-style page: back button + title, scrolling body, optional pinned footer.
 * Requires edge-to-edge (WindowCompat.setDecorFitsSystemWindows(window, false)) for the inset paddings to apply.
 */
@Composable
fun AuraScreen(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Aura.colors
    AuraBackground(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) AuraIconButton(AuraGlyph.Back, "Back", onBack, tint = c.textPrimary) else Spacer(Modifier.width(12.dp))
                AuraText(title, style = Aura.type.title, modifier = Modifier.semantics { heading() })
            }
            if (subtitle != null) {
                AuraText(subtitle, style = Aura.type.body, color = c.textSecondary, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 4.dp))
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(AuraDims.m),
            ) {
                content()
                if (footer == null) Spacer(Modifier.navigationBarsPadding())
            }
            if (footer != null) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), content = footer)
            }
        }
    }
}
