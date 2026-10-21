package com.aura.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.LocalAuraColors
import com.aura.ui.theme.LocalAuraReduceMotion
import com.aura.ui.theme.LocalAuraText

/** 48dp touch target, 24dp glyph, soft press halo instead of a ripple/border. */
@Composable
fun AuraIconButton(
    kind: AuraIconKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalAuraColors.current.ink,
    rotation: Float = 0f,
    size: Dp = 48.dp,
) {
    val colors = LocalAuraColors.current
    val reduce = LocalAuraReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = if (reduce) snap() else tween(120),
        label = "btnScale",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind {
                if (pressed) {
                    drawCircle(
                        Brush.radialGradient(listOf(colors.gold.copy(alpha = 0.35f), Color.Transparent)),
                    )
                }
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        AuraIcon(kind, tint, Modifier.size(24.dp).rotate(rotation))
    }
}

@Composable
fun AuraSettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    AuraIconButton(AuraIconKind.TUNE, "Aura settings", onClick, modifier)

@Composable
fun AuraAttachmentButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    AuraIconButton(AuraIconKind.PLUS, "Attach a file", onClick, modifier)

@Composable
fun AuraSendButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    AuraIconButton(AuraIconKind.SEND, "Send message", onClick, modifier, tint = LocalAuraColors.current.rose)

/** Text-only action (e.g. "Cancel" while listening). */
@Composable
fun AuraTextButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = styles.button.copy(color = colors.inkDim))
    }
}

/** The one saturated element in the bar. A pill, not a circle; swaps to Stop while listening. */
@Composable
fun AuraMicButton(listening: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAuraColors.current
    val reduce = LocalAuraReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = if (reduce) snap() else tween(120),
        label = "micScale",
    )
    val label = if (listening) "Stop listening" else "Start listening"
    Box(
        modifier = modifier
            .size(width = 60.dp, height = 48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(Brush.horizontalGradient(listOf(colors.primaryFrom, colors.primaryTo))),
            contentAlignment = Alignment.Center,
        ) {
            AuraIcon(
                if (listening) AuraIconKind.STOP else AuraIconKind.MIC,
                colors.onPrimary,
                Modifier.size(22.dp),
            )
        }
    }
}

/**
 * [+] [ text field ] [send] [mic]. The field has no outline: a faint wash and a glowing
 * underline that brightens on focus, so it reads as part of the light, not a stock TextField.
 */
@Composable
fun AuraInputBar(
    state: AuraUiState,
    onSend: (String) -> Unit,
    onAttach: () -> Unit,
    onMicClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAuraColors.current
    val styles = LocalAuraText.current
    val reduce = LocalAuraReduceMotion.current
    var text by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(
        targetValue = if (focused) 0.95f else 0.35f,
        animationSpec = if (reduce) snap() else tween(220),
        label = "fieldGlow",
    )
    val canSend = text.isNotBlank()
    val submit = {
        if (text.isNotBlank()) {
            onSend(text.trim())
            text = ""
        }
    }

    Row(modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        AuraAttachmentButton(onAttach)
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                .drawBehind {
                    drawRoundRect(colors.wash, cornerRadius = CornerRadius(22.dp.toPx()))
                    val inset = 14.dp.toPx()
                    val y = size.height - 1.dp.toPx()
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                colors.gold.copy(alpha = glow),
                                colors.rose.copy(alpha = glow),
                                colors.orchid.copy(alpha = glow),
                                Color.Transparent,
                            ),
                            startX = 0f,
                            endX = size.width,
                        ),
                        start = Offset(inset, y),
                        end = Offset(size.width - inset, y),
                        strokeWidth = 1.5f.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        if (focused != it.isFocused) {
                            focused = it.isFocused
                            onFocusChanged(it.isFocused)
                        }
                    }
                    .semantics { contentDescription = "Message to Aura" },
                textStyle = styles.input.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.rose),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            BasicText(
                                text = if (state == AuraUiState.LISTENING) "Or type instead" else "Ask Aura",
                                style = styles.input.copy(color = colors.inkFaint),
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
            )
        }
        if (canSend) AuraSendButton({ submit() })
        AuraMicButton(listening = state == AuraUiState.LISTENING, onClick = onMicClick)
    }
}
