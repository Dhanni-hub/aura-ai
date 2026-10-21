package com.aura.ui.state

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aura.ui.audio.AuraAudioBus

/**
 * Every visual state of Aura. The UI is a pure function of [AuraUiModel.state].
 *
 * NOTE: the original brief's enum list omitted RESULT, but section 8 of the brief requires it,
 * so it is included here.
 */
enum class AuraUiState {
    DORMANT,
    ACTIVATING,
    LISTENING,
    THINKING,
    READING,
    UNDERSTANDING_FILE,
    RESULT,
    CONFIRMING,
    EXECUTING,
    SUCCESS,
    ERROR,
    OFFLINE,
    SPEAKING,
}

/** How much room Aura takes. Independent of [AuraUiState]. */
enum class AuraPresentation { COMPACT, EXPANDED, MINIMIZED }

enum class AuraAuthor { USER, AURA }

enum class AuraFileKind { DOCUMENT, IMAGE, OTHER }

@Immutable
data class AuraMessage(val id: Long, val author: AuraAuthor, val text: String)

@Immutable
data class AuraFileInfo(
    val name: String,
    val typeLabel: String,
    val sizeLabel: String? = null,
    val kind: AuraFileKind = AuraFileKind.DOCUMENT,
)

@Immutable
data class AuraResult(
    val title: String? = null,
    val summary: String,
    val keyPoints: List<String> = emptyList(),
    val details: String? = null,
    val followUps: List<String> = emptyList(),
)

@Immutable
data class AuraConfirmation(
    val title: String,
    val description: String? = null,
    val confirmLabel: String = "Confirm",
    val cancelLabel: String = "Cancel",
)

/** Message shown for SUCCESS / ERROR / OFFLINE. All copy is supplied by the host app. */
@Immutable
data class AuraNotice(
    val message: String,
    val hint: String? = null,
    val actionLabel: String? = null,
)

@Immutable
data class AuraAttachmentPreview(
    val name: String,
    val typeLabel: String,
    val statusLabel: String,
    val canShowText: Boolean,
    val isReady: Boolean,
)

/**
 * Everything the UI needs to render. Plain data: no logic, no platform types.
 * The existing Aura backend only ever writes into this (via [AuraStore]).
 */
@Immutable
data class AuraUiModel(
    val state: AuraUiState = AuraUiState.DORMANT,
    val presentation: AuraPresentation = AuraPresentation.COMPACT,
    val companionModeActive: Boolean = false,
    val companionModePaused: Boolean = false,
    /** Small header badge. Independent of the OFFLINE *state*. */
    val isOnline: Boolean = true,
    /** Live speech: finalised words. */
    val transcriptStable: String = "",
    /** Live speech: words the recogniser may still change. */
    val transcriptPartial: String = "",
    /** History for the current interaction. */
    val messages: List<AuraMessage> = emptyList(),
    /** Replaces the default status label, e.g. "Adding event…". */
    val statusOverride: String? = null,
    val file: AuraFileInfo? = null,
    /** 0..1, or null for indeterminate. Used by UNDERSTANDING_FILE and EXECUTING. */
    val progress: Float? = null,
    val result: AuraResult? = null,
    val confirmation: AuraConfirmation? = null,
    val notice: AuraNotice? = null,
    val attachmentPreview: AuraAttachmentPreview? = null,
    val attachmentResult: String? = null,
)

/**
 * Callbacks the existing project wires to its own logic. All have no-op defaults so the UI
 * can be previewed without a backend.
 */
interface AuraCallbacks {
    fun onStartListening() {}
    fun onStopListening() {}
    fun onSendText(text: String) {}
    fun onAttachFile() {}
    fun onRemoveAttachment() {}
    fun onShowAttachmentText() {}
    fun onSummarizeAttachment() {}
    fun onSettings() {}
    fun onDismiss() {}
    fun onMinimize() {}
    fun onRestore() {}
    fun onToggleExpanded() {}
    fun onConfirm() {}
    fun onCancel() {}
    fun onRetry() {}
    fun onFollowUp(text: String) {}
    fun onStartCompanion() {}
    fun onPauseCompanion() {}
    fun onResumeCompanion() {}
    fun onEndCompanion() {}

    /** The text field gained/lost focus. The overlay host uses this to toggle window focusability. */
    fun onInputFocusChanged(focused: Boolean) {}

    /** The user is dragging the header. Deltas are in screen pixels. Handled by the overlay host. */
    fun onDragBy(dxPx: Float, dyPx: Float) {}

    companion object None : AuraCallbacks
}

/**
 * Observable holder shared between the backend (writer) and Compose (reader).
 * Uses only compose-runtime snapshot state, so no coroutines/Flow dependency is required.
 */
class AuraStore {
    var model: AuraUiModel by mutableStateOf(AuraUiModel())
        private set

    /** Feed amplitude data in here. See [AuraAudioBus]. */
    val audio: AuraAudioBus = AuraAudioBus()

    fun set(model: AuraUiModel) {
        this.model = model
    }

    fun update(transform: (AuraUiModel) -> AuraUiModel) {
        model = transform(model)
    }

    fun setState(state: AuraUiState) = update { it.copy(state = state) }

    fun setPresentation(presentation: AuraPresentation) =
        update { it.copy(presentation = presentation) }

    fun toggleExpanded() = update {
        when (it.presentation) {
            AuraPresentation.EXPANDED -> it.copy(presentation = AuraPresentation.COMPACT)
            else -> it.copy(presentation = AuraPresentation.EXPANDED)
        }
    }

    fun setLiveTranscript(stable: String, partial: String = "") =
        update { it.copy(transcriptStable = stable, transcriptPartial = partial) }

    fun addMessage(author: AuraAuthor, text: String) = update {
        it.copy(messages = it.messages + AuraMessage(System.nanoTime(), author, text))
    }

    fun clearInteraction() = update {
        it.copy(
            transcriptStable = "", transcriptPartial = "", messages = emptyList(),
            statusOverride = null, file = null, progress = null, result = null,
            confirmation = null, notice = null, attachmentPreview = null, attachmentResult = null,
        )
    }
}
