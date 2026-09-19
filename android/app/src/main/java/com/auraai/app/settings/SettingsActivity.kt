package com.auraai.app.settings

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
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
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.auraai.app.accessibility.AuraAccessibilityService
import com.auraai.app.commands.ScreenReadMode
import com.auraai.app.service.AuraOverlayService
import com.auraai.app.tools.apps.ScreenTimeTool
import com.auraai.app.tools.apps.UsageLimitTool
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private val primaryColor = Color.rgb(108, 77, 255)
    private val backgroundColor = Color.WHITE
    private val surfaceColor = Color.rgb(245, 246, 250)
    private val textColor = Color.rgb(30, 30, 30)

    private lateinit var usageLimitTool: UsageLimitTool
    private lateinit var screenTimeTool: ScreenTimeTool
    private lateinit var accessibilityStatus: TextView
    private lateinit var usageAccessStatus: TextView
    private lateinit var overlaySwitch: Switch
    private lateinit var hotwordSwitch: Switch
    private lateinit var focusModeSwitch: Switch
    private lateinit var speechSwitch: Switch

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Float = 8f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius * resources.displayMetrics.density
            setColor(color)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        usageLimitTool = UsageLimitTool(this)
        screenTimeTool = ScreenTimeTool(this)

        val prefs = AuraPreferences.prefs(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(28))
            setBackgroundColor(backgroundColor)
        }

        content.addView(header())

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
            buttonText = "Open Accessibility",
            onClick = { openAccessibilitySettings() }
        ))

        usageAccessStatus = statusText()
        content.addView(actionRow(
            title = "Usage access",
            subtitle = "Required for screen-time summaries, reports, limits, and focus nudges.",
            statusView = usageAccessStatus,
            buttonText = "Open Usage Access",
            onClick = { openUsageAccessSettings() }
        ))

        content.addView(screenReaderModeRow())
        content.addView(focusModeRow())
        content.addView(permissionNotesRow())

        setContentView(
            ScrollView(this).apply {
                isFillViewport = true
                setBackgroundColor(backgroundColor)
                addView(content)
            }
        )
    }

    override fun onResume() {
        super.onResume()
        refreshStatuses()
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

            val done = Button(this@SettingsActivity).apply {
                text = "Done"
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = rounded(primaryColor)
                setOnClickListener { finish() }
            }
            addView(done, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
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
                setTextColor(Color.DKGRAY)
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
                setTextColor(Color.DKGRAY)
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
        buttonText: String,
        onClick: () -> Unit
    ): View {
        return card().apply {
            addView(titleText(title))
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(statusView)
            addView(Button(this@SettingsActivity).apply {
                text = buttonText
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = rounded(primaryColor)
                setOnClickListener { onClick() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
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
                setTextColor(Color.DKGRAY)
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
            background = rounded(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val endInput = EditText(this).apply {
            hint = "17:00"
            setSingleLine(true)
            setText(settings.endMinutes?.let { formatMinutes(it) }.orEmpty())
            background = rounded(Color.WHITE)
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
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(8), 0, dp(6))
            })
            addView(startInput)
            addView(endInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            addView(Button(this@SettingsActivity).apply {
                text = "Save Window"
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = rounded(primaryColor)
                setOnClickListener {
                    val start = parseTime(startInput.text.toString())
                    val end = parseTime(endInput.text.toString())
                    if (start == null || end == null) {
                        Toast.makeText(this@SettingsActivity, "Use 24-hour time like 09:00 and 17:00.", Toast.LENGTH_SHORT).show()
                    } else {
                        usageLimitTool.setFocusModeWindow(start, end)
                        focusModeSwitch.isChecked = true
                        Toast.makeText(this@SettingsActivity, "Focus window saved.", Toast.LENGTH_SHORT).show()
                    }
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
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
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(4), 0, 0)
            })
        }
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
            setTextColor(Color.DKGRAY)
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
