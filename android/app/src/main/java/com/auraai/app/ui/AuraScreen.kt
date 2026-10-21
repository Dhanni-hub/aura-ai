package com.auraai.app.ui

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.graphics.Typeface
import com.auraai.app.R
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.contacts.ContactMatch
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.AuraTextSize
import com.auraai.app.settings.AuraTheme

enum class VoiceInputState {
    IDLE, LISTENING, SPEAKING
}

class AuraScreen(
    private val context: Context,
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
    onConfirmAccessibility: () -> Unit,
    onCancelAccessibility: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    private val onAppSelected: (LaunchableApp) -> Unit,
    private val onContactSelected: (ContactMatch) -> Unit
) {
    private val isDarkMode = when (AuraPreferences.getTheme(context)) {
        AuraTheme.DARK -> true
        AuraTheme.LIGHT -> false
        AuraTheme.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val textScale = AuraPreferences.getTextSize(context).scale
    private val primaryColor = if (isDarkMode) Color.WHITE else Color.rgb(80, 79, 190)
    private val surfaceColor = if (isDarkMode) Color.TRANSPARENT else Color.argb(150, 255, 255, 255)
    private val textColor = if (isDarkMode) Color.WHITE else Color.rgb(31, 34, 49)
    private val mutedTextColor = if (isDarkMode) Color.WHITE else Color.rgb(91, 96, 116)
    private val backgroundColor = if (isDarkMode) Color.BLACK else Color.rgb(237, 242, 250)
    private val companionModeStatus = TextView(context).apply {
        textSize = sp(13f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(if (isDarkMode) Color.rgb(151, 235, 213) else Color.rgb(30, 112, 93))
        setPadding(dp(14), dp(8), dp(14), dp(8))
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun sp(value: Float): Float = value * textScale

    private fun rounded(color: Int, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius * context.resources.displayMetrics.density
            setColor(color)
        }
    }

    private fun oval(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun stylePrimaryButton(button: Button) {
        button.background = rounded(if (isDarkMode) Color.WHITE else Color.argb(210, 220, 225, 255), 18f)
        button.setTextColor(if (isDarkMode) Color.BLACK else textColor)
        button.isAllCaps = false
        button.setPadding(dp(18), dp(10), dp(18), dp(10))
    }

    private fun styleSecondaryButton(button: Button) {
        val bgColor = if (isDarkMode) Color.BLACK else Color.argb(180, 255, 255, 255)
        button.background = rounded(bgColor, 8f)
        button.setTextColor(textColor)
        button.isAllCaps = false
        button.setPadding(dp(18), dp(10), dp(18), dp(10))
    }

    private val commandInput = EditText(context).apply {
        hint = "Type a command"
        textSize = sp(15f)
        setSingleLine(true)
        imeOptions = EditorInfo.IME_ACTION_DONE
        background = rounded(surfaceColor, 20f)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        setTextColor(textColor)
        setHintTextColor(mutedTextColor)
    }

    val statusText = TextView(context).apply {
        text = "Ready to help."
        textSize = sp(15f)
        gravity = Gravity.CENTER
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        setTextColor(textColor)
        setPadding(dp(16), dp(10), dp(16), dp(10))
    }

    private val tapToTalkButton = Button(context).apply {
        text = "Tap to Talk"
        textSize = sp(17f)
        gravity = Gravity.CENTER
        background = rounded(if (isDarkMode) Color.rgb(207, 249, 238) else Color.rgb(42, 117, 206), 16f)
        setTextColor(if (isDarkMode) Color.rgb(8, 28, 34) else Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        isAllCaps = false
        minHeight = dp(56)
        setOnClickListener { onStartVoiceInput() }
    }

    private val settingsButton = iconButton(R.drawable.ic_settings, "Open Settings") { onOpenSettings() }
    private val accessibilityCardStatus = TextView(context).apply {
        textSize = sp(12f)
        setTextColor(mutedTextColor)
        maxLines = 2
        text = "Screen Reading requires Aura AccessibilityService."
    }
    private val accessibilityButton = Button(context).apply {
        text = "Accessibility settings"
        textSize = sp(13f)
        isAllCaps = false
        background = rounded(surfaceColor, 12f)
        setTextColor(textColor)
        setOnClickListener { onOpenAccessibilitySettings() }
    }
    private val activationHeadline = TextView(context).apply {
        text = "Ready when you are"
        textSize = sp(24f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(if (isDarkMode) Color.WHITE else Color.rgb(31, 34, 49))
    }

    private val appChoiceTitle = promptTitle("Choose an app")
    private val appChoiceContainer = choiceContainer()
    private val contactChoiceTitle = promptTitle("Choose a contact")
    private val contactChoiceContainer = choiceContainer()

    private val usageAccessConfirmationText = hiddenPrompt()
    private val confirmUsageAccessButton = actionButton("Open Settings", onConfirmUsageAccess)
    private val cancelUsageAccessButton = secondaryActionButton("Cancel", onCancelUsageAccess)
    private val alarmConfirmationText = hiddenPrompt()
    private val confirmAlarmButton = actionButton("Confirm Alarm", onConfirmAlarm)
    private val cancelAlarmButton = secondaryActionButton("Cancel Alarm", onCancelAlarm)
    private val callConfirmationText = hiddenPrompt()
    private val confirmCallButton = actionButton("Call Now", onConfirmCall)
    private val cancelCallButton = secondaryActionButton("Cancel Call", onCancelCall)
    private val appManagementConfirmationText = hiddenPrompt()
    private val confirmAppManagementButton = actionButton("Open App Settings", onConfirmAppManagement)
    private val cancelAppManagementButton = secondaryActionButton("Cancel", onCancelAppManagement)
    private val messageConfirmationText = hiddenPrompt()
    private val confirmMessageButton = actionButton("Open SMS Draft", onConfirmMessage)
    private val cancelMessageButton = secondaryActionButton("Cancel Message", onCancelMessage)
    private val smsConfirmationText = hiddenPrompt()
    private val confirmSmsButton = actionButton("Send Message", onConfirmSms)
    private val cancelSmsButton = secondaryActionButton("Cancel", onCancelSms)
    private val addContactConfirmationText = hiddenPrompt()
    private val confirmAddContactButton = actionButton("Open Contact Editor", onConfirmAddContact)
    private val cancelAddContactButton = secondaryActionButton("Cancel Contact", onCancelAddContact)
    private val directContactCreationConfirmationText = hiddenPrompt()
    private val confirmDirectContactCreationButton = actionButton("Create Contact", onConfirmDirectContactCreation)
    private val cancelDirectContactCreationButton = secondaryActionButton("Cancel", onCancelDirectContactCreation)
    private val accessibilityConfirmationText = hiddenPrompt()
    private val confirmAccessibilityButton = actionButton("Open Settings", onConfirmAccessibility)
    private val cancelAccessibilityButton = secondaryActionButton("Cancel", onCancelAccessibility)
    private val reminderConfirmationText = hiddenPrompt()
    private val confirmReminderButton = actionButton("Create Reminder", onConfirmReminder)
    private val cancelReminderButton = secondaryActionButton("Cancel Reminder", onCancelReminder)

    private fun promptTitle(title: String): TextView {
        return TextView(context).apply {
            text = title
            textSize = sp(16f)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setTextColor(textColor)
            setPadding(dp(16), dp(20), dp(16), dp(8))
        }
    }

    private fun hiddenPrompt(): TextView {
        return TextView(context).apply {
            textSize = sp(16f)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setTextColor(textColor)
            setPadding(dp(16), dp(20), dp(16), dp(8))
        }
    }

    private fun choiceContainer(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(8), 0, dp(8), 0)
        }
    }

    private fun actionButton(textValue: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = textValue
            visibility = View.GONE
            stylePrimaryButton(this)
            setOnClickListener { onClick() }
        }
    }

    private fun secondaryActionButton(textValue: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = textValue
            visibility = View.GONE
            styleSecondaryButton(this)
            setOnClickListener { onClick() }
        }
    }

    private val contentView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(24), dp(18), dp(24), dp(28))

        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = "Aura"
                textSize = sp(26f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(primaryColor)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(settingsButton, LinearLayout.LayoutParams(dp(52), dp(52)))
        }

        val sendButton = iconButton(R.drawable.ic_send, "Send command") { onRunTypedCommand(commandInput.text.toString()) }

        val typedRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(commandInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(sendButton, LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                leftMargin = dp(8)
            })
        }

        commandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onRunTypedCommand(commandInput.text.toString())
                true
            } else {
                false
            }
        }

        addView(topBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(companionModeStatus, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                if (isDarkMode) intArrayOf(Color.rgb(13, 34, 42), Color.rgb(19, 26, 48))
                else intArrayOf(Color.rgb(227, 239, 255), Color.rgb(240, 232, 255))
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), if (isDarkMode) Color.rgb(52, 91, 99) else Color.rgb(211, 217, 239))
            }
            setPadding(dp(24), dp(28), dp(24), dp(26))
            addView(TextView(context).apply {
                text = "A U R A   /   PERSONAL ASSISTANT"
                textSize = sp(11f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(if (isDarkMode) Color.rgb(151, 235, 213) else Color.rgb(72, 91, 157))
            })
            addView(activationHeadline, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) })
            addView(TextView(context).apply {
                text = "Your conversation opens in Aura's summoned assistant."
                textSize = sp(14f)
                gravity = Gravity.CENTER
                setTextColor(mutedTextColor)
                setPadding(0, dp(8), 0, dp(20))
            })
            addView(tapToTalkButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(20)
        })
        addView(statusText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surfaceColor, 18f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(accessibilityCardStatus)
            addView(accessibilityButton, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })
        addView(typedRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })

        addView(appChoiceTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(appChoiceContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(contactChoiceTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(contactChoiceContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        addConfirmationCard(usageAccessConfirmationText, confirmUsageAccessButton, cancelUsageAccessButton)
        addConfirmationCard(alarmConfirmationText, confirmAlarmButton, cancelAlarmButton)
        addConfirmationCard(callConfirmationText, confirmCallButton, cancelCallButton)
        addConfirmationCard(appManagementConfirmationText, confirmAppManagementButton, cancelAppManagementButton)
        addConfirmationCard(messageConfirmationText, confirmMessageButton, cancelMessageButton)
        addConfirmationCard(smsConfirmationText, confirmSmsButton, cancelSmsButton)
        addConfirmationCard(addContactConfirmationText, confirmAddContactButton, cancelAddContactButton)
        addConfirmationCard(directContactCreationConfirmationText, confirmDirectContactCreationButton, cancelDirectContactCreationButton)
        addConfirmationCard(accessibilityConfirmationText, confirmAccessibilityButton, cancelAccessibilityButton)
        addConfirmationCard(reminderConfirmationText, confirmReminderButton, cancelReminderButton)
    }

    private fun LinearLayout.addConfirmationCard(text: View, primary: View, secondary: View) {
        val wrapper = FrameLayout(context).apply {
            setPadding(0, dp(16), 0, dp(16))
            visibility = View.GONE
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surfaceColor, 20f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(text)
            addView(primary, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })
            addView(secondary, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        }
        wrapper.addView(card)
        text.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            wrapper.visibility = if (text.visibility == View.VISIBLE) View.VISIBLE else View.GONE
        }
        addView(wrapper, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun iconButton(icon: Int, description: String, onClick: () -> Unit): ImageButton {
        return ImageButton(context).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(if (isDarkMode) Color.BLACK else Color.WHITE)
            contentDescription = description
            background = rounded(if (isDarkMode) Color.WHITE else primaryColor, 18f)
            setPadding(dp(13), dp(13), dp(13), dp(13))
            setOnClickListener { onClick() }
        }
    }

    val rootView = ScrollView(context).apply {
        isFillViewport = true
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (isDarkMode) intArrayOf(Color.BLACK, Color.BLACK, Color.BLACK)
            else intArrayOf(Color.rgb(237, 242, 250), Color.rgb(249, 246, 255), Color.rgb(235, 248, 248))
        )
        addView(contentView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
    }

    fun showStatus(message: String) {
        statusText.text = message
    }

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun clearCommandInput() {
        commandInput.text.clear()
    }

    fun showRecognizedCommand(transcript: String) {
        commandInput.setText(transcript)
        commandInput.setSelection(transcript.length)
    }

    fun updateVoiceInputButton(state: VoiceInputState) {
        when (state) {
            VoiceInputState.LISTENING -> {
                tapToTalkButton.isEnabled = false
                tapToTalkButton.text = "Listening in Aura..."
                activationHeadline.text = "Listening"
            }
            VoiceInputState.SPEAKING -> {
                tapToTalkButton.isEnabled = false
                tapToTalkButton.text = "Speaking"
                activationHeadline.text = "Preparing your response"
            }
            VoiceInputState.IDLE -> {
                tapToTalkButton.isEnabled = true
                tapToTalkButton.text = "Tap to Talk"
                if (companionModeStatus.visibility != View.VISIBLE) activationHeadline.text = "Ready when you are"
            }
        }
    }

    fun setVisualState(state: AuraVisualState) {
        activationHeadline.text = when (state) {
            AuraVisualState.IDLE -> "Ready when you are"
            AuraVisualState.LISTENING -> "Listening"
            AuraVisualState.THINKING -> "Thinking"
            AuraVisualState.CONFIRMING -> "Awaiting confirmation"
            AuraVisualState.EXECUTING -> "Working on it"
            AuraVisualState.SUCCESS -> "All set"
            AuraVisualState.ERROR -> "Let's try that again"
            AuraVisualState.OFFLINE -> "Available offline"
        }
    }

    fun setCompanionMode(active: Boolean, paused: Boolean = false) {
        companionModeStatus.text = if (paused) "COMPANION MODE  ·  PAUSED" else "COMPANION MODE  ·  ACTIVE"
        companionModeStatus.visibility = if (active) View.VISIBLE else View.GONE
        activationHeadline.text = when {
            paused -> "Conversation paused"
            active -> "Here with you"
            else -> "Ready when you are"
        }
    }

    fun setAccessibilityEnabled(enabled: Boolean) {
        accessibilityCardStatus.text = if (enabled) {
            "Aura AccessibilityService is enabled. Screen Reading is available."
        } else {
            "Screen Reading requires Aura AccessibilityService."
        }
        accessibilityButton.text = if (enabled) "Accessibility settings" else "Enable Accessibility"
    }

    fun setTapToTalkVisible(visible: Boolean) {
        tapToTalkButton.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun showAppChoices(apps: List<LaunchableApp>) {
        hideContactChoices()
        appChoiceContainer.removeAllViews()
        apps.forEach { app ->
            appChoiceContainer.addView(Button(context).apply {
                text = app.label
                styleSecondaryButton(this)
                setOnClickListener {
                    hideAppChoices()
                    onAppSelected(app)
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            })
        }
        appChoiceTitle.visibility = View.VISIBLE
        appChoiceContainer.visibility = View.VISIBLE
        rootView.post { rootView.smoothScrollTo(0, appChoiceTitle.top) }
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
            contactChoiceContainer.addView(Button(context).apply {
                text = "${match.displayName}\n${match.phoneNumber}"
                styleSecondaryButton(this)
                setOnClickListener {
                    hideContactChoices()
                    onContactSelected(match)
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            })
        }
        contactChoiceTitle.visibility = View.VISIBLE
        contactChoiceContainer.visibility = View.VISIBLE
        rootView.post { rootView.smoothScrollTo(0, contactChoiceTitle.top) }
    }

    fun hideContactChoices() {
        contactChoiceTitle.visibility = View.GONE
        contactChoiceContainer.visibility = View.GONE
        contactChoiceContainer.removeAllViews()
    }

    fun showUsageAccessConfirmation(message: String) = showConfirmation(message, usageAccessConfirmationText, confirmUsageAccessButton, cancelUsageAccessButton)
    fun hideUsageAccessConfirmation() = hideConfirmation(usageAccessConfirmationText, confirmUsageAccessButton, cancelUsageAccessButton)
    fun showAlarmConfirmation(message: String) = showConfirmation(message, alarmConfirmationText, confirmAlarmButton, cancelAlarmButton)
    fun hideAlarmConfirmation() = hideConfirmation(alarmConfirmationText, confirmAlarmButton, cancelAlarmButton)
    fun showCallConfirmation(message: String) = showConfirmation(message, callConfirmationText, confirmCallButton, cancelCallButton)
    fun hideCallConfirmation() = hideConfirmation(callConfirmationText, confirmCallButton, cancelCallButton)
    fun showAppManagementConfirmation(message: String) = showConfirmation(message, appManagementConfirmationText, confirmAppManagementButton, cancelAppManagementButton)
    fun hideAppManagementConfirmation() = hideConfirmation(appManagementConfirmationText, confirmAppManagementButton, cancelAppManagementButton)
    fun showMessageConfirmation(message: String) = showConfirmation(message, messageConfirmationText, confirmMessageButton, cancelMessageButton)
    fun hideMessageConfirmation() = hideConfirmation(messageConfirmationText, confirmMessageButton, cancelMessageButton)
    fun showSmsConfirmation(message: String) = showConfirmation(message, smsConfirmationText, confirmSmsButton, cancelSmsButton)
    fun hideSmsConfirmation() = hideConfirmation(smsConfirmationText, confirmSmsButton, cancelSmsButton)
    fun showAddContactConfirmation(message: String) = showConfirmation(message, addContactConfirmationText, confirmAddContactButton, cancelAddContactButton)
    fun hideAddContactConfirmation() = hideConfirmation(addContactConfirmationText, confirmAddContactButton, cancelAddContactButton)
    fun showDirectContactCreationConfirmation(message: String) = showConfirmation(message, directContactCreationConfirmationText, confirmDirectContactCreationButton, cancelDirectContactCreationButton)
    fun hideDirectContactCreationConfirmation() = hideConfirmation(directContactCreationConfirmationText, confirmDirectContactCreationButton, cancelDirectContactCreationButton)
    fun showAccessibilityConfirmation(message: String) = showConfirmation(message, accessibilityConfirmationText, confirmAccessibilityButton, cancelAccessibilityButton)
    fun hideAccessibilityConfirmation() = hideConfirmation(accessibilityConfirmationText, confirmAccessibilityButton, cancelAccessibilityButton)
    fun showReminderConfirmation(message: String) = showConfirmation(message, reminderConfirmationText, confirmReminderButton, cancelReminderButton)
    fun hideReminderConfirmation() = hideConfirmation(reminderConfirmationText, confirmReminderButton, cancelReminderButton)

    private fun showConfirmation(message: String, text: TextView, primary: Button, secondary: Button) {
        text.text = message
        text.visibility = View.VISIBLE
        primary.visibility = View.VISIBLE
        secondary.visibility = View.VISIBLE
        rootView.post { rootView.smoothScrollTo(0, text.top) }
    }

    private fun hideConfirmation(text: TextView, primary: Button, secondary: Button) {
        text.visibility = View.GONE
        primary.visibility = View.GONE
        secondary.visibility = View.GONE
    }

    fun updateVoiceButton(isMuted: Boolean) {
        // Voice response preference lives in Settings; this method is kept for existing lifecycle wiring.
    }
}
