package com.aura.ui.theme // TODO: change to your project's package

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// ───────────────────────── User-controlled appearance ─────────────────────────
// Map these from your existing stored preferences. The UI never writes them itself.

enum class AuraThemeMode { System, Light, Dark }

@Immutable
data class AuraAppearance(
    val themeMode: AuraThemeMode = AuraThemeMode.System,
    /** 0f..1f – strength of the edge light in the overlay. */
    val edgeGlow: Float = 0.6f,
    /** 0f = most opaque scrim, 1f = most transparent. */
    val overlayTransparency: Float = 0.5f,
    /** Multiplies every text size (1f = Normal, ~1.15f = Large, ~1.3f = Extra Large). */
    val textScale: Float = 1f,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
)

// ───────────────────────── Colour tokens ─────────────────────────

@Immutable
data class AuraColors(
    val isDark: Boolean,
    // backgrounds
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceHigh: Color,
    // translucent panels
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val border: Color,
    val divider: Color,
    val shadow: Color,
    // text
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    /** Accent that is safe to use as TEXT on [surface]/[bgTop] (cyan in dark, deep blue in light). */
    val accentText: Color,
    /** Text/icon colour placed on the cyan→blue accent fill. */
    val onAccent: Color,
    // brand accents
    val cyan: Color,
    val blue: Color,
    val violet: Color,
    val magenta: Color,
    // controls
    val inputFill: Color,
    val selectedFill: Color,
    val controlOff: Color,
    // states
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color,
    // overlay
    val scrim: Color,
    /** Multiplier for edge/ambient glow (light theme is calmer). */
    val glowStrength: Float,
) {
    val accentBrush: Brush get() = Brush.horizontalGradient(listOf(cyan, blue))
    val spectrumBrush: Brush get() = Brush.horizontalGradient(listOf(cyan, blue, violet, magenta))
    val tileBrush: Brush
        get() = Brush.linearGradient(
            listOf(
                cyan.copy(alpha = if (isDark) 0.20f else 0.16f),
                violet.copy(alpha = if (isDark) 0.22f else 0.14f),
            )
        )
}

val DarkAuraColors = AuraColors(
    isDark = true,
    bgTop = Color(0xFF05091A), bgBottom = Color(0xFF05091A),
    surface = Color(0xFF0B1530), surfaceHigh = Color(0xFF102344),
    glass = Color(0xA3102344), glassStrong = Color(0xEB0B1530),
    glassBorder = Color(0x4700D9FF), border = Color(0xFF1E3A6B),
    divider = Color(0x14FFFFFF), shadow = Color(0x00000000),
    textPrimary = Color(0xFFF5F8FF), textSecondary = Color(0xFFB7C5DE), textMuted = Color(0xFF8FA1C2),
    accentText = Color(0xFF00D9FF), onAccent = Color(0xFF04122B),
    cyan = Color(0xFF00D9FF), blue = Color(0xFF168CFF), violet = Color(0xFF8557FF), magenta = Color(0xFFD94FFF),
    inputFill = Color(0xB3081230), selectedFill = Color(0x2900D9FF), controlOff = Color(0xFF2A3A5E),
    success = Color(0xFF2EE6A6), warning = Color(0xFFFFC857), error = Color(0xFFFF6B8A), info = Color(0xFF4CC9FF),
    scrim = Color(0xFF05091A), glowStrength = 1f,
)

val LightAuraColors = AuraColors(
    isDark = false,
    bgTop = Color(0xFFF5F8FF), bgBottom = Color(0xFFF5F8FF),
    surface = Color(0xFFFFFFFF), surfaceHigh = Color(0xFFEAF1FC),
    glass = Color(0xB8FFFFFF), glassStrong = Color(0xF2FFFFFF),
    glassBorder = Color(0x338557FF), border = Color(0xFFD3DEF0),
    divider = Color(0x14101A32), shadow = Color(0x40233A6B),
    textPrimary = Color(0xFF101A32), textSecondary = Color(0xFF46546D), textMuted = Color(0xFF5B6B86),
    accentText = Color(0xFF0A6FD6), onAccent = Color(0xFF04122B),
    cyan = Color(0xFF00D9FF), blue = Color(0xFF168CFF), violet = Color(0xFF8557FF), magenta = Color(0xFFD94FFF),
    inputFill = Color(0xFFEAF1FC), selectedFill = Color(0x1F168CFF), controlOff = Color(0xFFB9C6DC),
    success = Color(0xFF087A55), warning = Color(0xFF9A5B00), error = Color(0xFFC62747), info = Color(0xFF0A6FD6),
    scrim = Color(0xFFF5F8FF), glowStrength = 0.75f,
)

/** High-contrast variant: promotes secondary/muted text and strengthens borders. */
fun AuraColors.forHighContrast(): AuraColors = copy(
    textSecondary = textPrimary,
    textMuted = textSecondary,
    glassBorder = textSecondary,
    border = textSecondary,
    divider = textMuted.copy(alpha = 0.5f),
)

/**
 * Fixed brand colours for the logo and app-icon tile. Sampled directly from the supplied logo image,
 * so they are intentionally NOT theme-dependent and not part of the UI palette.
 */
object AuraBrand {
    // waveform stroke, left → right
    val LogoLavender = Color(0xFF9D97FC)
    val LogoPeriwinkle = Color(0xFF83A6FD)
    val LogoSky = Color(0xFF43C6FE)
    val LogoCyan = Color(0xFF01E8FE)
    // tile
    val TileEdge = Color(0xFF000513)
    val TileCenter = Color(0xFF00103A)
    val TileBorderViolet = Color(0xFF6477BF)
    val TileBorderBlue = Color(0xFF0668BD)
    val TileBorderViolet2 = Color(0xFF665DCF)
}

// ───────────────────────── Typography ─────────────────────────
// SansSerif keeps APK size at zero. To match the boards more closely, drop a rounded
// geometric font (e.g. Space Grotesk / Sora) into res/font and change [family].

@Immutable
class AuraTypography(scale: Float, family: FontFamily = FontFamily.SansSerif) {
    private fun st(size: Float, w: FontWeight, lh: Float = size * 1.35f, ls: Float = 0f) = TextStyle(
        fontFamily = family, fontSize = (size * scale).sp, fontWeight = w,
        lineHeight = (lh * scale).sp, letterSpacing = ls.sp,
    )

    val wordmark = TextStyle(fontFamily = family, fontSize = (34 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = 0.32.em)
    val wordmarkSmall = TextStyle(fontFamily = family, fontSize = (20 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = 0.28.em)
    val display = st(26f, FontWeight.SemiBold, lh = 32f)
    val title = st(21f, FontWeight.SemiBold, lh = 28f)
    val heading = st(17f, FontWeight.SemiBold)
    val body = st(15f, FontWeight.Normal, lh = 22f)
    val bodyStrong = st(15f, FontWeight.Medium, lh = 21f)
    val label = st(14f, FontWeight.Medium, lh = 19f)
    val caption = st(13f, FontWeight.Normal, lh = 18f)
    val button = st(16f, FontWeight.SemiBold, lh = 22f)
}

// ───────────────────────── Spacing / radius ─────────────────────────

object AuraDims {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val radiusM = 14.dp
    val radiusL = 20.dp
    val touchTarget = 48.dp
}

// ───────────────────────── Provider ─────────────────────────

private val LocalAuraColors = staticCompositionLocalOf { DarkAuraColors }
private val LocalAuraType = staticCompositionLocalOf { AuraTypography(1f) }
private val LocalAuraAppearance = staticCompositionLocalOf { AuraAppearance() }

object Aura {
    val colors: AuraColors @Composable @ReadOnlyComposable get() = LocalAuraColors.current
    val type: AuraTypography @Composable @ReadOnlyComposable get() = LocalAuraType.current
    val appearance: AuraAppearance @Composable @ReadOnlyComposable get() = LocalAuraAppearance.current
}

@Composable
fun AuraTheme(appearance: AuraAppearance = AuraAppearance(), content: @Composable () -> Unit) {
    val dark = when (appearance.themeMode) {
        AuraThemeMode.System -> isSystemInDarkTheme()
        AuraThemeMode.Light -> false
        AuraThemeMode.Dark -> true
    }
    val colors = remember(dark, appearance.highContrast) {
        val base = if (dark) DarkAuraColors else LightAuraColors
        if (appearance.highContrast) base.forHighContrast() else base
    }
    val type = remember(appearance.textScale) { AuraTypography(appearance.textScale) }
    CompositionLocalProvider(
        LocalAuraColors provides colors,
        LocalAuraType provides type,
        LocalAuraAppearance provides appearance,
        content = content,
    )
}
