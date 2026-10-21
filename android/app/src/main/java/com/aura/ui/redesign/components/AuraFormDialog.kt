package com.aura.ui.redesign.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aura.ui.redesign.theme.Aura

data class AuraFormDialogField(
    val label: String,
    val value: String = "",
    val placeholder: String = "",
    val multiline: Boolean = false,
)

data class AuraFormDialogSpec(
    val title: String,
    val message: String? = null,
    val fields: List<AuraFormDialogField> = emptyList(),
    val confirmLabel: String = "Done",
    val cancelLabel: String? = "Cancel",
    val destructive: Boolean = false,
    val onConfirm: (List<String>) -> Unit,
)

@Composable
fun AuraFormDialog(
    spec: AuraFormDialogSpec,
    onDismiss: () -> Unit,
) {
    val values = remember(spec) { spec.fields.map { mutableStateOf(it.value) } }
    val c = Aura.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).padding(horizontal = 24.dp),
            strong = true,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                AuraText(spec.title, style = Aura.type.title)
                if (spec.message != null) {
                    Spacer(Modifier.height(8.dp))
                    AuraText(spec.message, style = Aura.type.body, color = c.textSecondary)
                }
                spec.fields.forEachIndexed { index, field ->
                    Spacer(Modifier.height(14.dp))
                    AuraText(field.label, style = Aura.type.label, color = c.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    AuraTextField(
                        value = values[index].value,
                        onValueChange = { values[index].value = it },
                        description = field.label,
                        placeholder = field.placeholder,
                        singleLine = !field.multiline,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (spec.cancelLabel != null) {
                        AuraTextButton(spec.cancelLabel, onDismiss)
                    }
                    AuraButton(
                        text = spec.confirmLabel,
                        onClick = {
                            spec.onConfirm(values.map { it.value })
                            onDismiss()
                        },
                        style = if (spec.destructive) AuraButtonStyle.Danger else AuraButtonStyle.Primary,
                    )
                }
            }
        }
    }
}
