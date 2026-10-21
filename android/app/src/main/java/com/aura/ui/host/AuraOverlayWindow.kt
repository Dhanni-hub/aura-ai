package com.aura.ui.host

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.aura.ui.overlay.AuraOverlay
import com.aura.ui.overlay.AuraOverlayLayer
import com.aura.ui.state.AuraCallbacks
import com.aura.ui.state.AuraPresentation
import com.aura.ui.state.AuraStore
import com.aura.ui.theme.AuraSettings

object AuraRuntime {
    val store = AuraStore()

    @Volatile
    var callbacks: AuraCallbacks = AuraCallbacks.None

    @Volatile
    var activationHandler: ((String) -> Unit)? = null

    var settings: AuraSettings by mutableStateOf(AuraSettings())
}

object AuraOverlayPermission {
    fun has(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun requestIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/**
 * A non-touchable full-screen visual window plus independent, wrap-content control windows.
 * Keeping the interactive windows to their actual header/input/result bounds lets all other
 * touches continue to the app beneath Aura on API 23 and newer.
 */
class AuraOverlayWindow(
    private val context: Context,
    private val store: AuraStore = AuraRuntime.store,
    private val callbacksProvider: () -> AuraCallbacks = { AuraRuntime.callbacks },
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val metrics get() = context.resources.displayMetrics
    private val views = linkedMapOf<ComposeView, WindowManager.LayoutParams>()
    private var owner: AuraViewTreeOwner? = null
    private var visualView: ComposeView? = null
    private var inputView: ComposeView? = null
    private var centerView: ComposeView? = null
    private var centerInteractive = false
    private var minimized = store.model.presentation == AuraPresentation.MINIMIZED

    val isShowing: Boolean get() = visualView != null

    fun show(): Boolean {
        if (!AuraOverlayPermission.has(context)) return false
        if (isShowing) return true

        val treeOwner = AuraViewTreeOwner().also { it.start() }
        owner = treeOwner
        return try {
            visualView = createComposeView(treeOwner, AuraOverlayLayer.VISUAL).also {
                add(it, layoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.TOP or Gravity.START, visual = true))
            }
            createComposeView(treeOwner, AuraOverlayLayer.HEADER).also {
                add(it, layoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
            }
            inputView = createComposeView(treeOwner, AuraOverlayLayer.INPUT)
            if (!minimized) {
                inputView?.let { add(it, layoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)) }
            }
            if (centerInteractive) showCenterWindow(treeOwner)
            true
        } catch (exception: RuntimeException) {
            Log.e(TAG, "OVERLAY_WINDOW_ADD_FAILED", exception)
            teardown()
            false
        }
    }

    fun hide() = teardown()

    fun setInputFocused(focused: Boolean) {
        val v = inputView ?: return
        val params = views[v] ?: return
        params.flags = if (focused) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        updateLayout(v, params)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (focused) {
            v.post { imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT) }
        } else {
            imm.hideSoftInputFromWindow(v.windowToken, 0)
        }
    }

    private fun createComposeView(treeOwner: AuraViewTreeOwner, layer: AuraOverlayLayer): ComposeView =
        ComposeView(context).apply {
            setViewTreeLifecycleOwner(treeOwner)
            setViewTreeViewModelStoreOwner(treeOwner)
            setViewTreeSavedStateRegistryOwner(treeOwner)
            setContent {
                AuraOverlay(
                    model = store.model,
                    audio = store.audio,
                    callbacks = hostCallbacks,
                    settings = AuraRuntime.settings,
                    layer = layer,
                    onCenterInteractionChanged = { active ->
                        if (layer == AuraOverlayLayer.VISUAL) setCenterInteractive(active, treeOwner)
                    },
                    onPresentationChanged = { presentation ->
                        if (layer == AuraOverlayLayer.VISUAL) setMinimized(presentation == AuraPresentation.MINIMIZED)
                    },
                )
            }
        }

    private fun setCenterInteractive(active: Boolean, treeOwner: AuraViewTreeOwner) {
        if (centerInteractive == active) return
        centerInteractive = active
        if (active) showCenterWindow(treeOwner) else centerView?.let(::remove)
    }

    private fun setMinimized(value: Boolean) {
        if (minimized == value) return
        minimized = value
        val v = inputView ?: return
        if (value) {
            remove(v)
        } else if (views[v] == null) {
            add(v, layoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }
    }

    private fun showCenterWindow(treeOwner: AuraViewTreeOwner) {
        if (centerView != null) return
        centerView = createComposeView(treeOwner, AuraOverlayLayer.CENTER).also {
            val maxWidth = (440f * metrics.density).toInt().coerceAtMost(metrics.widthPixels)
            add(it, layoutParams(maxWidth, WRAP_CONTENT, Gravity.CENTER))
        }
    }

    private fun add(view: ComposeView, params: WindowManager.LayoutParams) {
        windowManager.addView(view, params)
        views[view] = params
    }

    private fun remove(view: ComposeView) {
        if (views.remove(view) != null) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (exception: RuntimeException) {
                Log.w(TAG, "OVERLAY_WINDOW_REMOVE_FAILED", exception)
            }
        }
        if (view === centerView) centerView = null
    }

    private fun updateLayout(view: ComposeView, params: WindowManager.LayoutParams) {
        if (views[view] == null) return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (exception: RuntimeException) {
            Log.w(TAG, "OVERLAY_WINDOW_UPDATE_FAILED", exception)
        }
    }

    private fun layoutParams(
        width: Int,
        height: Int,
        gravity: Int,
        visual: Boolean = false,
    ) = WindowManager.LayoutParams(
        width,
        height,
        overlayType(),
        if (visual) VISUAL_FLAGS else CONTROL_FLAGS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        this.gravity = gravity
        alpha = if (visual) MAX_PASS_THROUGH_ALPHA else 1f
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
    }

    private val hostCallbacks = object : AuraCallbacks {
        private val d get() = callbacksProvider()
        override fun onInputFocusChanged(focused: Boolean) {
            setInputFocused(focused)
            d.onInputFocusChanged(focused)
        }
        override fun onMinimize() { store.setPresentation(AuraPresentation.MINIMIZED); d.onMinimize() }
        override fun onRestore() { store.setPresentation(AuraPresentation.COMPACT); d.onRestore() }
        override fun onToggleExpanded() { store.toggleExpanded(); d.onToggleExpanded() }
        override fun onStartListening() = d.onStartListening()
        override fun onStopListening() = d.onStopListening()
        override fun onSendText(text: String) = d.onSendText(text)
        override fun onAttachFile() = d.onAttachFile()
        override fun onSettings() = d.onSettings()
        override fun onDismiss() = d.onDismiss()
        override fun onConfirm() = d.onConfirm()
        override fun onCancel() = d.onCancel()
        override fun onRetry() = d.onRetry()
        override fun onFollowUp(text: String) = d.onFollowUp(text)
        override fun onStartCompanion() = d.onStartCompanion()
        override fun onPauseCompanion() = d.onPauseCompanion()
        override fun onResumeCompanion() = d.onResumeCompanion()
        override fun onEndCompanion() = d.onEndCompanion()
    }

    private fun teardown() {
        views.keys.toList().asReversed().forEach { view ->
            try {
                view.disposeComposition()
            } catch (exception: RuntimeException) {
                Log.w(TAG, "OVERLAY_COMPOSITION_DISPOSE_FAILED", exception)
            }
            remove(view)
        }
        views.clear()
        visualView = null
        inputView = null
        centerView = null
        centerInteractive = false
        owner?.stop()
        owner = null
    }

    private companion object {
        const val TAG = "AuraOverlayWindow"
        const val MATCH_PARENT = WindowManager.LayoutParams.MATCH_PARENT
        const val WRAP_CONTENT = WindowManager.LayoutParams.WRAP_CONTENT
        const val VISUAL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        const val CONTROL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        const val MAX_PASS_THROUGH_ALPHA = 0.79f

        @Suppress("DEPRECATION")
        fun overlayType(): Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }
    }
}
