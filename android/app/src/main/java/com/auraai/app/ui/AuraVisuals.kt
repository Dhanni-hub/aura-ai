package com.auraai.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin


enum class AuraVisualState {
    IDLE, LISTENING, THINKING, CONFIRMING, EXECUTING, SUCCESS, ERROR, OFFLINE
}

class AuraOrbView(context: Context) : View(context) {
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val signalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val clipPath = Path()
    private val signalPath = Path()
    private var phase = 0f
    private var state = AuraVisualState.IDLE
    private var reducedMotion = false
    private var animator: ValueAnimator? = null
    private var audioLevelDb = MIN_AUDIO_LEVEL_DB
    private var audioActive = false
    private var lastFrameAt = 0L

    init {
        isClickable = true
        contentDescription = "Aura, ready. Tap to talk"
        reducedMotion = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
        signalPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!reducedMotion && animator == null) {
            animator = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
                duration = 4_800L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { animation ->
                    phase = animation.animatedValue as Float
                    val now = System.currentTimeMillis()
                    val frameInterval = if (audioActive) ACTIVE_FRAME_INTERVAL_MS else IDLE_FRAME_INTERVAL_MS
                    if (now - lastFrameAt >= frameInterval) {
                        lastFrameAt = now
                        invalidate()
                    }
                }
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        corePaint.shader = null
        glowPaint.shader = null
        super.onDetachedFromWindow()
    }

    fun setVisualState(newState: AuraVisualState) {
        if (state == newState) return
        state = newState
        contentDescription = when (newState) {
            AuraVisualState.IDLE -> "Aura, ready. Tap to talk"
            AuraVisualState.LISTENING -> "Aura, listening"
            AuraVisualState.THINKING -> "Aura, thinking"
            AuraVisualState.CONFIRMING -> "Aura, waiting for confirmation"
            AuraVisualState.EXECUTING -> "Aura, executing"
            AuraVisualState.SUCCESS -> "Aura, completed successfully"
            AuraVisualState.ERROR -> "Aura, needs attention"
            AuraVisualState.OFFLINE -> "Aura, offline"
        }
        if (newState != AuraVisualState.LISTENING) audioLevelDb = MIN_AUDIO_LEVEL_DB
        invalidate()
    }

    fun setAudioLevelDb(levelDb: Float) {
        val safeLevel = if (levelDb.isFinite()) levelDb.coerceIn(MIN_AUDIO_LEVEL_DB, MAX_AUDIO_LEVEL_DB) else MIN_AUDIO_LEVEL_DB
        if (audioLevelDb == safeLevel) return
        audioLevelDb = safeLevel
        if (isAttachedToWindow) {
            val now = System.currentTimeMillis()
            if (now - lastFrameAt >= ACTIVE_FRAME_INTERVAL_MS) {
                lastFrameAt = now
                invalidate()
            }
        }
    }

    fun setAudioActivity(active: Boolean) {
        if (audioActive == active) return
        audioActive = active
        if (!active) audioLevelDb = MIN_AUDIO_LEVEL_DB
        invalidate()
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isClickable = isClickable
        info.className = "android.widget.Button"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val centerY = height / 2f
        if (width <= 0 || height <= 0) return
        val radius = min(width, height) * 0.30f
        val motion = if (reducedMotion) 0f else phase
        val signalLevel = normalizedAudioLevel()
        val breath = when (state) {
            AuraVisualState.LISTENING -> 1f + 0.035f * signalLevel + 0.025f * sin(motion * 2f)
            AuraVisualState.THINKING, AuraVisualState.EXECUTING -> 1f + 0.05f * sin(motion * 1.5f)
            AuraVisualState.SUCCESS -> 1f + 0.035f * sin(motion)
            AuraVisualState.ERROR -> 1f + 0.025f * sin(motion * 0.8f)
            else -> 1f + 0.025f * sin(motion)
        }
        val orbRadius = radius * breath
        val colors = rainbowColors(motion)
        val driftX = if (reducedMotion) 0f else cos(motion) * radius * 0.025f
        val driftY = if (reducedMotion) 0f else sin(motion * 1.3f) * radius * 0.025f
        val x = centerX + driftX
        val y = centerY + driftY

        val glowRadius = orbRadius * 1.42f
        glowPaint.shader = RadialGradient(
            x,
            y,
            glowRadius,
            intArrayOf(withAlpha(colors[0], 0x4c), withAlpha(colors[1], 0x20), Color.TRANSPARENT),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, glowRadius, glowPaint)

        clipPath.reset()
        clipPath.addCircle(x, y, orbRadius, Path.Direction.CW)
        val saveCount = canvas.save()
        canvas.clipPath(clipPath)
        corePaint.shader = RadialGradient(
            x - orbRadius * 0.22f,
            y - orbRadius * 0.28f,
            orbRadius * 1.35f,
            intArrayOf(Color.WHITE, colors[0], colors[1], colors[2], colors[0]),
            floatArrayOf(0f, 0.20f, 0.48f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, orbRadius, corePaint)

        if (!reducedMotion) {
            val fluidX = x + cos(motion * 1.17f) * orbRadius * 0.32f
            val fluidY = y + sin(motion * 0.91f) * orbRadius * 0.27f
            corePaint.shader = RadialGradient(
                fluidX,
                fluidY,
                orbRadius * 0.92f,
                intArrayOf(withAlpha(colors[2], 0x9a), withAlpha(colors[1], 0x4c), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(x, y, orbRadius, corePaint)
        }

        if (audioActive && signalLevel > 0.025f) {
            drawSignalWave(canvas, x, y, orbRadius, motion, signalLevel, colors[2])
        }
        canvas.restoreToCount(saveCount)

        corePaint.shader = null
        glowPaint.shader = null
    }

    private fun drawSignalWave(canvas: Canvas, centerX: Float, centerY: Float, radius: Float, motion: Float, level: Float, color: Int) {
        signalPath.reset()
        val halfWidth = radius * 0.68f
        val amplitude = radius * (0.05f + level * 0.22f)
        val segments = 40
        for (index in 0..segments) {
            val fraction = index.toFloat() / segments
            val x = centerX - halfWidth + fraction * halfWidth * 2f
            val envelope = sin(Math.PI.toFloat() * fraction).coerceAtLeast(0f)
            val y = centerY + sin(fraction * Math.PI.toFloat() * 4f + motion * 2.5f) * amplitude * envelope
            if (index == 0) signalPath.moveTo(x, y) else signalPath.lineTo(x, y)
        }
        signalPaint.color = withAlpha(color, (0x66 + 0x99 * level).toInt().coerceIn(0, 255))
        signalPaint.strokeWidth = max(1.5f, radius * (0.012f + level * 0.018f))
        canvas.drawPath(signalPath, signalPaint)

        for (ring in 1..2) {
            val ringPhase = motion * 2f + ring * 1.35f
            val ringRadius = radius * (1.10f + 0.12f * level + 0.045f * sin(ringPhase))
            signalPaint.color = withAlpha(color, (0x44 + 0x44 * level).toInt().coerceIn(0, 255))
            signalPaint.strokeWidth = max(1f, radius * 0.012f)
            canvas.drawCircle(centerX, centerY, ringRadius, signalPaint)
        }
    }

    private fun rainbowColors(motion: Float): IntArray {
        val hue = ((motion * 28f) % 360f + 360f) % 360f
        return intArrayOf(
            Color.HSVToColor(floatArrayOf(hue, 0.58f, 1f)),
            Color.HSVToColor(floatArrayOf((hue + 118f) % 360f, 0.68f, 1f)),
            Color.HSVToColor(floatArrayOf((hue + 238f) % 360f, 0.62f, 1f))
        )
    }

    private fun normalizedAudioLevel(): Float =
        ((audioLevelDb - MIN_AUDIO_LEVEL_DB) / (MAX_AUDIO_LEVEL_DB - MIN_AUDIO_LEVEL_DB)).coerceIn(0f, 1f)

    companion object {
        private const val MIN_AUDIO_LEVEL_DB = -2f
        private const val MAX_AUDIO_LEVEL_DB = 10f
        private const val ACTIVE_FRAME_INTERVAL_MS = 50L
        private const val IDLE_FRAME_INTERVAL_MS = 125L
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
