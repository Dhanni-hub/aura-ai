package com.auraai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.auraai.app.assistant.AssistantUiState
import com.auraai.app.commands.AlarmTime
import com.auraai.app.commands.AuraCommand
import com.auraai.app.commands.CommandRouter
import com.auraai.app.commands.VoiceCommandNormalizer
import com.auraai.app.tools.ToolResult
import com.auraai.app.tools.alarms.AlarmTool
import com.auraai.app.tools.apps.AppLaunchTool
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.apps.SupportedApps
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.tools.speech.SpeechTool
import com.auraai.app.tools.voice.VoiceInputTool
import com.auraai.app.ui.AuraScreen
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val commandRouter = CommandRouter()
    private val voiceCommandNormalizer = VoiceCommandNormalizer()

    private lateinit var auraScreen: AuraScreen
    private lateinit var flashlightTool: FlashlightTool
    private lateinit var appLaunchTool: AppLaunchTool
    private lateinit var alarmTool: AlarmTool
    private lateinit var speechTool: SpeechTool
    private lateinit var voiceInputTool: VoiceInputTool

    private var pendingTorchState: Boolean? = null
    private var pendingAlarmTime: AlarmTime? = null

    private val cameraPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val requestedState = pendingTorchState
            pendingTorchState = null

            if (granted && requestedState != null) {
                runFlashlightCommand(requestedState)
            } else {
                renderState(
                    AssistantUiState.Error(
                        "Camera permission was denied. Aura needs it to control the flashlight."
                    )
                )
            }
        }

    private val microphonePermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startVoiceInput()
            } else {
                renderState(
                    AssistantUiState.Error(
                        "Microphone permission was denied. Tap to Talk needs it for voice commands."
                    )
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auraScreen = AuraScreen(
            context = this,
            onTurnOnFlashlight = {
                requestFlashlightChange(enabled = true)
            },
            onTurnOffFlashlight = {
                requestFlashlightChange(enabled = false)
            },
            onRunTypedCommand = { input ->
                handleTypedCommand(input)
            },
            onConfirmAlarm = {
                confirmPendingAlarm()
            },
            onCancelAlarm = {
                cancelPendingAlarm()
            },
            onToggleVoice = {
                toggleVoice()
            },
            onStartVoiceInput = {
                requestVoiceInput()
            },
            onAppSelected = { app ->
                openSelectedLaunchableApp(app)
            }
        )

        flashlightTool = FlashlightTool(
            context = this,
            onTorchStateChanged = { enabled ->
                renderState(
                    AssistantUiState.Success(
                        if (enabled) {
                            "Flashlight is on."
                        } else {
                            "Flashlight is off."
                        }
                    )
                )
            },
            onTorchUnavailable = {
                renderState(
                    AssistantUiState.Error(
                        "The flashlight is unavailable. Close other camera apps and try again."
                    )
                )
            }
        )

        appLaunchTool = AppLaunchTool(this)
        alarmTool = AlarmTool(this)

        speechTool = SpeechTool(
            context = this,
            onReady = {
                runOnUiThread {
                    auraScreen.updateVoiceButton(
                        isMuted = speechTool.isMuted()
                    )
                }
            },
            onUnavailable = {
                runOnUiThread {
                    auraScreen.showStatus(
                        "Voice output is unavailable on this device."
                    )
                }
            }
        )

        voiceInputTool = VoiceInputTool(
            context = this,
            onListeningStarted = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(
                        isListening = true
                    )
                    auraScreen.showStatus(
                        "Listening..."
                    )
                }
            },
            onListeningFinished = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(
                        isListening = false
                    )
                }
            },
            onTranscriptReceived = { transcript ->
                runOnUiThread {
                    val normalizedCommand = voiceCommandNormalizer.normalize(
                        transcript
                    )

                    auraScreen.showRecognizedCommand(
                        normalizedCommand
                    )

                    handleTypedCommand(normalizedCommand)
                }
            },
            onError = { message ->
                runOnUiThread {
                    renderState(
                        AssistantUiState.Error(message)
                    )
                }
            }
        )

        setContentView(auraScreen.rootView)
        renderState(AssistantUiState.Idle)
    }

    override fun onDestroy() {
        flashlightTool.release()
        speechTool.release()
        voiceInputTool.release()
        super.onDestroy()
    }

    private fun requestVoiceInput() {
        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            startVoiceInput()
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    private fun startVoiceInput() {
        speechTool.stop()
        voiceInputTool.startListening()
    }

    private fun toggleVoice() {
        val newMutedState = !speechTool.isMuted()

        speechTool.setMuted(newMutedState)

        auraScreen.updateVoiceButton(
            isMuted = newMutedState
        )

        auraScreen.showStatus(
            if (newMutedState) {
                "Voice responses muted."
            } else {
                "Voice responses enabled."
            }
        )

        if (!newMutedState) {
            speechTool.speak("Voice responses enabled.")
        }
    }

    private fun handleTypedCommand(input: String) {
        auraScreen.hideAppChoices()

        when (val command = commandRouter.route(input)) {
            AuraCommand.TurnFlashlightOn -> {
                auraScreen.clearCommandInput()
                requestFlashlightChange(enabled = true)
            }

            AuraCommand.TurnFlashlightOff -> {
                auraScreen.clearCommandInput()
                requestFlashlightChange(enabled = false)
            }

            is AuraCommand.OpenApp -> {
                auraScreen.clearCommandInput()
                runOpenAppCommand(command.appAlias)
            }

            is AuraCommand.SetAlarm -> {
                auraScreen.clearCommandInput()
                requestAlarmConfirmation(command.time)
            }

            AuraCommand.Empty -> {
                renderState(
                    AssistantUiState.Error(
                        "Type or say a command first."
                    )
                )
            }

            is AuraCommand.Unsupported -> {
                handleUnsupportedCommand(input)
            }
        }
    }

    private fun handleUnsupportedCommand(input: String) {
        val normalizedInput = input
            .lowercase(Locale.US)
            .trim()

        if (normalizedInput.startsWith("open ")) {
            val appQuery = normalizedInput
                .removePrefix("open ")
                .trim()

            if (appQuery.isBlank()) {
                renderState(
                    AssistantUiState.Error(
                        "Tell me which app you want to open."
                    )
                )
                return
            }

            findAndOpenLaunchableApp(appQuery)
            return
        }

        renderState(
            AssistantUiState.Error(
                "I do not support that command yet. Try “open WhatsApp”, flashlight commands, or “set alarm for 7 AM.”"
            )
        )
    }

    private fun runOpenAppCommand(appAlias: String) {
        val supportedApp = SupportedApps.findByAlias(appAlias)

        if (supportedApp == null) {
            findAndOpenLaunchableApp(appAlias)
            return
        }

        renderState(
            AssistantUiState.Processing(
                "Opening ${supportedApp.displayName}..."
            )
        )

        when (val result = appLaunchTool.open(supportedApp)) {
            is ToolResult.Success -> {
                renderState(
                    AssistantUiState.Success(result.message)
                )
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun findAndOpenLaunchableApp(appQuery: String) {
        val matches = appLaunchTool.findLaunchableApps(appQuery)

        if (matches.isEmpty()) {
            renderState(
                AssistantUiState.Error(
                    "I could not find a launchable app named $appQuery."
                )
            )
            return
        }

        val exactMatch = matches.firstOrNull { app ->
            normalizeAppName(app.label) == normalizeAppName(appQuery)
        }

        if (exactMatch != null) {
            openSelectedLaunchableApp(exactMatch)
            return
        }

        if (matches.size == 1) {
            openSelectedLaunchableApp(matches.first())
            return
        }

        auraScreen.showAppChoices(matches)

        renderState(
            AssistantUiState.Processing(
                "I found ${matches.size} apps matching $appQuery. Choose one to open."
            )
        )
    }

    private fun openSelectedLaunchableApp(app: LaunchableApp) {
        renderState(
            AssistantUiState.Processing(
                "Opening ${app.label}..."
            )
        )

        when (val result = appLaunchTool.openLaunchableApp(app)) {
            is ToolResult.Success -> {
                renderState(
                    AssistantUiState.Success(result.message)
                )
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun normalizeAppName(name: String): String {
        return name
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun requestAlarmConfirmation(time: AlarmTime) {
        pendingAlarmTime = time

        auraScreen.showAlarmConfirmation(
            "Set an alarm for ${formatAlarmTime(time)}?"
        )

        renderState(
            AssistantUiState.Processing(
                "Set an alarm for ${formatAlarmTime(time)}?"
            )
        )
    }

    private fun confirmPendingAlarm() {
        val time = pendingAlarmTime

        if (time == null) {
            renderState(
                AssistantUiState.Error(
                    "There is no pending alarm to confirm."
                )
            )
            return
        }

        auraScreen.hideAlarmConfirmation()
        pendingAlarmTime = null

        when (
            val result = alarmTool.setAlarm(
                hour = time.hour,
                minute = time.minute
            )
        ) {
            is ToolResult.Success -> {
                renderState(
                    AssistantUiState.Success(result.message)
                )
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun cancelPendingAlarm() {
        pendingAlarmTime = null
        auraScreen.hideAlarmConfirmation()
        renderState(AssistantUiState.Idle)
    }

    private fun formatAlarmTime(time: AlarmTime): String {
        val suffix = if (time.hour < 12) "AM" else "PM"

        val hourIn12 = when (time.hour % 12) {
            0 -> 12
            else -> time.hour % 12
        }

        return String.format(
            "%d:%02d %s",
            hourIn12,
            time.minute,
            suffix
        )
    }

    private fun requestFlashlightChange(enabled: Boolean) {
        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            runFlashlightCommand(enabled)
        } else {
            pendingTorchState = enabled
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun runFlashlightCommand(enabled: Boolean) {
        renderState(
            AssistantUiState.Processing(
                if (enabled) {
                    "Turning on flashlight..."
                } else {
                    "Turning off flashlight..."
                }
            )
        )

        val result = if (enabled) {
            flashlightTool.turnOn()
        } else {
            flashlightTool.turnOff()
        }

        when (result) {
            is ToolResult.Success -> {
                auraScreen.showStatus(result.message)
            }

            is ToolResult.Failure -> {
                renderState(
                    AssistantUiState.Error(result.message)
                )
            }
        }
    }

    private fun renderState(state: AssistantUiState) {
        val message = when (state) {
            AssistantUiState.Idle -> {
                "Ready to help."
            }

            is AssistantUiState.Processing -> {
                state.message
            }

            is AssistantUiState.Success -> {
                state.message
            }

            is AssistantUiState.Error -> {
                state.message
            }
        }

        auraScreen.showStatus(message)

        when (state) {
            AssistantUiState.Idle -> Unit

            is AssistantUiState.Processing,
            is AssistantUiState.Success,
            is AssistantUiState.Error -> {
                speechTool.speak(message)
            }
        }
    }
}