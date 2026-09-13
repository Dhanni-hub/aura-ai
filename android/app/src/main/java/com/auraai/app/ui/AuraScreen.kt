package com.auraai.app.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.auraai.app.tools.apps.LaunchableApp

class AuraScreen(
    context: Context,
    onTurnOnFlashlight: () -> Unit,
    onTurnOffFlashlight: () -> Unit,
    onRunTypedCommand: (String) -> Unit,
    onConfirmAlarm: () -> Unit,
    onCancelAlarm: () -> Unit,
    onToggleVoice: () -> Unit,
    onStartVoiceInput: () -> Unit,
    private val onAppSelected: (LaunchableApp) -> Unit
) {
    private val commandInput = EditText(context).apply {
        hint = "Type or speak a command..."
        textSize = 16f
        setSingleLine(true)
        imeOptions = EditorInfo.IME_ACTION_DONE
    }

    val statusText = TextView(context).apply {
        text = "Ready to help."
        textSize = 18f
        gravity = Gravity.CENTER
        setPadding(24, 24, 24, 24)
    }

    private val confirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmAlarmButton = Button(context).apply {
        text = "Confirm Alarm"
        visibility = View.GONE
        setOnClickListener {
            onConfirmAlarm()
        }
    }

    private val cancelAlarmButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        setOnClickListener {
            onCancelAlarm()
        }
    }

    private val voiceButton = Button(context).apply {
        text = "Mute Voice"
        setOnClickListener {
            onToggleVoice()
        }
    }

    private val tapToTalkButton = Button(context).apply {
        text = "Tap to Talk"
        setOnClickListener {
            onStartVoiceInput()
        }
    }

    private val appChoiceTitle = TextView(context).apply {
        text = "Choose an app to open"
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val appChoiceContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    val rootView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(32, 32, 32, 32)

        val titleText = TextView(context).apply {
            text = "Aura AI"
            textSize = 32f
            gravity = Gravity.CENTER
            setPadding(24, 48, 24, 16)
        }

        val orbText = TextView(context).apply {
            text = "A"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(108, 77, 255))
            setPadding(64, 40, 64, 40)
        }

        val runCommandButton = Button(context).apply {
            text = "Run Command"
            setOnClickListener {
                onRunTypedCommand(commandInput.text.toString())
            }
        }

        val onButton = Button(context).apply {
            text = "Turn On Flashlight"
            setOnClickListener {
                onTurnOnFlashlight()
            }
        }

        val offButton = Button(context).apply {
            text = "Turn Off Flashlight"
            setOnClickListener {
                onTurnOffFlashlight()
            }
        }

        val helpText = TextView(context).apply {
            text = "Try typing or saying: “open WhatsApp”, “turn on flashlight”, or “set alarm for 7 AM”"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(16, 20, 16, 12)
        }

        commandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onRunTypedCommand(commandInput.text.toString())
                true
            } else {
                false
            }
        }

        addView(
            titleText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            orbText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
            }
        )

        addView(
            statusText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 32
            }
        )

        addView(
            commandInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
        )

        addView(
            runCommandButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 12
            }
        )

        addView(
            tapToTalkButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            helpText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            voiceButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            appChoiceTitle,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            appChoiceContainer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmAlarmButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelAlarmButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            onButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
        )

        addView(
            offButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
        )
    }

    fun showStatus(message: String) {
        statusText.text = message
    }

    fun clearCommandInput() {
        commandInput.text.clear()
    }

    fun showRecognizedCommand(transcript: String) {
        commandInput.setText(transcript)
        commandInput.setSelection(transcript.length)
    }

    fun updateVoiceInputButton(isListening: Boolean) {
        tapToTalkButton.isEnabled = !isListening
        tapToTalkButton.text = if (isListening) {
            "Listening..."
        } else {
            "Tap to Talk"
        }
    }

    fun showAppChoices(apps: List<LaunchableApp>) {
        appChoiceContainer.removeAllViews()

        apps.forEach { app ->
            val button = Button(rootView.context).apply {
                text = app.label
                setOnClickListener {
                    hideAppChoices()
                    onAppSelected(app)
                }
            }

            appChoiceContainer.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 8
                }
            )
        }

        appChoiceTitle.visibility = View.VISIBLE
        appChoiceContainer.visibility = View.VISIBLE
    }

    fun hideAppChoices() {
        appChoiceTitle.visibility = View.GONE
        appChoiceContainer.visibility = View.GONE
        appChoiceContainer.removeAllViews()
    }

    fun showAlarmConfirmation(message: String) {
        confirmationText.text = message
        confirmationText.visibility = View.VISIBLE
        confirmAlarmButton.visibility = View.VISIBLE
        cancelAlarmButton.visibility = View.VISIBLE
    }

    fun hideAlarmConfirmation() {
        confirmationText.visibility = View.GONE
        confirmAlarmButton.visibility = View.GONE
        cancelAlarmButton.visibility = View.GONE
    }

    fun updateVoiceButton(isMuted: Boolean) {
        voiceButton.text = if (isMuted) {
            "Unmute Voice"
        } else {
            "Mute Voice"
        }
    }
}