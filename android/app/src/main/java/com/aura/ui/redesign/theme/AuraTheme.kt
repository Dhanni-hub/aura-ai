package com.aura.ui.redesign.theme // TODO: change to your project's package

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
    // ── Aura Glass material (true glass is used ONLY for navigation, composer and floating controls) ──
    /** Top / bottom fill of a glass control. Tuned to stay legible over ANY app content (no backdrop blur on API 23). */
    val glassTop: Color = Color.Transparent,
    val glassBottom: Color = Color.Transparent,
    /** Specular rim: bright at the top-left edge, fading around the control. */
    val glassRim: Color = Color.Transparent,
    /** Soft ambient colour pools in the page background (very low alpha). */
    val auroraA: Color = Color.Transparent,
    val auroraB: Color = Color.Transparent,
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

/** Aura Glass · Midnight. Deep ink with icy cyan and soft violet. Contrast (WCAG): text 15:1, secondary 9.6:1, muted 6.1:1 on panels. */
val DarkAuraColors = AuraColors(
    isDark = true,
    bgTop = Color(0xFF0A1020), bgBottom = Color(0xFF0C1427),
    surface = Color(0xFF131C31), surfaceHigh = Color(0xFF1A2540),
    // `glass` / `glassStrong` are the legible-over-anything translucent fills used by the floating overlay controls.
    glass = Color(0xCC0D1527), glassStrong = Color(0xE60D1527),
    glassBorder = Color(0x2EFFFFFF), border = Color(0x1FFFFFFF),
    divider = Color(0x14FFFFFF), shadow = Color(0x66000000),
    textPrimary = Color(0xFFF3F6FC), textSecondary = Color(0xFFB8C3DA), textMuted = Color(0xFF8F9CB8),
    accentText = Color(0xFF7ADFFF), onAccent = Color(0xFF05142B),
    cyan = Color(0xFF6FDCFF), blue = Color(0xFF6AA2FF), violet = Color(0xFFA596FF), magenta = Color(0xFFD18BFF),
    inputFill = Color(0xFF0F1729), selectedFill = Color(0x246FDCFF), controlOff = Color(0xFF3A4666),
    success = Color(0xFF3DDC97), warning = Color(0xFFFFC857), error = Color(0xFFFF7A90), info = Color(0xFF7ADFFF),
    scrim = Color(0xFF0A1020), glowStrength = 1f,
    glassTop = Color(0x29FFFFFF), glassBottom = Color(0x12FFFFFF), glassRim = Color(0x59FFFFFF),
    auroraA = Color(0x2E6FDCFF), auroraB = Color(0x26A596FF),
)

/** Aura Glass · Pearl. Frosted white on a cool pearl ground with deep-ink text. Contrast: text 18:1, secondary 8.7:1, muted 6:1 on panels. */
val LightAuraColors = AuraColors(
    isDark = false,
    bgTop = Color(0xFFF4F7FC), bgBottom = Color(0xFFE9EDF6),
    surface = Color(0xFFFFFFFF), surfaceHigh = Color(0xFFF3F5FA),
    glass = Color(0xCCFFFFFF), glassStrong = Color(0xEBFFFFFF),
    glassBorder = Color(0xE6FFFFFF), border = Color(0x140C1426),
    divider = Color(0x140C1426), shadow = Color(0x2E1B2A4A),
    textPrimary = Color(0xFF0C1426), textSecondary = Color(0xFF3E4B66), textMuted = Color(0xFF566380),
    accentText = Color(0xFF0A6AA8), onAccent = Color(0xFF04152B),
    cyan = Color(0xFF33C9F5), blue = Color(0xFF4F8DFF), violet = Color(0xFFA08CFF), magenta = Color(0xFFC77CFF),
    inputFill = Color(0xFFEEF1F8), selectedFill = Color(0x2433C9F5), controlOff = Color(0xFFC5CEDF),
    success = Color(0xFF08704C), warning = Color(0xFF8F5600), error = Color(0xFFB8223F), info = Color(0xFF0A6AA8),
    scrim = Color(0xFFF4F7FC), glowStrength = 0.75f,
    glassTop = Color(0xD1FFFFFF), glassBottom = Color(0x94FFFFFF), glassRim = Color(0xF2FFFFFF),
    auroraA = Color(0x3333C9F5), auroraB = Color(0x2CA08CFF),
)

/** High-contrast variant: promotes secondary/muted text and strengthens borders. */
fun AuraColors.forHighContrast(): AuraColors = copy(
    textSecondary = textPrimary,
    textMuted = textSecondary,
    glassBorder = textSecondary,
    glassRim = textSecondary,
    border = textSecondary,
    divider = textMuted.copy(alpha = 0.5f),
)

/** Fixed brand colours for the waveform logo; intentionally independent of the UI theme. */
object AuraBrand {
    // waveform stroke, left → right
    val LogoLavender = Color(0xFF9D97FC)
    val LogoPeriwinkle = Color(0xFF83A6FD)
    val LogoSky = Color(0xFF43C6FE)
    val LogoCyan = Color(0xFF01E8FE)
}

// ───────────────────────── Typography ─────────────────────────
// SansSerif keeps APK size at zero. To match the boards more closely, drop a rounded
// geometric font (e.g. Space Grotesk / Sora) into res/font and change [family].

@Immutable
class AuraTypography(private val scale: Float, private val family: FontFamily = FontFamily.SansSerif) {
    private fun st(size: Float, w: FontWeight, lh: Float = size * 1.35f, ls: Float = 0f) = TextStyle(
        fontFamily = family, fontSize = (size * scale).sp, fontWeight = w,
        lineHeight = (lh * scale).sp, letterSpacing = ls.sp,
    )

    val wordmark = TextStyle(fontFamily = family, fontSize = (34 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = 0.32.em)
    val wordmarkSmall = TextStyle(fontFamily = family, fontSize = (20 * scale).sp, fontWeight = FontWeight.Light, letterSpacing = 0.28.em)
    val largeTitle = st(30f, FontWeight.SemiBold, lh = 36f, ls = -0.6f)
    val display = st(26f, FontWeight.SemiBold, lh = 32f, ls = -0.4f)
    val title = st(21f, FontWeight.SemiBold, lh = 28f, ls = -0.2f)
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
    val radiusM = 16.dp
    val radiusL = 22.dp
    val radiusXL = 28.dp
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
