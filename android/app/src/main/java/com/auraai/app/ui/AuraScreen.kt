package com.auraai.app.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.contacts.ContactMatch

class AuraScreen(
    context: Context,
    onTurnOnFlashlight: () -> Unit,
    onTurnOffFlashlight: () -> Unit,
    onRunTypedCommand: (String) -> Unit,
    onConfirmAlarm: () -> Unit,
    onCancelAlarm: () -> Unit,
    onConfirmCall: () -> Unit,
    onCancelCall: () -> Unit,
    onConfirmAppManagement: () -> Unit,
    onCancelAppManagement: () -> Unit,
    onConfirmMessage: () -> Unit,
    onCancelMessage: () -> Unit,
    onConfirmSms: () -> Unit,
    onCancelSms: () -> Unit,
    onConfirmAddContact: () -> Unit,
    onCancelAddContact: () -> Unit,
    onConfirmDirectContactCreation: () -> Unit,
    onCancelDirectContactCreation: () -> Unit,
        onConfirmReminder: () -> Unit,
    onCancelReminder: () -> Unit,
    onConfirmUsageAccess: () -> Unit,
    onCancelUsageAccess: () -> Unit,
    onToggleVoice: () -> Unit,
    onStartVoiceInput: () -> Unit,
    private val onAppSelected: (LaunchableApp) -> Unit,
    private val onContactSelected: (ContactMatch) -> Unit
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

    private val usageAccessConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmUsageAccessButton = Button(context).apply {
        text = "Open Settings"
        visibility = View.GONE
        setOnClickListener {
            onConfirmUsageAccess()
        }
    }

    private val cancelUsageAccessButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        setOnClickListener {
            onCancelUsageAccess()
        }
    }

    private val alarmConfirmationText = TextView(context).apply {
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
        text = "Cancel Alarm"
        visibility = View.GONE
        setOnClickListener {
            onCancelAlarm()
        }
    }

    private val callConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmCallButton = Button(context).apply {
        text = "Call Now"
        visibility = View.GONE
        setOnClickListener {
            onConfirmCall()
        }
    }

    private val cancelCallButton = Button(context).apply {
        text = "Cancel Call"
        visibility = View.GONE
        setOnClickListener {
            onCancelCall()
        }
    }

    private val appManagementConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmAppManagementButton = Button(context).apply {
        text = "Open App Settings"
        visibility = View.GONE
        setOnClickListener {
            onConfirmAppManagement()
        }
    }

    private val cancelAppManagementButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        setOnClickListener {
            onCancelAppManagement()
        }
    }

    private val messageConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmMessageButton = Button(context).apply {
        text = "Open SMS Draft"
        visibility = View.GONE
        setOnClickListener {
            onConfirmMessage()
        }
    }

    private val cancelMessageButton = Button(context).apply {
        text = "Cancel Message"
        visibility = View.GONE
        setOnClickListener {
            onCancelMessage()
        }
    }

    private val smsConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmSmsButton = Button(context).apply {
        text = "Send Message"
        visibility = View.GONE
        setOnClickListener {
            onConfirmSms()
        }
    }

    private val cancelSmsButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        setOnClickListener {
            onCancelSms()
        }
    }

    private val addContactConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmAddContactButton = Button(context).apply {
        text = "Open Contact Editor"
        visibility = View.GONE
        setOnClickListener {
            onConfirmAddContact()
        }
    }

    private val cancelAddContactButton = Button(context).apply {
        text = "Cancel Contact"
        visibility = View.GONE
        setOnClickListener {
            onCancelAddContact()
        }
    }

    private val directContactCreationConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmDirectContactCreationButton = Button(context).apply {
        text = "Create Contact"
        visibility = View.GONE
        setOnClickListener {
            onConfirmDirectContactCreation()
        }
    }

    private val cancelDirectContactCreationButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        setOnClickListener {
            onCancelDirectContactCreation()
        }
    }

    private val reminderConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val confirmReminderButton = Button(context).apply {
        text = "Create Reminder"
        visibility = View.GONE
        setOnClickListener {
            onConfirmReminder()
        }
    }

    private val cancelReminderButton = Button(context).apply {
        text = "Cancel Reminder"
        visibility = View.GONE
        setOnClickListener {
            onCancelReminder()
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
        text = "Choose an app"
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val appChoiceContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    private val contactChoiceTitle = TextView(context).apply {
        text = "Choose a contact"
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setPadding(16, 20, 16, 8)
    }

    private val contactChoiceContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    private val contentView = LinearLayout(context).apply {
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
            text = "Try: “send a message”. Aura will ask who to message and what to say."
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
            contactChoiceTitle,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

                addView(
            contactChoiceContainer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            usageAccessConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmUsageAccessButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelUsageAccessButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            alarmConfirmationText,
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
            callConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmCallButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelCallButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            appManagementConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmAppManagementButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelAppManagementButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            messageConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmMessageButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelMessageButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            smsConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmSmsButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelSmsButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            addContactConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmAddContactButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelAddContactButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            directContactCreationConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmDirectContactCreationButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelDirectContactCreationButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 8
            }
        )

        addView(
            reminderConfirmationText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            confirmReminderButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addView(
            cancelReminderButton,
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

    val rootView = ScrollView(context).apply {
        isFillViewport = true

        addView(
            contentView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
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
        hideContactChoices()
        appChoiceContainer.removeAllViews()

        apps.forEach { app ->
            val button = Button(contentView.context).apply {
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

        rootView.post {
            rootView.smoothScrollTo(0, appChoiceTitle.top)
        }
    }

    fun hideAppChoices() {
        appChoiceTitle.visibility = View.GONE
        appChoiceContainer.visibility = View.GONE
        appChoiceContainer.removeAllViews()
    }

    fun showContactChoices(matches: List<ContactMatch>) {
        hideAppChoices()
        contactChoiceContainer.removeAllViews()

        matches.forEach { match ->
            val button = Button(contentView.context).apply {
                text = "${match.displayName} — ${match.phoneNumber}"
                setOnClickListener {
                    hideContactChoices()
                    onContactSelected(match)
                }
            }

            contactChoiceContainer.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = 8
                }
            )
        }

        contactChoiceTitle.visibility = View.VISIBLE
        contactChoiceContainer.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, contactChoiceTitle.top)
        }
    }

    fun hideContactChoices() {
        contactChoiceTitle.visibility = View.GONE
        contactChoiceContainer.visibility = View.GONE
        contactChoiceContainer.removeAllViews()
    }

    fun showUsageAccessConfirmation(message: String) {
        usageAccessConfirmationText.text = message
        usageAccessConfirmationText.visibility = View.VISIBLE
        confirmUsageAccessButton.visibility = View.VISIBLE
        cancelUsageAccessButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, usageAccessConfirmationText.top)
        }
    }

    fun hideUsageAccessConfirmation() {
        usageAccessConfirmationText.visibility = View.GONE
        confirmUsageAccessButton.visibility = View.GONE
        cancelUsageAccessButton.visibility = View.GONE
    }

    fun showAlarmConfirmation(message: String) {
        alarmConfirmationText.text = message
        alarmConfirmationText.visibility = View.VISIBLE
        confirmAlarmButton.visibility = View.VISIBLE
        cancelAlarmButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, alarmConfirmationText.top)
        }
    }

    fun hideAlarmConfirmation() {
        alarmConfirmationText.visibility = View.GONE
        confirmAlarmButton.visibility = View.GONE
        cancelAlarmButton.visibility = View.GONE
    }

    fun showCallConfirmation(message: String) {
        callConfirmationText.text = message
        callConfirmationText.visibility = View.VISIBLE
        confirmCallButton.visibility = View.VISIBLE
        cancelCallButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, callConfirmationText.top)
        }
    }

    fun hideCallConfirmation() {
        callConfirmationText.visibility = View.GONE
        confirmCallButton.visibility = View.GONE
        cancelCallButton.visibility = View.GONE
    }

    fun showAppManagementConfirmation(message: String) {
        appManagementConfirmationText.text = message
        appManagementConfirmationText.visibility = View.VISIBLE
        confirmAppManagementButton.visibility = View.VISIBLE
        cancelAppManagementButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(
                0,
                appManagementConfirmationText.top
            )
        }
    }

    fun hideAppManagementConfirmation() {
        appManagementConfirmationText.visibility = View.GONE
        confirmAppManagementButton.visibility = View.GONE
        cancelAppManagementButton.visibility = View.GONE
    }

    fun showMessageConfirmation(message: String) {
        messageConfirmationText.text = message
        messageConfirmationText.visibility = View.VISIBLE
        confirmMessageButton.visibility = View.VISIBLE
        cancelMessageButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, messageConfirmationText.top)
        }
    }

    fun hideMessageConfirmation() {
        messageConfirmationText.visibility = View.GONE
        confirmMessageButton.visibility = View.GONE
        cancelMessageButton.visibility = View.GONE
    }

    fun showSmsConfirmation(message: String) {
        smsConfirmationText.text = message
        smsConfirmationText.visibility = View.VISIBLE
        confirmSmsButton.visibility = View.VISIBLE
        cancelSmsButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, smsConfirmationText.top)
        }
    }

    fun hideSmsConfirmation() {
        smsConfirmationText.visibility = View.GONE
        confirmSmsButton.visibility = View.GONE
        cancelSmsButton.visibility = View.GONE
    }

    fun showAddContactConfirmation(message: String) {
        addContactConfirmationText.text = message
        addContactConfirmationText.visibility = View.VISIBLE
        confirmAddContactButton.visibility = View.VISIBLE
        cancelAddContactButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(
                0,
                addContactConfirmationText.top
            )
        }
    }

    fun hideAddContactConfirmation() {
        addContactConfirmationText.visibility = View.GONE
        confirmAddContactButton.visibility = View.GONE
        cancelAddContactButton.visibility = View.GONE
    }

    fun showDirectContactCreationConfirmation(message: String) {
        directContactCreationConfirmationText.text = message
        directContactCreationConfirmationText.visibility = View.VISIBLE
        confirmDirectContactCreationButton.visibility = View.VISIBLE
        cancelDirectContactCreationButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, directContactCreationConfirmationText.top)
        }
    }

    fun hideDirectContactCreationConfirmation() {
        directContactCreationConfirmationText.visibility = View.GONE
        confirmDirectContactCreationButton.visibility = View.GONE
        cancelDirectContactCreationButton.visibility = View.GONE
    }

    fun showReminderConfirmation(message: String) {
        reminderConfirmationText.text = message
        reminderConfirmationText.visibility = View.VISIBLE
        confirmReminderButton.visibility = View.VISIBLE
        cancelReminderButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, reminderConfirmationText.top)
        }
    }

    fun hideReminderConfirmation() {
        reminderConfirmationText.visibility = View.GONE
        confirmReminderButton.visibility = View.GONE
        cancelReminderButton.visibility = View.GONE
    }

    fun updateVoiceButton(isMuted: Boolean) {
        voiceButton.text = if (isMuted) {
            "Unmute Voice"
        } else {
            "Mute Voice"
        }
    }
}