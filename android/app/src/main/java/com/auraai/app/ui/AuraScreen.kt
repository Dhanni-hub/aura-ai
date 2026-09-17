package com.auraai.app.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.contacts.ContactMatch

enum class VoiceInputState {
    IDLE, LISTENING, SPEAKING
}

class AuraScreen(
    private val context: Context,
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
    onConfirmAccessibility: () -> Unit,
    onCancelAccessibility: () -> Unit,
    onToggleVoice: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleHotword: (Boolean) -> Unit,
    private val onAppSelected: (LaunchableApp) -> Unit,
    private val onContactSelected: (ContactMatch) -> Unit
) {
    private val isDarkMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private val primaryColor = Color.rgb(108, 77, 255)
    private val surfaceColor = if (isDarkMode) Color.rgb(45, 45, 48) else Color.rgb(245, 246, 250)
    private val textColor = if (isDarkMode) Color.WHITE else Color.rgb(30, 30, 30)
    private val backgroundColor = if (isDarkMode) Color.rgb(30, 30, 30) else Color.WHITE

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun createRoundedDrawable(color: Int, radius: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius * context.resources.displayMetrics.density
            setColor(color)
        }
    }

    private fun stylePrimaryButton(button: Button) {
        button.background = createRoundedDrawable(primaryColor, 12f)
        button.setTextColor(Color.WHITE)
        button.isAllCaps = false
        button.setPadding(dp(24), dp(12), dp(24), dp(12))
    }

    private fun styleSecondaryButton(button: Button) {
        val bgColor = if (isDarkMode) Color.rgb(60, 60, 64) else Color.LTGRAY
        button.background = createRoundedDrawable(bgColor, 12f)
        button.setTextColor(textColor)
        button.isAllCaps = false
        button.setPadding(dp(20), dp(10), dp(20), dp(10))
    }

    private val commandInput = EditText(context).apply {
        hint = "Ask Aura or type a command..."
        textSize = 16f
        setSingleLine(true)
        imeOptions = EditorInfo.IME_ACTION_DONE
        background = createRoundedDrawable(surfaceColor, 8f)
        setPadding(dp(16), dp(12), dp(16), dp(12))
        setTextColor(textColor)
        setHintTextColor(Color.GRAY)
    }

    val statusText = TextView(context).apply {
        text = "Ready to help."
        textSize = 18f
        gravity = Gravity.CENTER
        setTextColor(textColor)
        setPadding(dp(24), dp(24), dp(24), dp(24))
    }

    private val usageAccessConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmUsageAccessButton = Button(context).apply {
        text = "Open Settings"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmUsageAccess() }
    }

    private val cancelUsageAccessButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelUsageAccess() }
    }

    private val alarmConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmAlarmButton = Button(context).apply {
        text = "Confirm Alarm"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmAlarm() }
    }

    private val cancelAlarmButton = Button(context).apply {
        text = "Cancel Alarm"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelAlarm() }
    }

    private val callConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmCallButton = Button(context).apply {
        text = "Call Now"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmCall() }
    }

    private val cancelCallButton = Button(context).apply {
        text = "Cancel Call"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelCall() }
    }

    private val appManagementConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmAppManagementButton = Button(context).apply {
        text = "Open App Settings"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmAppManagement() }
    }

    private val cancelAppManagementButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelAppManagement() }
    }

    private val messageConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmMessageButton = Button(context).apply {
        text = "Open SMS Draft"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmMessage() }
    }

    private val cancelMessageButton = Button(context).apply {
        text = "Cancel Message"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelMessage() }
    }

    private val smsConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmSmsButton = Button(context).apply {
        text = "Send Message"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmSms() }
    }

    private val cancelSmsButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelSms() }
    }

    private val addContactConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmAddContactButton = Button(context).apply {
        text = "Open Contact Editor"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmAddContact() }
    }

    private val cancelAddContactButton = Button(context).apply {
        text = "Cancel Contact"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelAddContact() }
    }

    private val directContactCreationConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmDirectContactCreationButton = Button(context).apply {
        text = "Create Contact"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmDirectContactCreation() }
    }

    private val cancelDirectContactCreationButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelDirectContactCreation() }
    }

    private val accessibilityConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmAccessibilityButton = Button(context).apply {
        text = "Open Settings"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmAccessibility() }
    }

    private val cancelAccessibilityButton = Button(context).apply {
        text = "Cancel"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelAccessibility() }
    }

    private val reminderConfirmationText = TextView(context).apply {
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val confirmReminderButton = Button(context).apply {
        text = "Create Reminder"
        visibility = View.GONE
        stylePrimaryButton(this)
        setOnClickListener { onConfirmReminder() }
    }

    private val cancelReminderButton = Button(context).apply {
        text = "Cancel Reminder"
        visibility = View.GONE
        styleSecondaryButton(this)
        setOnClickListener { onCancelReminder() }
    }

    private val voiceButton = Button(context).apply {
        text = "Mute Voice"
        styleSecondaryButton(this)
        setOnClickListener { onToggleVoice() }
    }

    private val overlayButton = Button(context).apply {
        text = "Show Floating Control"
        styleSecondaryButton(this)
        var isEnabled = false
        setOnClickListener {
            isEnabled = !isEnabled
            text = if (isEnabled) "Hide Floating Control" else "Show Floating Control"
            onToggleOverlay(isEnabled)
        }
    }

    private val hotwordButton = Button(context).apply {
        text = "Disable Hotword"
        styleSecondaryButton(this)
        var isEnabled = true
        setOnClickListener {
            isEnabled = !isEnabled
            text = if (isEnabled) "Disable Hotword" else "Enable Hotword"
            onToggleHotword(isEnabled)
        }
    }

    private val accessibilityButton = Button(context).apply {
        text = "Screen Reader Settings"
        styleSecondaryButton(this)
        setOnClickListener { onConfirmAccessibility() }
    }

    private val tapToTalkButton = Button(context).apply {
        text = "Tap to Talk"
        stylePrimaryButton(this)
        setOnClickListener { onStartVoiceInput() }
    }

    private val appChoiceTitle = TextView(context).apply {
        text = "Choose an app"
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val appChoiceContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(dp(8), dp(0), dp(8), dp(0))
    }

    private val contactChoiceTitle = TextView(context).apply {
        text = "Choose a contact"
        textSize = 16f
        gravity = Gravity.CENTER
        visibility = View.GONE
        setTextColor(textColor)
        setPadding(dp(16), dp(20), dp(16), dp(8))
    }

    private val contactChoiceContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(dp(8), dp(0), dp(8), dp(0))
    }

    private val contentView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(24), dp(24), dp(24), dp(24))

        val titleText = TextView(context).apply {
            text = "Aura AI"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(primaryColor)
            setPadding(dp(24), dp(24), dp(24), dp(16))
        }

        val orbContainer = FrameLayout(context)
        val orbText = TextView(context).apply {
            text = "A"
            textSize = 48f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = createRoundedDrawable(primaryColor, dp(60).toFloat())
            val size = dp(120)
            setPadding(0, 0, 0, 0)
            width = size
            height = size
        }
        orbContainer.addView(orbText, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        val runCommandButton = Button(context).apply {
            text = "Run Command"
            stylePrimaryButton(this)
            setOnClickListener { onRunTypedCommand(commandInput.text.toString()) }
        }

        val helpText = TextView(context).apply {
            text = "Try: “send a message”. Aura will ask who to message and what to say."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.GRAY)
            setPadding(dp(16), dp(20), dp(16), dp(12))
        }

        commandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                onRunTypedCommand(commandInput.text.toString())
                true
            } else {
                false
            }
        }

        addView(titleText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(orbContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })
        addView(statusText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(24) })
        addView(commandInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })
        addView(runCommandButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        addView(tapToTalkButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        addView(helpText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(voiceButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        addView(overlayButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        addView(hotwordButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        addView(accessibilityButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        
        addView(appChoiceTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(appChoiceContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(contactChoiceTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(contactChoiceContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val addCard = { text: View, b1: View, b2: View ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = createRoundedDrawable(surfaceColor, 16f)
                setPadding(dp(16), dp(16), dp(16), dp(16))
            }
            card.addView(text)
            card.addView(b1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })
            card.addView(b2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            
            val wrapper = FrameLayout(context).apply {
                setPadding(dp(0), dp(16), dp(0), dp(16))
                visibility = View.GONE
            }
            wrapper.addView(card)
            
            val observer = object : View.OnLayoutChangeListener {
                override fun onLayoutChange(v: View?, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                    wrapper.visibility = if (text.visibility == View.VISIBLE) View.VISIBLE else View.GONE
                }
            }
            text.addOnLayoutChangeListener(observer)

            addView(wrapper, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        addCard(usageAccessConfirmationText, confirmUsageAccessButton, cancelUsageAccessButton)
        addCard(alarmConfirmationText, confirmAlarmButton, cancelAlarmButton)
        addCard(callConfirmationText, confirmCallButton, cancelCallButton)
        addCard(appManagementConfirmationText, confirmAppManagementButton, cancelAppManagementButton)
        addCard(messageConfirmationText, confirmMessageButton, cancelMessageButton)
        addCard(smsConfirmationText, confirmSmsButton, cancelSmsButton)
        addCard(addContactConfirmationText, confirmAddContactButton, cancelAddContactButton)
        addCard(directContactCreationConfirmationText, confirmDirectContactCreationButton, cancelDirectContactCreationButton)
        addCard(accessibilityConfirmationText, confirmAccessibilityButton, cancelAccessibilityButton)
        addCard(reminderConfirmationText, confirmReminderButton, cancelReminderButton)
    }

    val rootView = ScrollView(context).apply {
        isFillViewport = true
        setBackgroundColor(this@AuraScreen.backgroundColor)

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
                tapToTalkButton.text = "Listening..."
                tapToTalkButton.background = createRoundedDrawable(Color.rgb(255, 87, 87), 12f)
            }
            VoiceInputState.SPEAKING -> {
                tapToTalkButton.isEnabled = false
                tapToTalkButton.text = "Speaking..."
                tapToTalkButton.background = createRoundedDrawable(Color.rgb(108, 77, 255), 12f)
            }
            VoiceInputState.IDLE -> {
                tapToTalkButton.isEnabled = true
                tapToTalkButton.text = "Tap to Talk"
                tapToTalkButton.background = createRoundedDrawable(primaryColor, 12f)
            }
        }
    }

    fun showAppChoices(apps: List<LaunchableApp>) {
        hideContactChoices()
        appChoiceContainer.removeAllViews()

        apps.forEach { app ->
            val button = Button(context).apply {
                text = app.label
                styleSecondaryButton(this)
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
                    topMargin = dp(8)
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
            val button = Button(context).apply {
                text = "${match.displayName}\n${match.phoneNumber}"
                styleSecondaryButton(this)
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
                    topMargin = dp(8)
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

    fun showAccessibilityConfirmation(message: String) {
        accessibilityConfirmationText.text = message
        accessibilityConfirmationText.visibility = View.VISIBLE
        confirmAccessibilityButton.visibility = View.VISIBLE
        cancelAccessibilityButton.visibility = View.VISIBLE

        rootView.post {
            rootView.smoothScrollTo(0, accessibilityConfirmationText.top)
        }
    }

    fun hideAccessibilityConfirmation() {
        accessibilityConfirmationText.visibility = View.GONE
        confirmAccessibilityButton.visibility = View.GONE
        cancelAccessibilityButton.visibility = View.GONE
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
