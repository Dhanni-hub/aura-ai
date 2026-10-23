package com.aura.ui.redesign.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure-JVM guard for Aura Glass legibility: every text-on-surface pair must reach WCAG 4.5:1 in both Pearl and Midnight,
 * and text on the floating glass tints must stay readable over worst-case foreign backdrops (white, black, mid-blue, yellow).
 * Fails the build if someone retunes a token below the threshold.
 */
class AuraGlassContrastTest {

    private fun channel(v: Float): Double {
        val c = v.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun over(fg: Color, backdrop: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + backdrop.red * (1f - a),
            green = fg.green * a + backdrop.green * (1f - a),
            blue = fg.blue * a + backdrop.blue * (1f - a),
            alpha = 1f,
        )
    }

    private val themes = mapOf("Midnight" to DarkAuraColors, "Pearl" to LightAuraColors)
    private val backdrops = listOf(Color.White, Color.Black, Color(0xFF4A78C8), Color(0xFFFFE650))

    @Test
    fun textAndStatusColoursMeetAaOnEverySolidSurface() {
        for ((name, c) in themes) {
            val surfaces = listOf(c.surface, c.surfaceHigh, c.bgTop, c.bgBottom)
            val foregrounds = mapOf(
                "textPrimary" to c.textPrimary, "textSecondary" to c.textSecondary, "textMuted" to c.textMuted,
                "accentText" to c.accentText, "success" to c.success, "warning" to c.warning, "error" to c.error,
            )
            for ((fgName, fg) in foregrounds) for (bg in surfaces) {
                val r = ratio(fg, bg)
                assertTrue("$name: $fgName on a surface is only ${"%.2f".format(r)}:1", r >= 4.5)
            }
        }
    }

    @Test
    fun onAccentIsReadableOnTheIcyPrimaryFill() {
        for ((name, c) in themes) {
            for (fill in listOf(c.cyan, c.blue)) {
                val r = ratio(c.onAccent, fill)
                assertTrue("$name: onAccent on primary fill is only ${"%.2f".format(r)}:1", r >= 4.5)
            }
        }
    }

    @Test
    fun floatingGlassStaysReadableOverAnyAppContent() {
        for ((name, c) in themes) {
            for (glass in listOf(c.glass, c.glassStrong)) for (backdrop in backdrops) {
                val surface = over(glass, backdrop)
                for ((fgName, fg) in mapOf("textPrimary" to c.textPrimary, "textSecondary" to c.textSecondary)) {
                    val r = ratio(fg, surface)
                    assertTrue("$name: $fgName on glass over $backdrop is only ${"%.2f".format(r)}:1", r >= 4.5)
                }
            }
        }
    }
}
