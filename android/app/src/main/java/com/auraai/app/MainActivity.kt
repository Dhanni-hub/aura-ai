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
import com.auraai.app.tools.apps.AppManagementTool
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.apps.SupportedApps
import com.auraai.app.tools.calls.CallTool
import com.auraai.app.tools.contacts.ContactEditorTool
import com.auraai.app.tools.contacts.ContactLookupTool
import com.auraai.app.tools.contacts.ContactMatch
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.tools.messages.SmsTool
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
    private lateinit var appManagementTool: AppManagementTool
    private lateinit var alarmTool: AlarmTool
    private lateinit var callTool: CallTool
    private lateinit var contactLookupTool: ContactLookupTool
    private lateinit var contactEditorTool: ContactEditorTool
    private lateinit var smsTool: SmsTool
    private lateinit var speechTool: SpeechTool
    private lateinit var voiceInputTool: VoiceInputTool

    private var pendingTorchState: Boolean? = null
    private var pendingAlarmTime: AlarmTime? = null

    private var pendingPhoneNumber: String? = null
    private var pendingContactName: String? = null
    private var pendingContactDisplayName: String? = null
    private var pendingContactChoices: List<ContactMatch> = emptyList()

    private var pendingAppChoices: List<LaunchableApp> = emptyList()
    private var pendingManagedApp: LaunchableApp? = null

    private var pendingMessagePhoneNumber: String? = null
    private var pendingMessageContactName: String? = null
    private var pendingMessageText: String? = null
    private var pendingMessageContactChoices: List<ContactMatch> =
        emptyList()

    private var pendingNewContactName: String? = null
    private var pendingNewContactPhoneNumber: String? = null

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

    private val messageContactsPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val contactName = pendingMessageContactName

            if (granted && contactName != null) {
                findContactForMessage(contactName)
            } else {
                clearPendingMessage()

                renderState(
                    AssistantUiState.Error(
                        "Contacts permission was denied. Aura needs it to find a message recipient by name."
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
            onConfirmAppManagement = {
                confirmPendingAppManagement()
            },
            onCancelAppManagement = {
                cancelPendingAppManagement()
            },
            onConfirmMessage = {
                confirmPendingMessage()
            },
            onCancelMessage = {
                cancelPendingMessage()
            },
            onConfirmAddContact = {
                confirmPendingAddContact()
            },
            onCancelAddContact = {
                cancelPendingAddContact()
            },
            onToggleVoice = {
                toggleVoice()
            },
            onStartVoiceInput = {
                requestVoiceInput()
            },
            onAppSelected = { app ->
                handleSelectedApp(app)
            },
            onContactSelected = { match ->
                handleSelectedContact(match)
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
        appManagementTool = AppManagementTool(this)
        alarmTool = AlarmTool(this)
        callTool = CallTool(this)
        contactLookupTool = ContactLookupTool(this)
        contactEditorTool = ContactEditorTool(this)
        smsTool = SmsTool(this)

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
            },
            onListenAfterSpeech = {
                Unit
            }
        )

        voiceInputTool = VoiceInputTool(
            context = this,
            onListeningStarted = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(
                        isListening = true
                    )

                    auraScreen.showStatus("Listening...")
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

                    is VoiceDialogueState.AwaitingAppManagementConfirmation -> {
                        confirmPendingAppManagement()
                    }

                    is VoiceDialogueState.AwaitingMessageConfirmation -> {
                        confirmPendingMessage()
                    }

                    is VoiceDialogueState.AwaitingAddContactConfirmation -> {
                        confirmPendingAddContact()
                    }

                    is VoiceDialogueState.AwaitingContactChoice,
                    is VoiceDialogueState.AwaitingAppChoice,
                    is VoiceDialogueState.AwaitingMessageContactChoice,
                    is VoiceDialogueState.AwaitingMessageRecipient,
                    is VoiceDialogueState.AwaitingMessageBody,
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
                clearVoiceDialogue()
                selectContactForCall(selectedContact)
            }

            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                val selectedContact = pendingMessageContactChoices
                    .getOrNull(choiceIndex)

                if (selectedContact == null) {
                    repeatDialoguePrompt(
                        "That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}."
                    )
                    return
                }

                auraScreen.hideContactChoices()
                pendingMessageContactChoices = emptyList()
                clearVoiceDialogue()
                selectContactForMessage(selectedContact)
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
                clearVoiceDialogue()
                openSelectedLaunchableApp(selectedApp)
            }

            is VoiceDialogueState.AwaitingAlarmConfirmation,
            is VoiceDialogueState.AwaitingCallConfirmation,
            is VoiceDialogueState.AwaitingAppManagementConfirmation,
            is VoiceDialogueState.AwaitingMessageConfirmation,
            is VoiceDialogueState.AwaitingAddContactConfirmation,
            is VoiceDialogueState.AwaitingMessageRecipient,
            is VoiceDialogueState.AwaitingMessageBody,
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
            is VoiceDialogueState.AwaitingAppChoice,
            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                repeatDialoguePrompt(
                    "Please say first, second, third, fourth, fifth, cancel, or repeat."
                )
            }

            is VoiceDialogueState.AwaitingMessageRecipient -> {
                repeatDialoguePrompt(
                    "Please say the name or phone number of the person you want to message, cancel, or repeat."
                )
            }

            is VoiceDialogueState.AwaitingMessageBody -> {
                repeatDialoguePrompt(
                    "Please say the message you want to send, cancel, or repeat."
                )
            }

            is VoiceDialogueState.AwaitingAlarmConfirmation,
            is VoiceDialogueState.AwaitingCallConfirmation,
            is VoiceDialogueState.AwaitingAppManagementConfirmation,
            is VoiceDialogueState.AwaitingMessageConfirmation,
            is VoiceDialogueState.AwaitingAddContactConfirmation -> {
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

            is VoiceDialogueState.AwaitingAppManagementConfirmation -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingMessageConfirmation -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingAddContactConfirmation -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingMessageRecipient -> {
                state.prompt
            }

            is VoiceDialogueState.AwaitingMessageBody -> {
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

            is VoiceDialogueState.AwaitingAppManagementConfirmation -> {
                cancelPendingAppManagement()
            }

            is VoiceDialogueState.AwaitingMessageConfirmation -> {
                cancelPendingMessage()
            }

            is VoiceDialogueState.AwaitingAddContactConfirmation -> {
                cancelPendingAddContact()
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

            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                pendingMessageContactChoices = emptyList()
                auraScreen.hideContactChoices()
                clearPendingMessage()
                clearVoiceDialogue()

                renderState(
                    AssistantUiState.Success(
                        "Message recipient selection cancelled."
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

            is VoiceDialogueState.AwaitingMessageRecipient,
            is VoiceDialogueState.AwaitingMessageBody -> {
                clearPendingMessage()
                clearVoiceDialogue()

                renderState(
                    AssistantUiState.Success(
                        "Message composition cancelled."
                    )
                )
            }

            VoiceDialogueState.None -> {
                renderState(AssistantUiState.Idle)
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
        auraScreen.hideAppManagementConfirmation()
        auraScreen.hideMessageConfirmation()
        auraScreen.hideAddContactConfirmation()

        pendingAppChoices = emptyList()
        pendingContactChoices = emptyList()
        pendingMessageContactChoices = emptyList()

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

            is AuraCommand.ManageApp -> {
                auraScreen.clearCommandInput()
                requestAppManagement(command.appAlias)
            }

            AuraCommand.CloseAura -> {
                auraScreen.clearCommandInput()
                closeAura()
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

            is AuraCommand.SendMessageToNumber -> {
                auraScreen.clearCommandInput()

                requestMessageConfirmation(
                    phoneNumber = command.phoneNumber,
                    contactName = null,
                    message = command.message
                )
            }

            is AuraCommand.SendMessageToContact -> {
                auraScreen.clearCommandInput()

                requestMessageContactLookup(
                    contactName = command.contactName,
                    message = command.message
                )
            }

            is AuraCommand.AddContact -> {
                auraScreen.clearCommandInput()

                requestAddContactConfirmation(
                    displayName = command.displayName,
                    phoneNumber = command.phoneNumber
                )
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
                "I do not support that command yet. Try “add contact John 08012345678”, “open WhatsApp”, “close WhatsApp”, “call John”, “text Mum hello”, or “set alarm for 7 AM.”"
            )
        )
    }

    private fun closeAura() {
        renderState(
            AssistantUiState.Success(
                "Closing Aura."
            )
        )

        auraScreen.rootView.postDelayed(
            {
                finishAndRemoveTask()
            },
            450
        )
    }

    private fun requestAppManagement(appQuery: String) {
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
            requestAppManagementConfirmation(exactMatch)
            return
        }

        if (matches.size == 1) {
            requestAppManagementConfirmation(matches.first())
            return
        }

        val prompt = buildAppChoicePrompt(
            matches = matches,
            actionDescription = "manage"
        )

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

    private fun requestAppManagementConfirmation(app: LaunchableApp) {
        pendingManagedApp = app

        val prompt =
            "Open Android settings for ${app.label}? Say yes or no."

        voiceDialogueState =
            VoiceDialogueState.AwaitingAppManagementConfirmation(
                prompt = prompt
            )

        auraScreen.showAppManagementConfirmation(
            "Open Android settings for ${app.label}?"
        )

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun confirmPendingAppManagement() {
        val app = pendingManagedApp

        if (app == null) {
            clearVoiceDialogue()

            renderState(
                AssistantUiState.Error(
                    "There is no app management request to confirm."
                )
            )
            return
        }

        auraScreen.hideAppManagementConfirmation()
        pendingManagedApp = null
        clearVoiceDialogue()

        when (val result = appManagementTool.openAppInfo(app)) {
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

    private fun cancelPendingAppManagement() {
        pendingManagedApp = null
        auraScreen.hideAppManagementConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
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

        val prompt = buildContactChoicePrompt(
            matches = matches,
            actionDescription = "call"
        )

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

    private fun requestMessageContactLookup(
        contactName: String,
        message: String
    ) {
        pendingMessageContactName = contactName
        pendingMessageText = message

        val permissionGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            findContactForMessage(contactName)
        } else {
            messageContactsPermissionLauncher.launch(
                Manifest.permission.READ_CONTACTS
            )
        }
    }

    private fun findContactForMessage(contactName: String) {
        val message = pendingMessageText

        if (message.isNullOrBlank()) {
            clearPendingMessage()

            renderState(
                AssistantUiState.Error(
                    "There is no message text to send."
                )
            )
            return
        }

        renderState(
            AssistantUiState.Processing(
                "Looking for $contactName in your contacts..."
            )
        )

        val matches = contactLookupTool.findPhoneContacts(contactName)

        if (matches.isEmpty()) {
            clearPendingMessage()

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
            selectContactForMessage(exactMatch)
            return
        }

        if (matches.size == 1) {
            selectContactForMessage(matches.first())
            return
        }

        val prompt = buildContactChoicePrompt(
            matches = matches,
            actionDescription = "message"
        )

        pendingMessageContactChoices = matches

        voiceDialogueState =
            VoiceDialogueState.AwaitingMessageContactChoice(
                prompt = prompt,
                choiceCount = matches.size
            )

        auraScreen.showContactChoices(matches)

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun selectContactForMessage(match: ContactMatch) {
        val message = pendingMessageText

        if (message.isNullOrBlank()) {
            clearPendingMessage()

            renderState(
                AssistantUiState.Error(
                    "There is no message text to send."
                )
            )
            return
        }

        requestMessageConfirmation(
            phoneNumber = match.phoneNumber,
            contactName = match.displayName,
            message = message
        )
    }

    private fun requestMessageConfirmation(
        phoneNumber: String,
        contactName: String?,
        message: String
    ) {
        pendingMessagePhoneNumber = phoneNumber
        pendingMessageContactName = contactName
        pendingMessageText = message

        val targetDescription = if (contactName != null) {
            "$contactName at $phoneNumber"
        } else {
            phoneNumber
        }

        val prompt =
            "Open an SMS draft for $targetDescription with this message: $message. Say yes or no."

        voiceDialogueState =
            VoiceDialogueState.AwaitingMessageConfirmation(
                prompt = prompt
            )

        auraScreen.showMessageConfirmation(
            "Open SMS draft for $targetDescription?\n\nMessage:\n$message"
        )

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun confirmPendingMessage() {
        val phoneNumber = pendingMessagePhoneNumber
        val message = pendingMessageText

        if (phoneNumber.isNullOrBlank() || message.isNullOrBlank()) {
            clearPendingMessage()
            clearVoiceDialogue()

            renderState(
                AssistantUiState.Error(
                    "There is no pending message to confirm."
                )
            )
            return
        }

        auraScreen.hideMessageConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()

        when (val result = smsTool.openSmsComposer(phoneNumber, message)) {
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

    private fun cancelPendingMessage() {
        auraScreen.hideMessageConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun clearPendingMessage() {
        pendingMessagePhoneNumber = null
        pendingMessageContactName = null
        pendingMessageText = null
        pendingMessageContactChoices = emptyList()
    }

    private fun requestAddContactConfirmation(
        displayName: String,
        phoneNumber: String
    ) {
        pendingNewContactName = displayName
        pendingNewContactPhoneNumber = phoneNumber

        val prompt =
            "Open the Contacts editor to add $displayName with $phoneNumber? Say yes or no."

        voiceDialogueState =
            VoiceDialogueState.AwaitingAddContactConfirmation(
                prompt = prompt
            )

        auraScreen.showAddContactConfirmation(
            "Open the Contacts editor to add $displayName with $phoneNumber?"
        )

        renderState(
            AssistantUiState.Processing(prompt)
        )
    }

    private fun confirmPendingAddContact() {
        val displayName = pendingNewContactName
        val phoneNumber = pendingNewContactPhoneNumber

        if (displayName.isNullOrBlank() || phoneNumber.isNullOrBlank()) {
            clearPendingAddContact()
            clearVoiceDialogue()

            renderState(
                AssistantUiState.Error(
                    "There is no pending contact to add."
                )
            )
            return
        }

        auraScreen.hideAddContactConfirmation()
        clearPendingAddContact()
        clearVoiceDialogue()

        when (
            val result = contactEditorTool.openAddContactEditor(
                displayName = displayName,
                phoneNumber = phoneNumber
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

    private fun cancelPendingAddContact() {
        auraScreen.hideAddContactConfirmation()
        clearPendingAddContact()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun clearPendingAddContact() {
        pendingNewContactName = null
        pendingNewContactPhoneNumber = null
    }

    private fun handleSelectedContact(match: ContactMatch) {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                auraScreen.hideContactChoices()
                pendingMessageContactChoices = emptyList()
                clearVoiceDialogue()
                selectContactForMessage(match)
            }

            else -> {
                auraScreen.hideContactChoices()
                pendingContactChoices = emptyList()
                clearVoiceDialogue()
                selectContactForCall(match)
            }
        }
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

        val prompt = buildAppChoicePrompt(
            matches = matches,
            actionDescription = "open"
        )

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

    private fun handleSelectedApp(app: LaunchableApp) {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingAppChoice -> {
                auraScreen.hideAppChoices()
                pendingAppChoices = emptyList()
                clearVoiceDialogue()
                openSelectedLaunchableApp(app)
            }

            else -> {
                auraScreen.hideAppChoices()
                openSelectedLaunchableApp(app)
            }
        }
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

    private fun buildAppChoicePrompt(
        matches: List<LaunchableApp>,
        actionDescription: String
    ): String {
        val choices = matches.mapIndexed { index, app ->
            "${choiceWord(index + 1)}, ${app.label}"
        }.joinToString(". ")

        return "I found ${matches.size} apps to $actionDescription. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
    }

    private fun buildContactChoicePrompt(
        matches: List<ContactMatch>,
        actionDescription: String
    ): String {
        val choices = matches.mapIndexed { index, match ->
            "${choiceWord(index + 1)}, ${match.displayName}"
        }.joinToString(". ")

        return "I found ${matches.size} contacts to $actionDescription. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
    }

    private fun normalizeContactName(name: String): String {
        return name
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()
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

        val prompt =
            "Set an alarm for ${formatAlarmTime(time)}? Say yes or no."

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

            cameraPermissionLauncher.launch(
                Manifest.permission.CAMERA
            )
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