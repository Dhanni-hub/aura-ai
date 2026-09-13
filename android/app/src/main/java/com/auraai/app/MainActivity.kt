package com.auraai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.auraai.app.assistant.AssistantUiState
import com.auraai.app.assistant.VoiceDialogueInterpreter
import com.auraai.app.assistant.VoiceDialogueResponse
import com.auraai.app.assistant.VoiceDialogueState
import com.auraai.app.commands.AlarmTime
import com.auraai.app.commands.AuraCommand
import com.auraai.app.commands.CommandRouter
import com.auraai.app.commands.VoiceCommandNormalizer
import com.auraai.app.tools.ToolResult
import com.auraai.app.tools.alarms.AlarmTool
import com.auraai.app.tools.apps.AppLaunchTool
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.apps.SupportedApps
import com.auraai.app.tools.calls.CallTool
import com.auraai.app.tools.contacts.ContactLookupTool
import com.auraai.app.tools.contacts.ContactMatch
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.tools.speech.SpeechTool
import com.auraai.app.tools.voice.VoiceInputTool
import com.auraai.app.ui.AuraScreen
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val commandRouter = CommandRouter()
    private val voiceCommandNormalizer = VoiceCommandNormalizer()
    private val voiceDialogueInterpreter = VoiceDialogueInterpreter()

    private lateinit var auraScreen: AuraScreen
    private lateinit var flashlightTool: FlashlightTool
    private lateinit var appLaunchTool: AppLaunchTool
    private lateinit var alarmTool: AlarmTool
    private lateinit var callTool: CallTool
    private lateinit var contactLookupTool: ContactLookupTool
    private lateinit var speechTool: SpeechTool
    private lateinit var voiceInputTool: VoiceInputTool

    private var pendingTorchState: Boolean? = null
    private var pendingAlarmTime: AlarmTime? = null
    private var pendingPhoneNumber: String? = null
    private var pendingContactName: String? = null
    private var pendingContactDisplayName: String? = null
    private var pendingContactChoices: List<ContactMatch> = emptyList()
    private var pendingAppChoices: List<LaunchableApp> = emptyList()
    private var voiceDialogueState: VoiceDialogueState =
        VoiceDialogueState.None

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

    private val contactsPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val contactName = pendingContactName
            pendingContactName = null

            if (granted && contactName != null) {
                findContactToCall(contactName)
            } else {
                renderState(
                    AssistantUiState.Error(
                        "Contacts permission was denied. Aura needs it to find a contact by name."
                    )
                )
            }
        }

    private val phonePermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                placeConfirmedCall()
            } else {
                cancelPendingCall()
                renderState(
                    AssistantUiState.Error(
                        "Phone-call permission was denied. Aura cannot place calls directly."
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
            onConfirmCall = {
                confirmPendingCall()
            },
            onCancelCall = {
                cancelPendingCall()
            },
            onToggleVoice = {
                toggleVoice()
            },
            onStartVoiceInput = {
                requestVoiceInput()
            },
            onAppSelected = { app ->
                openSelectedLaunchableApp(app)
            },
            onContactSelected = { match ->
                selectContactForCall(match)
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
        callTool = CallTool(this)
        contactLookupTool = ContactLookupTool(this)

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
                    handleVoiceTranscript(transcript)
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

    private fun handleVoiceTranscript(transcript: String) {
        val normalizedCommand = voiceCommandNormalizer.normalize(
            transcript
        )

        auraScreen.showRecognizedCommand(normalizedCommand)

        if (voiceDialogueState != VoiceDialogueState.None) {
            handleVoiceDialogueResponse(normalizedCommand)
        } else {
            handleTypedCommand(normalizedCommand)
        }
    }

    private fun handleVoiceDialogueResponse(transcript: String) {
        when (
            val response = voiceDialogueInterpreter.interpret(transcript)
        ) {
            VoiceDialogueResponse.Yes -> {
                when (voiceDialogueState) {
                    is VoiceDialogueState.AwaitingAlarmConfirmation -> {
                        confirmPendingAlarm()
                    }

                    is VoiceDialogueState.AwaitingCallConfirmation -> {
                        confirmPendingCall()
                    }

                    is VoiceDialogueState.AwaitingContactChoice,
                    is VoiceDialogueState.AwaitingAppChoice,
                    VoiceDialogueState.None -> {
                        repeatDialoguePrompt(
                            "Say first, second, third, fourth, or fifth."
                        )
                    }
                }
            }

            VoiceDialogueResponse.No,
            VoiceDialogueResponse.Cancel -> {
                cancelCurrentDialogue()
            }

            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
            }

            is VoiceDialogueResponse.Choice -> {
                handleVoiceChoice(response.index)
            }

            VoiceDialogueResponse.Unknown -> {
                handleUnknownDialogueResponse()
            }
        }
    }

    private fun handleVoiceChoice(choiceIndex: Int) {
        when (val state = voiceDialogueState) {
            is VoiceDialogueState.AwaitingContactChoice -> {
                val selectedContact = pendingContactChoices
                    .getOrNull(choiceIndex)

                if (selectedContact == null) {
                    repeatDialoguePrompt(
                        "That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}."
                    )
                    return
                }

                auraScreen.hideContactChoices()
                pendingContactChoices = emptyList()
                voiceDialogueState = VoiceDialogueState.None
                selectContactForCall(selectedContact)
            }

            is VoiceDialogueState.AwaitingAppChoice -> {
                val selectedApp = pendingAppChoices
                    .getOrNull(choiceIndex)

                if (selectedApp == null) {
                    repeatDialoguePrompt(
                        "That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}."
                    )
                    return
                }

                auraScreen.hideAppChoices()
                pendingAppChoices = emptyList()
                voiceDialogueState = VoiceDialogueState.None
                openSelectedLaunchableApp(selectedApp)
            }

            is VoiceDialogueState.AwaitingAlarmConfirmation,
            is VoiceDialogueState.AwaitingCallConfirmation,
            VoiceDialogueState.None -> {
                repeatDialoguePrompt(
                    "Please say yes, no, cancel, or repeat."
                )
            }
        }
    }

    private fun handleUnknownDialogueResponse() {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingContactChoice,
            is VoiceDialogueState.AwaitingAppChoice -> {
                repeatDialoguePrompt(
                    "Please say first, second, third, fourth, fifth, cancel, or repeat."
                )
            }

            is VoiceDialogueState.AwaitingAlarmConfirmation,
            is VoiceDialogueState.AwaitingCallConfirmation -> {
                repeatDialoguePrompt(
                    "Please say yes, no, cancel, or repeat."
                )
            }

            VoiceDialogueState.None -> Unit
        }
    }

    private fun repeatDialoguePrompt(
        prefix: String? = null
    ) {
        val prompt = when (val state = voiceDialogueState) {
            is VoiceDialogueState.AwaitingAlarmConfirmation -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingCallConfirmation -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingContactChoice -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingAppChoice -> {
                state.prompt
            }

            VoiceDialogueState.None -> {
                "There is nothing to repeat."
            }
        }

        val message = if (prefix.isNullOrBlank()) {
            prompt
        } else {
            "$prefix $prompt"
        }

        renderState(
            AssistantUiState.Processing(message)
        )
    }

    private fun cancelCurrentDialogue() {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingAlarmConfirmation -> {
                cancelPendingAlarm()
            }

            is VoiceDialogueState.AwaitingCallConfirmation -> {
                cancelPendingCall()
            }

            is VoiceDialogueState.AwaitingContactChoice -> {
                pendingContactChoices = emptyList()
                auraScreen.hideContactChoices()
                clearVoiceDialogue()
                renderState(
                    AssistantUiState.Success(
                        "Contact selection cancelled."
                    )
                )
            }

            is VoiceDialogueState.AwaitingAppChoice -> {
                pendingAppChoices = emptyList()
                auraScreen.hideAppChoices()
                clearVoiceDialogue()
                renderState(
                    AssistantUiState.Success(
                        "App selection cancelled."
                    )
                )
            }

            VoiceDialogueState.None -> {
                renderState(
                    AssistantUiState.Idle
                )
            }
        }
    }

    private fun clearVoiceDialogue() {
        voiceDialogueState = VoiceDialogueState.None
    }

    private fun choiceWord(choiceCount: Int): String {
        return when (choiceCount) {
            1 -> "first"
            2 -> "second"
            3 -> "third"
            4 -> "fourth"
            else -> "fifth"
        }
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
        auraScreen.hideContactChoices()
        pendingAppChoices = emptyList()
        pendingContactChoices = emptyList()
        clearVoiceDialogue()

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

            is AuraCommand.CallNumber -> {
                auraScreen.clearCommandInput()
                requestCallConfirmation(
                    phoneNumber = command.phoneNumber,
                    contactName = null
                )
            }

            is AuraCommand.CallContact -> {
                auraScreen.clearCommandInput()
                requestContactLookup(command.contactName)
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
                "I do not support that command yet. Try “open WhatsApp”, “call John”, “call 08012345678”, flashlight commands, or “set alarm for 7 AM.”"
            )
        )
    }

    private fun requestContactLookup(contactName: String) {
        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            findContactToCall(contactName)
        } else {
            pendingContactName = contactName

            contactsPermissionLauncher.launch(
                Manifest.permission.READ_CONTACTS
            )
        }
    }

    private fun findContactToCall(contactName: String) {
        renderState(
            AssistantUiState.Processing(
                "Looking for $contactName in your contacts..."
            )
        )

        val matches = contactLookupTool.findPhoneContacts(contactName)

        if (matches.isEmpty()) {
            renderState(
                AssistantUiState.Error(
                    "I could not find a phone contact named $contactName."
                )
            )
            return
        }

        val exactMatch = matches.firstOrNull { match ->
            normalizeContactName(match.displayName) ==
                normalizeContactName(contactName)
        }

        if (exactMatch != null && matches.size == 1) {
            selectContactForCall(exactMatch)
            return
        }

        if (matches.size == 1) {
            selectContactForCall(matches.first())
            return
        }

        val prompt = buildContactChoicePrompt(matches)

        pendingContactChoices = matches
        voiceDialogueState =
            VoiceDialogueState.AwaitingContactChoice(
                prompt = prompt,
                choiceCount = matches.size
            )

        auraScreen.showContactChoices(matches)

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun buildContactChoicePrompt(
        matches: List<ContactMatch>
    ): String {
        val choices = matches.mapIndexed { index, match ->
            "${choiceWord(index + 1)}, ${match.displayName}"
        }.joinToString(". ")

        return "I found ${matches.size} contacts. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
    }

    private fun selectContactForCall(match: ContactMatch) {
        requestCallConfirmation(
            phoneNumber = match.phoneNumber,
            contactName = match.displayName
        )
    }

    private fun requestCallConfirmation(
        phoneNumber: String,
        contactName: String?
    ) {
        pendingPhoneNumber = phoneNumber
        pendingContactDisplayName = contactName

        val targetDescription = if (contactName != null) {
            "$contactName at $phoneNumber"
        } else {
            phoneNumber
        }

        val prompt = "Call $targetDescription now? Say yes or no."

        voiceDialogueState =
            VoiceDialogueState.AwaitingCallConfirmation(
                prompt = prompt
            )

        auraScreen.showCallConfirmation(
            "Call $targetDescription now?"
        )

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun confirmPendingCall() {
        val phoneNumber = pendingPhoneNumber

        if (phoneNumber == null) {
            clearVoiceDialogue()
            renderState(
                AssistantUiState.Error(
                    "There is no pending call to confirm."
                )
            )
            return
        }

        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            placeConfirmedCall()
        } else {
            phonePermissionLauncher.launch(
                Manifest.permission.CALL_PHONE
            )
        }
    }

    private fun placeConfirmedCall() {
        val phoneNumber = pendingPhoneNumber

        if (phoneNumber == null) {
            clearVoiceDialogue()
            renderState(
                AssistantUiState.Error(
                    "There is no pending call to place."
                )
            )
            return
        }

        auraScreen.hideCallConfirmation()
        pendingPhoneNumber = null
        pendingContactDisplayName = null
        clearVoiceDialogue()

        when (val result = callTool.placeCall(phoneNumber)) {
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

    private fun cancelPendingCall() {
        pendingPhoneNumber = null
        pendingContactDisplayName = null
        auraScreen.hideCallConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun normalizeContactName(name: String): String {
        return name
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()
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

        val prompt = buildAppChoicePrompt(matches)

        pendingAppChoices = matches
        voiceDialogueState =
            VoiceDialogueState.AwaitingAppChoice(
                prompt = prompt,
                choiceCount = matches.size
            )

        auraScreen.showAppChoices(matches)

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun buildAppChoicePrompt(
        matches: List<LaunchableApp>
    ): String {
        val choices = matches.mapIndexed { index, app ->
            "${choiceWord(index + 1)}, ${app.label}"
        }.joinToString(". ")

        return "I found ${matches.size} apps. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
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

        val prompt = "Set an alarm for ${formatAlarmTime(time)}? Say yes or no."

        voiceDialogueState =
            VoiceDialogueState.AwaitingAlarmConfirmation(
                prompt = prompt
            )

        auraScreen.showAlarmConfirmation(
            "Set an alarm for ${formatAlarmTime(time)}?"
        )

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun confirmPendingAlarm() {
        val time = pendingAlarmTime

        if (time == null) {
            clearVoiceDialogue()
            renderState(
                AssistantUiState.Error(
                    "There is no pending alarm to confirm."
                )
            )
            return
        }

        auraScreen.hideAlarmConfirmation()
        pendingAlarmTime = null
        clearVoiceDialogue()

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
        clearVoiceDialogue()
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