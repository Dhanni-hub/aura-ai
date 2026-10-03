package com.auraai.app.settings

import android.Manifest
import android.app.AppOpsManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.auraai.app.accessibility.AuraAccessibilityService
import com.auraai.app.R
import com.auraai.app.commands.ScreenReadMode
import com.auraai.app.service.AuraOverlayService
import com.auraai.app.tools.apps.ScreenTimeTool
import com.auraai.app.tools.apps.UsageLimitTool
import com.auraai.app.memory.AuraMemory
import com.auraai.app.memory.SqliteAuraMemoryRepository
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private val isDarkMode: Boolean
        get() = when (AuraPreferences.getTheme(this)) {
            AuraTheme.DARK -> true
            AuraTheme.LIGHT -> false
            AuraTheme.SYSTEM -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
    private val primaryColor: Int
        get() = if (isDarkMode) Color.WHITE else Color.rgb(80, 79, 190)
    private val backgroundColor: Int
        get() = if (isDarkMode) Color.BLACK else Color.rgb(237, 242, 250)
    private val surfaceColor: Int
        get() = if (isDarkMode) Color.TRANSPARENT else Color.argb(180, 255, 255, 255)
    private val textColor: Int
        get() = if (isDarkMode) Color.WHITE else Color.rgb(31, 34, 49)
    private val mutedTextColor: Int
        get() = if (isDarkMode) Color.WHITE else Color.rgb(91, 96, 116)

    private lateinit var usageLimitTool: UsageLimitTool
    private lateinit var screenTimeTool: ScreenTimeTool
    private lateinit var accessibilityStatus: TextView
    private lateinit var usageAccessStatus: TextView
    private lateinit var overlaySwitch: Switch
    private lateinit var hotwordSwitch: Switch
    private lateinit var focusModeSwitch: Switch
    private lateinit var speechSwitch: Switch
    private lateinit var memorySwitch: Switch
    private lateinit var memoryRepository: SqliteAuraMemoryRepository

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Float = 8f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius * resources.displayMetrics.density
            setColor(color)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        when (AuraPreferences.getTheme(this)) {
            AuraTheme.LIGHT -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            AuraTheme.DARK -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            AuraTheme.SYSTEM -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
        super.onCreate(savedInstanceState)

        usageLimitTool = UsageLimitTool(this)
        screenTimeTool = ScreenTimeTool(this)
        memoryRepository = SqliteAuraMemoryRepository(this)

        val prefs = AuraPreferences.prefs(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(28))
            setBackgroundColor(backgroundColor)
        }

        content.addView(header())

        content.addView(sectionLabel("Assistant"))

        content.addView(appearanceCard())

        content.addView(sectionLabel("Voice"))

        content.addView(voiceActivationModeRow())

        overlaySwitch = switchRow(
            title = "Show floating Aura control",
            subtitle = "Show the tap-to-talk control over other apps.",
            checked = prefs.getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false),
            onChanged = { enabled -> setOverlayEnabled(enabled) }
        )
        content.addView(overlaySwitch.settingRow())

        hotwordSwitch = switchRow(
            title = "Enable hotword detection",
            subtitle = "Listen for Hey Aura while Aura is active.",
            checked = AuraPreferences.isHotwordEnabled(this),
            onChanged = { enabled ->
                if (enabled) {
                    AuraPreferences.setVoiceActivationMode(this, VoiceActivationMode.HOTWORD)
                } else {
                    AuraPreferences.setVoiceActivationMode(this, VoiceActivationMode.TAP_TO_TALK)
                }
            }
        )
        content.addView(hotwordSwitch.settingRow())

        speechSwitch = switchRow(
            title = "Voice responses",
            subtitle = "Speak confirmations, prompts, and errors aloud.",
            checked = !prefs.getBoolean(AuraPreferences.KEY_SPEECH_MUTED, false),
            onChanged = { enabled ->
                prefs.edit().putBoolean(AuraPreferences.KEY_SPEECH_MUTED, !enabled).apply()
            }
        )
        content.addView(speechSwitch.settingRow())

        accessibilityStatus = statusText()
        content.addView(actionRow(
            title = "Enable screen reader",
            subtitle = "Use Accessibility to read the current screen aloud.",
            statusView = accessibilityStatus,
            buttonIcon = R.drawable.ic_open,
            buttonDescription = "Open Accessibility",
            onClick = { openAccessibilitySettings() }
        ))

        usageAccessStatus = statusText()
        content.addView(actionRow(
            title = "Usage access",
            subtitle = "Required for screen-time summaries, reports, limits, and focus nudges.",
            statusView = usageAccessStatus,
            buttonIcon = R.drawable.ic_open,
            buttonDescription = "Open Usage Access",
            onClick = { openUsageAccessSettings() }
        ))

        content.addView(screenReaderModeRow())
        content.addView(focusModeRow())

        content.addView(sectionLabel("Memory"))
        content.addView(memoryManagementCard())

        content.addView(sectionLabel("Permissions"))
        content.addView(permissionNotesRow())

        content.addView(sectionLabel("Automations"))
        content.addView(infoRow("Local routines", "Create, enable, disable, and run automations by voice. Automations stay on this device."))

        content.addView(sectionLabel("Privacy"))
        content.addView(infoRow("On-device by default", "Aura's memories and automations are stored locally. Commands only request permissions when needed."))

        content.addView(sectionLabel("Offline"))
        content.addView(infoRow("Offline-ready", "Core commands, memories, automations, and the Aura interface remain available without a network connection."))

        content.addView(sectionLabel("Notifications"))
        content.addView(infoRow("Quiet by design", "Aura uses in-context status and voice feedback instead of adding notification clutter."))

        content.addView(sectionLabel("Security"))
        content.addView(infoRow("Confirmation required", "Sensitive actions ask for confirmation before they run."))

        val settingsScroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(backgroundColor)
            addView(content)
        }
        setContentView(settingsScroll)
        applySavedTextScale(settingsScroll)
    }

    override fun onResume() {
        super.onResume()
        refreshStatuses()
    }

    private fun applySavedTextScale(view: View) {
        val scale = AuraPreferences.getTextSize(this).scale
        when (view) {
            is TextView -> view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, view.textSize * scale)
            is ViewGroup -> for (index in 0 until view.childCount) applySavedTextScale(view.getChildAt(index))
        }
    }

    override fun onDestroy() {
        if (::memoryRepository.isInitialized) memoryRepository.close()
        super.onDestroy()
    }

    private fun header(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))

            val title = TextView(this@SettingsActivity).apply {
                text = "Settings"
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
            }
            addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                addView(iconButton(R.drawable.ic_check, "Close Settings") { finish() })
        }
    }

    private fun voiceActivationModeRow(): View {
        val currentMode = AuraPreferences.getVoiceActivationMode(this)
        val tapId = View.generateViewId()
        val hotwordId = View.generateViewId()

        return card().apply {
            addView(titleText("Voice activation mode"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Choose one microphone entry point. Aura will not run both at once."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })

            addView(RadioGroup(this@SettingsActivity).apply {
                orientation = RadioGroup.VERTICAL
                addView(RadioButton(this@SettingsActivity).apply {
                    id = tapId
                    text = "Tap to Talk"
                    textSize = 15f
                    setTextColor(textColor)
                })
                addView(RadioButton(this@SettingsActivity).apply {
                    id = hotwordId
                    text = "Voice activation (hotword)"
                    textSize = 15f
                    setTextColor(textColor)
                })

                check(if (currentMode == VoiceActivationMode.HOTWORD) hotwordId else tapId)
                setOnCheckedChangeListener { _, checkedId ->
                    val mode = if (checkedId == hotwordId) VoiceActivationMode.HOTWORD else VoiceActivationMode.TAP_TO_TALK
                    AuraPreferences.setVoiceActivationMode(this@SettingsActivity, mode)
                    if (::hotwordSwitch.isInitialized) {
                        hotwordSwitch.isChecked = mode == VoiceActivationMode.HOTWORD
                    }
                    Toast.makeText(this@SettingsActivity, "Voice mode updated.", Toast.LENGTH_SHORT).show()
                }
            })
        }
    }

    private fun appearanceCard(): View {
        return card().apply {
            addView(titleText("Appearance"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Shape Aura's atmosphere and reading comfort."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "Theme"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
            })
            addView(choiceGroup(
                labels = listOf("Light", "Dark", "System Default"),
                selected = when (AuraPreferences.getTheme(this@SettingsActivity)) {
                    AuraTheme.LIGHT -> 0
                    AuraTheme.DARK -> 1
                    AuraTheme.SYSTEM -> 2
                },
                onSelected = { index ->
                    val theme = listOf(AuraTheme.LIGHT, AuraTheme.DARK, AuraTheme.SYSTEM)[index]
                    AuraPreferences.setTheme(this@SettingsActivity, theme)
                    recreate()
                }
            ))
            addView(TextView(this@SettingsActivity).apply {
                text = "Text size"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
                setPadding(0, dp(12), 0, 0)
            })
            addView(choiceGroup(
                labels = listOf("Small", "Default", "Large"),
                selected = when (AuraPreferences.getTextSize(this@SettingsActivity)) {
                    AuraTextSize.SMALL -> 0
                    AuraTextSize.DEFAULT -> 1
                    AuraTextSize.LARGE -> 2
                },
                onSelected = { index ->
                    AuraPreferences.setTextSize(this@SettingsActivity, listOf(AuraTextSize.SMALL, AuraTextSize.DEFAULT, AuraTextSize.LARGE)[index])
                }
            ))
        }
    }

    private fun sectionLabel(value: String): TextView {
        return TextView(this).apply {
            text = value.uppercase(Locale.US)
            textSize = 12f
            letterSpacing = 0.12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(primaryColor)
            setPadding(dp(4), dp(18), dp(4), dp(4))
        }
    }

    private fun infoRow(title: String, subtitle: String): View {
        return card().apply {
            addView(titleText(title))
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, 0)
            })
        }
    }

    private fun choiceGroup(labels: List<String>, selected: Int, onSelected: (Int) -> Unit): RadioGroup {
        return RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            labels.forEachIndexed { index, label ->
                addView(RadioButton(this@SettingsActivity).apply {
                    id = View.generateViewId()
                    text = label
                    textSize = 15f
                    setTextColor(textColor)
                    setPadding(0, dp(4), 0, dp(4))
                })
            }
            check(getChildAt(selected).id)
            setOnCheckedChangeListener { group, checkedId ->
                onSelected((0 until group.childCount).firstOrNull { group.getChildAt(it).id == checkedId } ?: selected)
            }
        }
    }

    private fun switchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onChanged: (Boolean) -> Unit
    ): Switch {
        val row = Switch(this).apply {
            text = title
            textSize = 16f
            setTextColor(textColor)
            isChecked = checked
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surfaceColor)
        }

        row.setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(dp(16), dp(4), dp(16), dp(10))
            })
        }
        row.tag = wrapper
        return row
    }

    private fun actionRow(
        title: String,
        subtitle: String,
        statusView: TextView,
        buttonIcon: Int,
        buttonDescription: String,
        onClick: () -> Unit
    ): View {
        return card().apply {
            addView(titleText(title))
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(statusView)
            addView(iconButton(buttonIcon, buttonDescription, onClick), LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                gravity = Gravity.END
                topMargin = dp(10)
            })
        }
    }

    private fun screenReaderModeRow(): View {
        val labels = listOf("Full screen", "Main content", "Headings only", "Links only")
        val modes = listOf(ScreenReadMode.FULL, ScreenReadMode.MAIN_CONTENT, ScreenReadMode.HEADINGS_ONLY, ScreenReadMode.LINKS_ONLY)
        val saved = AuraPreferences.getDefaultScreenReadMode(this)

        return card().apply {
            addView(titleText("Screen-reader default mode"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Used when you say a general screen-read command."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })

            addView(Spinner(this@SettingsActivity).apply {
                adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item, labels)
                setSelection(modes.indexOf(saved).coerceAtLeast(0))
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        AuraPreferences.prefs(this@SettingsActivity)
                            .edit()
                            .putString(AuraPreferences.KEY_SCREEN_READER_MODE, modes[position].name)
                            .apply()
                    }

                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                }
            })
        }
    }

    private fun focusModeRow(): View {
        val settings = usageLimitTool.getFocusModeSettings()
        val startInput = EditText(this).apply {
            hint = "09:00"
            setSingleLine(true)
            setText(settings.startMinutes?.let { formatMinutes(it) }.orEmpty())
            background = rounded(if (isDarkMode) Color.BLACK else Color.WHITE)
            setTextColor(textColor)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val endInput = EditText(this).apply {
            hint = "17:00"
            setSingleLine(true)
            setText(settings.endMinutes?.let { formatMinutes(it) }.orEmpty())
            background = rounded(if (isDarkMode) Color.BLACK else Color.WHITE)
            setTextColor(textColor)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        return card().apply {
            addView(titleText("Focus mode"))
            focusModeSwitch = Switch(this@SettingsActivity).apply {
                text = "Usage-limit nudges active"
                textSize = 15f
                setTextColor(textColor)
                isChecked = settings.enabled
                setOnCheckedChangeListener { _, enabled ->
                    usageLimitTool.setFocusModeEnabled(enabled)
                }
            }
            addView(focusModeSwitch)

            addView(TextView(this@SettingsActivity).apply {
                text = "Optional daily window"
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(8), 0, dp(6))
            })
            addView(startInput)
            addView(endInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            addView(iconButton(R.drawable.ic_save, "Save focus window") {
                    val start = parseTime(startInput.text.toString())
                    val end = parseTime(endInput.text.toString())
                    if (start == null || end == null) {
                        Toast.makeText(this@SettingsActivity, "Use 24-hour time like 09:00 and 17:00.", Toast.LENGTH_SHORT).show()
                    } else {
                        usageLimitTool.setFocusModeWindow(start, end)
                        focusModeSwitch.isChecked = true
                        Toast.makeText(this@SettingsActivity, "Focus window saved.", Toast.LENGTH_SHORT).show()
                    }
                }, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                gravity = Gravity.END
                topMargin = dp(10)
            })
        }
    }

    private fun permissionNotesRow(): View {
        return card().apply {
            addView(titleText("Action permissions"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Calendar, SMS, contacts, phone, microphone, and camera permissions are requested only when a command needs them."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, 0)
            })
        }
    }

    private fun memoryManagementCard(): View {
        return card().apply {
            addView(titleText("Local memory"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Saved memories stay on this device and are separate from conversation history."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })
            memorySwitch = Switch(this@SettingsActivity).apply {
                text = "Use local memory"
                textSize = 15f
                setTextColor(textColor)
                isChecked = AuraPreferences.isMemoryEnabled(this@SettingsActivity)
                setOnCheckedChangeListener { _, enabled -> AuraPreferences.setMemoryEnabled(this@SettingsActivity, enabled) }
            }
            addView(memorySwitch)
            addView(memoryButton(R.drawable.ic_open, "View memories") { viewMemories() })
            addView(memoryButton(R.drawable.ic_edit, "Edit memory") { chooseMemory("Edit memory", ::editMemory) })
            addView(memoryButton(R.drawable.ic_delete, "Forget memory") { chooseMemory("Forget memory", ::confirmDeleteMemory) })
            addView(memoryButton(R.drawable.ic_clear, "Clear all memories") { confirmClearMemories() })
        }
    }

    private fun memoryButton(icon: Int, description: String, onClick: () -> Unit): ImageButton = iconButton(icon, description, onClick).apply {
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            gravity = Gravity.END
            topMargin = dp(6)
        }
    }

    private fun iconButton(icon: Int, description: String, onClick: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(if (isDarkMode) Color.BLACK else Color.WHITE)
            contentDescription = description
            background = rounded(if (isDarkMode) Color.WHITE else primaryColor, 18f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener { onClick() }
        }
    }

    private fun viewMemories() {
        val memories = runCatching { memoryRepository.listEnabled() }.getOrElse {
            Toast.makeText(this, "Could not load local memories.", Toast.LENGTH_SHORT).show()
            return
        }
        val message = memories.takeIf { it.isNotEmpty() }
            ?.joinToString("\n\n") { "${it.content}\nUpdated ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.updatedAt))}" }
            ?: "No saved memories."
        AlertDialog.Builder(this).setTitle("Your memories").setMessage(message).setPositiveButton("Done", null).show()
    }

    private fun chooseMemory(title: String, onSelected: (AuraMemory) -> Unit) {
        val memories = runCatching { memoryRepository.listEnabled() }.getOrElse {
            Toast.makeText(this, "Could not load local memories.", Toast.LENGTH_SHORT).show()
            return
        }
        if (memories.isEmpty()) {
            Toast.makeText(this, "No saved memories.", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(memories.map(AuraMemory::content).toTypedArray()) { _, index -> onSelected(memories[index]) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun editMemory(memory: AuraMemory) {
        val editor = EditText(this).apply {
            setText(memory.content)
            minLines = 3
            maxLines = 8
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        AlertDialog.Builder(this)
            .setTitle("Edit memory")
            .setView(editor)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val content = editor.text.toString().trim()
                val saved = content.isNotBlank() && runCatching { memoryRepository.update(memory.id, content, memory.category, System.currentTimeMillis()) }.getOrDefault(false)
                Toast.makeText(this, if (saved) "Memory updated." else "Could not update memory.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun confirmDeleteMemory(memory: AuraMemory) {
        AlertDialog.Builder(this)
            .setTitle("Forget memory?")
            .setMessage(memory.content)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Forget") { _, _ ->
                val deleted = runCatching { memoryRepository.delete(memory.id) }.getOrDefault(false)
                Toast.makeText(this, if (deleted) "Memory deleted." else "Could not delete memory.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun confirmClearMemories() {
        AlertDialog.Builder(this)
            .setTitle("Clear all memories?")
            .setMessage("This permanently deletes every saved memory from this device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear all") { _, _ ->
                val cleared = runCatching { memoryRepository.clear() }.getOrNull()
                Toast.makeText(this, cleared?.let { "Cleared $it memories." } ?: "Could not clear memories.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(surfaceColor)
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, dp(6), 0, dp(8))
            layoutParams = params
        }
    }

    private fun titleText(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
        }
    }

    private fun statusText(): TextView {
        return TextView(this).apply {
            textSize = 13f
            setTextColor(mutedTextColor)
        }
    }

    private fun Switch.settingRow(): View = tag as? View ?: this

    private fun refreshStatuses() {
        if (::accessibilityStatus.isInitialized) {
            accessibilityStatus.text = if (AuraAccessibilityService.isEnabled(this)) "Enabled" else "Not enabled"
        }
        if (::usageAccessStatus.isInitialized) {
            usageAccessStatus.text = if (screenTimeTool.isUsageAccessEnabled()) "Enabled" else "Not enabled"
        }
        if (::overlaySwitch.isInitialized) {
            overlaySwitch.isChecked = AuraPreferences.prefs(this)
                .getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false) && Settings.canDrawOverlays(this)
        }
    }

    private fun setOverlayEnabled(enabled: Boolean) {
        val prefs = AuraPreferences.prefs(this)
        if (enabled && !Settings.canDrawOverlays(this)) {
            prefs.edit().putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false).apply()
            overlaySwitch.isChecked = false
            openOverlaySettings()
            Toast.makeText(this, "Allow Display over other apps, then turn this on again.", Toast.LENGTH_LONG).show()
            return
        }

        prefs.edit().putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, enabled).apply()
        val intent = Intent(this, AuraOverlayService::class.java)
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        } else {
            stopService(intent)
        }
    }

    private fun openOverlaySettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open Accessibility settings.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUsageAccessSettings() {
        try {
            startActivity(screenTimeTool.getUsageAccessIntent())
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open Usage Access settings.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun parseTime(value: String): Int? {
        val match = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(value.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun formatMinutes(minutes: Int): String {
        return String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
    }
}
