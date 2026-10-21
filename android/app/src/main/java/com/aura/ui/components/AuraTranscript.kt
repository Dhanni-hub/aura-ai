package com.aura.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.aura.ui.state.AuraAuthor
import com.aura.ui.state.AuraMessage
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.LocalAuraText

private const val MAX_LIVE_CHARS = 150

/**
 * Large live transcript set in the "voice" face. Stable words are full ink; the partial
 * (still-changing) tail is dimmed. Long speech keeps the most recent words in view.
 */
@Composable
fun AuraLiveTranscript(
    stable: String,
    partial: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val total = stable.length + partial.length

    if (total == 0) {
        BasicText(
            text = placeholder,
            modifier = modifier.fillMaxWidth(),
            style = styles.live.copy(color = colors.inkFaint),
            maxLines = 2,
        )
        return
    }

    var cut = (total - MAX_LIVE_CHARS).coerceAtLeast(0)
    if (cut > 0) {
        val joined = stable + partial
        val sp = joined.indexOf(' ', cut)
        if (sp in 0 until total - 1) cut = sp + 1
    }
    val stableVisible = stable.drop(cut)
    val partialVisible = if (cut > stable.length) partial.drop(cut - stable.length) else partial

    val text = buildAnnotatedString {
        if (cut > 0) append("… ")
        withStyle(SpanStyle(color = colors.ink)) { append(stableVisible) }
        withStyle(SpanStyle(color = colors.ink.copy(alpha = 0.55f))) { append(partialVisible) }
    }
    BasicText(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "You said: " + stable + partial },
        style = styles.live,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Compact scrolling history for the current interaction. No bubbles; authorship is typographic. */
@Composable
fun AuraConversation(messages: List<AuraMessage>, modifier: Modifier = Modifier) {
    val reduce = LocalAuraReduceMotion.current
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            if (reduce) listState.scrollToItem(messages.size - 1)
            else listState.animateScrollToItem(messages.size - 1)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(messages, key = { it.id }) { m -> AuraMessageRow(m) }
    }
}

@Composable
private fun AuraMessageRow(m: AuraMessage) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val fromAura = m.author == AuraAuthor.AURA
    val label = (if (fromAura) "Aura: " else "You: ") + m.text
    Row(Modifier.fillMaxWidth().semantics { contentDescription = label }) {
        if (fromAura) {
            // a short strand of light marks Aura's lines
            Canvas(Modifier.padding(top = 3.dp).width(3.dp).height(18.dp)) {
                drawLine(
                    Brush.verticalGradient(listOf(colors.gold, colors.rose, colors.orchid)),
                    Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height),
                    size.width, StrokeCap.Round,
                )
            }
            Spacer(Modifier.width(10.dp))
            BasicText(m.text, style = styles.body.copy(color = colors.ink))
        } else {
            BasicText(m.text, style = styles.voice.copy(color = colors.inkDim))
        }
    }
}
