package com.auraai.app

import android.app.AlertDialog
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.auraai.app.accessibility.AuraAccessibilityService
import com.auraai.app.assistant.AssistantUiState
import com.auraai.app.assistant.VoiceDialogueInterpreter
import com.auraai.app.assistant.VoiceDialogueResponse
import com.auraai.app.assistant.VoiceDialogueState
import com.auraai.app.commands.AlarmTime
import com.auraai.app.commands.AuraCommand
import com.auraai.app.commands.CommandRouter
import com.auraai.app.commands.CandidateResolution
import com.auraai.app.commands.candidateResolution
import com.auraai.app.commands.ReminderRequest
import com.auraai.app.commands.ScreenReadMode
import com.auraai.app.commands.VoiceCommandNormalizer
import com.auraai.app.automation.AuraAutomation
import com.auraai.app.automation.AuraAutomationService
import com.auraai.app.automation.AutomationResult
import com.auraai.app.automation.NewAuraAutomation
import com.auraai.app.automation.SqliteAuraAutomationRepository
import com.auraai.app.tools.ToolResult
import com.auraai.app.tools.AuraToolContracts
import com.auraai.app.tools.ToolExecutionReport
import com.auraai.app.tools.ToolRegistry
import com.auraai.app.tools.ToolVerificationHandler
import com.auraai.app.memory.AuraMemory
import com.auraai.app.memory.AuraMemoryService
import com.auraai.app.memory.MemoryResult
import com.auraai.app.memory.SqliteAuraMemoryRepository
import com.auraai.app.memory.MemoryMatchState
import com.auraai.app.memory.memoryMatchState
import com.auraai.app.tools.SystemIntentTool
import com.auraai.app.tools.alarms.AlarmTool
import com.auraai.app.tools.apps.AppLaunchTool
import com.auraai.app.tools.apps.AppManagementTool
import com.auraai.app.tools.apps.LaunchableApp
import com.auraai.app.tools.apps.ScreenTimeTool
import com.auraai.app.tools.apps.SupportedApps
import com.auraai.app.tools.apps.UsageLimitTool
import com.auraai.app.tools.apps.UsageLimitRule
import com.auraai.app.tools.calls.CallTool
import com.auraai.app.tools.contacts.ContactEditorTool
import com.auraai.app.tools.contacts.ContactLookupTool
import com.auraai.app.tools.contacts.ContactMatch
import com.auraai.app.tools.contacts.DirectContactTool
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.tools.messages.SmsTool
import com.auraai.app.tools.notes.NotesTool
import com.auraai.app.tools.phone.PhoneDoctorTool
import com.auraai.app.tools.reminders.ReminderTool
import com.auraai.app.tools.speech.SpeechRequestResult
import com.auraai.app.tools.speech.SpeechTool
import com.auraai.app.tools.voice.VoiceInputTool
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.AuraTextSize
import com.auraai.app.settings.AuraTheme
import com.auraai.app.settings.SettingsActivity
import com.auraai.app.settings.VoiceActivationMode
import com.auraai.app.ui.AuraScreen
import com.auraai.app.ui.AuraVisualState
import com.auraai.app.ui.VoiceInputState
import com.auraai.app.tools.voice.AuraAudioOwner
import com.auraai.app.tools.voice.AuraAudioCoordinator
import com.auraai.app.tools.voice.AuraHotwordState
import com.auraai.app.service.AuraOverlayService
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val commandRouter = CommandRouter()
    private val voiceCommandNormalizer = VoiceCommandNormalizer()
    private val voiceDialogueInterpreter = VoiceDialogueInterpreter()

    private lateinit var auraScreen: AuraScreen
    private lateinit var flashlightTool: FlashlightTool
    private lateinit var appLaunchTool: AppLaunchTool
    private lateinit var appManagementTool: AppManagementTool
    private lateinit var screenTimeTool: ScreenTimeTool
    private lateinit var usageLimitTool: UsageLimitTool
    private lateinit var alarmTool: AlarmTool
    private lateinit var callTool: CallTool
    private lateinit var contactLookupTool: ContactLookupTool
    private lateinit var contactEditorTool: ContactEditorTool
    private lateinit var directContactTool: DirectContactTool
    private lateinit var systemIntentTool: SystemIntentTool
    private lateinit var smsTool: SmsTool
    private lateinit var reminderTool: ReminderTool
    private lateinit var notesTool: NotesTool
    private lateinit var phoneDoctorTool: PhoneDoctorTool
    private lateinit var speechTool: SpeechTool
    private lateinit var voiceInputTool: VoiceInputTool
    private lateinit var auraMemoryService: AuraMemoryService
    private lateinit var auraMemoryRepository: SqliteAuraMemoryRepository
    private lateinit var auraAutomationService: AuraAutomationService
    private lateinit var auraAutomationRepository: SqliteAuraAutomationRepository
    private var appliedAuraTheme: AuraTheme? = null
    private var appliedAuraTextSize: AuraTextSize? = null

    private var pendingTorchState: Boolean? = null
    private var pendingAlarmTime: AlarmTime? = null
    private var pendingReminderRequest: ReminderRequest? = null
    private var pendingPhoneNumber: String? = null
    private var pendingContactName: String? = null
    private var pendingContactDisplayName: String? = null
    private var pendingContactChoices: List<ContactMatch> = emptyList()
    private var pendingAppChoices: List<LaunchableApp> = emptyList()
    private var pendingManagedApp: LaunchableApp? = null
    private var pendingUsageLimitMinutes: Int? = null
    private var pendingUsageLimitApp: LaunchableApp? = null
    private var pendingMessagePhoneNumber: String? = null
    private var pendingMessageContactName: String? = null
    private var pendingMessageText: String? = null
    private var pendingMessageContactChoices: List<ContactMatch> = emptyList()
    private var pendingDirectSmsContactLookup = false
    private var pendingSmsSendInProgress = false
    private var pendingNewContactName: String? = null
    private var pendingNewContactPhoneNumber: String? = null
    private var pendingDirectContactName: String? = null
    private var pendingDirectContactPhoneNumber: String? = null
    private var directContactCreationInProgress = false
    private var stopwatchStartedAtMillis: Long? = null
    private var stopwatchElapsedMillis: Long = 0L
    private var voiceDialogueState: VoiceDialogueState = VoiceDialogueState.None
    private var shouldAutoListen = false
    private var isDestroyedForAura = false
    private var isHotwordEnabled = false
    private var voiceActivationMode = VoiceActivationMode.TAP_TO_TALK
    private var isHotwordTriggered = false
    private var activationUtteranceId: String? = null
    private var lastUserInteractionAtMillis = 0L
    private var pendingScreenReadRemainder: String? = null
    private val settingsPrefs by lazy { AuraPreferences.prefs(this) }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                Log.d("AuraUsage", "Screen off: pausing hotword detection")
                voiceInputTool.stopListening()
            } else if (intent?.action == Intent.ACTION_SCREEN_ON) {
                requestHotwordRearm("screen-on")
            }
        }
    }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val requestedState = pendingTorchState
            pendingTorchState = null
            if (granted && requestedState != null) {
                runFlashlightCommand(requestedState)
            } else {
                Log.e("AuraUsage", "Camera permission request failed/denied")
                renderState(AssistantUiState.Error("Camera permission was denied. Aura needs it to control the flashlight."))
            }
        }

    private val microphonePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceInput(if (voiceActivationMode == VoiceActivationMode.HOTWORD) AuraAudioOwner.COMMAND else AuraAudioOwner.TAP_TO_TALK)
            } else {
                Log.e("AuraUsage", "Microphone permission request failed/denied")
                renderState(AssistantUiState.Error("Microphone permission was denied. Tap to Talk needs it for voice commands."))
            }
        }

    private val contactsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val contactName = pendingContactName
            pendingContactName = null
            if (granted && contactName != null) {
                findContactToCall(contactName)
            } else {
                Log.e("AuraContacts", "Read contacts permission request failed/denied")
                renderState(AssistantUiState.Error("Contacts permission was denied. Aura needs it to find a contact by name."))
            }
        }

    private val messageContactsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val contactName = pendingMessageContactName
            val directSmsLookup = pendingDirectSmsContactLookup
            pendingDirectSmsContactLookup = false
            if (granted && contactName != null) {
                if (directSmsLookup) findContactForSms(contactName) else findContactForMessage(contactName)
            } else {
                Log.e("AuraSMS", "Contacts permission request for messaging failed/denied")
                clearPendingMessage()
                renderState(AssistantUiState.Error("Contacts permission was denied. Aura needs it to find a message recipient by name."))
            }
        }

    private val phonePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                placeConfirmedCall()
            } else {
                Log.e("AuraUsage", "Phone permission request failed/denied")
                cancelPendingCall()
                renderState(AssistantUiState.Error("Phone-call permission was denied. Aura cannot place calls directly."))
            }
        }

    private val calendarPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val request = pendingReminderRequest
            pendingReminderRequest = null
            if (granted && request != null) {
                createConfirmedReminder(request)
            } else {
                Log.e("AuraReminders", "Calendar permission request failed/denied")
                clearVoiceDialogue()
                auraScreen.hideReminderConfirmation()
                renderState(AssistantUiState.Error("Calendar permission was denied. Aura needs it to create reminders."))
            }
        }

    private val smsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                sendConfirmedSms()
            } else {
                Log.e("AuraSMS", "SMS permission request failed/denied")
                pendingSmsSendInProgress = false
                clearPendingMessage()
                clearVoiceDialogue()
                auraScreen.hideSmsConfirmation()
                renderState(AssistantUiState.Error("SMS permission was denied. Aura did not send the message."))
            }
        }

    private val writeContactsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                createConfirmedDirectContact()
            } else {
                Log.e("AuraContacts", "Write contacts permission request failed/denied")
                directContactCreationInProgress = false
                clearPendingDirectContact()
                clearVoiceDialogue()
                auraScreen.hideDirectContactCreationConfirmation()
                renderState(AssistantUiState.Error("Contacts permission was denied. Aura did not create the contact."))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        when (AuraPreferences.getTheme(this)) {
            AuraTheme.LIGHT -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            AuraTheme.DARK -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            AuraTheme.SYSTEM -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
        super.onCreate(savedInstanceState)

        auraScreen = AuraScreen(
            context = this,
            onRunTypedCommand = { input -> handleTypedCommand(input) },
            onConfirmAlarm = { confirmPendingAlarm() },
            onCancelAlarm = { cancelPendingAlarm() },
            onConfirmCall = { confirmPendingCall() },
            onCancelCall = { cancelPendingCall() },
            onConfirmAppManagement = { confirmPendingAppManagement() },
            onCancelAppManagement = { cancelPendingAppManagement() },
            onConfirmMessage = { confirmPendingMessage() },
            onCancelMessage = { cancelPendingMessage() },
            onConfirmSms = { confirmPendingSms() },
            onCancelSms = { cancelPendingSms() },
            onConfirmAddContact = { confirmPendingAddContact() },
            onCancelAddContact = { cancelPendingAddContact() },
            onConfirmDirectContactCreation = { confirmPendingDirectContactCreation() },
            onCancelDirectContactCreation = { cancelPendingDirectContactCreation() },
            onConfirmReminder = { confirmPendingReminder() },
            onCancelReminder = { cancelPendingReminder() },
            onConfirmUsageAccess = { openUsageAccessSettings() },
            onCancelUsageAccess = { cancelPendingUsageAccess() },
            onConfirmAccessibility = { openAccessibilitySettings() },
            onCancelAccessibility = { cancelPendingAccessibility() },
            onStartVoiceInput = { requestVoiceInput() },
            onOpenSettings = { openAuraSettings() },
            onAppSelected = { app -> handleSelectedApp(app) },
            onContactSelected = { match -> handleSelectedContact(match) }
        )
        appliedAuraTheme = AuraPreferences.getTheme(this)
        appliedAuraTextSize = AuraPreferences.getTextSize(this)

        flashlightTool = FlashlightTool(
            context = this,
            onTorchStateChanged = { enabled ->
                renderState(AssistantUiState.Success(if (enabled) "Flashlight is on." else "Flashlight is off."))
            },
            onTorchUnavailable = {
                renderState(AssistantUiState.Error("The flashlight is unavailable. Close other camera apps and try again."))
            }
        )
        appLaunchTool = AppLaunchTool(this)
        appManagementTool = AppManagementTool(this)
        screenTimeTool = ScreenTimeTool(this)
        usageLimitTool = UsageLimitTool(this)
        alarmTool = AlarmTool(this)
        callTool = CallTool(this)
        contactLookupTool = ContactLookupTool(this)
        contactEditorTool = ContactEditorTool(this)
        directContactTool = DirectContactTool(this)
        systemIntentTool = SystemIntentTool(this)
        smsTool = SmsTool(this)
        reminderTool = ReminderTool(this)
        notesTool = NotesTool(this)
        phoneDoctorTool = PhoneDoctorTool(this, screenTimeTool)
        auraMemoryRepository = SqliteAuraMemoryRepository(this)
        auraMemoryService = AuraMemoryService(
            repository = auraMemoryRepository,
            isMemoryEnabled = { AuraPreferences.isMemoryEnabled(this) }
        )
        auraAutomationRepository = SqliteAuraAutomationRepository(this)
        auraAutomationService = AuraAutomationService(
            repository = auraAutomationRepository,
            registry = automationRegistry()
        )

        speechTool = SpeechTool(
            context = this,
            onReady = {
                runOnUiThread {
                    auraScreen.updateVoiceButton(speechTool.isMuted())
                }
            },
            onUnavailable = {
                runOnUiThread {
                    auraScreen.showStatus("Voice output is unavailable on this device.")
                }
            },
            onListenAfterSpeech = {
                runOnUiThread {
                    scheduleAutomaticListening()
                }
            },
            onSpeechStarted = { utteranceId ->
                runOnUiThread {
                    if (isDestroyedForAura) return@runOnUiThread
                    AuraAudioCoordinator.setHotwordState(
                        if (activationUtteranceId == utteranceId) AuraHotwordState.SPEAKING_ACTIVATION else AuraHotwordState.SPEAKING_RESPONSE
                    )
                    auraScreen.updateVoiceInputButton(VoiceInputState.SPEAKING)
                    AuraOverlayService.updateFloatingUi(AuraVisualState.THINKING)
                }
            },
            onSpeechFinished = { utteranceId, completed ->
                runOnUiThread {
                    if (isDestroyedForAura) return@runOnUiThread
                    auraScreen.updateVoiceInputButton(VoiceInputState.IDLE)
                    AuraOverlayService.updateFloatingUi(AuraVisualState.IDLE)
                    if (activationUtteranceId == utteranceId && isHotwordTriggered && completed &&
                        AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.SPEAKING_ACTIVATION &&
                        AuraAudioCoordinator.currentOwner() == AuraAudioOwner.NONE
                    ) {
                        Log.d("AuraVoice", "Activation speech completed utterance=$utteranceId")
                        activationUtteranceId = null
                        startVoiceInput(AuraAudioOwner.COMMAND)
                    } else if (activationUtteranceId == utteranceId && isHotwordTriggered) {
                        Log.d("AuraVoice", "Activation speech ended without successful completion utterance=$utteranceId")
                        activationUtteranceId = null
                        isHotwordTriggered = false
                        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                    } else if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.SPEAKING_RESPONSE) {
                        if (completed) {
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                            requestHotwordRearm("response-tts-complete")
                        } else {
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                        }
                    }
                }
            },
            onSpeechError = { utteranceId, errorCode ->
                runOnUiThread {
                    if (!isDestroyedForAura && activationUtteranceId == utteranceId && isHotwordTriggered) {
                        Log.d("AuraVoice", "Activation speech failed utterance=$utteranceId code=$errorCode")
                        activationUtteranceId = null
                        isHotwordTriggered = false
                        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                        auraScreen.showStatus("I couldn't finish the listening prompt. Try again.")
                    } else if (!isDestroyedForAura && AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.SPEAKING_RESPONSE) {
                        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                    }
                }
            }
        )

        voiceInputTool = VoiceInputTool(
            context = this,
            onListeningStarted = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(VoiceInputState.LISTENING)
                    auraScreen.setAudioLevelDb(-2f)
                    auraScreen.showStatus("Listening...")
                    AuraOverlayService.updateFloatingUi(AuraVisualState.LISTENING, "Listening...")
                }
            },
            onListeningFinished = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(VoiceInputState.IDLE)
                    auraScreen.setAudioLevelDb(-2f)
                    AuraOverlayService.updateFloatingUi(AuraVisualState.IDLE)
                }
            },
            onAudioLevelChanged = { levelDb ->
                runOnUiThread {
                    if (!isDestroyedForAura) auraScreen.setAudioLevelDb(levelDb)
                }
                AuraOverlayService.updateAudioLevel(levelDb)
            },
            onAudioActivityChanged = { active ->
                runOnUiThread {
                    if (!isDestroyedForAura) auraScreen.setAudioActivity(active)
                }
                AuraOverlayService.updateAudioActivity(active)
            },
            onTranscriptReceived = { transcript ->
                runOnUiThread {
                    AuraOverlayService.updateFloatingUi(AuraVisualState.LISTENING, transcript)
                    handleVoiceTranscript(transcript)
                }
            },
            onError = { message ->
                runOnUiThread {
                    shouldAutoListen = false
                    renderState(AssistantUiState.Error(message))
                }
            },
            onHotwordDetected = {
                runOnUiThread {
                    if (!canAcceptHotwordDetection()) return@runOnUiThread
                    Log.d("AuraVoice", "HOTWORD_DETECTED owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
                    markUserInteraction()
                    isHotwordTriggered = true
                    speakActivationPrompt()
                }
            },
            onHotwordIdle = { reason ->
                runOnUiThread {
                    requestHotwordRearm("hotword-idle-$reason")
                }
            },
            isHotwordEnabled = { isHotwordEnabled }
        )

        setContentView(auraScreen.rootView)
        applySettingsPreferences()
        renderState(AssistantUiState.Idle)
        checkUsageLimits()
        handleIntent(intent)

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        registerReceiver(screenStateReceiver, filter)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let { handleIntent(it) }
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(AuraOverlayService.EXTRA_START_LISTENING, false)) {
            if (voiceActivationMode == VoiceActivationMode.TAP_TO_TALK) {
                requestVoiceInput()
            } else {
                auraScreen.showStatus("Voice activation mode is on. Say Hey Aura.")
            }
        }
    }

    private fun openAuraSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun applySettingsPreferences() {
        AuraPreferences.applyHotwordSafetyReset(this)
        voiceActivationMode = AuraPreferences.getVoiceActivationMode(this)
        isHotwordEnabled = AuraPreferences.isHotwordEnabled(this)
        speechTool.setMuted(settingsPrefs.getBoolean(AuraPreferences.KEY_SPEECH_MUTED, false))
        auraScreen.setTapToTalkVisible(voiceActivationMode == VoiceActivationMode.TAP_TO_TALK)

        if (!canRunHotwordMode()) {
            Log.d("AuraVoice", "Hotword disabled or mode is Tap to Talk - stopping listener")
            voiceInputTool.cancelCurrentRecognition()
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
        } else if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.DISABLED) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        }

        if (settingsPrefs.getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false) && Settings.canDrawOverlays(this)) {
            val intent = Intent(this, AuraOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val currentTheme = AuraPreferences.getTheme(this)
        val currentTextSize = AuraPreferences.getTextSize(this)
        if (::auraScreen.isInitialized && (currentTheme != appliedAuraTheme || currentTextSize != appliedAuraTextSize)) {
            appliedAuraTheme = currentTheme
            appliedAuraTextSize = currentTextSize
            recreate()
            return
        }
        applySettingsPreferences()
        requestHotwordRearm("activity-resume")
    }

    override fun onPause() {
        super.onPause()
        voiceInputTool.stopListening()
    }

    private fun toggleOverlay(enabled: Boolean) {
        if (enabled) {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                startActivity(intent)
                auraScreen.showToast("Please grant 'Display over other apps' permission.")
            } else {
                val intent = Intent(this, AuraOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            }
        } else {
            stopService(Intent(this, AuraOverlayService::class.java))
        }
    }

    private fun toggleHotword(enabled: Boolean) {
        isHotwordEnabled = enabled
        if (enabled) {
            voiceActivationMode = VoiceActivationMode.HOTWORD
            requestHotwordRearm("hotword-toggle-on")
        } else {
            voiceActivationMode = VoiceActivationMode.TAP_TO_TALK
            voiceInputTool.stopListening()
        }
    }

    override fun onDestroy() {
        isDestroyedForAura = true
        shouldAutoListen = false
        unregisterReceiver(screenStateReceiver)
        flashlightTool.release()
        speechTool.release()
        voiceInputTool.release()
        auraMemoryRepository.close()
        auraAutomationRepository.close()
        super.onDestroy()
    }

    private fun automationRegistry(): ToolRegistry = AuraToolContracts.createRegistry(
        executor = { name -> com.auraai.app.tools.ToolExecutor { arguments, _ ->
            when (name) {
                "timer.start" -> startTimer(arguments["durationMinutes"] as Int)
                "apps.open" -> runOpenAppCommand(arguments["app"] as String)
                "time.current" -> reportCurrentTime()
                "date.current" -> reportCurrentDate()
            }
            ToolExecutionReport("$name completed.")
        } },
        verifier = { ToolVerificationHandler { _, _, _ -> true } }
    )

    private fun requestVoiceInput() {
        markUserInteraction()
        if (voiceActivationMode != VoiceActivationMode.TAP_TO_TALK) {
            auraScreen.showStatus("Tap to Talk is disabled in voice activation mode.")
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) startVoiceInput(AuraAudioOwner.TAP_TO_TALK) else microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startVoiceInput(owner: AuraAudioOwner) {
        shouldAutoListen = false
        if (owner == AuraAudioOwner.COMMAND && isHotwordTriggered) {
            Log.d("AuraVoice", "COMMAND_RECOGNITION_REQUESTED_FROM_HOTWORD owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
            isHotwordTriggered = false
            activationUtteranceId = null
        }
        speechTool.stop()
        voiceInputTool.startListening(owner)
    }

    private fun speakActivationPrompt() {
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.SPEAKING_ACTIVATION)
        val utteranceId = "activation-${UUID.randomUUID()}"
        activationUtteranceId = utteranceId
        val request = speechTool.speakForResult(
            message = "I'm listening.",
            utteranceIdOverride = utteranceId
        )
        if (request.result == SpeechRequestResult.QUEUED && request.utteranceId != null) {
            Log.d("AuraVoice", "TTS_ACTIVATION_QUEUED utterance=${request.utteranceId}")
            return
        }

        activationUtteranceId = null
        isHotwordTriggered = false
        Log.d("AuraVoice", "TTS_ACTIVATION_NOT_QUEUED result=${request.result}; command recognition not started")
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
        auraScreen.showStatus("I couldn't start the listening prompt. Try again.")
    }

    private fun canRunHotword(): Boolean {
        return canRunHotwordRearm()
    }

    private fun canRunHotwordMode(): Boolean {
        return voiceActivationMode == VoiceActivationMode.HOTWORD &&
            isHotwordEnabled &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
            voiceDialogueState == VoiceDialogueState.None
    }

    private fun canRunHotwordRearm(): Boolean {
        val state = AuraAudioCoordinator.currentHotwordState()
        return canRunHotwordMode() &&
            !isHotwordTriggered &&
            activationUtteranceId == null &&
            state == AuraHotwordState.IDLE
    }

    private fun canAcceptHotwordDetection(): Boolean {
        val state = AuraAudioCoordinator.currentHotwordState()
        return canRunHotwordMode() &&
            !isHotwordTriggered &&
            activationUtteranceId == null &&
            state == AuraHotwordState.HOTWORD_DETECTED
    }

    private fun requestHotwordRearm(reason: String) {
        val state = AuraAudioCoordinator.currentHotwordState()
        val owner = AuraAudioCoordinator.currentOwner()
        Log.d("AuraVoice", "HOTWORD_REARM_REQUEST reason=$reason owner=$owner state=$state triggered=$isHotwordTriggered activationUtterance=${activationUtteranceId != null}")
        if (!canRunHotwordMode()) {
            Log.d("AuraVoice", "HOTWORD_REARM_SKIPPED_STATE reason=$reason owner=$owner state=$state mode=false")
            return
        }
        if (state != AuraHotwordState.IDLE || isHotwordTriggered || activationUtteranceId != null) {
            Log.d("AuraVoice", "HOTWORD_REARM_SKIPPED_STATE reason=$reason owner=$owner state=$state")
            return
        }
        Log.d("AuraVoice", "HOTWORD_REARM_STARTED reason=$reason owner=$owner state=$state")
        voiceInputTool.startHotwordListening()
    }

    private fun scheduleAutomaticListening() {
        if (!shouldAutoListen || isDestroyedForAura || voiceDialogueState == VoiceDialogueState.None) return
        shouldAutoListen = false
        auraScreen.rootView.postDelayed({
            if (!isDestroyedForAura && voiceDialogueState != VoiceDialogueState.None) {
                val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) startVoiceInput(AuraAudioOwner.COMMAND) else microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }, 500)
    }

    private fun handleVoiceTranscript(transcript: String) {
        try {
            val normalized = voiceCommandNormalizer.normalize(transcript)
            auraScreen.showRecognizedCommand(normalized)
            if (voiceDialogueState != VoiceDialogueState.None) {
                handleVoiceDialogueResponse(normalized)
            } else {
                handleTypedCommand(normalized)
            }
        } catch (e: Exception) {
            Log.e("AuraDialogues", "Error processing voice transcript", e)
            renderState(AssistantUiState.Error("An error occurred while processing your voice command."))
        }
    }

    private fun handleVoiceDialogueResponse(transcript: String) {
        val state = voiceDialogueState
        when (state) {
            is VoiceDialogueState.AwaitingMessageRecipient -> {
                handleGuidedMessageRecipient(transcript)
                return
            }
            is VoiceDialogueState.AwaitingMessageBody -> {
                handleGuidedMessageBody(transcript)
                return
            }
            is VoiceDialogueState.AwaitingSmsBodyForRecipient -> {
                handleSmsBodyForRecipient(transcript, state.recipient)
                return
            }
            is VoiceDialogueState.AwaitingContactNameForCreation -> {
                handleContactNameForCreation(transcript)
                return
            }
            is VoiceDialogueState.AwaitingContactPhoneForCreation -> {
                handleContactPhoneForCreation(transcript, state.displayName)
                return
            }
            is VoiceDialogueState.AwaitingReminderTime -> {
                handleReminderTimeResponse(transcript, state.title)
                return
            }
            is VoiceDialogueState.AwaitingScreenTimeApp -> {
                handleScreenTimeAppResponse(transcript)
                return
            }
            is VoiceDialogueState.AwaitingAppName -> {
                handleAppNameResponse(transcript)
                return
            }
            is VoiceDialogueState.AwaitingTimerDuration -> {
                handleTimerDurationResponse(transcript)
                return
            }
            else -> Unit
        }

        when (val response = voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Yes -> when (voiceDialogueState) {
                is VoiceDialogueState.AwaitingAlarmConfirmation -> confirmPendingAlarm()
                is VoiceDialogueState.AwaitingCallConfirmation -> confirmPendingCall()
                is VoiceDialogueState.AwaitingAppManagementConfirmation -> confirmPendingAppManagement()
                is VoiceDialogueState.AwaitingMessageConfirmation -> confirmPendingMessage()
                is VoiceDialogueState.AwaitingSmsConfirmation -> confirmPendingSms()
                is VoiceDialogueState.AwaitingAddContactConfirmation -> confirmPendingAddContact()
                is VoiceDialogueState.AwaitingDirectContactCreationConfirmation -> confirmPendingDirectContactCreation()
                is VoiceDialogueState.AwaitingReminderConfirmation -> confirmPendingReminder()
                is VoiceDialogueState.AwaitingUsageAccessConfirmation -> openUsageAccessSettings()
                is VoiceDialogueState.AwaitingAccessibilityConfirmation -> openAccessibilitySettings()
                else -> repeatDialoguePrompt("Say first, second, third, fourth, or fifth.")
            }
            VoiceDialogueResponse.No, VoiceDialogueResponse.Cancel -> cancelCurrentDialogue()
            VoiceDialogueResponse.Repeat -> repeatDialoguePrompt()
            is VoiceDialogueResponse.Choice -> handleVoiceChoice(response.index)
            VoiceDialogueResponse.Unknown -> handleUnknownDialogueResponse()
        }
    }

    private fun handleGuidedMessageRecipient(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val recipient = transcript.trim()
        if (recipient.isBlank()) {
            repeatDialoguePrompt("Please say the name or phone number of the person you want to message.")
            return
        }

        val number = normalizePhoneNumber(recipient)
        if (number != null) {
            pendingMessagePhoneNumber = number
            pendingMessageContactName = null
            askForMessageBody(number)
        } else {
            pendingMessageContactName = recipient
            findContactForGuidedMessage(recipient)
        }
    }

    private fun handleGuidedMessageBody(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val message = transcript.trim()
        if (message.isBlank()) {
            repeatDialoguePrompt("Please say the message you want to draft.")
            return
        }

        val phoneNumber = pendingMessagePhoneNumber
        if (phoneNumber.isNullOrBlank()) {
            clearPendingMessage()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("I lost the message recipient. Please start again."))
            return
        }

        requestMessageConfirmation(
            phoneNumber = phoneNumber,
            contactName = pendingMessageContactName,
            message = message
        )
    }

    private fun askForSmsBody(recipient: String) {
        val prompt = "What should I send to $recipient?"
        voiceDialogueState = VoiceDialogueState.AwaitingSmsBodyForRecipient(prompt, recipient)
        renderDialoguePrompt(prompt)
    }

    private fun handleSmsBodyForRecipient(transcript: String, recipient: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val message = transcript.trim()
        if (message.isBlank()) {
            repeatDialoguePrompt("Please say the message you want to send.")
            return
        }

        val phoneNumber = normalizePhoneNumber(recipient)
        if (phoneNumber != null) {
            requestSmsConfirmation(phoneNumber, null, message)
        } else {
            requestSmsContactLookup(recipient, message)
        }
    }

    private fun askForContactName() {
        val prompt = "What is the contact's name?"
        voiceDialogueState = VoiceDialogueState.AwaitingContactNameForCreation(prompt)
        renderDialoguePrompt(prompt)
    }

    private fun handleContactNameForCreation(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val name = transcript.trim()
        if (name.isBlank()) {
            repeatDialoguePrompt("Please say the contact's name.")
            return
        }

        askForContactPhone(name)
    }

    private fun askForContactPhone(displayName: String) {
        val prompt = "What phone number should I save for $displayName?"
        voiceDialogueState = VoiceDialogueState.AwaitingContactPhoneForCreation(prompt, displayName)
        renderDialoguePrompt(prompt)
    }

    private fun handleContactPhoneForCreation(transcript: String, displayName: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val phoneNumber = normalizePhoneNumber(transcript)
        if (phoneNumber == null) {
            repeatDialoguePrompt("Please say a phone number with 7 to 15 digits.")
            return
        }

        requestDirectContactCreationConfirmation(displayName, phoneNumber)
    }

    private fun askForReminderTime(title: String) {
        val prompt = "When should I remind you to $title?"
        voiceDialogueState = VoiceDialogueState.AwaitingReminderTime(prompt, title)
        renderDialoguePrompt(prompt)
    }

    private fun handleReminderTimeResponse(transcript: String, title: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val timeText = transcript.trim()
        if (timeText.isBlank()) {
            repeatDialoguePrompt("Please say when I should remind you.")
            return
        }

        when (val command = commandRouter.route("remind me to $title at $timeText")) {
            is AuraCommand.CreateReminder -> requestReminderConfirmation(command.request)
            else -> repeatDialoguePrompt("I could not understand that reminder time. Try saying something like today at 5 PM or tomorrow at 9 AM.")
        }
    }

    private fun askForScreenTimeApp() {
        val prompt = "Which app should I check screen time for?"
        voiceDialogueState = VoiceDialogueState.AwaitingScreenTimeApp(prompt)
        renderDialoguePrompt(prompt)
    }

    private fun handleScreenTimeAppResponse(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val appName = transcript.trim()
        if (appName.isBlank()) {
            repeatDialoguePrompt("Please say the app name.")
            return
        }

        clearVoiceDialogue()
        handleScreenTimeQuery(AuraCommand.ScreenTimeQuery(appName, isWeekly = false))
    }

    private fun askForAppName() {
        val prompt = "Which app should I open?"
        voiceDialogueState = VoiceDialogueState.AwaitingAppName(prompt)
        renderDialoguePrompt(prompt)
    }

    private fun handleAppNameResponse(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val appName = transcript.trim()
        if (appName.isBlank()) {
            repeatDialoguePrompt("Please say the app name.")
            return
        }

        clearVoiceDialogue()
        runOpenAppCommand(appName)
    }

    private fun askForTimerDuration() {
        val prompt = "For how many minutes?"
        voiceDialogueState = VoiceDialogueState.AwaitingTimerDuration(prompt)
        renderDialoguePrompt(prompt)
    }

    private fun handleTimerDurationResponse(transcript: String) {
        when (voiceDialogueInterpreter.interpret(transcript)) {
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> {
                cancelCurrentDialogue()
                return
            }
            VoiceDialogueResponse.Repeat -> {
                repeatDialoguePrompt()
                return
            }
            else -> Unit
        }

        val minutes = Regex("\\d+").find(transcript)?.value?.toIntOrNull()
        if (minutes == null || minutes <= 0) {
            repeatDialoguePrompt("Please say a timer length in minutes.")
            return
        }

        clearVoiceDialogue()
        startTimer(minutes)
    }

    private fun handleVoiceChoice(choiceIndex: Int) {
        when (val state = voiceDialogueState) {
            is VoiceDialogueState.AwaitingContactChoice -> {
                val match = pendingContactChoices.getOrNull(choiceIndex)
                if (match == null) repeatDialoguePrompt("That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}.")
                else {
                    auraScreen.hideContactChoices()
                    pendingContactChoices = emptyList()
                    clearVoiceDialogue()
                    selectContactForCall(match)
                }
            }
            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                val match = pendingMessageContactChoices.getOrNull(choiceIndex)
                if (match == null) repeatDialoguePrompt("That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}.")
                else {
                    auraScreen.hideContactChoices()
                    pendingMessageContactChoices = emptyList()
                    clearVoiceDialogue()
                    if (pendingDirectSmsContactLookup) {
                        pendingDirectSmsContactLookup = false
                        selectContactForSms(match)
                    } else {
                        selectContactForMessage(match)
                    }
                }
            }
            is VoiceDialogueState.AwaitingAppChoice -> {
                val app = pendingAppChoices.getOrNull(choiceIndex)
                if (app == null) repeatDialoguePrompt("That choice is unavailable. Say first through ${choiceWord(state.choiceCount)}.")
                else {
                    auraScreen.hideAppChoices()
                    pendingAppChoices = emptyList()
                    clearVoiceDialogue()
                    openSelectedLaunchableApp(app)
                }
            }
            else -> repeatDialoguePrompt("Please say yes, no, cancel, or repeat.")
        }
    }

    private fun handleUnknownDialogueResponse() {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingContactChoice,
            is VoiceDialogueState.AwaitingAppChoice,
            is VoiceDialogueState.AwaitingMessageContactChoice -> repeatDialoguePrompt("Please say first, second, third, fourth, fifth, cancel, or repeat.")
            is VoiceDialogueState.AwaitingMessageRecipient -> repeatDialoguePrompt("Please say the name or phone number of the person you want to message, cancel, or repeat.")
            is VoiceDialogueState.AwaitingMessageBody -> repeatDialoguePrompt("Please say the message you want to draft, cancel, or repeat.")
            else -> repeatDialoguePrompt("Please say yes, no, cancel, or repeat.")
        }
    }

    private fun repeatDialoguePrompt(prefix: String? = null) {
        val prompt = dialoguePrompt()
        val message = if (prefix.isNullOrBlank()) prompt else "$prefix $prompt"
        renderDialoguePrompt(message)
    }

    private fun dialoguePrompt(): String = when (val state = voiceDialogueState) {
        is VoiceDialogueState.AwaitingAlarmConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingCallConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingContactChoice -> state.prompt
        is VoiceDialogueState.AwaitingAppChoice -> state.prompt
        is VoiceDialogueState.AwaitingAppManagementConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingMessageConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingSmsConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingMessageContactChoice -> state.prompt
        is VoiceDialogueState.AwaitingAddContactConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingDirectContactCreationConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingReminderConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingUsageAccessConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingAccessibilityConfirmation -> state.prompt
        is VoiceDialogueState.AwaitingMessageRecipient -> state.prompt
        is VoiceDialogueState.AwaitingMessageBody -> state.prompt
        is VoiceDialogueState.AwaitingSmsBodyForRecipient -> state.prompt
        is VoiceDialogueState.AwaitingContactNameForCreation -> state.prompt
        is VoiceDialogueState.AwaitingContactPhoneForCreation -> state.prompt
        is VoiceDialogueState.AwaitingReminderTime -> state.prompt
        is VoiceDialogueState.AwaitingScreenTimeApp -> state.prompt
        is VoiceDialogueState.AwaitingAppName -> state.prompt
        is VoiceDialogueState.AwaitingTimerDuration -> state.prompt
        VoiceDialogueState.None -> "There is nothing to repeat."
    }

    private fun cancelCurrentDialogue() {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingAlarmConfirmation -> cancelPendingAlarm()
            is VoiceDialogueState.AwaitingCallConfirmation -> cancelPendingCall()
            is VoiceDialogueState.AwaitingAppManagementConfirmation -> cancelPendingAppManagement()
            is VoiceDialogueState.AwaitingMessageConfirmation -> cancelPendingMessage()
            is VoiceDialogueState.AwaitingSmsConfirmation -> cancelPendingSms()
            is VoiceDialogueState.AwaitingAddContactConfirmation -> cancelPendingAddContact()
            is VoiceDialogueState.AwaitingDirectContactCreationConfirmation -> cancelPendingDirectContactCreation()
            is VoiceDialogueState.AwaitingReminderConfirmation -> cancelPendingReminder()
            is VoiceDialogueState.AwaitingUsageAccessConfirmation -> cancelPendingUsageAccess()
            is VoiceDialogueState.AwaitingAccessibilityConfirmation -> cancelPendingAccessibility()
            is VoiceDialogueState.AwaitingContactChoice -> {
                pendingContactChoices = emptyList()
                auraScreen.hideContactChoices()
                clearVoiceDialogue()
                renderState(AssistantUiState.Success("Contact selection cancelled."))
            }
            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                auraScreen.hideContactChoices()
                clearPendingMessage()
                clearVoiceDialogue()
                renderState(AssistantUiState.Success("Message recipient selection cancelled."))
            }
            is VoiceDialogueState.AwaitingAppChoice -> {
                pendingAppChoices = emptyList()
                auraScreen.hideAppChoices()
                clearVoiceDialogue()
                renderState(AssistantUiState.Success("App selection cancelled."))
            }
            is VoiceDialogueState.AwaitingMessageRecipient,
            is VoiceDialogueState.AwaitingMessageBody,
            is VoiceDialogueState.AwaitingSmsBodyForRecipient,
            is VoiceDialogueState.AwaitingContactNameForCreation,
            is VoiceDialogueState.AwaitingContactPhoneForCreation,
            is VoiceDialogueState.AwaitingReminderTime,
            is VoiceDialogueState.AwaitingScreenTimeApp,
            is VoiceDialogueState.AwaitingAppName,
            is VoiceDialogueState.AwaitingTimerDuration -> {
                clearPendingMessage()
                clearVoiceDialogue()
                renderState(AssistantUiState.Success("Cancelled."))
            }
            VoiceDialogueState.None -> renderState(AssistantUiState.Idle)
        }
    }

    private fun clearVoiceDialogue() {
        shouldAutoListen = false
        voiceDialogueState = VoiceDialogueState.None
    }

    private fun choiceWord(count: Int): String = when (count) {
        1 -> "first"
        2 -> "second"
        3 -> "third"
        4 -> "fourth"
        else -> "fifth"
    }

    private fun toggleVoice() {
        val muted = !speechTool.isMuted()
        speechTool.setMuted(muted)
        auraScreen.updateVoiceButton(muted)
        auraScreen.showStatus(if (muted) "Voice responses muted." else "Voice responses enabled.")
        if (!muted) speechTool.speak("Voice responses enabled.")
    }

    private fun handleTypedCommand(input: String) {
        markUserInteraction()
        auraScreen.hideAppChoices()
        auraScreen.hideContactChoices()
        auraScreen.hideAppManagementConfirmation()
        auraScreen.hideUsageAccessConfirmation()
        auraScreen.hideMessageConfirmation()
        auraScreen.hideSmsConfirmation()
        auraScreen.hideAddContactConfirmation()
        auraScreen.hideDirectContactCreationConfirmation()
        auraScreen.hideAccessibilityConfirmation()
        auraScreen.hideReminderConfirmation()
        pendingAppChoices = emptyList()
        pendingContactChoices = emptyList()
        pendingMessageContactChoices = emptyList()
        pendingAlarmTime = null
        pendingReminderRequest = null
        pendingPhoneNumber = null
        pendingContactName = null
        pendingContactDisplayName = null
        pendingManagedApp = null
        pendingUsageLimitMinutes = null
        pendingUsageLimitApp = null
        pendingMessagePhoneNumber = null
        pendingMessageContactName = null
        pendingMessageText = null
        pendingNewContactName = null
        pendingNewContactPhoneNumber = null
        pendingDirectContactName = null
        pendingDirectContactPhoneNumber = null
        pendingDirectSmsContactLookup = false
        pendingSmsSendInProgress = false
        directContactCreationInProgress = false
        clearVoiceDialogue()

        val parsedIntent = commandRouter.parseIntent(input)
        Log.d(
            "AuraIntent",
            "PARSED intentType=${parsedIntent.intentType} confidence=${parsedIntent.confidence} risk=${parsedIntent.riskLevel} confirmation=${parsedIntent.requiresConfirmation} clarification=${parsedIntent.clarificationReason != null} error=${parsedIntent.errorReason != null}"
        )

        val contractError = AuraToolContracts.validateIntent(parsedIntent.intentType, parsedIntent.parameters)
        if (contractError != null) {
            Log.e("AuraIntent", "TOOL_ARGUMENT_REJECTED intentType=${parsedIntent.intentType} reason=$contractError")
            renderState(AssistantUiState.Error("I could not validate that command. Please rephrase it."))
            checkUsageLimits()
            return
        }

        if (parsedIntent.confidence < 0.4f) {
            handleUnsupportedCommand(input)
            checkUsageLimits()
            return
        }
        if (parsedIntent.confidence < 0.75f && parsedIntent.clarificationReason == null) {
            renderState(AssistantUiState.Error("I am not sure what you want me to do. Please clarify or rephrase."))
            checkUsageLimits()
            return
        }

        try {
            when (val command = parsedIntent.command ?: AuraCommand.Unsupported) {
                is AuraCommand.ReadScreen -> {
                    auraScreen.clearCommandInput()
                    handleReadScreenCommand(command.mode)
                }
                is AuraCommand.StopReading -> {
                    auraScreen.clearCommandInput()
                    handleStopReadingCommand()
                }
                AuraCommand.ContinueReading -> {
                    auraScreen.clearCommandInput()
                    handleContinueReadingCommand()
                }
                AuraCommand.OpenPowerMenu -> {
                    auraScreen.clearCommandInput()
                    handleOpenPowerMenuCommand()
                }
                is AuraCommand.TurnFlashlightOn -> {
                    auraScreen.clearCommandInput()
                    requestFlashlightChange(true)
                }
                is AuraCommand.TurnFlashlightOff -> {
                    auraScreen.clearCommandInput()
                    requestFlashlightChange(false)
                }
                is AuraCommand.OpenApp -> {
                    auraScreen.clearCommandInput()
                    runOpenAppCommand(command.appAlias)
                }
                is AuraCommand.OpenUrl -> {
                    auraScreen.clearCommandInput()
                    openUrlCommand(command.url)
                }
                is AuraCommand.OpenSettings -> {
                    auraScreen.clearCommandInput()
                    openSettingsCommand(command.screen)
                }
                is AuraCommand.ToggleRadio -> {
                    auraScreen.clearCommandInput()
                    openRadioSettings(command.target, command.action)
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
                    requestCallConfirmation(command.phoneNumber, null)
                }
                is AuraCommand.CallContact -> {
                    auraScreen.clearCommandInput()
                    requestContactLookup(command.contactName)
                }
                is AuraCommand.SendMessageToNumber -> {
                    auraScreen.clearCommandInput()
                    requestSmsConfirmation(command.phoneNumber, null, command.message)
                }
                is AuraCommand.SendMessageToContact -> {
                    auraScreen.clearCommandInput()
                    requestSmsContactLookup(command.contactName, command.message)
                }
                is AuraCommand.AddContact -> {
                    auraScreen.clearCommandInput()
                    requestAddContactConfirmation(command.displayName, command.phoneNumber)
                }
                is AuraCommand.CreateContactDirect -> {
                    auraScreen.clearCommandInput()
                    requestDirectContactCreationConfirmation(command.displayName, command.phoneNumber)
                }
                is AuraCommand.CreateReminder -> {
                    auraScreen.clearCommandInput()
                    requestReminderConfirmation(command.request)
                }
                is AuraCommand.AskReminderTime -> {
                    auraScreen.clearCommandInput()
                    askForReminderTime(command.title)
                }
                AuraCommand.AskMessageRecipient -> {
                    auraScreen.clearCommandInput()
                    startGuidedMessage()
                }
                is AuraCommand.AskMessageBody -> {
                    auraScreen.clearCommandInput()
                    askForSmsBody(command.recipient)
                }
                AuraCommand.AskContactName -> {
                    auraScreen.clearCommandInput()
                    askForContactName()
                }
                is AuraCommand.AskContactPhone -> {
                    auraScreen.clearCommandInput()
                    askForContactPhone(command.displayName)
                }
                AuraCommand.AskScreenTimeApp -> {
                    auraScreen.clearCommandInput()
                    askForScreenTimeApp()
                }
                AuraCommand.AskAppName -> {
                    auraScreen.clearCommandInput()
                    askForAppName()
                }
                AuraCommand.AskTimerDuration -> {
                    auraScreen.clearCommandInput()
                    askForTimerDuration()
                }
                is AuraCommand.StartTimer -> {
                    auraScreen.clearCommandInput()
                    startTimer(command.durationMinutes)
                }
                AuraCommand.StartStopwatch -> {
                    auraScreen.clearCommandInput()
                    startStopwatch()
                }
                AuraCommand.StopStopwatch -> {
                    auraScreen.clearCommandInput()
                    stopStopwatch()
                }
                AuraCommand.ResetStopwatch -> {
                    auraScreen.clearCommandInput()
                    resetStopwatch()
                }
                AuraCommand.StopwatchElapsed -> {
                    auraScreen.clearCommandInput()
                    reportStopwatchElapsed()
                }
                is AuraCommand.AddNote -> {
                    auraScreen.clearCommandInput()
                    addNote(command.text)
                }
                AuraCommand.ShowNotes -> {
                    auraScreen.clearCommandInput()
                    showNotes()
                }
                AuraCommand.ClearNotes -> {
                    auraScreen.clearCommandInput()
                    requestClearNotesConfirmation()
                }
                is AuraCommand.RememberMemory -> {
                    auraScreen.clearCommandInput()
                    requestMemoryCreateConfirmation(command.content)
                }
                is AuraCommand.SearchMemories -> {
                    auraScreen.clearCommandInput()
                    searchMemories(command.query)
                }
                AuraCommand.ListMemories -> {
                    auraScreen.clearCommandInput()
                    listMemories()
                }
                is AuraCommand.ForgetMemory -> {
                    auraScreen.clearCommandInput()
                    requestForgetMemory(command.query)
                }
                is AuraCommand.CreateAutomation -> {
                    auraScreen.clearCommandInput()
                    requestAutomationCreation(command)
                }
                AuraCommand.ListAutomations -> {
                    auraScreen.clearCommandInput()
                    listAutomations()
                }
                is AuraCommand.SetAutomationEnabled -> {
                    auraScreen.clearCommandInput()
                    setAutomationEnabled(command.name, command.enabled)
                }
                is AuraCommand.DeleteAutomation -> {
                    auraScreen.clearCommandInput()
                    requestAutomationDeletion(command.name)
                }
                is AuraCommand.TriggerAutomation -> {
                    auraScreen.clearCommandInput()
                    triggerAutomation(command.triggerPhrase)
                }
                AuraCommand.CurrentTime -> {
                    auraScreen.clearCommandInput()
                    reportCurrentTime()
                }
                AuraCommand.CurrentDate -> {
                    auraScreen.clearCommandInput()
                    reportCurrentDate()
                }
                AuraCommand.PhoneHealthReport -> {
                    auraScreen.clearCommandInput()
                    reportPhoneHealth()
                }
                is AuraCommand.Clarify -> {
                    auraScreen.clearCommandInput()
                    renderDialoguePrompt(command.message)
                }
                is AuraCommand.ScreenTimeQuery -> {
                    auraScreen.clearCommandInput()
                    handleScreenTimeQuery(command)
                }
                is AuraCommand.TopAppsQuery -> {
                    auraScreen.clearCommandInput()
                    handleTopAppsQuery(command)
                }
                is AuraCommand.ScreenTimeSummaryQuery -> {
                    auraScreen.clearCommandInput()
                    handleScreenTimeSummaryQuery(command)
                }
                is AuraCommand.ScreenTimeReport -> {
                    auraScreen.clearCommandInput()
                    handleScreenTimeReport(command.isWeekly)
                }
                is AuraCommand.AppLaunchCountQuery -> {
                    auraScreen.clearCommandInput()
                    handleAppLaunchCountQuery(command)
                }
                AuraCommand.SocialMediaComparisonQuery -> {
                    auraScreen.clearCommandInput()
                    handleSocialMediaComparisonQuery()
                }
                is AuraCommand.SetUsageLimit -> {
                    auraScreen.clearCommandInput()
                    handleSetUsageLimitCommand(command)
                }
                AuraCommand.EnableFocusMode -> {
                    auraScreen.clearCommandInput()
                    handleEnableFocusMode()
                }
                AuraCommand.DisableFocusMode -> {
                    auraScreen.clearCommandInput()
                    handleDisableFocusMode()
                }
                is AuraCommand.SetFocusModeWindow -> {
                    auraScreen.clearCommandInput()
                    handleSetFocusModeWindow(command.startMinutes, command.endMinutes)
                }
                AuraCommand.Empty -> renderState(AssistantUiState.Error("Type or say a command first."))
                is AuraCommand.Unsupported -> handleUnsupportedCommand(input)
            }
        } catch (e: Exception) {
            Log.e("AuraDialogues", "Error processing command: $input", e)
            renderState(AssistantUiState.Error("An error occurred while executing the command."))
        }
        checkUsageLimits()
    }

    private fun handleUnsupportedCommand(input: String) {
        val command = input.lowercase(Locale.US).trim()
        if (command in setOf("send a message", "send message", "compose a message", "compose message", "write a message", "write message", "text someone", "message someone")) {
            startGuidedMessage()
            return
        }
        if (command.startsWith("open ")) {
            val app = command.removePrefix("open ").trim()
            if (app.isNotBlank()) {
                findAndOpenLaunchableApp(app)
                return
            }
        }
        if (command.startsWith("add contact") || command.startsWith("create contact") || command.startsWith("new contact")) {
            renderState(AssistantUiState.Error("To create a contact, provide a name and phone number, for example: add contact Alice number +234 812 345 6789."))
            return
        }
        renderState(AssistantUiState.Error("I do not support that command yet. Try “send a message”, “add contact John 08012345678”, “open WhatsApp”, “call John”, or “set alarm for 7 AM.”"))
    }

    private fun openUrlCommand(url: String) {
        renderState(AssistantUiState.Processing("Opening ${Uri.parse(url).host ?: "the website"}..."))
        when (val result = systemIntentTool.openUrl(url)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun openSettingsCommand(screen: String) {
        renderState(AssistantUiState.Processing("Opening settings..."))
        when (val result = systemIntentTool.openSettings(screen)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun openRadioSettings(target: String, action: String) {
        val settingsScreen = when (target) {
            "bluetooth" -> "bluetooth"
            "wifi" -> "wifi"
            "mobile data" -> "mobile_data"
            else -> "airplane"
        }
        val instruction = when (target) {
            "bluetooth" -> "Opening Bluetooth settings. Turn Bluetooth $action here."
            "wifi" -> "Opening Wi-Fi settings. Turn Wi-Fi $action here."
            "mobile data" -> "Opening network settings. Turn mobile data $action here."
            else -> "Opening Airplane mode settings. Turn Airplane mode $action here."
        }
        renderState(AssistantUiState.Processing(instruction))
        when (val result = systemIntentTool.openSettings(settingsScreen)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(instruction))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun handleOpenPowerMenuCommand() {
        renderState(AssistantUiState.Processing("Opening power menu..."))
        when (val result = systemIntentTool.openPowerMenu()) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun startGuidedMessage() {
        clearPendingMessage()
        val prompt = "Who should I message?"
        voiceDialogueState = VoiceDialogueState.AwaitingMessageRecipient(prompt)
        renderDialoguePrompt(prompt)
    }

    private fun requestFlashlightChange(enabled: Boolean) {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) runFlashlightCommand(enabled) else {
            pendingTorchState = enabled
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun runFlashlightCommand(enabled: Boolean) {
        renderState(AssistantUiState.Processing(if (enabled) "Turning on flashlight..." else "Turning off flashlight..."))
        when (val result = if (enabled) flashlightTool.turnOn() else flashlightTool.turnOff()) {
            is ToolResult.Success -> auraScreen.showStatus(result.message)
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun closeAura() {
        renderState(AssistantUiState.Success("Closing Aura."))
        auraScreen.rootView.postDelayed({ finishAndRemoveTask() }, 450)
    }

    private fun requestAppManagement(query: String) {
        val matches = appLaunchTool.findLaunchableApps(query)
        if (matches.isEmpty()) {
            renderState(AssistantUiState.Error("I couldn't find an app called $query."))
            return
        }
        val exact = matches.firstOrNull { normalizeAppName(it.label) == normalizeAppName(query) }
        if (exact != null) requestAppManagementConfirmation(exact)
        else if (matches.size == 1) requestAppManagementConfirmation(matches.first())
        else showAppChoices(matches, "manage")
    }

    private fun requestAppManagementConfirmation(app: LaunchableApp) {
        pendingManagedApp = app
        val prompt = "Open Android settings for ${app.label}? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingAppManagementConfirmation(prompt)
        auraScreen.showAppManagementConfirmation("Open Android settings for ${app.label}?")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingAppManagement() {
        val app = pendingManagedApp ?: run {
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no app management request to confirm."))
            return
        }
        auraScreen.hideAppManagementConfirmation()
        pendingManagedApp = null
        clearVoiceDialogue()
        when (val result = appManagementTool.openAppInfo(app)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun cancelPendingAppManagement() {
        pendingManagedApp = null
        auraScreen.hideAppManagementConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun requestContactLookup(contactName: String) {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) findContactToCall(contactName) else {
            pendingContactName = contactName
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun findContactToCall(contactName: String) {
        renderState(AssistantUiState.Processing("Looking for $contactName in your contacts..."))
        val matches = contactLookupTool.findPhoneContacts(contactName)
        when (candidateResolution(matches.size)) {
            CandidateResolution.NO_MATCH -> renderState(AssistantUiState.Error("I could not find a phone contact named $contactName."))
            CandidateResolution.UNIQUE_MATCH -> selectContactForCall(matches.single())
            CandidateResolution.AMBIGUOUS -> {
                pendingContactChoices = matches
                val prompt = buildContactChoicePrompt(matches, "call")
                voiceDialogueState = VoiceDialogueState.AwaitingContactChoice(prompt, matches.size)
                auraScreen.showContactChoices(matches)
                renderDialoguePrompt(prompt)
            }
        }
    }

    private fun selectContactForCall(match: ContactMatch) {
        requestCallConfirmation(match.phoneNumber, match.displayName)
    }

    private fun requestCallConfirmation(phoneNumber: String, contactName: String?) {
        pendingPhoneNumber = phoneNumber
        pendingContactDisplayName = contactName
        val target = if (contactName == null) phoneNumber else "$contactName at $phoneNumber"
        val prompt = "Call $target now? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingCallConfirmation(prompt)
        auraScreen.showCallConfirmation("Call $target now?")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingCall() {
        val number = pendingPhoneNumber ?: run {
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending call to confirm."))
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (granted) placeConfirmedCall() else phonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
    }

    private fun placeConfirmedCall() {
        val number = pendingPhoneNumber ?: run {
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending call to place."))
            return
        }
        auraScreen.hideCallConfirmation()
        pendingPhoneNumber = null
        pendingContactDisplayName = null
        clearVoiceDialogue()
        when (val result = callTool.placeCall(number)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun cancelPendingCall() {
        pendingPhoneNumber = null
        pendingContactDisplayName = null
        auraScreen.hideCallConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun requestMessageContactLookup(contactName: String, message: String) {
        pendingDirectSmsContactLookup = false
        pendingMessageContactName = contactName
        pendingMessageText = message
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) findContactForMessage(contactName) else messageContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    private fun requestSmsContactLookup(contactName: String, message: String) {
        pendingDirectSmsContactLookup = true
        pendingMessageContactName = contactName
        pendingMessageText = message
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) findContactForSms(contactName) else messageContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    private fun findContactForSms(contactName: String) {
        val message = pendingMessageText ?: run {
            clearPendingMessage()
            renderState(AssistantUiState.Error("There is no message text to send."))
            return
        }
        renderState(AssistantUiState.Processing("Looking for $contactName in your contacts..."))
        val matches = contactLookupTool.findPhoneContacts(contactName)
        when (candidateResolution(matches.size)) {
            CandidateResolution.NO_MATCH -> {
                clearPendingMessage()
                renderState(AssistantUiState.Error("I could not find a phone contact named $contactName. Opening the SMS draft flow instead."))
                startGuidedMessage()
            }
            CandidateResolution.UNIQUE_MATCH -> selectContactForSms(matches.single(), message)
            CandidateResolution.AMBIGUOUS -> {
                pendingMessageContactChoices = matches
                val prompt = buildContactChoicePrompt(matches, "message")
                voiceDialogueState = VoiceDialogueState.AwaitingMessageContactChoice(prompt, matches.size)
                auraScreen.showContactChoices(matches)
                renderDialoguePrompt(prompt)
            }
        }
    }

    private fun findContactForMessage(contactName: String) {
        val message = pendingMessageText ?: run {
            clearPendingMessage()
            renderState(AssistantUiState.Error("There is no message text to send."))
            return
        }
        renderState(AssistantUiState.Processing("Looking for $contactName in your contacts..."))
        val matches = contactLookupTool.findPhoneContacts(contactName)
        when (candidateResolution(matches.size)) {
            CandidateResolution.NO_MATCH -> {
                clearPendingMessage()
                renderState(AssistantUiState.Error("I could not find a phone contact named $contactName."))
            }
            CandidateResolution.UNIQUE_MATCH -> selectContactForMessage(matches.single())
            CandidateResolution.AMBIGUOUS -> {
                pendingMessageContactChoices = matches
                val prompt = buildContactChoicePrompt(matches, "message")
                voiceDialogueState = VoiceDialogueState.AwaitingMessageContactChoice(prompt, matches.size)
                auraScreen.showContactChoices(matches)
                renderDialoguePrompt(prompt)
            }
        }
    }

    private fun findContactForGuidedMessage(contactName: String) {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            messageContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            return
        }
        renderState(AssistantUiState.Processing("Looking for $contactName in your contacts..."))
        val matches = contactLookupTool.findPhoneContacts(contactName)
        when (candidateResolution(matches.size)) {
            CandidateResolution.NO_MATCH -> {
                val prompt = "I could not find a phone contact named $contactName. Who should I message?"
                voiceDialogueState = VoiceDialogueState.AwaitingMessageRecipient(prompt)
                renderDialoguePrompt(prompt)
            }
            CandidateResolution.UNIQUE_MATCH -> {
                val match = matches.single()
                pendingMessagePhoneNumber = match.phoneNumber
                pendingMessageContactName = match.displayName
                askForMessageBody(match.displayName)
            }
            CandidateResolution.AMBIGUOUS -> {
                pendingMessageContactChoices = matches
                val prompt = buildContactChoicePrompt(matches, "message")
                voiceDialogueState = VoiceDialogueState.AwaitingMessageContactChoice(prompt, matches.size)
                auraScreen.showContactChoices(matches)
                renderDialoguePrompt(prompt)
            }
        }
    }

    private fun selectContactForMessage(match: ContactMatch) {
        pendingMessagePhoneNumber = match.phoneNumber
        pendingMessageContactName = match.displayName
        askForMessageBody(match.displayName)
    }

    private fun selectContactForSms(match: ContactMatch, message: String = pendingMessageText.orEmpty()) {
        pendingMessagePhoneNumber = match.phoneNumber
        pendingMessageContactName = match.displayName
        requestSmsConfirmation(match.phoneNumber, match.displayName, message)
    }

    private fun askForMessageBody(recipientDescription: String) {
        val prompt = "What should I say to $recipientDescription?"
        voiceDialogueState = VoiceDialogueState.AwaitingMessageBody(prompt, recipientDescription)
        renderDialoguePrompt(prompt)
    }

    private fun requestMessageConfirmation(phoneNumber: String, contactName: String?, message: String) {
        pendingMessagePhoneNumber = phoneNumber
        pendingMessageContactName = contactName
        pendingMessageText = message
        val target = if (contactName == null) phoneNumber else "$contactName at $phoneNumber"
        val prompt = "Open an SMS draft for $target with this message: $message. Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingMessageConfirmation(prompt)
        auraScreen.showMessageConfirmation("Open SMS draft for $target?\n\nMessage:\n$message")
        renderDialoguePrompt(prompt)
    }

    private fun requestSmsConfirmation(phoneNumber: String, contactName: String?, message: String) {
        pendingMessagePhoneNumber = phoneNumber
        pendingMessageContactName = contactName
        pendingMessageText = message
        val target = if (contactName == null) phoneNumber else "$contactName ($phoneNumber)"
        val prompt = "Send this message to $target? $message Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingSmsConfirmation(prompt)
        auraScreen.showSmsConfirmation("Send this message to $target?\n\n$message\n\nSay yes or no.")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingSms() {
        if (pendingSmsSendInProgress) return
        val number = pendingMessagePhoneNumber
        val message = pendingMessageText
        if (number.isNullOrBlank() || message.isNullOrBlank()) {
            clearPendingMessage()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending SMS to send."))
            return
        }

        pendingSmsSendInProgress = true
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (granted) sendConfirmedSms() else smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
    }

    private fun sendConfirmedSms() {
        val number = pendingMessagePhoneNumber
        val message = pendingMessageText
        if (number.isNullOrBlank() || message.isNullOrBlank()) {
            pendingSmsSendInProgress = false
            clearVoiceDialogue()
            auraScreen.hideSmsConfirmation()
            renderState(AssistantUiState.Error("There is no pending SMS to send."))
            return
        }

        auraScreen.hideSmsConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()
        when (val result = smsTool.sendSms(number, message)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> {
                Log.e("AuraSMS", "SMS send failure: ${result.message}")
                renderState(AssistantUiState.Error(result.message))
            }
        }
        pendingSmsSendInProgress = false
    }

    private fun cancelPendingSms() {
        pendingSmsSendInProgress = false
        auraScreen.hideSmsConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun confirmPendingMessage() {
        val number = pendingMessagePhoneNumber
        val message = pendingMessageText
        if (number.isNullOrBlank() || message.isNullOrBlank()) {
            clearPendingMessage()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending message to confirm."))
            return
        }
        auraScreen.hideMessageConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()
        when (val result = smsTool.openSmsComposer(number, message)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun cancelPendingMessage() {
        auraScreen.hideMessageConfirmation()
        clearPendingMessage()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun clearPendingMessage() {
        pendingDirectSmsContactLookup = false
        pendingMessagePhoneNumber = null
        pendingMessageContactName = null
        pendingMessageText = null
        pendingMessageContactChoices = emptyList()
    }

    private fun requestAddContactConfirmation(name: String, number: String) {
        pendingNewContactName = name
        pendingNewContactPhoneNumber = number
        val prompt = "Open the Contacts editor to add $name with $number? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingAddContactConfirmation(prompt)
        auraScreen.showAddContactConfirmation("Open the Contacts editor to add $name with $number?")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingAddContact() {
        val name = pendingNewContactName
        val number = pendingNewContactPhoneNumber
        if (name.isNullOrBlank() || number.isNullOrBlank()) {
            clearPendingAddContact()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending contact to add."))
            return
        }
        auraScreen.hideAddContactConfirmation()
        clearPendingAddContact()
        clearVoiceDialogue()
        when (val result = contactEditorTool.openAddContactEditor(name, number)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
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

    private fun requestDirectContactCreationConfirmation(name: String, number: String) {
        pendingDirectContactName = name
        pendingDirectContactPhoneNumber = number
        val prompt = "Create this contact? Name: $name. Number: $number. Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingDirectContactCreationConfirmation(prompt)
        auraScreen.showDirectContactCreationConfirmation("Create this contact?\n\nName: $name\nNumber: $number\n\nSay yes or no.")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingDirectContactCreation() {
        if (directContactCreationInProgress) return
        val name = pendingDirectContactName
        val number = pendingDirectContactPhoneNumber
        if (name.isNullOrBlank() || number.isNullOrBlank()) {
            clearPendingDirectContact()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending contact to create."))
            return
        }

        directContactCreationInProgress = true
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (granted) createConfirmedDirectContact() else writeContactsPermissionLauncher.launch(Manifest.permission.WRITE_CONTACTS)
    }

    private fun createConfirmedDirectContact() {
        val name = pendingDirectContactName
        val number = pendingDirectContactPhoneNumber
        if (name.isNullOrBlank() || number.isNullOrBlank()) {
            directContactCreationInProgress = false
            clearVoiceDialogue()
            auraScreen.hideDirectContactCreationConfirmation()
            renderState(AssistantUiState.Error("There is no pending contact to create."))
            return
        }

        auraScreen.hideDirectContactCreationConfirmation()
        clearPendingDirectContact()
        clearVoiceDialogue()
        Thread {
            try {
                when (val result = directContactTool.insertContact(name, number)) {
                    is ToolResult.Success -> runOnUiThread { renderState(AssistantUiState.Success(result.message)) }
                    is ToolResult.Failure -> {
                        Log.e("AuraContacts", "Contact creation failure: ${result.message}")
                        runOnUiThread { renderState(AssistantUiState.Error(result.message)) }
                    }
                }
            } catch (e: Exception) {
                Log.e("AuraContacts", "Error during contact creation", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not create contact.")) }
            } finally {
                directContactCreationInProgress = false
            }
        }.start()
    }

        private fun cancelPendingDirectContactCreation() {
        directContactCreationInProgress = false
        auraScreen.hideDirectContactCreationConfirmation()
        clearPendingDirectContact()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun handleScreenTimeQuery(query: AuraCommand.ScreenTimeQuery) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        val appName = query.appName
        if (appName != null) {
            val apps = appLaunchTool.findLaunchableApps(appName)
            if (apps.isEmpty()) {
                renderState(AssistantUiState.Error("I could not find an app named $appName."))
            } else {
                Thread {
                    try {
                        if (apps.size == 1) {
                            val time = screenTimeTool.getScreenTimeForApp(apps.first().packageName, query.isWeekly)
                            runOnUiThread {
                                renderState(AssistantUiState.Success("You used ${apps.first().label} for $time ${if (query.isWeekly) "this week" else "today"}."))
                            }
                        } else {
                            val chosen = apps.first()
                            val time = screenTimeTool.getScreenTimeForApp(chosen.packageName, query.isWeekly)
                            runOnUiThread {
                                renderState(AssistantUiState.Success("You used ${chosen.label} (most likely match) for $time ${if (query.isWeekly) "this week" else "today"}."))
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("AuraUsage", "Error querying screen time", e)
                        runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve screen time data.")) }
                    }
                }.start()
            }
        } else {
            handleScreenTimeSummaryQuery(AuraCommand.ScreenTimeSummaryQuery(query.isWeekly))
        }
    }

    private fun handleTopAppsQuery(query: AuraCommand.TopAppsQuery) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        Thread {
            try {
                val topApps = screenTimeTool.getTopApps(5, query.isWeekly)
                if (topApps.isEmpty()) {
                    runOnUiThread {
                        renderState(AssistantUiState.Success("No usage data available for ${if (query.isWeekly) "this week" else "today"}."))
                    }
                } else {
                    val window = if (query.isWeekly) "this week" else "today"
                    val response = StringBuilder("Your top apps $window are:\n")
                    topApps.forEach { app ->
                        val label = screenTimeTool.getApplicationLabel(app.packageName)
                        response.append("• $label – ${screenTimeTool.formatDuration(app.totalTimeInForeground)}\n")
                    }
                    runOnUiThread {
                        renderState(AssistantUiState.Success(response.toString().trim()))
                    }
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error querying top apps", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve top apps data.")) }
            }
        }.start()
    }

    private fun handleScreenTimeSummaryQuery(query: AuraCommand.ScreenTimeSummaryQuery) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        Thread {
            try {
                val summaries = screenTimeTool.getUsageSummary(query.isWeekly)
                val totalTime = summaries.sumOf { it.totalTimeInForeground }
                if (totalTime <= 0L) {
                    runOnUiThread {
                        renderState(AssistantUiState.Success("No screen-time data is available for ${if (query.isWeekly) "this week" else "today"} yet."))
                    }
                } else {
                    val window = if (query.isWeekly) "this week" else "today"
                    val response = StringBuilder("You used your phone for ${screenTimeTool.formatDuration(totalTime)} $window.\n")
                    response.append("Your top apps $window are:\n")
                    summaries
                        .sortedByDescending { it.totalTimeInForeground }
                        .take(5)
                        .forEach { app ->
                            response.append("• ${screenTimeTool.getApplicationLabel(app.packageName)} – ${screenTimeTool.formatDuration(app.totalTimeInForeground)}\n")
                        }
                    runOnUiThread {
                        renderState(AssistantUiState.Success(response.toString().trim()))
                    }
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error querying screen time summary", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve screen time summary.")) }
            }
        }.start()
    }

    private fun handleScreenTimeReport(isWeekly: Boolean) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        Thread {
            try {
                val summaries = screenTimeTool.getUsageSummary(isWeekly)
                    .filter { it.totalTimeInForeground > 0L }
                    .sortedByDescending { it.totalTimeInForeground }
                val totalTime = summaries.sumOf { it.totalTimeInForeground }
                val window = if (isWeekly) "This week, from Monday to now," else "Today"

                if (totalTime <= 0L) {
                    runOnUiThread {
                        renderState(AssistantUiState.Success("No screen-time data is available for ${if (isWeekly) "this week" else "today"} yet."))
                    }
                    return@Thread
                }

                val topApps = summaries.take(5).joinToString(", ") { app ->
                    val launches = if (app.launchCount > 0) {
                        ", opened ${app.launchCount} ${if (app.launchCount == 1) "time" else "times"}"
                    } else {
                        ""
                    }
                    "${screenTimeTool.getApplicationLabel(app.packageName)} - ${screenTimeTool.formatDuration(app.totalTimeInForeground)}$launches"
                }
                val message = "$window you used your phone for ${screenTimeTool.formatDuration(totalTime)}. Your top apps are: $topApps."
                runOnUiThread {
                    renderState(AssistantUiState.Success(message))
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error building screen-time report", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve the screen-time report.")) }
            }
        }.start()
    }

    private fun handleAppLaunchCountQuery(query: AuraCommand.AppLaunchCountQuery) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        val matches = appLaunchTool.findLaunchableApps(query.appName)
        if (matches.isEmpty()) {
            renderState(AssistantUiState.Error("I could not find an installed app named ${query.appName}."))
            return
        }

        val chosen = matches.first()
        Thread {
            try {
                val summary = screenTimeTool.getUsageSummary(query.isWeekly)
                    .firstOrNull { it.packageName == chosen.packageName }
                val count = summary?.launchCount ?: 0
                val window = if (query.isWeekly) "this week" else "today"
                val qualifier = if (matches.size > 1) " (most likely match)" else ""
                runOnUiThread {
                    renderState(AssistantUiState.Success("You opened ${chosen.label}$qualifier $count ${if (count == 1) "time" else "times"} $window."))
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error querying app launch count", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve app launch count.")) }
            }
        }.start()
    }

    private fun handleSocialMediaComparisonQuery() {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        Thread {
            try {
                val socialPackages = setOf(
                    "com.instagram.android",
                    "com.facebook.katana",
                    "com.zhiliaoapp.musically",
                    "com.twitter.android",
                    "com.x.android"
                )
                val today = screenTimeTool.getUsageSummary(false)
                    .filter { it.packageName in socialPackages }
                    .sumOf { it.totalTimeInForeground }
                val week = screenTimeTool.getUsageSummary(true)
                    .filter { it.packageName in socialPackages }
                    .sumOf { it.totalTimeInForeground }
                runOnUiThread {
                    renderState(AssistantUiState.Success("Today you used social media apps for ${screenTimeTool.formatDuration(today)}. This week so far, ${screenTimeTool.formatDuration(week)}."))
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error querying social media comparison", e)
                runOnUiThread { renderState(AssistantUiState.Error("Could not retrieve social media data.")) }
            }
        }.start()
    }

    private fun requestUsageAccessConfirmation() {
        val prompt = "Aura needs “Usage access” to report screen time. Open settings? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingUsageAccessConfirmation(prompt)
        auraScreen.showUsageAccessConfirmation("Aura needs “Usage access” to report screen time. Open settings?")
        renderDialoguePrompt(prompt)
    }

    private fun openUsageAccessSettings() {
        auraScreen.hideUsageAccessConfirmation()
        clearVoiceDialogue()
        try {
            startActivity(screenTimeTool.getUsageAccessIntent())
        } catch (e: Exception) {
            renderState(AssistantUiState.Error("Could not open usage access settings."))
        }
    }

    private fun cancelPendingUsageAccess() {
        auraScreen.hideUsageAccessConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun clearPendingDirectContact() {
        pendingDirectContactName = null
        pendingDirectContactPhoneNumber = null
    }

    private fun handleSelectedContact(match: ContactMatch) {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingMessageContactChoice -> {
                auraScreen.hideContactChoices()
                pendingMessageContactChoices = emptyList()
                clearVoiceDialogue()
                if (pendingDirectSmsContactLookup) {
                    pendingDirectSmsContactLookup = false
                    selectContactForSms(match)
                } else {
                    selectContactForMessage(match)
                }
            }
            else -> {
                auraScreen.hideContactChoices()
                pendingContactChoices = emptyList()
                clearVoiceDialogue()
                selectContactForCall(match)
            }
        }
    }

    private fun runOpenAppCommand(alias: String) {
        val supported = SupportedApps.findByAlias(alias)
        if (supported == null) {
            findAndOpenLaunchableApp(alias)
            return
        }
        renderState(AssistantUiState.Processing("Opening ${supported.displayName}..."))
        when (val result = appLaunchTool.open(supported)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun findAndOpenLaunchableApp(query: String) {
        val matches = appLaunchTool.findLaunchableApps(query)
        if (matches.isEmpty()) {
            renderState(AssistantUiState.Error("I could not find a launchable app named $query."))
            return
        }
        val exact = matches.firstOrNull { normalizeAppName(it.label) == normalizeAppName(query) }
        if (exact != null) openSelectedLaunchableApp(exact)
        else showAppChoices(matches, "open")
    }

    private fun showAppChoices(matches: List<LaunchableApp>, action: String) {
        pendingAppChoices = matches
        val prompt = buildAppChoicePrompt(matches, action)
        voiceDialogueState = VoiceDialogueState.AwaitingAppChoice(prompt, matches.size)
        auraScreen.showAppChoices(matches)
        renderDialoguePrompt(prompt)
    }

    private fun handleSelectedApp(app: LaunchableApp) {
        auraScreen.hideAppChoices()
        pendingAppChoices = emptyList()
        clearVoiceDialogue()
        val usageLimitMinutes = pendingUsageLimitMinutes
        pendingUsageLimitMinutes = null
        if (usageLimitMinutes != null) {
            requestUsageLimitConfirmation(app, usageLimitMinutes)
        } else {
            openSelectedLaunchableApp(app)
        }
    }

    private fun openSelectedLaunchableApp(app: LaunchableApp) {
        renderState(AssistantUiState.Processing("Opening ${app.label}..."))
        when (val result = appLaunchTool.openLaunchableApp(app)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun buildAppChoicePrompt(matches: List<LaunchableApp>, action: String): String {
        val choices = matches.mapIndexed { index, app -> "${choiceWord(index + 1)}, ${app.label}" }.joinToString(". ")
        return "I found ${matches.size} apps to $action. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
    }

    private fun buildContactChoicePrompt(matches: List<ContactMatch>, action: String): String {
        val choices = matches.mapIndexed { index, match -> "${choiceWord(index + 1)}, ${match.displayName}" }.joinToString(". ")
        return "I found ${matches.size} contacts to $action. $choices. Say first through ${choiceWord(matches.size)}, cancel, or repeat."
    }

    private fun requestAlarmConfirmation(time: AlarmTime) {
        pendingAlarmTime = time
        val prompt = "Set an alarm for ${formatAlarmTime(time)}? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingAlarmConfirmation(prompt)
        auraScreen.showAlarmConfirmation("Set an alarm for ${formatAlarmTime(time)}?")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingAlarm() {
        val time = pendingAlarmTime ?: run {
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending alarm to confirm."))
            return
        }
        auraScreen.hideAlarmConfirmation()
        pendingAlarmTime = null
        clearVoiceDialogue()
        when (val result = alarmTool.setAlarm(time.hour, time.minute)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun cancelPendingAlarm() {
        pendingAlarmTime = null
        auraScreen.hideAlarmConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun requestReminderConfirmation(request: ReminderRequest) {
        pendingReminderRequest = request
        val formattedDateTime = formatReminderDateTime(request.scheduledAt)
        val prompt = "Create a reminder to ${request.title} on $formattedDateTime? Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingReminderConfirmation(prompt)
        auraScreen.showReminderConfirmation("Create a reminder to ${request.title} on $formattedDateTime?")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingReminder() {
        val request = pendingReminderRequest ?: run {
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("There is no pending reminder to confirm."))
            return
        }
        auraScreen.hideReminderConfirmation()
        pendingReminderRequest = null
        clearVoiceDialogue()
        
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            createConfirmedReminder(request)
        } else {
            pendingReminderRequest = request
            calendarPermissionLauncher.launch(Manifest.permission.WRITE_CALENDAR)
        }
    }

    private fun cancelPendingReminder() {
        pendingReminderRequest = null
        auraScreen.hideReminderConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun createConfirmedReminder(request: ReminderRequest) {
        when (val result = reminderTool.createReminder(request)) {
            is ToolResult.Success -> {
                val formattedDateTime = formatReminderDateTime(request.scheduledAt)
                renderState(AssistantUiState.Success("Reminder created for ${request.title} on $formattedDateTime."))
            }
            is ToolResult.Failure -> {
                Log.e("AuraReminders", "reminder creation failed: ${result.message}")
                renderState(AssistantUiState.Error(result.message))
            }
        }
    }

    private fun formatReminderDateTime(dateTime: java.time.LocalDateTime): String {
        val dayPart = when {
            dateTime.toLocalDate() == java.time.LocalDate.now() -> "today"
            dateTime.toLocalDate() == java.time.LocalDate.now().plusDays(1) -> "tomorrow"
            else -> {
                val dayOfWeek = dateTime.dayOfWeek.toString().lowercase().replaceFirstChar { it.uppercase() }
                val month = dateTime.month.toString().lowercase().replaceFirstChar { it.uppercase() }
                "$dayOfWeek, $month ${dateTime.dayOfMonth}"
            }
        }
        val suffix = if (dateTime.hour < 12) "AM" else "PM"
        val hour = when (dateTime.hour % 12) {
            0 -> 12
            else -> dateTime.hour % 12
        }
        val timePart = String.format("%d:%02d %s", hour, dateTime.minute, suffix)
        return "$dayPart at $timePart"
    }

    private fun formatAlarmTime(time: AlarmTime): String {
        val suffix = if (time.hour < 12) "AM" else "PM"
        val hour = when (time.hour % 12) {
            0 -> 12
            else -> time.hour % 12
        }
        return String.format("%d:%02d %s", hour, time.minute, suffix)
    }

    private fun normalizePhoneNumber(value: String): String? {
        val trimmed = value.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length !in 7..15) return null
        return if (trimmed.startsWith("+")) "+$digits" else digits
    }

    private fun normalizeContactName(name: String): String = name.lowercase(Locale.US).replace(Regex("\\s+"), " ").trim()

    private fun normalizeAppName(name: String): String = name.lowercase(Locale.US).replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun handleSetUsageLimitCommand(query: AuraCommand.SetUsageLimit) {
        if (!screenTimeTool.isUsageAccessEnabled()) {
            requestUsageAccessConfirmation()
            return
        }

        val apps = appLaunchTool.findLaunchableApps(query.appName)
        when (candidateResolution(apps.size)) {
            CandidateResolution.NO_MATCH -> {
                renderState(AssistantUiState.Error("I could not find an installed app named ${query.appName}."))
                return
            }
            CandidateResolution.UNIQUE_MATCH -> requestUsageLimitConfirmation(apps.single(), query.thresholdMinutes)
            CandidateResolution.AMBIGUOUS -> {
                pendingUsageLimitMinutes = query.thresholdMinutes
                showAppChoices(apps, "set a usage limit for")
            }
        }
    }

    private fun requestUsageLimitConfirmation(app: LaunchableApp, thresholdMinutes: Int) {
        pendingUsageLimitApp = app
        android.app.AlertDialog.Builder(this)
            .setTitle("Set usage limit?")
            .setMessage("Limit ${app.label} to $thresholdMinutes minutes today?")
            .setNegativeButton("Cancel") { dialog, _ ->
                pendingUsageLimitApp = null
                dialog.dismiss()
            }
            .setPositiveButton("Set limit") { _, _ ->
                val confirmedApp = pendingUsageLimitApp
                pendingUsageLimitApp = null
                if (confirmedApp != null) saveUsageLimitForApp(confirmedApp, thresholdMinutes)
            }
            .setOnCancelListener { pendingUsageLimitApp = null }
            .show()
    }

    private fun saveUsageLimitForApp(chosen: LaunchableApp, thresholdMinutes: Int) {
        val todayStr = LocalDate.now().toString()
        val rule = UsageLimitRule(
            packageName = chosen.packageName,
            appLabel = chosen.label,
            thresholdMinutes = thresholdMinutes,
            date = todayStr,
            remindedFlag = false
        )
        usageLimitTool.saveRule(rule)

        val nudgeState = if (usageLimitTool.isFocusModeActive(minutesSinceMidnight())) {
            "I will remind you if you exceed it while focus mode is active."
        } else {
            "Focus mode is off right now, so nudges are paused until you turn focus mode on."
        }
        renderState(AssistantUiState.Success("I've set a limit of $thresholdMinutes minutes for ${chosen.label} today. $nudgeState"))
        
        checkUsageLimits()
    }

    private fun startTimer(minutes: Int) {
        if (minutes <= 0) {
            askForTimerDuration()
            return
        }
        val label = if (minutes == 1) "1 minute" else "$minutes minutes"
        renderState(AssistantUiState.Success("Timer set for $label."))
        auraScreen.rootView.postDelayed({
            if (!isDestroyedForAura) {
                renderState(AssistantUiState.Success("Your $label timer is up."))
            }
        }, TimeUnit.MINUTES.toMillis(minutes.toLong()))
    }

    private fun startStopwatch() {
        if (stopwatchStartedAtMillis != null) {
            renderState(AssistantUiState.Success("Stopwatch is already running."))
            return
        }
        stopwatchStartedAtMillis = System.currentTimeMillis()
        renderState(AssistantUiState.Success("Stopwatch started."))
    }

    private fun stopStopwatch() {
        val startedAt = stopwatchStartedAtMillis
        if (startedAt == null) {
            renderState(AssistantUiState.Success("Stopwatch is not running."))
            return
        }
        stopwatchElapsedMillis += System.currentTimeMillis() - startedAt
        stopwatchStartedAtMillis = null
        renderState(AssistantUiState.Success("Stopwatch stopped at ${formatElapsed(stopwatchElapsedMillis)}."))
    }

    private fun resetStopwatch() {
        stopwatchStartedAtMillis = null
        stopwatchElapsedMillis = 0L
        renderState(AssistantUiState.Success("Stopwatch reset."))
    }

    private fun reportStopwatchElapsed() {
        val elapsed = stopwatchElapsedMillis + (stopwatchStartedAtMillis?.let { System.currentTimeMillis() - it } ?: 0L)
        if (elapsed <= 0L) {
            renderState(AssistantUiState.Success("Stopwatch has not started yet."))
        } else {
            renderState(AssistantUiState.Success(formatElapsed(elapsed)))
        }
    }

    private fun addNote(note: String) {
        val cleaned = note.trim()
        if (cleaned.isBlank()) {
            renderState(AssistantUiState.Error("What should I write in the note?"))
            return
        }
        notesTool.add(cleaned)
        renderState(AssistantUiState.Success("Note added: $cleaned."))
    }

    private fun showNotes() {
        val notes = notesTool.getAll()
        if (notes.isEmpty()) {
            renderState(AssistantUiState.Success("You have no notes."))
            return
        }
        val preview = notes.take(5).joinToString("; ")
        val suffix = if (notes.size > 5) " and ${notes.size - 5} more." else "."
        renderState(AssistantUiState.Success("You have ${notes.size} notes: $preview$suffix"))
    }

    private fun clearNotes() {
        notesTool.clear()
        renderState(AssistantUiState.Success("Notes cleared."))
    }

    private fun requestClearNotesConfirmation() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Clear notes?")
            .setMessage("This will delete all saved notes.")
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .setPositiveButton("Clear") { _, _ -> clearNotes() }
            .show()
    }

    private fun requestAutomationCreation(command: AuraCommand.CreateAutomation) {
        AlertDialog.Builder(this)
            .setTitle("Create automation?")
            .setMessage("When you say \"${command.triggerPhrase}\", run ${command.actions.size} action(s).")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                when (val result = auraAutomationService.create(NewAuraAutomation(command.name, command.triggerPhrase, command.actions))) {
                    is AutomationResult.Created -> renderState(AssistantUiState.Success("Automation ${result.automation.name} was created."))
                    is AutomationResult.Rejected -> renderState(AssistantUiState.Error(result.message))
                    is AutomationResult.Executed -> Unit
                }
            }
            .show()
    }

    private fun listAutomations() {
        val automations = auraAutomationRepository.list()
        renderState(AssistantUiState.Success(if (automations.isEmpty()) {
            "You do not have any automations."
        } else {
            automations.joinToString(" ") { automation ->
                "${automation.name}: ${if (automation.enabled) "enabled" else "disabled"}, ${automation.actions.size} action(s)."
            }
        }))
    }

    private fun setAutomationEnabled(name: String, enabled: Boolean) {
        val automation = auraAutomationRepository.list().firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (automation == null) {
            renderState(AssistantUiState.Error("I could not find an automation named $name."))
            return
        }
        if (auraAutomationService.setEnabled(automation.id, enabled)) {
            renderState(AssistantUiState.Success("Automation ${automation.name} is now ${if (enabled) "enabled" else "disabled"}."))
        } else {
            renderState(AssistantUiState.Error("I could not update that automation."))
        }
    }

    private fun requestAutomationDeletion(name: String) {
        val automation = auraAutomationRepository.list().firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (automation == null) {
            renderState(AssistantUiState.Error("I could not find an automation named $name."))
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Delete automation?")
            .setMessage(automation.name)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                renderState(if (auraAutomationService.delete(automation.id)) {
                    AssistantUiState.Success("Automation ${automation.name} was deleted.")
                } else {
                    AssistantUiState.Error("That automation was already deleted.")
                })
            }
            .show()
    }

    private fun triggerAutomation(triggerPhrase: String) {
        when (val result = auraAutomationService.execute(triggerPhrase)) {
            is AutomationResult.Executed -> renderState(AssistantUiState.Success(result.report.userMessage()))
            is AutomationResult.Rejected -> renderState(AssistantUiState.Error(result.message))
            is AutomationResult.Created -> Unit
        }
    }

    private fun requestMemoryCreateConfirmation(content: String) {
        if (!AuraPreferences.isMemoryEnabled(this)) {
            renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to save this."))
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Remember this?")
            .setMessage(content)
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .setPositiveButton("Remember") { _, _ ->
                when (val result = auraMemoryService.create(content, source = "user_command")) {
                    is MemoryResult.Success -> renderState(AssistantUiState.Success("I will remember that."))
                    MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off."))
                    is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                }
            }
            .show()
    }

    private fun searchMemories(query: String) {
        when (val result = auraMemoryService.search(query)) {
            is MemoryResult.Success -> showMemoryResults(result.value, query)
            MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to search memories."))
            is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun listMemories() {
        when (val result = auraMemoryService.list()) {
            is MemoryResult.Success -> showMemoryResults(result.value, null)
            MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to view memories."))
            is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun showMemoryResults(memories: List<AuraMemory>, query: String?) {
        if (memories.isEmpty()) {
            renderState(AssistantUiState.Success(if (query == null) "You do not have any saved memories." else "I do not have a memory matching $query."))
            return
        }
        val message = memories.joinToString("\n") { "${it.id}. ${it.content}" }
        renderState(AssistantUiState.Success(if (query == null) "Your memories: $message" else "I found these memories: $message"))
    }

    private fun requestForgetMemory(query: String) {
        when (val result = auraMemoryService.search(query)) {
            is MemoryResult.Success -> when (memoryMatchState(result.value)) {
                MemoryMatchState.NO_MATCH -> renderState(AssistantUiState.Success("I could not find a memory matching $query."))
                MemoryMatchState.UNIQUE -> confirmForgetMemory(result.value.single())
                MemoryMatchState.AMBIGUOUS -> android.app.AlertDialog.Builder(this)
                    .setTitle("Which memory should I forget?")
                    .setItems(result.value.map { it.content }.toTypedArray()) { _, index -> confirmForgetMemory(result.value[index]) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to forget a memory."))
            is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
        }
    }

    private fun confirmForgetMemory(memory: AuraMemory) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Forget this memory?")
            .setMessage(memory.content)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Forget") { _, _ ->
                when (val result = auraMemoryService.delete(memory.id)) {
                    is MemoryResult.Success -> renderState(AssistantUiState.Success(if (result.value) "I forgot that memory." else "That memory was already removed."))
                    MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off."))
                    is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                }
            }
            .show()
    }

    private fun reportCurrentTime() {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
        renderState(AssistantUiState.Success("It's $time."))
    }

    private fun reportCurrentDate() {
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US))
        renderState(AssistantUiState.Success("Today is $date."))
    }

    private fun reportPhoneHealth() {
        Thread {
            val report = runCatching { phoneDoctorTool.buildReport() }
                .getOrElse {
                    Log.e("AuraPhoneDoctor", "Phone health report failed", it)
                    null
                }
            runOnUiThread {
                if (report == null) {
                    renderState(AssistantUiState.Error("I couldn't check the phone health right now."))
                } else {
                    renderState(AssistantUiState.Success(report.details))
                }
            }
        }.start()
    }

    private fun formatElapsed(elapsedMillis: Long): String {
        val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(elapsedMillis).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return when {
            minutes <= 0 -> "$seconds ${if (seconds == 1L) "second" else "seconds"}."
            seconds == 0L -> "$minutes ${if (minutes == 1L) "minute" else "minutes"}."
            else -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} $seconds ${if (seconds == 1L) "second" else "seconds"}."
        }
    }

    private fun checkUsageLimits() {
        if (!screenTimeTool.isUsageAccessEnabled()) return
        if (!usageLimitTool.isFocusModeActive(minutesSinceMidnight())) return

        Thread {
            try {
                val todayStr = LocalDate.now().toString()
                val rules = usageLimitTool.getAllRules().filter { it.date == todayStr && !it.remindedFlag }
                if (rules.isEmpty()) return@Thread

                val summaries = screenTimeTool.getUsageSummary(false)
                for (rule in rules) {
                    val summary = summaries.firstOrNull { it.packageName == rule.packageName }
                    val totalTimeMs = summary?.totalTimeInForeground ?: 0L
                    val currentMinutes = TimeUnit.MILLISECONDS.toMinutes(totalTimeMs)
                    if (currentMinutes > rule.thresholdMinutes) {
                        usageLimitTool.updateRuleReminded(rule.packageName, todayStr)
                        runOnUiThread {
                            renderState(AssistantUiState.Success("You’ve used ${rule.appLabel} for $currentMinutes minutes today. Your limit was ${rule.thresholdMinutes} minutes."))
                        }
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e("AuraUsage", "Error evaluating usage limits", e)
            }
        }.start()
    }

    private fun handleEnableFocusMode() {
        usageLimitTool.setFocusModeEnabled(true)
        val settings = usageLimitTool.getFocusModeSettings()
        val window = if (settings.startMinutes != null && settings.endMinutes != null) {
            " from ${formatMinutesOfDay(settings.startMinutes)} to ${formatMinutesOfDay(settings.endMinutes)}"
        } else {
            ""
        }
        renderState(AssistantUiState.Success("Focus mode is on$window. Usage-limit nudges are active."))
        checkUsageLimits()
    }

    private fun handleDisableFocusMode() {
        usageLimitTool.setFocusModeEnabled(false)
        renderState(AssistantUiState.Success("Focus mode is off. Usage-limit nudges are paused."))
    }

    private fun handleSetFocusModeWindow(startMinutes: Int, endMinutes: Int) {
        usageLimitTool.setFocusModeWindow(startMinutes, endMinutes)
        renderState(AssistantUiState.Success("Focus mode is set from ${formatMinutesOfDay(startMinutes)} to ${formatMinutesOfDay(endMinutes)}. Usage-limit nudges will only play during that window."))
        checkUsageLimits()
    }

    private fun minutesSinceMidnight(): Int {
        val now = LocalTime.now()
        return now.hour * 60 + now.minute
    }

    private fun formatMinutesOfDay(minutes: Int): String {
        val hour24 = (minutes / 60) % 24
        val minute = minutes % 60
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when (hour24 % 12) {
            0 -> 12
            else -> hour24 % 12
        }
        return if (minute == 0) "$hour12 $suffix" else String.format("%d:%02d %s", hour12, minute, suffix)
    }

    private fun renderDialoguePrompt(message: String) {
        markUserInteraction()
        shouldAutoListen = true
        auraScreen.showStatus(message)
        if (speechTool.isMuted()) {
            scheduleAutomaticListening()
        } else {
            speechTool.speakAndListen(message)
        }
    }

    private fun renderState(state: AssistantUiState) {
        val visualState = when (state) {
            AssistantUiState.Idle -> AuraVisualState.IDLE
            is AssistantUiState.Processing -> AuraVisualState.THINKING
            is AssistantUiState.Success -> AuraVisualState.SUCCESS
            is AssistantUiState.Error -> AuraVisualState.ERROR
        }
        auraScreen.setVisualState(visualState)
        AuraOverlayService.updateFloatingUi(visualState)
        val message = when (state) {
            AssistantUiState.Idle -> "Ready to help."
            is AssistantUiState.Processing -> state.message
            is AssistantUiState.Success -> state.message
            is AssistantUiState.Error -> state.message
        }
        auraScreen.showStatus(message)

        if (state is AssistantUiState.Success) {
            auraScreen.showToast(message)
        }

        // Only speak for meaningful outcomes or errors, not for purely internal status updates
        val shouldSpeak = state is AssistantUiState.Success || 
                         state is AssistantUiState.Error || 
                         (state is AssistantUiState.Processing && !message.contains("Listening", ignoreCase = true))

        if (shouldSpeak && shouldSpeakForCurrentInteraction()) {
            speechTool.speak(message)
        }

        // Automatically return to Idle after a success/error message to re-arm hotword detection
        if (state is AssistantUiState.Success || state is AssistantUiState.Error) {
            auraScreen.rootView.postDelayed({
                if (!isDestroyedForAura && voiceDialogueState == VoiceDialogueState.None) {
                    renderState(AssistantUiState.Idle)
                }
            }, 5000) // 5 second visible confirmation before returning to idle
        }

        // Always try to re-arm hotword when in Idle state
        if (state is AssistantUiState.Idle && canRunHotword()) {
            requestHotwordRearm("render-idle")
        }
    }

    private fun markUserInteraction() {
        lastUserInteractionAtMillis = System.currentTimeMillis()
    }

    private fun shouldSpeakForCurrentInteraction(): Boolean {
        return System.currentTimeMillis() - lastUserInteractionAtMillis < 90_000L
    }

    private fun handleReadScreenCommand(mode: ScreenReadMode) {
        val readMode = if (mode == ScreenReadMode.FULL) {
            AuraPreferences.getDefaultScreenReadMode(this)
        } else {
            mode
        }

        if (!AuraAccessibilityService.isEnabled(this)) {
            val prompt = "I need Accessibility permission to read your screen. Open Accessibility settings? Say yes or no."
            voiceDialogueState = VoiceDialogueState.AwaitingAccessibilityConfirmation(prompt)
            auraScreen.showAccessibilityConfirmation("Enable screen reader? Aura will read what is on your screen using accessibility APIs (no screen capture required).")
            renderDialoguePrompt(prompt)
            return
        }

        pendingScreenReadRemainder = null
        renderState(AssistantUiState.Processing("Reading your screen..."))
        
        Thread {
            // Using accessibility service directly to avoid MediaProjection dialogs
            val content = AuraAccessibilityService.get()?.getScreenContent(readMode) ?: "I cannot access your screen content right now."
            val summary = summarizeContent(content, readMode)
            
            runOnUiThread {
                speechTool.speak(summary)
            }
        }.start()
    }

    private fun handleStopReadingCommand() {
        speechTool.stop()
        pendingScreenReadRemainder = null
        renderState(AssistantUiState.Idle)
    }

    private fun handleContinueReadingCommand() {
        val remainder = pendingScreenReadRemainder
        if (remainder.isNullOrBlank()) {
            renderState(AssistantUiState.Success("There is no more screen content queued."))
            return
        }
        val next = summarizeContent(remainder, ScreenReadMode.FULL)
        speechTool.speak(next)
    }

    private fun summarizeContent(content: String, mode: ScreenReadMode): String {
        if (content.length < 700) {
            pendingScreenReadRemainder = null
            return content
        }
        
        val parts = content.split(". ")
        if (parts.size <= 6) {
            pendingScreenReadRemainder = null
            return content
        }
        
        val spokenParts = parts.take(6)
        pendingScreenReadRemainder = parts.drop(6).joinToString(". ")
        val suffix = when (mode) {
            ScreenReadMode.MAIN_CONTENT -> " There is more main content. Say read more to continue."
            ScreenReadMode.HEADINGS_ONLY -> " There are more headings. Say read more to continue."
            ScreenReadMode.LINKS_ONLY -> " There are more links. Say read more to continue."
            ScreenReadMode.FULL -> " There is more on the screen. Say read more to continue."
        }
        return spokenParts.joinToString(". ") + "." + suffix
    }

    private fun cancelPendingAccessibility() {
        auraScreen.hideAccessibilityConfirmation()
        clearVoiceDialogue()
        renderState(AssistantUiState.Idle)
    }

    private fun openAccessibilitySettings() {
        auraScreen.hideAccessibilityConfirmation()
        clearVoiceDialogue()
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        } catch (e: Exception) {
            renderState(AssistantUiState.Error("Could not open accessibility settings."))
        }
    }
}
