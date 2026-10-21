package com.aura.ui.redesign.host

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.aura.ui.host.AuraRuntime
import com.aura.ui.audio.shouldPollMicrophoneSamples
import com.aura.ui.host.AuraViewTreeOwner
import com.aura.ui.redesign.model.AuraOverlayActions
import com.aura.ui.redesign.model.AuraState
import com.aura.ui.redesign.screens.AuraOverlayVisualLayer
import com.aura.ui.redesign.theme.AuraAppearance
import com.aura.ui.redesign.theme.AuraTheme
import com.aura.ui.redesign.overlay.AuraDockSide
import com.aura.ui.redesign.overlay.AuraMinimizedPresence
import com.aura.ui.redesign.overlay.AuraOverlayDock
import com.aura.ui.redesign.overlay.AuraOverlayTopControls
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.AuraTheme as StoredAuraTheme
import com.auraai.app.tools.voice.AuraAudioCoordinator
import com.auraai.app.tools.voice.AuraAudioOwner
import com.aura.ui.state.AuraCallbacks
import com.aura.ui.state.AuraPresentation
import com.aura.ui.state.AuraUiModel
import com.aura.ui.state.AuraUiState
import kotlinx.coroutines.delay
import kotlin.math.hypot

class AuraRedesignOverlayWindow(
    private val context: Context,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val attachedViews = linkedMapOf<OverlayFrame, WindowManager.LayoutParams>()
    private var owner: AuraViewTreeOwner? = null
    private var visual: OverlayFrame? = null
    private var top: OverlayFrame? = null
    private var dock: OverlayFrame? = null
    private var minimizedView: OverlayFrame? = null
    private var minimized by mutableStateOf(false)
    private var dockSide by mutableStateOf(AuraDockSide.End)
    private var dockFocusable = false
    private var minimizedY = -1
    private var dragX = 0f

    fun show(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return false
        if (visual != null || minimizedView != null) return true

        return try {
            owner = AuraViewTreeOwner().also { it.start() }
            minimized = AuraRuntime.store.model.presentation == AuraPresentation.MINIMIZED
            if (minimized) addMinimized() else addMaximized()
            true
        } catch (exception: RuntimeException) {
            Log.e(TAG, "REDESIGN_OVERLAY_ADD_FAILED", exception)
            teardown()
            false
        }
    }

    fun hide() {
        setDockFocusable(false)
        teardown()
    }

    private fun addMaximized() {
        if (visual != null) return
        val treeOwner = requireNotNull(owner)
        try {
            val visualFrame = host(treeOwner, fill = true) {
                val model = AuraRuntime.store.model
                val capturesMic = model.state == AuraUiState.LISTENING ||
                    (model.companionModeActive && !model.companionModePaused)
                val hotwordEnabled = AuraPreferences.isHotwordEnabled(context)
                var audioTick by remember { mutableIntStateOf(0) }
                LaunchedEffect(capturesMic, hotwordEnabled) {
                    if (shouldPollMicrophoneSamples(capturesMic, hotwordEnabled)) {
                        while (true) {
                            delay(AUDIO_REFRESH_MILLIS)
                            if (capturesMic || AuraAudioCoordinator.currentOwner() == AuraAudioOwner.HOTWORD) {
                                audioTick++
                            }
                        }
                    }
                }
                val micLevels = remember(audioTick, capturesMic, hotwordEnabled) {
                    if (shouldPollMicrophoneSamples(capturesMic, hotwordEnabled)) FloatArray(AUDIO_HISTORY_SIZE).also(AuraRuntime.store.audio.mic::copyLatest) else null
                }
                AuraOverlayVisualLayer(model.toRedesignState(micLevels))
            }
            attach(visualFrame, visualParams())
            visual = visualFrame

            val topFrame = host(treeOwner) {
                val actions = remember { overlayActions() }
                AuraOverlayTopControls(actions)
            }
            attach(topFrame, topParams())
            top = topFrame

            val dockFrame = host(treeOwner) {
                val actions = remember { overlayActions() }
                AuraOverlayDock(
                    state = AuraRuntime.store.model.toRedesignState(null),
                    actions = actions,
                    attachment = AuraRuntime.store.model.attachmentPreview,
                    attachmentResult = AuraRuntime.store.model.attachmentResult,
                    onInputActive = ::setDockFocusable,
                )
            }
            dockFrame.onBack = { if (dockFocusable) setDockFocusable(false) }
            dockFrame.onOutside = { if (dockFocusable) setDockFocusable(false) }
            attach(dockFrame, dockParams())
            dock = dockFrame
        } catch (exception: RuntimeException) {
            removeMaximized()
            throw exception
        }
    }

    private fun removeMaximized() {
        setDockFocusable(false)
        detach(dock)
        detach(top)
        detach(visual)
        dock = null
        top = null
        visual = null
    }

    private fun addMinimized() {
        if (minimizedView != null) return
        val treeOwner = requireNotNull(owner)
        val frame = host(treeOwner) {
            val model = AuraRuntime.store.model
            val capturesMic = model.state == AuraUiState.LISTENING ||
                (model.companionModeActive && !model.companionModePaused)
            val hotwordEnabled = AuraPreferences.isHotwordEnabled(context)
            var audioTick by remember { mutableIntStateOf(0) }
            LaunchedEffect(capturesMic, hotwordEnabled) {
                if (shouldPollMicrophoneSamples(capturesMic, hotwordEnabled)) {
                    while (true) {
                        delay(AUDIO_REFRESH_MILLIS)
                        if (capturesMic || AuraAudioCoordinator.currentOwner() == AuraAudioOwner.HOTWORD) {
                            audioTick++
                        }
                    }
                }
            }
            val levels = remember(audioTick, capturesMic, hotwordEnabled) {
                if (shouldPollMicrophoneSamples(capturesMic, hotwordEnabled)) FloatArray(AUDIO_HISTORY_SIZE).also(AuraRuntime.store.audio.mic::copyLatest) else null
            }
            val state = model.toRedesignState(levels)
            val actions = remember { overlayActions() }
            AuraMinimizedPresence(
                state = state,
                onExpand = ::restore,
                onDismiss = actions.onDismiss,
                dockSide = dockSide,
            )
        }
        frame.onDragDelta = ::dragMinimizedBy
        frame.onDragEnd = ::finishMinimizedDrag
        attach(frame, minimizedParams())
        minimizedView = frame
    }

    private fun removeMinimized() {
        detach(minimizedView)
        minimizedView = null
    }

    private fun minimize() {
        if (minimizedView != null) return
        removeMaximized()
        minimized = true
        try {
            addMinimized()
            AuraRuntime.store.setPresentation(AuraPresentation.MINIMIZED)
        } catch (exception: RuntimeException) {
            minimized = false
            Log.e(TAG, "REDESIGN_OVERLAY_MINIMIZE_FAILED", exception)
            addMaximized()
        }
    }

    private fun restore() {
        if (visual != null) return
        removeMinimized()
        minimized = false
        try {
            addMaximized()
            AuraRuntime.store.setPresentation(AuraPresentation.EXPANDED)
            AuraRuntime.callbacks.onRestore()
        } catch (exception: RuntimeException) {
            minimized = true
            Log.e(TAG, "REDESIGN_OVERLAY_RESTORE_FAILED", exception)
            addMinimized()
        }
    }

    private fun dragMinimizedBy(dx: Float, dy: Float) {
        val frame = minimizedView ?: return
        val params = frame.layoutParams as? WindowManager.LayoutParams ?: return
        params.y = (params.y + dy.toInt()).coerceIn(0, maxOf(0, context.resources.displayMetrics.heightPixels - dp(64)))
        dragX += dx
        updateLayout(frame, params)
    }

    private fun finishMinimizedDrag() {
        val frame = minimizedView ?: return
        val params = frame.layoutParams as? WindowManager.LayoutParams ?: return
        val threshold = context.resources.displayMetrics.widthPixels * 0.35f
        val shouldFlip = (dockSide == AuraDockSide.End && dragX < -threshold) ||
            (dockSide == AuraDockSide.Start && dragX > threshold)
        if (shouldFlip) {
            dockSide = if (dockSide == AuraDockSide.End) AuraDockSide.Start else AuraDockSide.End
            params.gravity = Gravity.TOP or if (dockSide == AuraDockSide.End) Gravity.END else Gravity.START
            updateLayout(frame, params)
        }
        dragX = 0f
    }

    private fun setDockFocusable(focusable: Boolean) {
        val frame = dock ?: return
        if (dockFocusable == focusable) return
        dockFocusable = focusable
        val params = frame.layoutParams as? WindowManager.LayoutParams ?: return
        params.flags = if (focusable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (!updateLayout(frame, params)) return

        val inputMethod = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        if (focusable) {
            frame.postDelayed({
                if (dockFocusable && dock === frame) {
                    inputMethod.showSoftInput(frame.findFocus() ?: frame, InputMethodManager.SHOW_IMPLICIT)
                }
            }, KEYBOARD_HANDOFF_MILLIS)
        } else {
            inputMethod.hideSoftInputFromWindow(frame.windowToken, 0)
        }
    }

    private fun host(
        treeOwner: AuraViewTreeOwner,
        fill: Boolean = false,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ): OverlayFrame {
        val frame = OverlayFrame(context)
        frame.setViewTreeLifecycleOwner(treeOwner)
        frame.setViewTreeViewModelStoreOwner(treeOwner)
        frame.setViewTreeSavedStateRegistryOwner(treeOwner)
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(treeOwner)
            setViewTreeViewModelStoreOwner(treeOwner)
            setViewTreeSavedStateRegistryOwner(treeOwner)
            setContent { AuraTheme(loadAppearance()) { content() } }
        }
        val childSize = if (fill) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
        frame.addView(composeView, FrameLayout.LayoutParams(childSize, childSize))
        return frame
    }

    private fun attach(frame: OverlayFrame, params: WindowManager.LayoutParams) {
        try {
            windowManager.addView(frame, params)
            attachedViews[frame] = params
        } catch (exception: RuntimeException) {
            frame.findComposeView()?.disposeComposition()
            throw exception
        }
    }

    private fun detach(frame: OverlayFrame?) {
        if (frame == null || attachedViews.remove(frame) == null) return
        try {
            frame.findComposeView()?.disposeComposition()
        } catch (exception: RuntimeException) {
            Log.w(TAG, "REDESIGN_OVERLAY_COMPOSITION_DISPOSE_FAILED", exception)
        }
        try {
            windowManager.removeViewImmediate(frame)
        } catch (exception: RuntimeException) {
            Log.w(TAG, "REDESIGN_OVERLAY_REMOVE_FAILED", exception)
        }
    }

    private fun updateLayout(frame: OverlayFrame, params: WindowManager.LayoutParams): Boolean {
        if (frame !in attachedViews) return false
        return try {
            windowManager.updateViewLayout(frame, params)
            true
        } catch (exception: RuntimeException) {
            Log.w(TAG, "REDESIGN_OVERLAY_UPDATE_FAILED", exception)
            false
        }
    }

    private fun overlayActions(): AuraOverlayActions {
        val callbacks = { AuraRuntime.callbacks }
        return AuraOverlayActions(
            onMicClick = {
                if (AuraRuntime.store.model.state == AuraUiState.LISTENING) callbacks().onStopListening()
                else callbacks().onStartListening()
            },
            onSendText = { callbacks().onSendText(it) },
            onAttach = { callbacks().onAttachFile() },
            onRemoveAttachment = { callbacks().onRemoveAttachment() },
            onShowAttachmentText = { callbacks().onShowAttachmentText() },
            onSummarizeAttachment = { callbacks().onSummarizeAttachment() },
            onCancel = { callbacks().onCancel() },
            onConfirm = { callbacks().onConfirm() },
            onDecline = { callbacks().onCancel() },
            onRetry = { callbacks().onRetry() },
            onPauseCompanion = { callbacks().onPauseCompanion() },
            onResumeCompanion = { callbacks().onResumeCompanion() },
            onEndCompanion = { callbacks().onEndCompanion() },
            onInputFocusChanged = { setDockFocusable(it) },
            onMinimize = {
                minimize()
                callbacks().onMinimize()
            },
            onDismiss = { callbacks().onDismiss() },
            onOpenSettings = {
                hide()
                callbacks().onSettings()
            },
        )
    }

    private fun loadAppearance(): AuraAppearance {
        val theme = when (AuraPreferences.getTheme(context)) {
            StoredAuraTheme.LIGHT -> com.aura.ui.redesign.theme.AuraThemeMode.Light
            StoredAuraTheme.DARK -> com.aura.ui.redesign.theme.AuraThemeMode.Dark
            StoredAuraTheme.SYSTEM -> com.aura.ui.redesign.theme.AuraThemeMode.System
        }
        return AuraAppearance(
            themeMode = theme,
            edgeGlow = AuraPreferences.getEdgeGlow(context),
            overlayTransparency = AuraPreferences.getOverlayTransparency(context),
            textScale = AuraPreferences.getAppearanceTextScale(context),
            reducedMotion = AuraPreferences.isReducedMotion(context),
            highContrast = AuraPreferences.isHighContrast(context),
        )
    }

    private fun AuraUiModel.toRedesignState(micLevels: FloatArray?): AuraState {
        if (companionModeActive) {
            return AuraState.CompanionActive(
                paused = companionModePaused,
                partialTranscript = listOf(transcriptStable, transcriptPartial)
                    .filter(String::isNotBlank)
                    .joinToString(" "),
                levels = if (companionModePaused) null else micLevels,
            )
        }
        val message = statusOverride ?: notice?.message.orEmpty()
        return when (state) {
            AuraUiState.DORMANT -> AuraState.Ready
            AuraUiState.ACTIVATING -> AuraState.Activating
            AuraUiState.LISTENING -> AuraState.Listening(
                partialTranscript = listOf(transcriptStable, transcriptPartial)
                    .filter(String::isNotBlank)
                    .joinToString(" "),
                levels = micLevels,
            )
            AuraUiState.THINKING -> AuraState.Thinking
            AuraUiState.READING -> AuraState.ReadingScreen()
            AuraUiState.UNDERSTANDING_FILE -> AuraState.ProcessingFile(file?.name)
            AuraUiState.RESULT -> AuraState.Success(result?.summary ?: message)
            AuraUiState.CONFIRMING -> AuraState.Confirming(
                prompt = confirmation?.description ?: confirmation?.title ?: message,
                confirmLabel = confirmation?.confirmLabel ?: "Confirm",
                declineLabel = confirmation?.cancelLabel ?: "Cancel",
            )
            AuraUiState.EXECUTING -> AuraState.Executing(message.ifBlank { null })
            AuraUiState.SUCCESS -> AuraState.Success(message)
            AuraUiState.ERROR -> AuraState.Error(message, retryable = notice?.actionLabel != null)
            AuraUiState.OFFLINE -> AuraState.Offline(message.ifBlank { null })
            AuraUiState.SPEAKING -> AuraState.Speaking(message)
        }
    }

    private fun visualParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alpha = MAX_PASS_THROUGH_ALPHA
            if (windowManager.isCrossWindowBlurEnabled) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = dp(BLUR_BEHIND_RADIUS_DP)
            }
        }
    }

    private fun topParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType(),
        CONTROL_FLAGS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.END
    }

    private fun dockParams() = WindowManager.LayoutParams(
        minOf(dp(MAX_DOCK_WIDTH_DP), context.resources.displayMetrics.widthPixels - dp(DOCK_SIDE_MARGIN_DP)),
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType(),
        CONTROL_FLAGS or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
    }

    private fun minimizedParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or (if (dockSide == AuraDockSide.End) Gravity.END else Gravity.START)
        y = if (minimizedY < 0) {
            (context.resources.displayMetrics.heightPixels / 3).also { minimizedY = it }
        } else minimizedY
    }

    private fun teardown() {
        attachedViews.keys.toList().asReversed().forEach(::detach)
        visual = null
        top = null
        dock = null
        minimizedView = null
        dockFocusable = false
        owner?.stop()
        owner = null
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun OverlayFrame.findComposeView(): ComposeView? =
        (0 until childCount).asSequence().mapNotNull { getChildAt(it) as? ComposeView }.firstOrNull()

    private companion object {
        const val TAG = "AuraRedesignOverlay"
        const val AUDIO_HISTORY_SIZE = 31
        const val AUDIO_REFRESH_MILLIS = 33L
        const val KEYBOARD_HANDOFF_MILLIS = 120L
        const val MAX_PASS_THROUGH_ALPHA = 0.8f
        const val MAX_DOCK_WIDTH_DP = 480
        const val DOCK_SIDE_MARGIN_DP = 24
        const val BLUR_BEHIND_RADIUS_DP = 18
        val CONTROL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
    }
}

private class OverlayFrame(context: Context) : FrameLayout(context) {
    var onBack: (() -> Unit)? = null
    var onOutside: (() -> Unit)? = null
    var onDragDelta: ((Float, Float) -> Unit)? = null
    var onDragEnd: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && onBack != null) {
            if (event.action == KeyEvent.ACTION_UP) onBack?.invoke()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (onDragDelta == null) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastX = downX
                lastY = downY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> if (!dragging && hypot(event.rawX - downX, event.rawY - downY) > touchSlop) {
                dragging = true
                lastX = event.rawX
                lastY = event.rawY
            }
        }
        return dragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) onOutside?.invoke()
        if (!dragging) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                onDragDelta?.invoke(event.rawX - lastX, event.rawY - lastY)
                lastX = event.rawX
                lastY = event.rawY
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                onDragEnd?.invoke()
            }
        }
        return true
    }
}
