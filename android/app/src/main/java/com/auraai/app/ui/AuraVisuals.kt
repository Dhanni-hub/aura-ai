package com.auraai.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin


enum class AuraVisualState {
    IDLE, LISTENING, THINKING, CONFIRMING, EXECUTING, SUCCESS, ERROR, OFFLINE
}

class AuraOrbView(context: Context) : View(context) {
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var state = AuraVisualState.IDLE
    private var reducedMotion = false
    private var animator: ValueAnimator? = null

    init {
        isClickable = true
        contentDescription = "Aura, ready. Tap to talk"
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        reducedMotion = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
        } catch (_: Exception) {
            false
        }
        if (!reducedMotion) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 5200L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    phase = it.animatedFraction * (Math.PI.toFloat() * 2f)
                    invalidate()
                }
                start()
            }
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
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
        val radius = min(width, height) * 0.34f
        val motion = if (reducedMotion) 0f else phase
        val breath = when (state) {
            AuraVisualState.LISTENING -> 1f + 0.09f * sin(motion * 2f)
            AuraVisualState.THINKING, AuraVisualState.EXECUTING -> 1f + 0.05f * sin(motion * 1.5f)
            AuraVisualState.SUCCESS -> 1f + 0.035f * sin(motion)
            AuraVisualState.ERROR -> 1f + 0.025f * sin(motion * 0.8f)
            else -> 1f + 0.025f * sin(motion)
        }
        val orbRadius = radius * breath
        val colors = colorsFor(state)
        val driftX = if (reducedMotion) 0f else cos(motion) * radius * 0.08f
        val driftY = if (reducedMotion) 0f else sin(motion * 1.3f) * radius * 0.06f
        val x = centerX + driftX
        val y = centerY + driftY

        glowPaint.shader = RadialGradient(
            x,
            y,
            orbRadius * 2.7f,
            intArrayOf(withAlpha(colors[0], 0x6a), withAlpha(colors[1], 0x2a), Color.TRANSPARENT),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, orbRadius * 2.7f, glowPaint)

        corePaint.shader = RadialGradient(
            x - orbRadius * 0.22f,
            y - orbRadius * 0.28f,
            orbRadius * 1.2f,
            intArrayOf(Color.WHITE, colors[0], colors[1], colors[2]),
            floatArrayOf(0f, 0.24f, 0.64f, 1f),
            Shader.TileMode.CLAMP
        )
        corePaint.setShadowLayer(orbRadius * 0.22f, 0f, orbRadius * 0.08f, withAlpha(colors[1], 0x88))
        canvas.drawCircle(x, y, orbRadius, corePaint)
        corePaint.clearShadowLayer()

        if (state == AuraVisualState.LISTENING || state == AuraVisualState.THINKING) {
            glowPaint.shader = null
            glowPaint.style = Paint.Style.STROKE
            glowPaint.strokeWidth = orbRadius * 0.018f
            glowPaint.color = withAlpha(Color.WHITE, 0x6c)
            canvas.drawCircle(x, y, orbRadius * (1.28f + 0.04f * sin(motion * 2f)), glowPaint)
            glowPaint.style = Paint.Style.FILL
        }
    }

    private fun colorsFor(state: AuraVisualState): IntArray = when (state) {
        AuraVisualState.IDLE -> intArrayOf(Color.rgb(113, 201, 255), Color.rgb(119, 111, 255), Color.rgb(231, 126, 255))
        AuraVisualState.LISTENING -> intArrayOf(Color.rgb(75, 232, 207), Color.rgb(72, 148, 255), Color.rgb(130, 112, 255))
        AuraVisualState.THINKING -> intArrayOf(Color.rgb(255, 205, 108), Color.rgb(255, 127, 174), Color.rgb(144, 115, 255))
        AuraVisualState.CONFIRMING -> intArrayOf(Color.rgb(255, 220, 126), Color.rgb(255, 157, 98), Color.rgb(255, 111, 154))
        AuraVisualState.EXECUTING -> intArrayOf(Color.rgb(104, 255, 199), Color.rgb(74, 177, 255), Color.rgb(117, 109, 255))
        AuraVisualState.SUCCESS -> intArrayOf(Color.rgb(138, 255, 196), Color.rgb(67, 211, 170), Color.rgb(67, 145, 255))
        AuraVisualState.ERROR -> intArrayOf(Color.rgb(255, 155, 143), Color.rgb(255, 91, 142), Color.rgb(153, 96, 255))
        AuraVisualState.OFFLINE -> intArrayOf(Color.rgb(173, 184, 198), Color.rgb(109, 122, 142), Color.rgb(71, 82, 101))
    }

    private fun withAlpha(color: Int, alpha: Int): Int = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
