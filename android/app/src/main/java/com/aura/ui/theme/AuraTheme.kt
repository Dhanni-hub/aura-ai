package com.aura.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.aura.ui.state.AuraUiState

// ───────────────────────────── settings ─────────────────────────────

enum class AuraThemeMode { SYSTEM, LIGHT, DARK }

enum class AuraTextSize(val scale: Float) { SMALL(0.88f), DEFAULT(1f), LARGE(1.22f) }

/**
 * Two typographic voices: [voice] is for human words (what you said, live transcript);
 * [chrome] is for the interface itself. Defaults use platform fonts so there are no assets.
 * To brand it, bundle fonts in res/font and pass e.g. FontFamily(Font(R.font.newsreader)).
 */
@Immutable
data class AuraFontSet(
    val voice: FontFamily = FontFamily.Serif,
    val chrome: FontFamily = FontFamily.SansSerif,
)

@Immutable
data class AuraSettings(
    val themeMode: AuraThemeMode = AuraThemeMode.SYSTEM,
    val textSize: AuraTextSize = AuraTextSize.DEFAULT,
    /** null = follow the system "animator duration scale = off" setting. */
    val reduceMotion: Boolean? = null,
    /** Raises scrim opacity and text contrast. */
    val highContrast: Boolean = false,
    /** Draw a faint tappable presence while DORMANT instead of nothing. */
    val showDormantPresence: Boolean = false,
    val fonts: AuraFontSet = AuraFontSet(),
)

// ───────────────────────────── colour ─────────────────────────────

/** The three light strands that make up Aura's filament. */
@Immutable
data class AuraStrands(val a: Color, val b: Color, val c: Color)

/**
 * "Opal spectrum": warm gold, rose and orchid light over an aubergine-black (dark) or pearl (light)
 * glass. Mint is reserved for "alive / done". Deliberately no blue.
 */
@Immutable
class AuraColors(
    val isDark: Boolean,
    val scrim: Color,
    val scrimAlpha: Float,
    val ink: Color,
    val inkDim: Color,
    val inkFaint: Color,
    val gold: Color,
    val rose: Color,
    val orchid: Color,
    val mint: Color,
    val sand: Color,
    val slate: Color,
    val primaryFrom: Color,
    val primaryTo: Color,
    val onPrimary: Color,
    val sheen: Color,
    val wash: Color,
)

fun auraDarkColors(highContrast: Boolean): AuraColors {
    val ink = Color(0xFFF7F1FF)
    return AuraColors(
        isDark = true,
        scrim = Color(0xFF140D1D),
        scrimAlpha = if (highContrast) 0.92f else 0.72f,
        ink = ink,
        inkDim = ink.copy(alpha = if (highContrast) 0.92f else 0.74f),
        inkFaint = ink.copy(alpha = if (highContrast) 0.72f else 0.50f),
        gold = Color(0xFFFFC38B),
        rose = Color(0xFFFF7FA8),
        orchid = Color(0xFFB894FF),
        mint = Color(0xFF7CF2CF),
        sand = Color(0xFFFFD27A),
        slate = Color(0xFFB4AEC6),
        primaryFrom = Color(0xFFFFC38B),
        primaryTo = Color(0xFFFF7FA8),
        onPrimary = Color(0xFF1A0F22),
        sheen = Color.White,
        wash = Color.White.copy(alpha = 0.08f),
    )
}

fun auraLightColors(highContrast: Boolean): AuraColors {
    val ink = Color(0xFF1B1226)
    return AuraColors(
        isDark = false,
        scrim = Color(0xFFFBF7FF),
        scrimAlpha = if (highContrast) 0.96f else 0.80f,
        ink = ink,
        inkDim = ink.copy(alpha = if (highContrast) 0.92f else 0.74f),
        inkFaint = ink.copy(alpha = if (highContrast) 0.72f else 0.52f),
        gold = Color(0xFFD27A22),
        rose = Color(0xFFE0457F),
        orchid = Color(0xFF7A4FE0),
        mint = Color(0xFF0E9F7A),
        sand = Color(0xFFC98A12),
        slate = Color(0xFF7D7692),
        primaryFrom = Color(0xFFE0457F),
        primaryTo = Color(0xFF7A4FE0),
        onPrimary = Color.White,
        sheen = Color.White,
        wash = Color(0xFF1B1226).copy(alpha = 0.06f),
    )
}

/** Which three colours the filament uses in each state. */
fun AuraColors.strandsFor(state: AuraUiState): AuraStrands = when (state) {
    AuraUiState.DORMANT, AuraUiState.ACTIVATING, AuraUiState.LISTENING -> AuraStrands(gold, rose, orchid)
    AuraUiState.THINKING -> AuraStrands(orchid, rose, gold)
    AuraUiState.READING -> AuraStrands(mint, gold, orchid)
    AuraUiState.UNDERSTANDING_FILE -> AuraStrands(gold, mint, orchid)
    AuraUiState.RESULT -> AuraStrands(gold, rose, orchid)
    AuraUiState.CONFIRMING -> AuraStrands(gold, gold, rose)
    AuraUiState.EXECUTING -> AuraStrands(mint, gold, orchid)
    AuraUiState.SUCCESS -> AuraStrands(mint, mint, gold)
    AuraUiState.ERROR -> AuraStrands(sand, sand, slate)   // restrained amber, not red
    AuraUiState.OFFLINE -> AuraStrands(slate, slate, orchid)
    AuraUiState.SPEAKING -> AuraStrands(rose, orchid, gold)
}

@Composable
fun animateStrands(target: AuraStrands): AuraStrands {
    val reduce = LocalAuraReduceMotion.current
    val spec = tween<Color>(durationMillis = if (reduce) 0 else 520)
    val a by animateColorAsState(target.a, spec, label = "strandA")
    val b by animateColorAsState(target.b, spec, label = "strandB")
    val c by animateColorAsState(target.c, spec, label = "strandC")
    return AuraStrands(a, b, c)
}

// ───────────────────────────── type ─────────────────────────────

@Immutable
class AuraTextStyles(
    /** Large live transcript. */
    val live: TextStyle,
    /** User's words in history. */
    val voice: TextStyle,
    /** Aura replies, panels. */
    val body: TextStyle,
    val caption: TextStyle,
    val status: TextStyle,
    val brand: TextStyle,
    val input: TextStyle,
    val button: TextStyle,
)

fun auraTextStyles(fonts: AuraFontSet) = AuraTextStyles(
    live = TextStyle(fontFamily = fonts.voice, fontSize = 22.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
    voice = TextStyle(fontFamily = fonts.voice, fontSize = 16.sp, lineHeight = 23.sp),
    body = TextStyle(fontFamily = fonts.chrome, fontSize = 15.sp, lineHeight = 22.sp),
    caption = TextStyle(fontFamily = fonts.chrome, fontSize = 13.sp, lineHeight = 18.sp),
    status = TextStyle(fontFamily = fonts.chrome, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    brand = TextStyle(fontFamily = fonts.chrome, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp),
    input = TextStyle(fontFamily = fonts.chrome, fontSize = 16.sp, lineHeight = 22.sp),
    button = TextStyle(fontFamily = fonts.chrome, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
)

// ───────────────────────────── locals ─────────────────────────────

val LocalAuraColors = staticCompositionLocalOf { auraDarkColors(false) }
val LocalAuraText = staticCompositionLocalOf { auraTextStyles(AuraFontSet()) }
val LocalAuraReduceMotion = staticCompositionLocalOf { false }

/** Shared ambient clock (seconds). Read it ONLY inside draw lambdas so only draw is invalidated. */
val LocalAuraTime = staticCompositionLocalOf<State<Float>> { mutableStateOf(0f) }

// ───────────────────────────── helpers ─────────────────────────────

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            val cr = context.contentResolver
            Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f ||
                Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
}

/** Seconds since the effect started; stops ticking (no frame callbacks) when [running] is false. */
@Composable
fun rememberAuraTime(running: Boolean): State<Float> {
    val time = remember { mutableStateOf(0f) }
    LaunchedEffect(running) {
        if (running) {
            val base = time.value
            var start = -1L
            while (true) {
                androidx.compose.runtime.withFrameNanos { now ->
                    if (start < 0) start = now
                    time.value = base + (now - start) / 1_000_000_000f
                }
            }
        }
    }
    return time
}

@Composable
fun AuraTheme(settings: AuraSettings = AuraSettings(), content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        AuraThemeMode.SYSTEM -> systemDark
        AuraThemeMode.DARK -> true
        AuraThemeMode.LIGHT -> false
    }
    val systemReduce = rememberSystemReduceMotion()
    val reduce = settings.reduceMotion ?: systemReduce
    val colors = remember(dark, settings.highContrast) {
        if (dark) auraDarkColors(settings.highContrast) else auraLightColors(settings.highContrast)
    }
    val styles = remember(settings.fonts) { auraTextStyles(settings.fonts) }
    val base = LocalDensity.current
    // Multiplies the user's system font scale, so system accessibility settings are still honoured.
    val density = remember(base, settings.textSize) {
        Density(base.density, base.fontScale * settings.textSize.scale)
    }
    CompositionLocalProvider(
        LocalAuraColors provides colors,
        LocalAuraText provides styles,
        LocalAuraReduceMotion provides reduce,
        LocalDensity provides density,
        content = content,
    )
}
