package com.aura.ui.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.ui.overlay.AuraOverlay
import com.aura.ui.state.AuraAuthor
import com.aura.ui.state.AuraCallbacks
import com.aura.ui.state.AuraConfirmation
import com.aura.ui.state.AuraFileInfo
import com.aura.ui.state.AuraMessage
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraPresentation
import com.aura.ui.state.AuraResult
import com.aura.ui.state.AuraStore
import com.aura.ui.state.AuraUiModel
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.AuraSettings
import com.aura.ui.theme.AuraTextSize
import com.aura.ui.theme.AuraThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.sin

/** Launch this from a debug menu or add it to the manifest to test every state without a backend. */
class AuraDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AuraDemoScreen() }
    }
}

private const val SAMPLE_REQUEST = "Summarize this screen and add the invoice due date to my calendar"

/** Realistic sample content for each state. Copy follows Aura's professional voice guidelines. */
object AuraDemoSamples {
    fun modelFor(state: AuraUiState, presentation: AuraPresentation): AuraUiModel {
        val base = AuraUiModel(state = state, presentation = presentation)
        val userMsg = AuraMessage(1, AuraAuthor.USER, SAMPLE_REQUEST)
        val auraMsg = AuraMessage(2, AuraAuthor.AURA, "The invoice is due on Friday, 14 November. I can add it to your calendar.")
        return when (state) {
            AuraUiState.DORMANT, AuraUiState.ACTIVATING -> base
            AuraUiState.LISTENING -> base.copy(transcriptStable = "", transcriptPartial = "")
            AuraUiState.THINKING -> base.copy(transcriptStable = SAMPLE_REQUEST, messages = listOf(userMsg))
            AuraUiState.READING -> base.copy(transcriptStable = SAMPLE_REQUEST, messages = listOf(userMsg))
            AuraUiState.UNDERSTANDING_FILE -> base.copy(
                file = AuraFileInfo("Supplier_agreement_Q3.pdf", "PDF document", "2.4 MB"),
                progress = 0.62f,
            )
            AuraUiState.RESULT -> base.copy(
                messages = listOf(userMsg, auraMsg),
                result = AuraResult(
                    title = "Invoice 2041, Northwind Supplies",
                    summary = "A 30-day invoice for 12 items, due Friday, 14 November.",
                    keyPoints = listOf(
                        "Total due is 482,500 NGN including delivery.",
                        "Late payments add 2% per week.",
                        "Bank transfer is the only accepted method.",
                    ),
                    details = "Payment terms are net 30 from the delivery date of 15 October. Delivery was confirmed on the same day. The supplier's account details appear at the bottom of the page.",
                    followUps = listOf("Add due date to calendar", "Draft a payment reminder", "Who is the supplier?"),
                ),
            )
            AuraUiState.CONFIRMING -> base.copy(
                confirmation = AuraConfirmation(
                    title = "Add \"Invoice due\" to your calendar?",
                    description = "Friday, 14 November at 09:00, with a reminder the day before.",
                    confirmLabel = "Add event",
                ),
            )
            AuraUiState.EXECUTING -> base.copy(statusOverride = "Adding event…", progress = null, transcriptStable = SAMPLE_REQUEST)
            AuraUiState.SUCCESS -> base.copy(notice = AuraNotice("Event added to your calendar."))
            AuraUiState.ERROR -> base.copy(
                notice = AuraNotice(
                    "I couldn't complete that action. Nothing was changed.",
                    "Check your connection, then try again.",
                    "Try again",
                ),
            )
            AuraUiState.OFFLINE -> base.copy(
                isOnline = false,
                notice = AuraNotice(
                    "You're offline. Aura is running on this device only.",
                    "Online features resume when you reconnect.",
                ),
            )
            AuraUiState.SPEAKING -> base.copy(messages = listOf(userMsg, auraMsg))
        }
    }
}

@Composable
fun AuraDemoScreen() {
    val store = remember { AuraStore() }
    var presentation by remember { mutableStateOf(AuraPresentation.COMPACT) }
    var themeMode by remember { mutableStateOf(AuraThemeMode.DARK) }
    var textSize by remember { mutableStateOf(AuraTextSize.DEFAULT) }
    var reduceMotion by remember { mutableStateOf(false) }
    var highContrast by remember { mutableStateOf(false) }
    var backdrop by remember { mutableStateOf(0) }

    val settings = AuraSettings(
        themeMode = themeMode,
        textSize = textSize,
        reduceMotion = if (reduceMotion) true else null,
        highContrast = highContrast,
    )
    val model = store.model

    fun select(state: AuraUiState) =
        store.set(AuraDemoSamples.modelFor(state, presentation))

    // Start in LISTENING so the real waveform is the first thing visible.
    LaunchedEffect(Unit) { select(AuraUiState.LISTENING) }

    DemoAudioFeeder(store, model.state)
    DemoTranscriptTyper(store, model.state)

    val callbacks = remember(store) {
        object : AuraCallbacks {
            override fun onStartListening() = store.set(AuraDemoSamples.modelFor(AuraUiState.LISTENING, store.model.presentation))
            override fun onStopListening() = store.setState(AuraUiState.THINKING)
            override fun onSendText(text: String) {
                store.update { it.copy(state = AuraUiState.THINKING, transcriptStable = text, transcriptPartial = "") }
                store.addMessage(AuraAuthor.USER, text)
            }
            override fun onCancel() = store.setState(AuraUiState.DORMANT)
            override fun onConfirm() = store.setState(AuraUiState.EXECUTING)
            override fun onRetry() = onStartListening()
            override fun onDismiss() = store.setState(AuraUiState.DORMANT)
            override fun onMinimize() = store.setPresentation(AuraPresentation.MINIMIZED)
            override fun onRestore() = store.setPresentation(AuraPresentation.COMPACT)
            override fun onToggleExpanded() = store.toggleExpanded()
        }
    }

    Box(Modifier.fillMaxSize()) {
        DemoBackdrop(backdrop)

        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(top = 24.dp, bottom = 8.dp),
        ) {
            ChipRow {
                AuraUiState.values().forEach { s ->
                    DemoChip(s.name.lowercase().replace('_', ' '), model.state == s) { select(s) }
                }
            }
            ChipRow {
                DemoChip("theme: ${themeMode.name.lowercase()}", false) {
                    themeMode = AuraThemeMode.values()[(themeMode.ordinal + 1) % 3]
                }
                DemoChip("text: ${textSize.name.lowercase()}", false) {
                    textSize = AuraTextSize.values()[(textSize.ordinal + 1) % 3]
                }
                DemoChip("reduce motion", reduceMotion) { reduceMotion = !reduceMotion }
                DemoChip("high contrast", highContrast) { highContrast = !highContrast }
                DemoChip("size: ${model.presentation.name.lowercase()}", false) {
                    presentation = AuraPresentation.values()[(model.presentation.ordinal + 1) % 3]
                    store.setPresentation(presentation)
                }
                DemoChip("backdrop ${backdrop + 1}", false) { backdrop = (backdrop + 1) % 3 }
            }
        }

        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
            AuraOverlay(model = model, audio = store.audio, callbacks = callbacks, settings = settings)
        }
    }
}

// ───────────────────────────── demo-only helpers ─────────────────────────────

/**
 * DEMO ONLY. Pushes a synthetic speech-like amplitude into the REAL audio bus so you can see the
 * waveform react without a microphone. In production the existing audio layer calls
 * store.audio.mic.submit*(…) instead and this function is not used.
 */
@Composable
private fun DemoAudioFeeder(store: AuraStore, state: AuraUiState) {
    LaunchedEffect(state) {
        if (state != AuraUiState.LISTENING && state != AuraUiState.SPEAKING) return@LaunchedEffect
        val track = if (state == AuraUiState.LISTENING) store.audio.mic else store.audio.tts
        track.reset()
        var t = 0f
        while (isActive) {
            val syllable = abs(sin(t * 6.1f)) * (0.55f + 0.45f * sin(t * 1.7f))
            val gate = if (sin(t * 0.9f) > -0.5f) 1f else 0.08f
            track.submitAmplitude(0.004f + 0.11f * syllable * gate)
            t += 0.033f
            delay(33)
        }
    }
}

/** DEMO ONLY. Types the sample request word by word, with the last word shown as "partial". */
@Composable
private fun DemoTranscriptTyper(store: AuraStore, state: AuraUiState) {
    LaunchedEffect(state) {
        if (state != AuraUiState.LISTENING) return@LaunchedEffect
        val words = SAMPLE_REQUEST.split(" ")
        while (isActive) {
            store.setLiveTranscript("", "")
            delay(700)
            for (i in words.indices) {
                store.setLiveTranscript(
                    stable = words.take(i).joinToString(" "),
                    partial = (if (i > 0) " " else "") + words[i],
                )
                delay(380)
            }
            store.setLiveTranscript(SAMPLE_REQUEST, "")
            delay(2200)
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun DemoChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .background(if (selected) Color(0xFFFFC38B) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (selected) Color(0xFF1A0F22) else Color.White,
            ),
        )
    }
}

/** Three stand-in "apps" to check legibility over light, dark and visually busy content. */
@Composable
private fun DemoBackdrop(kind: Int) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        when (kind) {
            0 -> {
                drawRect(Color(0xFFF1F3F7))
                drawRect(Color(0xFF2F6BFF), size = Size(w, 56.dp.toPx()))
                for (i in 0 until 14) {
                    val y = 76.dp.toPx() + i * 64.dp.toPx()
                    drawRoundRect(Color.White, Offset(12.dp.toPx(), y), Size(w - 24.dp.toPx(), 54.dp.toPx()), CornerRadius(10.dp.toPx()))
                    drawRoundRect(Color(0xFFC9CFDB), Offset(28.dp.toPx(), y + 14.dp.toPx()), Size(w * 0.5f, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                    drawRoundRect(Color(0xFFE2E6EE), Offset(28.dp.toPx(), y + 30.dp.toPx()), Size(w * 0.7f, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                }
            }
            1 -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1F2A), Color(0xFF17323F))))
                for (i in 0 until 14) {
                    val y = 76.dp.toPx() + i * 64.dp.toPx()
                    drawRoundRect(Color.White.copy(alpha = 0.07f), Offset(12.dp.toPx(), y), Size(w - 24.dp.toPx(), 54.dp.toPx()), CornerRadius(10.dp.toPx()))
                    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(28.dp.toPx(), y + 14.dp.toPx()), Size(w * 0.5f, 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                }
            }
            else -> {
                drawRect(Color(0xFFFFE14D))
                for (i in 0 until 40) {
                    drawLine(
                        if (i % 2 == 0) Color(0xFFE6007E) else Color(0xFF00A6A6),
                        Offset(i * 34.dp.toPx(), 0f),
                        Offset(i * 34.dp.toPx() - 320.dp.toPx(), h),
                        strokeWidth = 18.dp.toPx(),
                    )
                }
            }
        }
    }
}

// ───────────────────────────── previews ─────────────────────────────

@Preview(showBackground = true, widthDp = 360, heightDp = 640, name = "Listening")
@Composable
private fun PreviewListening() = AuraPreview(AuraUiState.LISTENING)

@Preview(showBackground = true, widthDp = 360, heightDp = 640, name = "Result")
@Composable
private fun PreviewResult() = AuraPreview(AuraUiState.RESULT)

@Preview(showBackground = true, widthDp = 360, heightDp = 640, name = "Confirming")
@Composable
private fun PreviewConfirming() = AuraPreview(AuraUiState.CONFIRMING)

@Composable
private fun AuraPreview(state: AuraUiState) {
    val store = remember { AuraStore() }
    Box(Modifier.fillMaxSize().background(Color(0xFF17323F)), contentAlignment = Alignment.BottomCenter) {
        AuraOverlay(
            model = AuraDemoSamples.modelFor(state, AuraPresentation.COMPACT).let {
                if (state == AuraUiState.LISTENING) it.copy(transcriptStable = "Summarize this screen", transcriptPartial = " and add") else it
            },
            audio = store.audio,
            callbacks = AuraCallbacks.None,
            settings = AuraSettings(themeMode = AuraThemeMode.DARK),
        )
    }
}
