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
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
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
import android.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.auraai.app.accessibility.AuraAccessibilityService
import com.auraai.app.tools.voice.AuraAudioCoordinator
import com.auraai.app.tools.voice.AuraHotwordState
import com.auraai.app.R
import com.auraai.app.commands.ScreenReadMode
import com.aura.ui.host.AuraOverlayPermission
import com.auraai.app.service.AuraOverlayService
import com.auraai.app.tools.apps.ScreenTimeTool
import com.auraai.app.tools.apps.UsageLimitTool
import com.auraai.app.memory.AuraMemory
import com.auraai.app.memory.SqliteAuraMemoryRepository
import com.auraai.app.automation.AuraAutomation
import com.auraai.app.automation.AuraAutomationService
import com.auraai.app.automation.AutomationAction
import com.auraai.app.automation.AutomationResult
import com.auraai.app.automation.NewAuraAutomation
import com.auraai.app.automation.SqliteAuraAutomationRepository
import com.auraai.app.tools.AuraToolContracts
import com.auraai.app.tools.ToolExecutionReport
import com.auraai.app.tools.ToolExecutor
import com.auraai.app.tools.ToolVerificationHandler
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class SettingsActivity : AppCompatActivity() {
    private val microphonePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            refreshStatuses()
            Toast.makeText(
                this,
                if (granted) "Microphone access granted for Hey Aura." else "Microphone access is required for Hey Aura.",
                Toast.LENGTH_SHORT,
            ).show()
        }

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
    private lateinit var hotwordStatus: TextView
    private lateinit var overlayPermissionStatus: TextView
    private lateinit var usageAccessStatus: TextView
    private lateinit var overlaySwitch: Switch
    private lateinit var focusModeSwitch: Switch
    private lateinit var speechSwitch: Switch
    private lateinit var memorySwitch: Switch
    private lateinit var memoryRepository: SqliteAuraMemoryRepository
    private lateinit var automationRepository: SqliteAuraAutomationRepository
    private lateinit var automationService: AuraAutomationService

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
        AuraPreferences.disableLegacyVolumeActivation(this)

        usageLimitTool = UsageLimitTool(this)
        screenTimeTool = ScreenTimeTool(this)
        memoryRepository = SqliteAuraMemoryRepository(this)
        automationRepository = SqliteAuraAutomationRepository(this)
        automationService = AuraAutomationService(
            automationRepository,
            AuraToolContracts.createRegistry(
                executor = { ToolExecutor { _, _ -> ToolExecutionReport("Validated automation action.") } },
                verifier = { ToolVerificationHandler { _, _, _ -> true } }
            )
        )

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
        hotwordStatus = statusText()
        content.addView(hotwordStatus)
        content.addView(companionModeCard())
        overlaySwitch = switchRow(
            title = "Keep Aura overlay available",
            subtitle = "Allow the summoned Aura conversation overlay to appear over other apps.",
            checked = prefs.getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false),
            onChanged = { enabled -> setOverlayEnabled(enabled) }
        )
        content.addView(overlaySwitch.settingRow())
        overlayPermissionStatus = statusText()
        content.addView(overlayPermissionStatus)

        speechSwitch = switchRow(
            title = "Voice responses",
            subtitle = "Speak confirmations, prompts, and errors aloud.",
            checked = !prefs.getBoolean(AuraPreferences.KEY_SPEECH_MUTED, false),
            onChanged = { enabled -> prefs.edit().putBoolean(AuraPreferences.KEY_SPEECH_MUTED, !enabled).apply() }
        )
        content.addView(speechSwitch.settingRow())

        accessibilityStatus = statusText()
        content.addView(actionRow(
            title = "Aura Accessibility service",
            subtitle = "Required for Screen Reading and other accessibility features.",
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
        content.addView(automationManagementCard())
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
        if (::automationRepository.isInitialized) automationRepository.close()
        super.onDestroy()
    }

    private fun header(): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(16))
        addView(TextView(this@SettingsActivity).apply {
            text = "Settings"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(iconButton(R.drawable.ic_check, "Close Settings") { finish() })
    }

    private fun voiceActivationModeRow(): View {
        return card().apply {
            addView(titleText("Voice activation"))
            addView(TextView(this@SettingsActivity).apply {
                text = "Tap to Talk is always available. Hotword is an independent microphone activation source."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(Switch(this@SettingsActivity).apply {
                text = "Hey Aura (hotword)"
                textSize = 15f
                setTextColor(textColor)
                isChecked = AuraPreferences.isHotwordEnabled(this@SettingsActivity)
                setOnCheckedChangeListener { _, enabled ->
                    AuraPreferences.setHotwordEnabled(this@SettingsActivity, enabled)
                    refreshStatuses()
                    if (enabled &&
                        ContextCompat.checkSelfPermission(this@SettingsActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                    ) {
                        microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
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
                    recreate()
                }
            ))
        }
    }

    private fun companionModeCard(): View {
        val endPhrase = EditText(this).apply {
            setSingleLine(true)
            hint = CompanionModePolicy.DEFAULT_END_PHRASE
            setText(AuraPreferences.getCompanionEndPhrase(this@SettingsActivity))
            setTextColor(textColor)
            background = rounded(if (isDarkMode) Color.BLACK else Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val timeoutOptions = CompanionModePolicy.INACTIVITY_TIMEOUT_SECONDS
        val timeoutLabels = listOf("15 seconds", "30 seconds", "1 minute", "5 minutes", "Never")
        return card().apply {
            addView(titleText("Companion Mode"))
            addView(Switch(this@SettingsActivity).apply {
                text = "Enable companion mode"
                textSize = 15f
                setTextColor(textColor)
                isChecked = AuraPreferences.isCompanionEnabled(this@SettingsActivity)
                setOnCheckedChangeListener { _, enabled ->
                    AuraPreferences.setCompanionEnabled(this@SettingsActivity, enabled)
                    Toast.makeText(this@SettingsActivity, if (enabled) "Companion Mode enabled." else "Companion Mode disabled.", Toast.LENGTH_SHORT).show()
                }
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "Continue a conversation without repeating the hotword."
                textSize = 13f
                setTextColor(mutedTextColor)
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "Ending phrase"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
            })
            addView(endPhrase)
            addView(TextView(this@SettingsActivity).apply {
                text = "End after inactivity"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(textColor)
                setPadding(0, dp(10), 0, dp(4))
            })
            addView(Spinner(this@SettingsActivity).apply {
                adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_dropdown_item, timeoutLabels)
                setSelection(timeoutOptions.indexOf(AuraPreferences.getCompanionTimeoutSeconds(this@SettingsActivity)).coerceAtLeast(0))
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                        AuraPreferences.setCompanionTimeoutSeconds(this@SettingsActivity, timeoutOptions[position])
                    }
                    override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                }
            })
            addView(iconButton(R.drawable.ic_save, "Save Companion Mode settings") {
                val phrase = endPhrase.text.toString().trim()
                if (phrase.isBlank()) {
                    Toast.makeText(this@SettingsActivity, "Enter an ending phrase.", Toast.LENGTH_SHORT).show()
                } else {
                    AuraPreferences.setCompanionEndPhrase(this@SettingsActivity, phrase)
                    Toast.makeText(this@SettingsActivity, "Companion Mode settings saved.", Toast.LENGTH_SHORT).show()
                }
            }, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                gravity = Gravity.END
                topMargin = dp(6)
            })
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
        if (memories.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Your memories").setMessage("No saved memories.").setPositiveButton("Done", null).show()
            return
        }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        memories.forEach { memory ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(4), dp(8))
            }
            row.addView(TextView(this).apply {
                text = memory.content
                textSize = 15f * AuraPreferences.getTextSize(this@SettingsActivity).scale
                setTextColor(textColor)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(overflowButton("More actions for memory") { anchor -> showMemoryMenu(anchor, memory) })
            rows.addView(row)
            rows.addView(divider())
        }
        AlertDialog.Builder(this)
            .setTitle("Your memories")
            .setView(ScrollView(this).apply { addView(rows) })
            .setPositiveButton("Done", null)
            .show()
    }

    private fun showMemoryMenu(anchor: View, memory: AuraMemory) {
        PopupMenu(this, anchor).apply {
            menu.add("Edit").setOnMenuItemClickListener { editMemory(memory); true }
            menu.add("Forget").setOnMenuItemClickListener { confirmDeleteMemory(memory); true }
            show()
        }
    }

    private fun overflowButton(description: String, onClick: (View) -> Unit): ImageButton = ImageButton(this).apply {
        setImageResource(android.R.drawable.ic_menu_more)
        contentDescription = description
        background = rounded(if (isDarkMode) Color.DKGRAY else surfaceColor, 24f)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        setOnClickListener(onClick)
    }.also { button ->
        button.layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
    }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(if (isDarkMode) Color.DKGRAY else Color.LTGRAY)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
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

    private fun automationManagementCard(): View = card().apply {
        addView(titleText("Local automations"))
        addView(TextView(this@SettingsActivity).apply {
            text = "Routines stay on this device and run only registered offline tools."
            textSize = 13f
            setTextColor(mutedTextColor)
            setPadding(0, dp(4), 0, dp(8))
        })
        addView(memoryButton(R.drawable.ic_open, "Manage automations") { showAutomations() })
        addView(memoryButton(android.R.drawable.ic_input_add, "Create automation") { showAutomationEditor(null) })
    }

    private fun showAutomations() {
        val automations = runCatching { automationRepository.list() }.getOrElse {
            Toast.makeText(this, "Could not load automations.", Toast.LENGTH_SHORT).show()
            return
        }
        if (automations.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Automations").setMessage("No saved automations.")
                .setPositiveButton("Done", null).setNeutralButton("Create") { _, _ -> showAutomationEditor(null) }.show()
            return
        }
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        automations.forEach { automation ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(4), dp(8))
            }
            row.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@SettingsActivity).apply {
                    text = automation.name
                    textSize = 15f * AuraPreferences.getTextSize(this@SettingsActivity).scale
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(textColor)
                })
                val lastRun = automation.lastExecutedAt?.let {
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it))
                } ?: "Never"
                addView(TextView(this@SettingsActivity).apply {
                    text = "${automation.triggerPhrase} · ${if (automation.enabled) "Enabled" else "Disabled"} · ${automation.executionCount} runs · $lastRun"
                    textSize = 12f * AuraPreferences.getTextSize(this@SettingsActivity).scale
                    setTextColor(mutedTextColor)
                })
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(overflowButton("More actions for ${automation.name}") { anchor -> showAutomationMenu(anchor, automation) })
            rows.addView(row)
            rows.addView(divider())
        }
        AlertDialog.Builder(this)
            .setTitle("Automations")
            .setView(ScrollView(this).apply { addView(rows) })
            .setPositiveButton("Done", null)
            .setNeutralButton("Create") { _, _ -> showAutomationEditor(null) }
            .show()
    }

    private fun showAutomationMenu(anchor: View, automation: AuraAutomation) {
        PopupMenu(this, anchor).apply {
            menu.add("Edit").setOnMenuItemClickListener { showAutomationEditor(automation); true }
            menu.add(if (automation.enabled) "Disable" else "Enable").setOnMenuItemClickListener {
                val changed = automationService.setEnabled(automation.id, !automation.enabled)
                Toast.makeText(this@SettingsActivity, if (changed) "Automation updated." else "Could not update automation.", Toast.LENGTH_SHORT).show()
                showAutomations()
                true
            }
            menu.add("Delete").setOnMenuItemClickListener { confirmDeleteAutomation(automation); true }
            show()
        }
    }

    private fun showAutomationEditor(automation: AuraAutomation?) {
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        fun field(hintText: String, value: String = "", multiline: Boolean = false) = EditText(this).apply {
            hint = hintText
            setText(value)
            setTextColor(textColor)
            if (multiline) {
                minLines = 3
                maxLines = 6
            } else setSingleLine(true)
            background = rounded(if (isDarkMode) Color.BLACK else Color.WHITE)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            fields.addView(this, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            })
        }
        val nameInput = field("Name", automation?.name.orEmpty())
        val triggerInput = field("Trigger phrase", automation?.triggerPhrase.orEmpty())
        val actionsInput = field("Actions JSON", encodeActionsForEditor(automation?.actions.orEmpty()), multiline = true)
        AlertDialog.Builder(this)
            .setTitle(if (automation == null) "Create automation" else "Edit automation")
            .setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (automation == null) "Create" else "Save") { _, _ ->
                val actions = parseActionsForEditor(actionsInput.text.toString())
                if (actions == null) {
                    Toast.makeText(this, "Actions must be a JSON array of registered tools and arguments.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val request = NewAuraAutomation(nameInput.text.toString(), triggerInput.text.toString(), actions)
                val result = if (automation == null) automationService.create(request) else automationService.update(automation.id, request)
                when (result) {
                    is AutomationResult.Created -> Toast.makeText(this, "Automation saved.", Toast.LENGTH_SHORT).show()
                    is AutomationResult.Rejected -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                    is AutomationResult.Executed -> Unit
                }
            }
            .show()
    }

    private fun confirmDeleteAutomation(automation: AuraAutomation) {
        AlertDialog.Builder(this)
            .setTitle("Delete automation?")
            .setMessage("${automation.name} · ${automation.triggerPhrase}")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                val deleted = automationService.delete(automation.id)
                Toast.makeText(this, if (deleted) "Automation deleted." else "Automation no longer exists.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun parseActionsForEditor(encoded: String): List<AutomationAction>? = runCatching {
        val array = JSONArray(encoded)
        require(array.length() in 1..8)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val args = item.getJSONObject("arguments")
            val arguments = args.keys().asSequence().associateWith { key ->
                when (val value = args.get(key)) {
                    is Number -> if (value.toDouble() % 1.0 == 0.0) value.toInt() else value.toDouble()
                    is String -> value
                    is Boolean -> value
                    else -> error("Unsupported argument value")
                }
            }
            AutomationAction(item.getString("toolName"), arguments)
        }
    }.getOrNull()?.takeIf { actions ->
        actions.all { action ->
            AuraToolContracts.names().contains(action.toolName) &&
                AuraToolContracts.validateIntent(action.toolName, action.arguments) == null
        }
    }

    private fun encodeActionsForEditor(actions: List<AutomationAction>): String = JSONArray().apply {
        actions.forEach { action ->
            put(JSONObject().apply {
                put("toolName", action.toolName)
                put("arguments", JSONObject(action.arguments))
            })
        }
    }.toString()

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
        if (::hotwordStatus.isInitialized) {
            hotwordStatus.text = when {
                !AuraPreferences.isHotwordEnabled(this) ->
                    "Hey Aura is off. Turn on Hotword to enable listening."
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                    "Hey Aura is enabled, but microphone access is required before Aura can listen."
                AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.HOTWORD_LISTENING ->
                    "Hey Aura is listening through Android speech recognition. Network use may occur; this is not guaranteed offline wake-word detection."
                AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.UNAVAILABLE ->
                    "Hey Aura is enabled but unavailable. Check microphone permission and the device's speech recognition service."
                else -> "Hey Aura is enabled but not currently listening."
            }
        }
        if (::accessibilityStatus.isInitialized) {
            accessibilityStatus.text = when {
                !AuraAccessibilityService.isEnabled(this) ->
                    "Disabled — enable Aura AccessibilityService to use Screen Reading."
                AuraAccessibilityService.get() == null ->
                    "Enabled in Android Settings, but disconnected. Aura will reconnect when Android starts the service."
                else ->
                    "Enabled and connected. Screen Reading is available."
            }
        }
        if (::usageAccessStatus.isInitialized) {
            usageAccessStatus.text = if (screenTimeTool.isUsageAccessEnabled()) "Enabled" else "Not enabled"
        }
        if (::overlaySwitch.isInitialized) {
            overlaySwitch.isChecked = AuraPreferences.prefs(this)
                .getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false) && AuraOverlayPermission.has(this)
        }
        if (::overlayPermissionStatus.isInitialized) {
            overlayPermissionStatus.text = if (AuraOverlayPermission.has(this)) {
                "Display over other apps: allowed."
            } else {
                "Display over other apps: not allowed. Aura's summoned conversation overlay cannot appear until this permission is enabled."
            }
        }
    }

    private fun setOverlayEnabled(enabled: Boolean) {
        val prefs = AuraPreferences.prefs(this)
        if (enabled && !AuraOverlayPermission.has(this)) {
            prefs.edit().putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false).apply()
            overlaySwitch.isChecked = false
            openOverlaySettings()
            Toast.makeText(this, "Aura needs Display over other apps permission. Allow it, return, and enable the overlay again.", Toast.LENGTH_LONG).show()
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
            startActivity(AuraOverlayPermission.requestIntent(this))
        } catch (exception: RuntimeException) {
            Log.e("AuraSettings", "OVERLAY_PERMISSION_SETTINGS_FAILED", exception)
            Toast.makeText(this, "Open Android Settings and allow Aura to Display over other apps.", Toast.LENGTH_LONG).show()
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
