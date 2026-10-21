package com.aura.ui.redesign.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import com.aura.ui.redesign.components.rememberAuraReducedMotion
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.theme.Aura
import kotlinx.coroutines.delay
import kotlin.math.exp

/**
 * ONE frame clock for everything the overlay animates (edge light + waveform). Write it once per tick
 * and read `.value` only inside draw lambdas, so a tick redraws canvases but recomposes nothing.
 *
 * - Ticks at most every [minFrameMillis] (33 ms ≈ 30 fps; use ~66 ms for the minimized state).
 * - Stops completely when [running] is false (value freezes, no frame callbacks are requested).
 * - Never ticks when the user enabled reduced motion.
 */
@Composable
fun rememberAuraClock(running: Boolean, minFrameMillis: Int = 33): State<Float> {
    val reduced = rememberAuraReducedMotion()
    val time = remember { mutableStateOf(0f) }
    LaunchedEffect(running, reduced, minFrameMillis) {
        if (!running || reduced) return@LaunchedEffect
        var origin = -1L
        var last = 0L
        while (true) {
            delay(minFrameMillis.toLong())
            withFrameNanos { now ->
                if (origin < 0L) { origin = now; last = now }
                if (now - last >= minFrameMillis * 1_000_000L) {
                    last = now
                    time.value = (now - origin) / 1_000_000_000f
                }
            }
        }
    }
    return time
}

/** Frame-rate independent attack/release smoothing (fast rise, slower fall). */
internal class AuraFollower(private val attack: Float = 16f, private val release: Float = 5f) {
    var value = 0f
        private set

    fun step(target: Float, dtSeconds: Float): Float {
        if (dtSeconds <= 0f) return value
        val rate = if (target > value) attack else release
        value += (target - value) * (1f - exp(-rate * dtSeconds))
        return value
    }

    fun snap(target: Float): Float { value = target; return value }
}

// ───────────────────────── AuraState → visual behaviour ─────────────────────────

enum class AuraWaveMode { Idle, Listening, Thinking, Speaking }

internal fun AuraState.waveMode(): AuraWaveMode = when (this) {
    is AuraState.Listening -> AuraWaveMode.Listening
    is AuraState.CompanionActive -> if (paused) AuraWaveMode.Idle else AuraWaveMode.Listening
    is AuraState.Thinking, is AuraState.ReadingScreen, is AuraState.ProcessingFile, is AuraState.Executing -> AuraWaveMode.Thinking
    is AuraState.Speaking -> AuraWaveMode.Speaking
    else -> AuraWaveMode.Idle
}

/** Measured microphone history (0..1, oldest→newest) or null. Only ever real data from the host. */
internal fun AuraState.micLevels(): FloatArray? = when (this) {
    is AuraState.Listening -> levels
    is AuraState.CompanionActive -> if (paused) null else levels
    else -> null
}

/** false → the overlay can stop its frame loop entirely (terminal / paused states). */
internal fun AuraState.isAnimated(): Boolean = when (this) {
    is AuraState.Success, is AuraState.Error, is AuraState.Offline -> false
    is AuraState.CompanionActive -> !paused
    else -> true
}
