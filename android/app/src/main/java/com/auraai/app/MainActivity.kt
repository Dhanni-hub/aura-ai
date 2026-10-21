package com.auraai.app

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BadParcelableException
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.app.AppOpsManager
import android.os.Process
import android.service.voice.VoiceInteractionService
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.auraai.app.accessibility.AuraAccessibilityService
import com.auraai.app.accessibility.ScreenReadOutcome
import com.auraai.app.accessibility.ScreenReadUnavailableReason
import com.auraai.app.activation.ActivationManager
import com.auraai.app.activation.ActivationSource
import com.auraai.app.activation.AuraActivationPipeline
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
import com.auraai.app.automation.AutomationAction
import com.auraai.app.automation.AutomationResult
import com.auraai.app.automation.NewAuraAutomation
import com.auraai.app.automation.SqliteAuraAutomationRepository
import com.auraai.app.tools.ToolResult
import com.auraai.app.tools.AuraResponseCopy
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
import com.auraai.app.tasks.AuraTask
import com.auraai.app.persistence.AuraDatabaseExecutor
import com.auraai.app.tasks.AuraTaskReminderScheduler
import com.auraai.app.tasks.AuraTaskService
import com.auraai.app.tasks.AuraTaskStatus
import com.auraai.app.tasks.AuraTaskSuggestionParser
import com.auraai.app.tasks.NewAuraTask
import com.auraai.app.tasks.ReminderScheduleResult
import com.auraai.app.tasks.TaskOperation
import com.auraai.app.tasks.TaskSuggestion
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
import com.auraai.app.tools.contacts.isValidContactData
import com.auraai.app.tools.flashlight.FlashlightTool
import com.auraai.app.tools.messages.SmsTool
import com.auraai.app.tools.messages.SmsRequest
import com.auraai.app.tools.messages.validateSmsRequest
import com.auraai.app.tools.notes.NotesTool
import com.auraai.app.tools.phone.PhoneDoctorTool
import com.auraai.app.tools.reminders.ReminderTool
import com.auraai.app.tools.speech.SpeechRequestResult
import com.auraai.app.tools.speech.SpeechTool
import com.auraai.app.tools.voice.VoiceInputTool
import com.auraai.app.settings.AuraPreferences
import com.auraai.app.settings.CompanionModePolicy
import com.auraai.app.settings.AuraTextSize
import com.auraai.app.settings.AuraTheme
import com.auraai.app.settings.VoiceActivationMode
import com.auraai.app.ui.AuraScreen
import com.auraai.app.ui.AuraVisualState
import com.auraai.app.ui.VoiceInputState
import com.auraai.app.tools.voice.AuraAudioOwner
import com.auraai.app.tools.voice.AuraAudioCoordinator
import com.auraai.app.tools.voice.AuraHotwordState
import com.auraai.app.tools.voice.isHotwordListeningAllowed
import com.auraai.app.service.AuraOverlayService
import com.auraai.app.share.ShareIntakeResult
import com.auraai.app.share.SharedContent
import com.auraai.app.share.SharedContentIntake
import com.auraai.app.share.LocalAttachment
import com.auraai.app.share.LocalAttachmentIntake
import com.auraai.app.share.ExtractionStatus
import com.aura.ui.host.AuraRuntime
import com.aura.ui.host.AuraOverlayPermission
import com.aura.ui.redesign.app.AuraApp
import com.aura.ui.redesign.app.AuraAppActions
import com.aura.ui.redesign.app.AuraAppModel
import com.aura.ui.redesign.components.AuraFormDialog
import com.aura.ui.redesign.components.AuraFormDialogField
import com.aura.ui.redesign.components.AuraFormDialogSpec
import com.aura.ui.redesign.model.AccessibilityServiceState
import com.aura.ui.redesign.model.ActivationMethod
import com.aura.ui.redesign.model.AuraAboutActions
import com.aura.ui.redesign.model.AuraAboutState
import com.aura.ui.redesign.model.AuraAccessibilityActions
import com.aura.ui.redesign.model.AuraAccessibilityState
import com.aura.ui.redesign.model.AuraAutomationsHubState
import com.aura.ui.redesign.model.AuraCompanionActions
import com.aura.ui.redesign.model.AuraCompanionState
import com.aura.ui.redesign.model.AuraControlCentreState
import com.aura.ui.redesign.model.AuraDestination
import com.aura.ui.redesign.model.AuraItemMenu
import com.aura.ui.redesign.model.AuraListActions
import com.aura.ui.redesign.model.AuraListItem
import com.aura.ui.redesign.model.AuraListState
import com.aura.ui.redesign.model.AuraMemoryHubState
import com.aura.ui.redesign.model.AuraReadiness
import com.aura.ui.redesign.model.AuraScreenReadingState
import com.aura.ui.redesign.model.AuraScreenReadingActions
import com.aura.ui.redesign.model.AuraRowInfo
import com.aura.ui.redesign.model.AuraVoiceActions
import com.aura.ui.redesign.model.AuraVoiceSettingsState
import com.aura.ui.redesign.model.CompanionRuntime
import com.aura.ui.redesign.model.CompanionTimeout
import com.aura.ui.redesign.model.HotwordStatus
import com.aura.ui.redesign.model.PermissionId
import com.aura.ui.redesign.model.PermissionItem
import com.aura.ui.redesign.model.PermissionStatus
import com.aura.ui.redesign.model.ScreenReadAction
import com.aura.ui.redesign.model.ScreenReadDefaultMode
import com.aura.ui.redesign.model.ScreenReadStatus
import com.aura.ui.redesign.model.AuraUsageFocusActions
import com.aura.ui.redesign.model.AuraUsageFocusState
import com.aura.ui.redesign.theme.AuraAppearance
import com.aura.ui.redesign.theme.AuraThemeMode as RedesignThemeMode
import com.aura.ui.state.AuraCallbacks
import com.aura.ui.state.AuraAttachmentPreview
import com.aura.ui.state.AuraAuthor
import com.aura.ui.state.AuraConfirmation
import com.aura.ui.state.AuraFileInfo
import com.aura.ui.state.AuraFileKind
import com.aura.ui.state.AuraNotice
import com.aura.ui.state.AuraUiState
import com.aura.ui.theme.AuraSettings
import com.aura.ui.theme.AuraThemeMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private data class PendingRedesignConfirmation(
        val onConfirm: () -> Unit,
        val onCancel: () -> Unit
    )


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
    private lateinit var auraTaskService: AuraTaskService
    private lateinit var auraTaskReminderScheduler: AuraTaskReminderScheduler
    private lateinit var auraAutomationService: AuraAutomationService
    private lateinit var auraAutomationRepository: SqliteAuraAutomationRepository
    private var redesignAppModel by mutableStateOf<AuraAppModel?>(null)
    private var redesignDialog by mutableStateOf<AuraFormDialogSpec?>(null)
    private lateinit var redesignAppActions: AuraAppActions
    private var redesignLists: Map<AuraDestination, AuraListState> = emptyMap()
    private var memoryListResult: MemoryResult<List<AuraMemory>> = MemoryResult.Success(emptyList())
    private var memoryListLoaded = false
    private var memoryLoadGeneration = 0L
    private var pendingTasksListState: AuraListState = AuraListState.Loading
    private var completedTasksListState: AuraListState = AuraListState.Loading
    private var taskLoadGeneration = 0L
    private var redesignScreenReading = AuraScreenReadingState()
    @Volatile
    private var screenReadGeneration = 0L
    private var screenReadThread: Thread? = null
    @Volatile
    private var shareIntakeGeneration = 0L
    private var shareIntakeThread: Thread? = null
    @Volatile
    private var attachmentGeneration = 0L
    private var attachmentIntakeThread: Thread? = null
    private var selectedLocalAttachment: LocalAttachment? = null
    private var appliedAuraTheme: AuraTheme? = null
    private var appliedAuraTextSize: AuraTextSize? = null

    private var pendingTorchState: Boolean? = null
    private var pendingAlarmTime: AlarmTime? = null
    private var pendingReminderRequest: ReminderRequest? = null
    private var pendingPhoneNumber: String? = null
    private var pendingContactName: String? = null
    private var pendingContactDisplayName: String? = null
    private var pendingContactChoices: List<ContactMatch> = emptyList()
    private var pendingMemoryChoices: List<AuraMemory> = emptyList()
    private var pendingAppChoices: List<LaunchableApp> = emptyList()
    private var pendingManagedApp: LaunchableApp? = null
    private var pendingRedesignConfirmation: PendingRedesignConfirmation? = null
    private var pendingUsageLimitMinutes: Int? = null
    private var pendingUsageLimitApp: LaunchableApp? = null
    private var pendingMessagePhoneNumber: String? = null
    private var pendingMessageContactName: String? = null
    private var pendingMessageText: String? = null
    private var pendingMessageContactChoices: List<ContactMatch> = emptyList()
    private var pendingDirectSmsContactLookup = false
    private var pendingSmsSendInProgress = false
    private var confirmedSmsRequest: SmsRequest? = null
    private var pendingHotwordPermissionRequest = false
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
    private var companionModeActive = false
    private var companionModePaused = false
    private var pendingCompanionStartAfterPermission = false
    private var pendingRedesignMicPermission = false
    private var pendingTaskNotificationPermission = false
    private var pendingOverlayEnableAfterPermission = false
    private var pendingActivationSource: ActivationSource? = null
    private var pendingOverlayPermissionActivation: ActivationSource? = null
    private var companionGeneration = 0L
    private var companionTimeoutRunnable: Runnable? = null
    private val companionHandler = Handler(Looper.getMainLooper())
    private var activationUtteranceId: String? = null
    private var lastUserInteractionAtMillis = 0L
    private var pendingScreenReadRemainder: String? = null
    private var speechReturnUiState = AuraUiState.DORMANT
    private val settingsPrefs by lazy { AuraPreferences.prefs(this) }
    private val activationManager by lazy { ActivationManager(this) }
    private val activationHandler: (String) -> Unit = { sourceName ->
        runOnUiThread {
            val source = runCatching { ActivationSource.valueOf(sourceName) }.getOrNull()
            if (source == null) {
                Log.e("AuraActivation", "ACTIVATION_REJECTED invalid source=$sourceName")
            } else {
                handleActivation(source)
            }
        }
    }
    private companion object {
        const val REQUEST_OVERLAY_FILE_PICKER = 6142
    }
    private val overlayFilePicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onOverlayFilePicked(uri)
        }
    private val assistantRoleSelectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshRedesignApp()
            val message = if (isAuraVoiceInteractionActive()) {
                "Android confirmed Aura is the selected assistant."
            } else {
                "Aura is not selected as the default assistant. You can choose it in Android Settings."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                Log.d("AuraUsage", "Screen off: pausing hotword detection")
                voiceInputTool.stopListening()
            } else if (intent?.action == Intent.ACTION_SCREEN_ON) {
                resumeAudioAfterInterruption("screen-on")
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
            if (pendingHotwordPermissionRequest) {
                pendingHotwordPermissionRequest = false
                if (granted) {
                    applySettingsPreferences()
                    AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                    requestHotwordRearm("hotword-microphone-permission-granted")
                } else {
                    Log.i("AuraHotword", "HOTWORD_PERMISSION_DENIED; preference remains enabled but listener is stopped")
                    refreshRedesignApp()
                }
            } else if (granted) {
                if (pendingCompanionStartAfterPermission) {
                    pendingCompanionStartAfterPermission = false
                    activateCompanionMode()
                } else if (pendingActivationSource != null) {
                    pendingActivationSource?.let { source ->
                        pendingActivationSource = null
                        handleActivation(source)
                    }
                } else if (pendingRedesignMicPermission) {
                    pendingRedesignMicPermission = false
                    refreshRedesignApp()
                } else {
                    startVoiceInput(if (voiceActivationMode == VoiceActivationMode.HOTWORD) AuraAudioOwner.COMMAND else AuraAudioOwner.TAP_TO_TALK)
                }
            } else {
                Log.e("AuraUsage", "Microphone permission request failed/denied")
                val fromRedesign = pendingRedesignMicPermission
                pendingRedesignMicPermission = false
                if (fromRedesign) refreshRedesignApp()
                else renderState(AssistantUiState.Error("Microphone permission was denied. Tap to Talk needs it for voice commands."))
            }
        }

    private val taskNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingTaskNotificationPermission = false
            if (granted) {
                schedulePendingTaskReminders()
            } else {
                Toast.makeText(
                    this,
                    "The task was saved, but Android notification permission is needed for reminders.",
                    Toast.LENGTH_LONG
                ).show()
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
                renderState(AssistantUiState.Error("I need access to send SMS."))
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
        AuraPreferences.disableLegacyVolumeActivation(this)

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
            onStartVoiceInput = {
                AuraActivationPipeline.activate(this, ActivationSource.TAP_TO_TALK)
            },
            onOpenSettings = { openAuraSettings() },
            onOpenAccessibilitySettings = { openAccessibilitySettings() },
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
        auraTaskService = AuraTaskService(auraMemoryRepository)
        auraTaskReminderScheduler = AuraTaskReminderScheduler(this)
        loadFollowThroughTasks()
        schedulePendingTaskReminders()
        auraMemoryService = AuraMemoryService(
            repository = auraMemoryRepository,
            isMemoryEnabled = { AuraPreferences.isMemoryEnabled(this) }
        )
        loadAuraMemories()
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
                    AuraOverlayService.updateOverlayState(AuraUiState.SPEAKING)
                }
            },
            onSpeechFinished = { utteranceId, completed ->
                runOnUiThread {
                    if (isDestroyedForAura) return@runOnUiThread
                    auraScreen.updateVoiceInputButton(VoiceInputState.IDLE)
                    AuraOverlayService.updateOverlayState(speechReturnUiState)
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
                        scheduleHotwordRearmAfterFailure("activation-tts-incomplete")
                    } else if (companionModeActive) {
                        if (companionModePaused || !completed) {
                            if (!completed) {
                                companionModePaused = true
                                cancelCompanionTimeout()
                                updateCompanionOverlayState()
                                AuraRuntime.store.update {
                                    it.copy(
                                        state = AuraUiState.ERROR,
                                        statusOverride = "Companion Mode paused because Aura's response could not finish."
                                    )
                                }
                            }
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
                        } else {
                            startCompanionListening()
                        }
                    } else if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.SPEAKING_RESPONSE) {
                        if (completed) {
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                            requestHotwordRearm("response-tts-complete")
                        } else {
                            AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                            scheduleHotwordRearmAfterFailure("response-tts-incomplete")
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
                        scheduleHotwordRearmAfterFailure("activation-tts-error")
                    } else if (!isDestroyedForAura && companionModeActive) {
                        if (companionModePaused) AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
                        else pauseCompanionAfterSpeechFailure()
                    } else if (!isDestroyedForAura && AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.SPEAKING_RESPONSE) {
                        AuraAudioCoordinator.setHotwordState(AuraHotwordState.ERROR_BACKOFF)
                        scheduleHotwordRearmAfterFailure("response-tts-error")
                    }
                }
            }
        )

        voiceInputTool = VoiceInputTool(
            context = this,
            onListeningStarted = {
                runOnUiThread {
                    auraScreen.updateVoiceInputButton(VoiceInputState.LISTENING)
                    auraScreen.showStatus("Listening...")
                    AuraRuntime.store.audio.mic.reset()
                    AuraOverlayService.updateOverlayState(AuraUiState.LISTENING, "Listening...")
                }
            },
            onListeningFinished = {
                runOnUiThread {
                    cancelCompanionTimeout()
                    auraScreen.updateVoiceInputButton(VoiceInputState.IDLE)
                    AuraRuntime.store.audio.mic.reset()
                    AuraOverlayService.updateOverlayState(
                        speechReturnUiState,
                        auraScreen.statusText.text?.toString()
                    )
                }
            },
            onAudioLevelChanged = { levelDb ->
                AuraOverlayService.updateAudioLevel(levelDb)
            },
            onAudioActivityChanged = { active ->
                runOnUiThread {
                    if (!isDestroyedForAura) {
                        if (active) cancelCompanionTimeout()
                    }
                }
                AuraOverlayService.updateAudioActivity(active)
            },
            onPartialTranscriptReceived = { partial ->
                runOnUiThread {
                    if (!isDestroyedForAura) {
                        AuraRuntime.store.update {
                            it.copy(state = AuraUiState.LISTENING, transcriptPartial = partial)
                        }
                    }
                }
            },
            onTranscriptReceived = { transcript ->
                runOnUiThread {
                    markUserInteraction()
                    if (companionModeActive) cancelCompanionTimeout()
                    AuraRuntime.store.update {
                        it.copy(
                            state = AuraUiState.THINKING,
                            transcriptStable = transcript,
                            transcriptPartial = ""
                        )
                    }
                    AuraRuntime.store.addMessage(AuraAuthor.USER, transcript)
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
                AuraActivationPipeline.activate(this, ActivationSource.HOTWORD)
            },
            onHotwordIdle = { reason ->
                runOnUiThread {
                    refreshRedesignApp()
                    requestHotwordRearm("hotword-idle-$reason")
                }
            },
            onHotwordStatusChanged = {
                runOnUiThread { refreshRedesignApp() }
            },
            isHotwordEnabled = { isHotwordEnabled }
        )

        AuraRuntime.callbacks = object : AuraCallbacks {
            override fun onStartListening() {
                AuraActivationPipeline.activate(this@MainActivity, ActivationSource.TAP_TO_TALK)
            }
            override fun onStopListening() = voiceInputTool.stopListening()
            override fun onSendText(text: String) {
                submitOverlayText(text)
            }
            override fun onAttachFile() = openOverlayFilePicker()
            override fun onRemoveAttachment() = removeSelectedAttachment()
            override fun onShowAttachmentText() = showSelectedAttachmentText()
            override fun onSummarizeAttachment() = summarizeSelectedAttachment()
            override fun onSettings() = openAuraSettings()
            override fun onDismiss() = dismissAuraOverlay()
            override fun onConfirm() {
                val confirmation = pendingRedesignConfirmation
                if (confirmation != null) {
                    pendingRedesignConfirmation = null
                    confirmation.onConfirm()
                } else {
                    handleVoiceDialogueResponse("yes")
                }
            }
            override fun onCancel() {
                val confirmation = pendingRedesignConfirmation
                if (confirmation != null) {
                    pendingRedesignConfirmation = null
                    confirmation.onCancel()
                } else if (voiceDialogueState != VoiceDialogueState.None) {
                    handleVoiceDialogueResponse("no")
                } else {
                    voiceInputTool.stopListening()
                }
            }
            override fun onRetry() {
                AuraActivationPipeline.activate(this@MainActivity, ActivationSource.FALLBACK)
            }
            override fun onFollowUp(text: String) = handleTypedCommand(text)
            override fun onToggleExpanded() = Unit
            override fun onStartCompanion() = requestStartCompanionMode()
            override fun onPauseCompanion() = pauseCompanionMode()
            override fun onResumeCompanion() = resumeCompanionMode()
            override fun onEndCompanion() = endCompanionMode("Conversation ended.")
        }
        AuraRuntime.activationHandler = activationHandler
        applySettingsPreferences()
        redesignAppActions = createRedesignActions()
        refreshRedesignApp()
        setContent {
            AuraApp(
                model = redesignAppModel,
                actions = redesignAppActions,
                dialogContent = {
                    redesignDialog?.let { spec ->
                        AuraFormDialog(spec) { redesignDialog = null }
                    }
                }
            )
        }
        renderState(AssistantUiState.Idle)
        checkUsageLimits()
        handleIntent(intent, processShare = savedInstanceState == null)
        intent.getStringExtra(AuraTaskReminderScheduler.EXTRA_TASK_ID)?.let { taskId ->
            window.decorView.post { showFollowThroughTaskDetails(taskId) }
        }

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        registerReceiver(screenStateReceiver, filter)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
        intent.getStringExtra(AuraTaskReminderScheduler.EXTRA_TASK_ID)?.let { taskId ->
            window.decorView.post { showFollowThroughTaskDetails(taskId) }
        }
    }

    private fun handleIntent(intent: Intent, processShare: Boolean = true) {
        val activationSourceName = if (intent.action == AuraOverlayService.ACTION_INTERNAL_ACTIVATION) {
            try {
                intent.getStringExtra(AuraOverlayService.EXTRA_ACTIVATION_SOURCE)
            } catch (_: BadParcelableException) {
                null
            } catch (_: ClassCastException) {
                null
            }
        } else null
        val activationSource = activationSourceName
            ?.let { runCatching { ActivationSource.valueOf(it) }.getOrNull() }
        if (activationSource != null) {
            handleActivation(activationSource)
            val backgroundRuntime = try {
                intent.getBooleanExtra(AuraOverlayService.EXTRA_BACKGROUND_RUNTIME, false)
            } catch (_: BadParcelableException) {
                false
            } catch (_: ClassCastException) {
                false
            }
            if (backgroundRuntime &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            ) {
                window.decorView.post { moveTaskToBack(true) }
            }
        }
        if (processShare) handleSharedIntent(intent)
    }

    private fun handleSharedIntent(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return
        shareIntakeGeneration += 1
        val generation = shareIntakeGeneration
        shareIntakeThread?.interrupt()
        shareIntakeThread = Thread({
            val result = try {
                SharedContentIntake.receive(intent, contentResolver)
            } catch (_: SecurityException) {
                ShareIntakeResult.Rejected("Aura could not access the shared content metadata.")
            } catch (_: BadParcelableException) {
                ShareIntakeResult.Rejected("The sharing app sent malformed content that Aura could not read.")
            } catch (_: IllegalArgumentException) {
                ShareIntakeResult.Rejected("The sharing app sent an invalid content reference.")
            }
            if (Thread.currentThread().isInterrupted || generation != shareIntakeGeneration) return@Thread
            runOnUiThread {
                if (isDestroyedForAura || generation != shareIntakeGeneration) return@runOnUiThread
                when (result) {
                    is ShareIntakeResult.Accepted -> showSharedContentReview(result.content)
                    is ShareIntakeResult.Rejected -> showShareIntakeError(result.explanation)
                }
            }
        }, "AuraShareIntake").also { it.start() }
    }

    private fun showSharedContentReview(content: SharedContent) {
        redesignDialog = AuraFormDialogSpec(
            title = "Review shared content",
            message = buildString {
                append(content.reviewText())
                append("\n\nAdding this will place it in Aura's current conversation for review. Aura will not execute it, open attachments, or send it to a provider.")
            },
            confirmLabel = "Add to Aura",
            cancelLabel = "Not now",
            onConfirm = {
                AuraRuntime.store.addMessage(AuraAuthor.USER, content.conversationText())
                Toast.makeText(
                    this,
                    "Added for review. Aura has not processed or sent this content.",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    private fun showShareIntakeError(explanation: String) {
        redesignDialog = AuraFormDialogSpec(
            title = "Couldn't use shared content",
            message = explanation,
            confirmLabel = "Got it",
            cancelLabel = null,
            onConfirm = {}
        )
    }

    private fun handleActivation(source: ActivationSource) {
        Log.d("AuraActivation", "ACTIVATION_RECEIVED source=$source")
        if (!AuraOverlayPermission.has(this)) {
            requestOverlayPermission(source)
            return
        }
        AuraOverlayService.show(this)
        if (source == ActivationSource.COMPANION_MODE) {
            requestStartCompanionMode()
            return
        }
        if (companionModeActive) {
            if (companionModePaused) resumeCompanionMode()
            else startCompanionListening()
            return
        }
        if (source == ActivationSource.HOTWORD) {
            if (!canAcceptHotwordDetection()) {
                Log.d("AuraActivation", "ACTIVATION_IGNORED source=$source reason=hotword-state")
                return
            }
            markUserInteraction()
            isHotwordTriggered = true
            AuraRuntime.store.update {
                it.copy(state = AuraUiState.ACTIVATING, transcriptStable = "", transcriptPartial = "")
            }
            speakActivationPrompt()
            return
        }
        if (source != ActivationSource.HOTWORD && AuraAudioCoordinator.currentOwner() == AuraAudioOwner.HOTWORD) {
            voiceInputTool.cancelCurrentRecognition()
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        }
        pendingActivationSource = source
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            pendingActivationSource = null
            AuraOverlayService.keepAlive(this, audioRequired = true)
            startVoiceInput(if (source == ActivationSource.TAP_TO_TALK) AuraAudioOwner.TAP_TO_TALK else AuraAudioOwner.COMMAND)
        } else {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .setAction(AuraOverlayService.ACTION_INTERNAL_ACTIVATION)
                        .putExtra(AuraOverlayService.EXTRA_ACTIVATION_SOURCE, source.name)
                        .putExtra(AuraOverlayService.EXTRA_BACKGROUND_RUNTIME, true)
                )
            }
        }
    }

    private fun requestOverlayPermission(source: ActivationSource) {
        pendingOverlayPermissionActivation = source
        val message = "Aura needs Display over other apps permission to appear over other apps. Allow it, then return to Aura."
        auraScreen.showStatus(message)
        AuraRuntime.store.update {
            it.copy(state = AuraUiState.ERROR, statusOverride = message, notice = AuraNotice(message))
        }
        try {
            startActivity(AuraOverlayPermission.requestIntent(this))
        } catch (exception: RuntimeException) {
            pendingOverlayPermissionActivation = null
            Log.e("AuraActivation", "OVERLAY_PERMISSION_SETTINGS_FAILED source=$source", exception)
            val fallbackMessage = "Open Android Settings and allow Aura to Display over other apps."
            auraScreen.showStatus(fallbackMessage)
            AuraRuntime.store.update {
                it.copy(state = AuraUiState.ERROR, statusOverride = fallbackMessage, notice = AuraNotice(fallbackMessage))
            }
        }
    }

    private fun onOverlayFilePicked(uri: Uri) {
        attachmentGeneration += 1
        val generation = attachmentGeneration
        attachmentIntakeThread?.interrupt()
        selectedLocalAttachment = null
        AuraRuntime.store.update {
            it.copy(
                attachmentPreview = AuraAttachmentPreview(
                    name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file",
                    typeLabel = "File",
                    statusLabel = "Checking access…",
                    canShowText = false,
                    isReady = false,
                ),
                attachmentResult = null,
            )
        }
        attachmentIntakeThread = Thread({
            try {
                val attachment = LocalAttachmentIntake.receive(uri, contentResolver)
                if (Thread.currentThread().isInterrupted || generation != attachmentGeneration) return@Thread
                runOnUiThread {
                    if (generation != attachmentGeneration || isDestroyedForAura) return@runOnUiThread
                    selectedLocalAttachment = attachment
                    val context = attachment.context
                    AuraRuntime.store.update {
                        it.copy(
                            attachmentPreview = AuraAttachmentPreview(
                                name = context.fileName ?: context.sourceLabel,
                                typeLabel = context.contentType,
                                statusLabel = context.extractionStatus.attachmentStatusLabel(),
                                canShowText = context.extractionStatus == ExtractionStatus.SUCCESS,
                                isReady = true,
                            ),
                            attachmentResult = null,
                        )
                    }
                    attachmentIntakeThread = null
                }
            } catch (exception: RuntimeException) {
                Log.e("AuraAttachment", "ATTACHMENT_INTAKE_FAILED", exception)
                runOnUiThread {
                    if (generation != attachmentGeneration || isDestroyedForAura) return@runOnUiThread
                    selectedLocalAttachment = null
                    AuraRuntime.store.update {
                        it.copy(
                            attachmentPreview = AuraAttachmentPreview(
                                name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file",
                                typeLabel = "Unknown file type",
                                statusLabel = "Could not read attachment",
                                canShowText = false,
                                isReady = true,
                            )
                        )
                    }
                    attachmentIntakeThread = null
                }
            }
        }, "AuraAttachmentIntake").also(Thread::start)
    }

    private fun ExtractionStatus.attachmentStatusLabel(): String = when (this) {
        ExtractionStatus.SUCCESS -> "Text extracted locally"
        ExtractionStatus.EMPTY -> "No readable text"
        ExtractionStatus.UNSUPPORTED -> "Metadata only; contents not extracted"
        ExtractionStatus.FAILED -> "Extraction failed"
        ExtractionStatus.NOT_ATTEMPTED -> "Contents not extracted"
    }

    private fun removeSelectedAttachment() {
        attachmentGeneration += 1
        attachmentIntakeThread?.interrupt()
        attachmentIntakeThread = null
        if (selectedLocalAttachment != null || AuraRuntime.store.model.attachmentPreview != null) {
            AuraRuntime.store.update { it.copy(attachmentPreview = null, attachmentResult = null) }
        }
        selectedLocalAttachment = null
        AuraRuntime.store.update { it.copy(attachmentPreview = null, attachmentResult = null) }
    }

    private fun showSelectedAttachmentText() {
        val context = selectedLocalAttachment?.context ?: return
        val text = context.extractedText ?: return
        val visibleText = text.take(8_000)
        val suffix = if (text.length > visibleText.length) {
            "\n\n[Showing 8,000 characters. The full extracted content remains attached.]"
        } else {
            ""
        }
        AuraRuntime.store.update {
            it.copy(attachmentResult = "${context.fileName ?: "Attachment"} — extracted text:\n$visibleText$suffix")
        }
    }

    private fun summarizeSelectedAttachment() {
        val context = selectedLocalAttachment?.context ?: return
        AuraRuntime.store.update {
            it.copy(attachmentResult = "Basic local extract (not AI-generated):\n${context.basicSummary()}")
        }
    }

    private fun submitOverlayText(text: String) {
        val attachment = selectedLocalAttachment
        if (text.isBlank() && attachment == null) return
        val requestText = text.trim().ifBlank {
            "Review attached file: ${attachment?.context?.fileName ?: "selected file"}"
        }
        AuraRuntime.store.addMessage(AuraAuthor.USER, requestText)
        if (attachment != null) {
            AuraRuntime.store.addMessage(AuraAuthor.USER, attachment.context.conversationContext())
            selectedLocalAttachment = null
            attachmentGeneration += 1
            attachmentIntakeThread?.interrupt()
            attachmentIntakeThread = null
            AuraRuntime.store.update {
                it.copy(
                    attachmentPreview = null,
                    attachmentResult = "Attachment context was added locally. No AI model is connected; its contents were not interpreted or sent externally.",
                )
            }
        }
        if (text.isNotBlank()) {
            handleTypedCommand(text)
        } else {
            AuraRuntime.store.update {
                it.copy(
                    state = AuraUiState.SUCCESS,
                    statusOverride = "Attachment context added locally.",
                    notice = AuraNotice("No AI model is connected to interpret attached content."),
                )
            }
        }
    }

    private fun openOverlayFilePicker() {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            overlayFilePicker.launch(arrayOf("*/*"))
        } else {
            val pickerIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            try {
                startActivityForResult(pickerIntent, REQUEST_OVERLAY_FILE_PICKER)
            } catch (exception: Exception) {
                Log.e("AuraOverlay", "FILE_PICKER_LAUNCH_FAILED", exception)
                auraScreen.showStatus("I couldn't open the file picker.")
            }
        }
    }

    @Deprecated("The overlay can be activated while this Activity is stopped.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_OVERLAY_FILE_PICKER &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            data.data?.let(::onOverlayFilePicked)
        }
    }

    private fun openAuraSettings() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    private fun createRedesignActions(): AuraAppActions {
        fun updateAppearance(appearance: AuraAppearance) {
            when (appearance.themeMode) {
                RedesignThemeMode.Light -> AuraPreferences.setTheme(this, AuraTheme.LIGHT)
                RedesignThemeMode.Dark -> AuraPreferences.setTheme(this, AuraTheme.DARK)
                RedesignThemeMode.System -> AuraPreferences.setTheme(this, AuraTheme.SYSTEM)
            }
            AuraPreferences.setEdgeGlow(this, appearance.edgeGlow)
            AuraPreferences.setOverlayTransparency(this, appearance.overlayTransparency)
            AuraPreferences.setAppearanceTextScale(this, appearance.textScale)
            AuraPreferences.setReducedMotion(this, appearance.reducedMotion)
            AuraPreferences.setHighContrast(this, appearance.highContrast)
            when (appearance.themeMode) {
                RedesignThemeMode.Light -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                RedesignThemeMode.Dark -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                RedesignThemeMode.System -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
            val closestTextSize = when {
                appearance.textScale < 0.98f -> AuraTextSize.SMALL
                appearance.textScale >= 1.12f -> AuraTextSize.LARGE
                else -> AuraTextSize.DEFAULT
            }
            AuraPreferences.setTextSize(this, closestTextSize)
            appliedAuraTheme = AuraPreferences.getTheme(this)
            appliedAuraTextSize = closestTextSize
            applySettingsPreferences()
            refreshRedesignApp()
        }

        fun refreshVoiceSettings() = refreshRedesignApp()

        return AuraAppActions(
            onRequestPermission = ::requestRedesignPermission,
            onStartListening = {
                AuraActivationPipeline.activate(this, ActivationSource.TAP_TO_TALK)
            },
            onSelectActivation = { method ->
                AuraPreferences.prefs(this).edit()
                    .putString(AuraPreferences.KEY_SELECTED_ACTIVATION_METHOD, method.name)
                    .apply()
            refreshRedesignApp()
            },
            onOnboardingFinished = {
                AuraPreferences.setOnboardingComplete(this, true)
                refreshRedesignApp()
            },
            onOpenPrivacyPolicy = {
                showUnavailableDocument("Privacy policy")
            },
            onOpenTerms = {
                showUnavailableDocument("Terms of service")
            },
            onAppearanceChange = ::updateAppearance,
            onOverlayEnabled = ::setRedesignOverlayEnabled,
            voice = AuraVoiceActions(
                onSelectMethod = { method ->
                    AuraPreferences.prefs(this).edit()
                        .putString(AuraPreferences.KEY_SELECTED_ACTIVATION_METHOD, method.name)
                        .apply()
                    refreshVoiceSettings()
                },
                onHotwordEnabled = { enabled ->
                    AuraPreferences.setHotwordEnabled(this, enabled)
                    isHotwordEnabled = enabled
                    if (enabled) AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                    applySettingsPreferences()
                    if (enabled && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        pendingHotwordPermissionRequest = true
                        microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else if (enabled) {
                        requestHotwordRearm("redesign-hotword-toggled")
                    }
                    refreshVoiceSettings()
                },
                onVoiceResponse = { index ->
                    AuraPreferences.prefs(this).edit()
                        .putBoolean(AuraPreferences.KEY_SPEECH_MUTED, index == 1)
                        .apply()
                    speechTool.setMuted(index == 1)
                    refreshVoiceSettings()
                },
                onTestVoice = {
                    speechTool.speak("Aura voice response test.")
                },
                onRequestDefaultAssistant = ::requestDefaultAssistantSelection,
            ),
            companion = AuraCompanionActions(
                onEnabled = { enabled ->
                    AuraPreferences.setCompanionEnabled(this, enabled)
                    if (!enabled && companionModeActive) endCompanionMode("Companion Mode was turned off.")
                    applySettingsPreferences()
                    refreshRedesignApp()
                },
                onStart = ::requestStartCompanionMode,
                onTimeout = { timeout ->
                    val seconds = when (timeout) {
                        CompanionTimeout.Seconds15 -> 15
                        CompanionTimeout.Seconds30 -> 30
                        CompanionTimeout.Minute1 -> 60
                        CompanionTimeout.Minutes5 -> 300
                        CompanionTimeout.Never -> 0
                    }
                    AuraPreferences.setCompanionTimeoutSeconds(this, seconds)
                    if (companionModeActive && !companionModePaused) {
                        cancelCompanionTimeout()
                        if (AuraAudioCoordinator.currentOwner() == AuraAudioOwner.COMMAND) scheduleCompanionTimeout()
                    }
                    refreshRedesignApp()
                },
                onEndPhrase = { phrase ->
                    AuraPreferences.setCompanionEndPhrase(this, phrase)
                    refreshRedesignApp()
                },
                onPause = ::pauseCompanionMode,
                onResume = ::resumeCompanionMode,
                onEnd = { endCompanionMode("Conversation ended.") }
            ),
            accessibility = AuraAccessibilityActions(
                onOpenSystemSettings = ::openAccessibilitySettings
            ),
            about = AuraAboutActions(
                onAbout = null,
                onHelp = null,
                onContact = null,
                onTerms = null,
                onPrivacyPolicy = null,
                onFeedback = null
            ),
            screenReading = AuraScreenReadingActions(
                onAction = ::runRedesignScreenRead,
                onFollowUp = ::handleTypedCommand,
                onStop = ::stopRedesignScreenRead,
                onDefaultMode = { mode ->
                    AuraPreferences.setDefaultScreenReadMode(this, mode.toStoredScreenReadMode())
                    refreshRedesignApp()
                },
                onOpenAccessibilitySettings = ::openAccessibilitySettings
            ),
            usageFocus = AuraUsageFocusActions(
                onOpenUsageAccess = ::openUsageAccessSettings,
                onFocusModeEnabled = { enabled ->
                    usageLimitTool.setFocusModeEnabled(enabled)
                    refreshRedesignApp()
                },
                onSaveWindow = { start, end ->
                    val startMinute = parseUsageTime(start)
                    val endMinute = parseUsageTime(end)
                    if (startMinute == null || endMinute == null) {
                        Toast.makeText(this, "Use 24-hour time like 09:00 and 17:00.", Toast.LENGTH_LONG).show()
                    } else {
                        usageLimitTool.setFocusModeWindow(startMinute, endMinute)
                        refreshRedesignApp()
                    }
                }
            ),
            listActions = createRedesignListActions(),
            onLearnMoreOverlay = null,
            onScreenShown = { destination ->
                if (destination != AuraDestination.ScreenReading) {
                    screenReadGeneration += 1
                    screenReadThread?.interrupt()
                    screenReadThread = null
                    redesignScreenReading = AuraScreenReadingState()
                }
                refreshRedesignApp()
            }
        )
    }

    private fun requestRedesignPermission(permission: PermissionId) {
        when (permission) {
            PermissionId.Microphone -> {
                pendingRedesignMicPermission = true
                microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }

            PermissionId.Overlay -> {
                try {
                    startActivity(AuraOverlayPermission.requestIntent(this))
                } catch (exception: RuntimeException) {
                    Log.e("AuraSettings", "OVERLAY_PERMISSION_SETTINGS_FAILED", exception)
                    Toast.makeText(this, "Open Android Settings and allow Aura to display over other apps.", Toast.LENGTH_LONG).show()
                }
            }
            PermissionId.Accessibility -> openAccessibilitySettings()
            PermissionId.UsageAccess -> openUsageAccessSettings()
        }
    }

    private fun setRedesignOverlayEnabled(enabled: Boolean) {
        if (enabled && !AuraOverlayPermission.has(this)) {
            pendingOverlayEnableAfterPermission = true
            requestRedesignPermission(PermissionId.Overlay)
            return
        }
        pendingOverlayEnableAfterPermission = false
        AuraPreferences.prefs(this).edit()
            .putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, enabled)
            .apply()
        if (enabled || canRunHotwordMode() || companionModeActive) {
            AuraOverlayService.keepAlive(this, audioRequired = canRunHotwordMode() || companionModeActive)
        } else {
            AuraOverlayService.hide(this)
        }
        refreshRedesignApp()
    }

    private fun parseUsageTime(value: String): Int? {
        val parts = value.trim().split(':')
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }

    private fun ScreenReadDefaultMode.toStoredScreenReadMode() = when (this) {
        ScreenReadDefaultMode.Full -> com.auraai.app.commands.ScreenReadMode.FULL
        ScreenReadDefaultMode.MainContent -> com.auraai.app.commands.ScreenReadMode.MAIN_CONTENT
        ScreenReadDefaultMode.Headings -> com.auraai.app.commands.ScreenReadMode.HEADINGS_ONLY
        ScreenReadDefaultMode.Links -> com.auraai.app.commands.ScreenReadMode.LINKS_ONLY
    }

    private fun com.auraai.app.commands.ScreenReadMode.toRedesignScreenReadMode() = when (this) {
        com.auraai.app.commands.ScreenReadMode.FULL -> ScreenReadDefaultMode.Full
        com.auraai.app.commands.ScreenReadMode.MAIN_CONTENT -> ScreenReadDefaultMode.MainContent
        com.auraai.app.commands.ScreenReadMode.HEADINGS_ONLY -> ScreenReadDefaultMode.Headings
        com.auraai.app.commands.ScreenReadMode.LINKS_ONLY -> ScreenReadDefaultMode.Links
    }

    private fun showUnavailableDocument(title: String) {
        redesignDialog = AuraFormDialogSpec(
            title = title,
            message = "$title information is not configured in this build.",
            confirmLabel = "Got it",
            cancelLabel = null,
            onConfirm = {}
        )
    }

    private fun isAuraVoiceInteractionRegistered(): Boolean {
        val voiceServiceIntent = Intent(VoiceInteractionService.SERVICE_INTERFACE)
            .setPackage(packageName)
        val sessionServiceIntent = Intent("android.service.voice.VoiceInteractionSessionService")
            .setPackage(packageName)
        val hasVoiceService = packageManager.queryIntentServices(
            voiceServiceIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        ).any { it.serviceInfo.name == com.auraai.app.assistant.AuraVoiceInteractionService::class.java.name }
        val hasSessionService = packageManager.queryIntentServices(
            sessionServiceIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        ).any { it.serviceInfo.name == com.auraai.app.assistant.AuraVoiceInteractionSessionService::class.java.name }
        return hasVoiceService && hasSessionService
    }

    private fun isAuraVoiceInteractionActive(): Boolean =
        isAuraVoiceInteractionRegistered() &&
            VoiceInteractionService.isActiveService(
                this,
                ComponentName(this, com.auraai.app.assistant.AuraVoiceInteractionService::class.java)
            )

    private fun canRequestDefaultAssistant(): Boolean {
        if (!isAuraVoiceInteractionRegistered()) return false
        val roleAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getSystemService(RoleManager::class.java)?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true
        } else {
            false
        }
        return roleAvailable ||
            packageManager.resolveActivity(
                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
                PackageManager.MATCH_DEFAULT_ONLY
            ) != null
    }

    private fun requestDefaultAssistantSelection() {
        if (!isAuraVoiceInteractionRegistered()) {
            Toast.makeText(this, "Aura's Android assistant service is unavailable in this build.", Toast.LENGTH_LONG).show()
            refreshRedesignApp()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                    refreshRedesignApp()
                    Toast.makeText(this, "Android already has Aura selected as the assistant.", Toast.LENGTH_LONG).show()
                    return
                }
                assistantRoleSelectionLauncher.launch(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                )
                return
            }
        }

        val settingsIntent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
        if (packageManager.resolveActivity(settingsIntent, PackageManager.MATCH_DEFAULT_ONLY) == null) {
            Toast.makeText(
                this,
                "This Android version does not expose a supported assistant-selection screen.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        assistantRoleSelectionLauncher.launch(settingsIntent)
    }

    private fun refreshRedesignApp() {
        if (!::auraAutomationRepository.isInitialized || !::auraMemoryRepository.isInitialized) return

        val overlayPermission = if (AuraOverlayPermission.has(this)) {
            PermissionStatus.Granted
        } else {
            PermissionStatus.NotGranted
        }
        val microphoneGranted =
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val accessibilityEnabled = AuraAccessibilityService.isEnabled(this)
        val usageAccessEnabled = screenTimeTool.isUsageAccessEnabled()
        val accessibilityState = when {
            !accessibilityEnabled -> AccessibilityServiceState.Disabled
            AuraAccessibilityService.get() == null -> AccessibilityServiceState.EnabledDisconnected
            else -> AccessibilityServiceState.Enabled
        }
        val hotwordEnabled = AuraPreferences.isHotwordEnabled(this)
        val assistantServiceRegistered = isAuraVoiceInteractionRegistered()
        val defaultAssistantActive = assistantServiceRegistered && isAuraVoiceInteractionActive()
        val assistantSelectionAvailable = assistantServiceRegistered && canRequestDefaultAssistant()
        val activeMethod = AuraPreferences.prefs(this)
            .getString(AuraPreferences.KEY_SELECTED_ACTIVATION_METHOD, null)
            ?.let { saved -> runCatching { ActivationMethod.valueOf(saved) }.getOrNull() }
            ?: if (hotwordEnabled) ActivationMethod.Hotword else ActivationMethod.TapToTalk
        val companionTimeout = when (AuraPreferences.getCompanionTimeoutSeconds(this)) {
            15 -> CompanionTimeout.Seconds15
            60 -> CompanionTimeout.Minute1
            300 -> CompanionTimeout.Minutes5
            0 -> CompanionTimeout.Never
            else -> CompanionTimeout.Seconds30
        }
        val focusSettings = usageLimitTool.getFocusModeSettings()
        val currentTime = LocalTime.now()
        val currentMinuteOfDay = currentTime.hour * 60 + currentTime.minute
        val memoryLoadFailed = memoryListResult is MemoryResult.Failure
        val memories = (memoryListResult as? MemoryResult.Success)?.value.orEmpty()
        val automationLoad = runCatching { auraAutomationRepository.list() }
        automationLoad.exceptionOrNull()?.let { Log.e("AuraRedesign", "AUTOMATIONS_LOAD_FAILED", it) }
        val automations = automationLoad.getOrNull().orEmpty()
        val appearance = AuraAppearance(
            themeMode = when (AuraPreferences.getTheme(this)) {
                AuraTheme.LIGHT -> RedesignThemeMode.Light
                AuraTheme.DARK -> RedesignThemeMode.Dark
                AuraTheme.SYSTEM -> RedesignThemeMode.System
            },
            edgeGlow = AuraPreferences.getEdgeGlow(this),
            overlayTransparency = AuraPreferences.getOverlayTransparency(this),
            textScale = AuraPreferences.getAppearanceTextScale(this),
            reducedMotion = AuraPreferences.isReducedMotion(this),
            highContrast = AuraPreferences.isHighContrast(this)
        )
        val activationDetail = when {
            !microphoneGranted && activeMethod == ActivationMethod.Hotword ->
                "Microphone access is needed for Hey Aura."
            !AuraOverlayPermission.has(this) ->
                "Allow Display over other apps so Aura can appear when summoned."
            hotwordEnabled && AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.HOTWORD_LISTENING ->
                "Hey Aura is listening for your wake phrase."
            else -> "Aura is ready with ${activationLabel(activeMethod)}."
        }
        val readiness = when {
            (!microphoneGranted && activeMethod == ActivationMethod.Hotword) ||
                !AuraOverlayPermission.has(this) -> AuraReadiness.NeedsSetup
            companionModePaused -> AuraReadiness.Paused
            else -> AuraReadiness.Ready
        }
        val listedMemories = if (!AuraPreferences.isMemoryEnabled(this)) emptyList() else memories
        val personalMemoryCount = listedMemories.count {
            it.category.equals("personal", ignoreCase = true) ||
                it.category.equals("preference", ignoreCase = true) ||
                it.category.equals("goal", ignoreCase = true)
        }
        val savedAutomationItems = automations.map { automation ->
            AuraListItem(
                id = automation.id.toString(),
                title = automation.name,
                subtitle = automation.triggerPhrase,
                meta = "${automation.executionCount} runs · " +
                    (automation.lastExecutedAt?.let { java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it)) } ?: "Never run"),
                enabled = automation.enabled
            )
        }
        val memoryItems = listedMemories.map { memory ->
            AuraListItem(
                id = memory.id.toString(),
                title = memory.content,
                subtitle = memory.category,
                meta = java.text.DateFormat.getDateInstance().format(java.util.Date(memory.updatedAt))
            )
        }
        val privacyItem = AuraListItem(
            id = "memory-enabled",
            title = "Use local memory",
            subtitle = "Memories remain on this device and are separate from chat history.",
            enabled = AuraPreferences.isMemoryEnabled(this)
        )
        val loadedLists = redesignLists.toMutableMap()
        loadedLists[AuraDestination.MemorySaved] = if (!memoryListLoaded) {
            AuraListState.Loading
        } else if (memoryLoadFailed) {
            AuraListState.Error("Saved information could not be loaded.")
        } else if (!AuraPreferences.isMemoryEnabled(this)) {
            AuraListState.Empty("Local memory is turned off.")
        } else if (memoryItems.isEmpty()) {
            AuraListState.Empty("No saved information yet.")
        } else {
            AuraListState.Items(memoryItems)
        }
        loadedLists[AuraDestination.MemoryPersonalContext] = if (!memoryListLoaded) {
            AuraListState.Loading
        } else if (memoryLoadFailed) {
            AuraListState.Error("Personal context could not be loaded.")
        } else if (!AuraPreferences.isMemoryEnabled(this)) {
            AuraListState.Empty("Local memory is turned off.")
        } else {
            val personal = memoryItems.filter { item ->
                item.subtitle.equals("personal", ignoreCase = true) ||
                    item.subtitle.equals("preference", ignoreCase = true) ||
                    item.subtitle.equals("goal", ignoreCase = true)
            }
            if (personal.isEmpty()) AuraListState.Empty("No personal context has been saved.")
            else AuraListState.Items(personal)
        }
        loadedLists[AuraDestination.MemoryPrivacy] = if (!memoryListLoaded) {
            AuraListState.Loading
        } else if (memoryLoadFailed) {
            AuraListState.Error("Memory privacy settings could not be loaded.")
        } else {
            AuraListState.Items(listOf(privacyItem))
        }
        loadedLists[AuraDestination.AutomationRoutines] = if (automationLoad.isFailure) {
            AuraListState.Error("Custom routines could not be loaded.")
        } else if (savedAutomationItems.isEmpty()) {
            AuraListState.Empty("No custom routines yet.")
        } else {
            AuraListState.Items(savedAutomationItems)
        }
        loadedLists[AuraDestination.AutomationTriggers] = if (automationLoad.isFailure) {
            AuraListState.Error("Trigger phrases could not be loaded.")
        } else if (savedAutomationItems.isEmpty()) {
            AuraListState.Empty("No trigger phrases yet.")
        } else {
            AuraListState.Items(savedAutomationItems.map { it.copy(title = it.subtitle ?: it.title, subtitle = it.title) })
        }
        loadedLists[AuraDestination.AutomationHistory] = if (automationLoad.isFailure) {
            AuraListState.Error("Automation history could not be loaded.")
        } else {
            automations.filter { it.lastExecutedAt != null }
                .sortedByDescending { it.lastExecutedAt }
                .map { automation ->
                AuraListItem(
                    id = automation.id.toString(),
                    title = automation.name,
                    subtitle = automation.triggerPhrase,
                    meta = automation.lastExecutedAt?.let {
                        java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it))
                    }
                )
                }.let { if (it.isEmpty()) AuraListState.Empty("No completed automation runs yet.") else AuraListState.Items(it) }
        }
        loadedLists[AuraDestination.FollowThrough] = pendingTasksListState
        loadedLists[AuraDestination.CompletedTasks] = completedTasksListState
        redesignLists = loadedLists
        val permissions = listOf(
            PermissionItem(PermissionId.Microphone, if (microphoneGranted) PermissionStatus.Granted else PermissionStatus.NotGranted),
            PermissionItem(PermissionId.Overlay, overlayPermission),
            PermissionItem(
                PermissionId.Accessibility,
                when (accessibilityState) {
                    AccessibilityServiceState.Enabled -> PermissionStatus.Granted
                    AccessibilityServiceState.EnabledDisconnected -> PermissionStatus.NeedsAttention
                    AccessibilityServiceState.Unavailable -> PermissionStatus.Unavailable
                    else -> PermissionStatus.NotGranted
                }
            ),
            PermissionItem(PermissionId.UsageAccess, if (usageAccessEnabled) PermissionStatus.Granted else PermissionStatus.NotGranted)
        )
        val overlayEnabled = AuraPreferences.prefs(this)
            .getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false)
        redesignAppModel = AuraAppModel(
            appearance = appearance,
            onboardingComplete = AuraPreferences.isOnboardingComplete(this),
            permissions = permissions,
            activationAvailable = buildSet {
                add(ActivationMethod.Hotword)
                add(ActivationMethod.TapToTalk)
            },
            activationSelected = activeMethod,
            controlCentre = AuraControlCentreState(
                readiness = readiness,
                readinessDetail = activationDetail,
                rows = mapOf(
                    AuraDestination.VoiceActivation to AuraRowInfo(activationLabel(activeMethod)),
                    AuraDestination.Appearance to AuraRowInfo(appearance.themeMode.name),
                    AuraDestination.Permissions to AuraRowInfo(
                        if (permissions.all { it.status == PermissionStatus.Granted }) "All granted" else "Setup needed",
                        permissions.all { it.status == PermissionStatus.Granted }
                    ),
                    AuraDestination.Companion to AuraRowInfo(
                        if (companionModeActive) "Active" else if (AuraPreferences.isCompanionEnabled(this)) "Enabled" else "Off",
                        companionModeActive
                    ),
                    AuraDestination.Memory to AuraRowInfo(
                        if (memoryListLoaded && memoryListResult is MemoryResult.Success) "${memories.size} saved" else null
                    ),
                    AuraDestination.Automations to AuraRowInfo(
                        if (automationLoad.isSuccess) "${automations.size} routines" else null
                    ),
                    AuraDestination.FollowThrough to AuraRowInfo(
                        (pendingTasksListState as? AuraListState.Items)?.items?.size?.let { "$it pending" }
                    ),
                    AuraDestination.Accessibility to AuraRowInfo(
                        if (accessibilityEnabled) "Enabled" else "Off",
                        accessibilityEnabled
                    ),
                    AuraDestination.Overlay to AuraRowInfo(
                        if (overlayEnabled) "Available" else "Off",
                        overlayEnabled
                    ),
                    AuraDestination.UsageFocus to AuraRowInfo(
                        if (focusSettings.enabled) "On" else "Off",
                        focusSettings.enabled
                    )
                )
            ),
            voice = AuraVoiceSettingsState(
                activeMethod = activeMethod,
                availableMethods = buildSet {
                    add(ActivationMethod.Hotword)
                    add(ActivationMethod.TapToTalk)
                },
                hotwordEnabled = hotwordEnabled,
                hotwordStatus = when {
                    !hotwordEnabled -> HotwordStatus.NotListening
                    !microphoneGranted || AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.UNAVAILABLE -> HotwordStatus.Unavailable
                    AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.HOTWORD_LISTENING -> HotwordStatus.Listening
                    else -> HotwordStatus.NotListening
                },
                voiceResponseOptions = listOf("Spoken", "Muted"),
                voiceResponseIndex = if (AuraPreferences.prefs(this).getBoolean(AuraPreferences.KEY_SPEECH_MUTED, false)) 1 else 0,
                canTestVoice = true,
                defaultAssistantActive = defaultAssistantActive,
                canRequestDefaultAssistant = assistantSelectionAvailable,
                defaultAssistantUnavailableReason = when {
                    !assistantServiceRegistered -> "The native Android assistant service is not registered."
                    !assistantSelectionAvailable -> "This device does not expose a supported assistant-selection route."
                    else -> null
                }
            ),
            companion = AuraCompanionState(
                enabled = AuraPreferences.isCompanionEnabled(this),
                runtime = when {
                    !companionModeActive -> CompanionRuntime.Inactive
                    companionModePaused -> CompanionRuntime.Paused
                    else -> CompanionRuntime.Active
                },
                timeout = companionTimeout,
                autoResume = false,
                endPhrase = AuraPreferences.getCompanionEndPhrase(this)
            ),
            accessibility = AuraAccessibilityState(accessibilityState),
            overlayPermission = overlayPermission,
            overlayEnabled = overlayEnabled,
            usageFocus = AuraUsageFocusState(
                usageAccess = if (usageAccessEnabled) PermissionStatus.Granted else PermissionStatus.NotGranted,
                focusModeEnabled = focusSettings.enabled,
                focusModeActive = usageLimitTool.isFocusModeActive(currentMinuteOfDay),
                startTime = focusSettings.startMinutes?.let(::formatMinutesOfDay).orEmpty(),
                endTime = focusSettings.endMinutes?.let(::formatMinutesOfDay).orEmpty()
            ),
            memoryHub = AuraMemoryHubState(
                personalContext = if (!memoryListLoaded || memoryLoadFailed) null else
                    personalMemoryCount.takeIf { it > 0 }?.let { "$it saved" },
                saved = if (memoryListLoaded && memoryListResult is MemoryResult.Success) "${listedMemories.size} saved" else null,
                privacy = if (AuraPreferences.isMemoryEnabled(this)) "On-device memory is on" else "Off"
            ),
            automationsHub = AuraAutomationsHubState(
                triggers = if (automationLoad.isSuccess) "${automations.size} trigger phrases" else null,
                routines = if (automationLoad.isSuccess) "${automations.size} routines" else null,
                history = if (automationLoad.isSuccess) "${automations.count { it.lastExecutedAt != null }} completed runs" else null
            ),
            lists = loadedLists,
            about = AuraAboutState(
                versionName = runCatching {
                    packageManager.getPackageInfo(packageName, 0).versionName
                }.getOrNull()
            ),
            screenReading = redesignScreenReading.copy(
                defaultMode = AuraPreferences.getDefaultScreenReadMode(this).toRedesignScreenReadMode()
            )
        )
    }

    private fun activationLabel(method: ActivationMethod?): String = when (method) {
        ActivationMethod.Hotword -> "Hey Aura"
        ActivationMethod.TapToTalk -> "Tap to Talk"
        null -> "No activation method"
    }

    private fun taskToListItem(task: AuraTask): AuraListItem {
        val due = task.dueAt?.let {
            java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it))
        }
        val supportingText = task.description ?: task.sourceContext
        return AuraListItem(
            id = task.id,
            title = task.title,
            subtitle = supportingText?.take(160) ?: "Source: ${task.source}",
            meta = listOfNotNull(task.source, due?.let { "Due $it" }).joinToString(" · ")
        )
    }

    private fun createRedesignListActions(): Map<AuraDestination, AuraListActions> {
        val memoryMenus = listOf(
            AuraItemMenu("Edit") { id -> editRedesignMemory(id) },
            AuraItemMenu("Forget", destructive = true) { id -> confirmForgetRedesignMemory(id) }
        )
        val automationMenus = listOf(
            AuraItemMenu("Edit") { id -> editRedesignAutomation(id) },
            AuraItemMenu("Delete", destructive = true) { id -> confirmDeleteRedesignAutomation(id) }
        )
        val pendingTaskMenus = listOf(
            AuraItemMenu("Edit task") { id -> editFollowThroughTask(id) },
            AuraItemMenu("Mark complete") { id -> updateFollowThroughTaskStatus(id, AuraTaskStatus.COMPLETED) },
            AuraItemMenu("Dismiss", destructive = true) { id -> updateFollowThroughTaskStatus(id, AuraTaskStatus.DISMISSED) },
            AuraItemMenu("Delete", destructive = true) { id -> confirmDeleteFollowThroughTask(id) }
        )
        val completedTaskMenus = listOf(
            AuraItemMenu("Reopen task") { id -> updateFollowThroughTaskStatus(id, AuraTaskStatus.PENDING) },
            AuraItemMenu("Dismiss", destructive = true) { id -> updateFollowThroughTaskStatus(id, AuraTaskStatus.DISMISSED) },
            AuraItemMenu("Delete", destructive = true) { id -> confirmDeleteFollowThroughTask(id) }
        )
        val memoryLists = listOf(AuraDestination.MemorySaved, AuraDestination.MemoryPersonalContext)
        val automationLists = listOf(AuraDestination.AutomationTriggers, AuraDestination.AutomationRoutines)
        return buildMap {
            memoryLists.forEach { destination ->
                put(
                    destination,
                    AuraListActions(
                        onItemClick = ::editRedesignMemory,
                        menu = memoryMenus,
                        addLabel = "Save information",
                        onAdd = { showRedesignMemoryEditor(null, destination == AuraDestination.MemoryPersonalContext) },
                        onRetry = ::refreshRedesignApp
                    )
                )
            }
            put(
                AuraDestination.MemoryPrivacy,
                AuraListActions(
                    onToggle = { id, enabled ->
                        if (id == "memory-enabled") {
                            AuraPreferences.setMemoryEnabled(this@MainActivity, enabled)
                            loadAuraMemories()
                            refreshRedesignApp()
                        }
                    },
                    menu = listOf(AuraItemMenu("Clear all memories", destructive = true) { confirmClearRedesignMemories() }),
                    onRetry = ::refreshRedesignApp
                )
            )
            automationLists.forEach { destination ->
                put(
                    destination,
                    AuraListActions(
                        onItemClick = ::editRedesignAutomation,
                        onToggle = { id, enabled ->
                            val changed = id.toLongOrNull()?.let { auraAutomationService.setEnabled(it, enabled) } ?: false
                            if (!changed) Toast.makeText(this@MainActivity, "That automation could not be updated.", Toast.LENGTH_SHORT).show()
                            refreshRedesignApp()
                        },
                        menu = automationMenus,
                        addLabel = "Create routine",
                        onAdd = { showRedesignAutomationEditor(null) },
                        onRetry = ::refreshRedesignApp
                    )
                )
            }
            put(AuraDestination.AutomationHistory, AuraListActions(onRetry = ::refreshRedesignApp))
            put(
                AuraDestination.FollowThrough,
                AuraListActions(
                    onItemClick = ::showFollowThroughTaskDetails,
                    menu = pendingTaskMenus,
                    addLabel = "Create task",
                    onAdd = { showFollowThroughTaskEditor(null) },
                    onRetry = ::refreshRedesignApp
                )
            )
            put(
                AuraDestination.CompletedTasks,
                AuraListActions(
                    onItemClick = ::showFollowThroughTaskDetails,
                    menu = completedTaskMenus,
                    onRetry = ::refreshRedesignApp
                )
            )
        }
    }

    private fun showTaskClarification(input: String, clarification: TaskSuggestion.NeedsClarification) {
        redesignDialog = AuraFormDialogSpec(
            title = "Clarify task details",
            message = clarification.message,
            fields = listOf(
                AuraFormDialogField("Task title", clarification.title.orEmpty(), "What needs follow-through?"),
                AuraFormDialogField("Due date/time (optional)", "", "yyyy-MM-dd HH:mm")
            ),
            confirmLabel = "Review and save",
            onConfirm = { values ->
                val title = values.getOrNull(0).orEmpty().trim()
                val dueInput = values.getOrNull(1).orEmpty()
                val dueAt = parseTaskTime(dueInput)
                if (dueInput.isNotBlank() && dueAt == null) {
                    Toast.makeText(this, "Use a valid local date and time: yyyy-MM-dd HH:mm.", Toast.LENGTH_LONG).show()
                    return@AuraFormDialogSpec
                }
                auraTaskService.createAsync(
                    NewAuraTask(
                        title = title,
                        dueAt = dueAt,
                        source = "Aura voice/text command",
                        sourceContext = input
                    )
                ) { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                            is TaskOperation.Success -> {
                                if (result.value.alreadyExisted) {
                                    Toast.makeText(this, "An identical pending task already exists.", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(this, "Task saved. You can add a reminder from the task details.", Toast.LENGTH_LONG).show()
                                }
                                loadFollowThroughTasks()
                            }
                        }
                    }
                }
            }
        )
    }

    private fun showFollowThroughTaskEditor(
        existing: AuraTask?,
        suggestion: NewAuraTask? = null
    ) {
        val initialTitle = existing?.title ?: suggestion?.title.orEmpty()
        val initialDescription = existing?.description ?: suggestion?.description.orEmpty()
        val initialDue = existing?.dueAt ?: suggestion?.dueAt
        val initialReminder = existing?.reminderAt ?: suggestion?.reminderAt
        val source = existing?.source ?: suggestion?.source ?: "manual entry"
        val sourceContext = existing?.sourceContext ?: suggestion?.sourceContext
        redesignDialog = AuraFormDialogSpec(
            title = when {
                existing != null -> "Edit task"
                suggestion != null -> "Review task suggestion"
                else -> "Create task"
            },
            message = buildString {
                append("Source: ")
                append(source)
                sourceContext?.let { append("\n\nSupporting context: "); append(it) }
                append("\n\nReminder delivery may be delayed by Android.")
            },
            fields = listOf(
                AuraFormDialogField("Task title", initialTitle, "What needs follow-through?"),
                AuraFormDialogField("Description (optional)", initialDescription, "Additional details", multiline = true),
                AuraFormDialogField("Due date/time (optional)", formatTaskTime(initialDue), "yyyy-MM-dd HH:mm"),
                AuraFormDialogField("Reminder time (optional)", formatTaskTime(initialReminder), "yyyy-MM-dd HH:mm")
            ),
            confirmLabel = if (existing == null) "Save task" else "Update task",
            onConfirm = { values ->
                val title = values.getOrNull(0).orEmpty().trim()
                val description = values.getOrNull(1).orEmpty().trim().ifBlank { null }
                val dueAt = parseTaskTime(values.getOrNull(2).orEmpty())
                val reminderAt = parseTaskTime(values.getOrNull(3).orEmpty())
                if (values.getOrNull(2).orEmpty().isNotBlank() && dueAt == null) {
                    Toast.makeText(this, "Use a valid local date and time: yyyy-MM-dd HH:mm.", Toast.LENGTH_LONG).show()
                    return@AuraFormDialogSpec
                }
                if (values.getOrNull(3).orEmpty().isNotBlank() && reminderAt == null) {
                    Toast.makeText(this, "Use a valid local date and time: yyyy-MM-dd HH:mm.", Toast.LENGTH_LONG).show()
                    return@AuraFormDialogSpec
                }
                if (existing == null) {
                    auraTaskService.createAsync(
                        NewAuraTask(
                            title = title,
                            description = description,
                            dueAt = dueAt,
                            source = source,
                            sourceContext = sourceContext,
                            reminderAt = reminderAt
                        )
                    ) { result ->
                        runOnUiThread {
                            if (isDestroyedForAura) return@runOnUiThread
                            when (result) {
                                is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                                is TaskOperation.Success -> {
                                    if (result.value.alreadyExisted) {
                                        Toast.makeText(this, "An identical pending task already exists.", Toast.LENGTH_LONG).show()
                                    } else {
                                        scheduleTaskReminder(result.value.task)
                                    }
                                    loadFollowThroughTasks()
                                }
                            }
                        }
                    }
                } else {
                    val updated = existing.copy(
                        title = title,
                        description = description,
                        dueAt = dueAt,
                        reminderAt = reminderAt
                    )
                    auraTaskService.updateAsync(updated) { result ->
                        runOnUiThread {
                            if (isDestroyedForAura) return@runOnUiThread
                            when (result) {
                                is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                                is TaskOperation.Success -> {
                                    if (result.value) scheduleTaskReminder(updated)
                                    else Toast.makeText(this, "That task no longer exists.", Toast.LENGTH_LONG).show()
                                    loadFollowThroughTasks()
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    private fun showFollowThroughTaskDetails(id: String) {
        auraTaskService.findAsync(id) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                    is TaskOperation.Success -> result.value?.let(::showFollowThroughTaskEditor)
                        ?: Toast.makeText(this, "That task no longer exists.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun editFollowThroughTask(id: String) = showFollowThroughTaskDetails(id)

    private fun confirmDeleteFollowThroughTask(id: String) {
        redesignDialog = AuraFormDialogSpec(
            title = "Delete this task?",
            message = "This permanently removes the task and its reminder from this device.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                auraTaskService.deleteAsync(id) { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                            is TaskOperation.Success -> {
                                if (result.value) {
                                    auraTaskReminderScheduler.cancel(id)
                                } else {
                                    Toast.makeText(this, "That task no longer exists.", Toast.LENGTH_SHORT).show()
                                }
                                loadFollowThroughTasks()
                            }
                        }
                    }
                }
            }
        )
    }

    private fun updateFollowThroughTaskStatus(id: String, status: AuraTaskStatus) {
        auraTaskService.findAsync(id) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is TaskOperation.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                    is TaskOperation.Success -> {
                        val task = result.value ?: run {
                            Toast.makeText(this, "That task no longer exists.", Toast.LENGTH_SHORT).show()
                            loadFollowThroughTasks()
                            return@runOnUiThread
                        }
                        auraTaskService.updateAsync(
                            task.copy(status = status, reminderAt = if (status == AuraTaskStatus.PENDING) task.reminderAt else null)
                        ) { update ->
                            runOnUiThread {
                                if (isDestroyedForAura) return@runOnUiThread
                                when (update) {
                                    is TaskOperation.Failure -> Toast.makeText(this, update.message, Toast.LENGTH_LONG).show()
                                    is TaskOperation.Success -> {
                                        if (update.value) auraTaskReminderScheduler.cancel(id)
                                        loadFollowThroughTasks()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun formatTaskTime(timestamp: Long?): String = timestamp?.let {
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT))
    }.orEmpty()

    private fun parseTaskTime(value: String): Long? {
        if (value.isBlank()) return null
        return try {
            LocalDateTime.parse(value.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun scheduleTaskReminder(task: AuraTask) {
        when (auraTaskReminderScheduler.schedule(task)) {
            ReminderScheduleResult.SCHEDULED,
            ReminderScheduleResult.CANCELLED,
            ReminderScheduleResult.NOT_CONFIGURED -> Unit
            ReminderScheduleResult.PERMISSION_REQUIRED -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                    !pendingTaskNotificationPermission
                ) {
                    pendingTaskNotificationPermission = true
                    taskNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Toast.makeText(this, "Enable Aura notifications in Android Settings to receive task reminders.", Toast.LENGTH_LONG).show()
                }
            }
            ReminderScheduleResult.INVALID_TIME ->
                Toast.makeText(this, "The reminder time has passed. Edit the task to choose a future time.", Toast.LENGTH_LONG).show()
            ReminderScheduleResult.UNAVAILABLE ->
                Toast.makeText(this, "Android could not schedule the reminder. The task is saved without a scheduled alert.", Toast.LENGTH_LONG).show()
        }
    }

    private fun schedulePendingTaskReminders() {
        if (!::auraTaskService.isInitialized || !::auraTaskReminderScheduler.isInitialized) return
        auraTaskService.listAsync(AuraTaskStatus.PENDING) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is TaskOperation.Failure ->
                        Log.e("AuraTasks", "TASK_REMINDERS_LOAD_FAILED: ${result.message}")
                    is TaskOperation.Success -> result.value.forEach { task ->
                        if (task.reminderAt != null && task.reminderAt > System.currentTimeMillis()) {
                            val scheduled = auraTaskReminderScheduler.schedule(task)
                            if (scheduled == ReminderScheduleResult.UNAVAILABLE) {
                                Log.e("AuraTasks", "TASK_REMINDER_SCHEDULE_FAILED task=${task.id}")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadFollowThroughTasks() {
        if (!::auraTaskService.isInitialized || isDestroyedForAura) return
        val generation = ++taskLoadGeneration
        auraTaskService.listAsync(AuraTaskStatus.PENDING) { result ->
            runOnUiThread {
                if (isDestroyedForAura || generation != taskLoadGeneration) return@runOnUiThread
                pendingTasksListState = taskListState(result, "No pending tasks. Create one or use “task: …” in a command to review a suggestion.")
                refreshRedesignApp()
            }
        }
        auraTaskService.listAsync(AuraTaskStatus.COMPLETED) { result ->
            runOnUiThread {
                if (isDestroyedForAura || generation != taskLoadGeneration) return@runOnUiThread
                completedTasksListState = taskListState(result, "Completed tasks will appear here.")
                refreshRedesignApp()
            }
        }
    }

    private fun taskListState(
        result: TaskOperation<List<AuraTask>>,
        emptyMessage: String
    ): AuraListState = when (result) {
        is TaskOperation.Failure -> AuraListState.Error(result.message)
        is TaskOperation.Success -> result.value
            .map(::taskToListItem)
            .let { if (it.isEmpty()) AuraListState.Empty(emptyMessage) else AuraListState.Items(it) }
    }

    private fun loadAuraMemories() {
        if (!::auraMemoryService.isInitialized || isDestroyedForAura) return
        val generation = ++memoryLoadGeneration
        auraMemoryService.listAsync { result ->
            runOnUiThread {
                if (isDestroyedForAura || generation != memoryLoadGeneration) return@runOnUiThread
                memoryListResult = result
                memoryListLoaded = true
                if (result is MemoryResult.Failure) {
                    Log.e("AuraRedesign", "MEMORIES_LOAD_FAILED: ${result.message}")
                }
                refreshRedesignApp()
            }
        }
    }

    private fun showRedesignMemoryEditor(memory: AuraMemory?, personalContext: Boolean = false) {
        redesignDialog = AuraFormDialogSpec(
            title = if (memory == null) "Save information" else "Edit saved information",
            fields = listOf(
                AuraFormDialogField(
                    label = "Information to remember",
                    value = memory?.content.orEmpty(),
                    placeholder = "Enter information",
                    multiline = true
                )
            ),
            confirmLabel = if (memory == null) "Save" else "Update",
            onConfirm = { values ->
                val content = values.firstOrNull().orEmpty().trim()
                val onResult: (MemoryResult<*>) -> Unit = { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is MemoryResult.Success<*> -> {
                                loadAuraMemories()
                                refreshRedesignApp()
                            }
                            is MemoryResult.Disabled ->
                                Toast.makeText(this, "Turn on local memory before saving or editing information.", Toast.LENGTH_LONG).show()
                            is MemoryResult.Failure ->
                                Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                if (memory == null) {
                    auraMemoryService.createAsync(
                        content = content,
                        source = "settings",
                        category = if (personalContext) "personal" else "saved",
                        callback = onResult
                    )
                } else {
                    auraMemoryService.editAsync(memory.id, content, memory.category, onResult)
                }
            }
        )
    }

    private fun editRedesignMemory(id: String) {
        val memoryId = id.toLongOrNull() ?: return
        auraMemoryService.getAsync(memoryId) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is MemoryResult.Success -> result.value?.let { showRedesignMemoryEditor(it) }
                        ?: Toast.makeText(this, "That memory no longer exists.", Toast.LENGTH_SHORT).show()
                    is MemoryResult.Disabled -> Toast.makeText(this, "Turn on local memory to edit saved information.", Toast.LENGTH_LONG).show()
                    is MemoryResult.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun confirmForgetRedesignMemory(id: String) {
        val memoryId = id.toLongOrNull() ?: return
        redesignDialog = AuraFormDialogSpec(
            title = "Forget this information?",
            message = "This permanently removes the saved item from this device.",
            confirmLabel = "Forget",
            destructive = true,
            onConfirm = {
                auraMemoryService.deleteAsync(memoryId) { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is MemoryResult.Success -> {
                                if (!result.value) Toast.makeText(this, "That memory no longer exists.", Toast.LENGTH_SHORT).show()
                                loadAuraMemories()
                            }
                            is MemoryResult.Disabled -> Toast.makeText(this, "Turn on local memory to remove saved information.", Toast.LENGTH_LONG).show()
                            is MemoryResult.Failure -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    private fun confirmClearRedesignMemories() {
        redesignDialog = AuraFormDialogSpec(
            title = "Clear local memories?",
            message = "This permanently deletes every saved memory from this device.",
            confirmLabel = "Clear all",
            destructive = true,
            onConfirm = {
                auraMemoryService.clearAsync { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is MemoryResult.Success -> {
                                Toast.makeText(this, "Cleared ${result.value} saved items.", Toast.LENGTH_SHORT).show()
                                loadAuraMemories()
                            }
                            is MemoryResult.Disabled ->
                                Toast.makeText(this, "Turn on local memory before clearing saved information.", Toast.LENGTH_LONG).show()
                            is MemoryResult.Failure -> {
                                Log.e("AuraRedesign", "MEMORIES_CLEAR_FAILED: ${result.message}")
                                Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        )
    }

    private fun editRedesignAutomation(id: String) {
        val automation = id.toLongOrNull()?.let(auraAutomationRepository::findById)
        if (automation == null) {
            Toast.makeText(this, "That automation no longer exists.", Toast.LENGTH_SHORT).show()
            refreshRedesignApp()
            return
        }
        showRedesignAutomationEditor(automation)
    }

    private fun showRedesignAutomationEditor(automation: AuraAutomation?) {
        val encodedActions = JSONArray().apply {
            automation?.actions.orEmpty().forEach { action ->
                put(JSONObject().apply {
                    put("toolName", action.toolName)
                    put("arguments", JSONObject(action.arguments))
                })
            }
        }.toString()
        redesignDialog = AuraFormDialogSpec(
            title = if (automation == null) "Create routine" else "Edit routine",
            message = "Routines run registered offline tools. Use a JSON array of toolName and arguments objects.",
            fields = listOf(
                AuraFormDialogField("Routine name", automation?.name.orEmpty(), "Name"),
                AuraFormDialogField("Trigger phrase", automation?.triggerPhrase.orEmpty(), "Phrase"),
                AuraFormDialogField("Actions JSON", encodedActions, "JSON array", multiline = true)
            ),
            confirmLabel = if (automation == null) "Create" else "Save",
            onConfirm = { values ->
                val parsed = parseRedesignAutomationActions(values.getOrElse(2) { "" })
                if (parsed == null) {
                    Toast.makeText(this, "Enter a valid JSON array of registered tools and arguments.", Toast.LENGTH_LONG).show()
                    return@AuraFormDialogSpec
                }
                val request = NewAuraAutomation(
                    values.getOrElse(0) { "" },
                    values.getOrElse(1) { "" },
                    parsed
                )
                val result = if (automation == null) auraAutomationService.create(request)
                else auraAutomationService.update(automation.id, request)
                when (result) {
                    is AutomationResult.Created -> refreshRedesignApp()
                    is AutomationResult.Rejected -> Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                    is AutomationResult.Executed -> Unit
                }
            }
        )
    }

    private fun parseRedesignAutomationActions(encoded: String): List<AutomationAction>? = runCatching {
        val array = JSONArray(encoded)
        require(array.length() in 1..8)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val arguments = item.getJSONObject("arguments").let { json ->
                json.keys().asSequence().associateWith { key ->
                    when (val value = json.get(key)) {
                        is Number -> if (value.toDouble() % 1.0 == 0.0) value.toInt() else value.toDouble()
                        is String -> value
                        is Boolean -> value
                        else -> error("Unsupported automation argument.")
                    }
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

    private fun confirmDeleteRedesignAutomation(id: String) {
        val automation = id.toLongOrNull()?.let(auraAutomationRepository::findById)
        if (automation == null) {
            Toast.makeText(this, "That automation no longer exists.", Toast.LENGTH_SHORT).show()
            refreshRedesignApp()
            return
        }
        redesignDialog = AuraFormDialogSpec(
            title = "Delete routine?",
            message = "${automation.name} · ${automation.triggerPhrase}",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                if (!auraAutomationService.delete(automation.id)) {
                    Toast.makeText(this, "That routine could not be deleted.", Toast.LENGTH_SHORT).show()
                }
                refreshRedesignApp()
            }
        )
    }

    private fun runRedesignScreenRead(action: ScreenReadAction) {
        if (!AuraAccessibilityService.isEnabled(this)) {
            redesignScreenReading = AuraScreenReadingState(
                status = ScreenReadStatus.Blocked,
                detail = "Aura Accessibility is disabled. Enable it to read the current screen."
            )
            refreshRedesignApp()
            return
        }
        val service = AuraAccessibilityService.get()
        if (service == null) {
            redesignScreenReading = AuraScreenReadingState(
                status = ScreenReadStatus.Blocked,
                detail = "Aura Accessibility is enabled in Settings but is not currently connected. Reopen Accessibility settings or restart Aura."
            )
            refreshRedesignApp()
            return
        }
        val mode = when (action) {
            ScreenReadAction.Summarize -> com.auraai.app.commands.ScreenReadMode.FULL
            ScreenReadAction.Explain -> com.auraai.app.commands.ScreenReadMode.MAIN_CONTENT
            ScreenReadAction.KeyPoints -> com.auraai.app.commands.ScreenReadMode.HEADINGS_ONLY
        }
        redesignScreenReading = AuraScreenReadingState(
            status = ScreenReadStatus.Reading,
            busyAction = action
        )
        refreshRedesignApp()
        screenReadGeneration += 1
        val generation = screenReadGeneration
        screenReadThread?.interrupt()
        screenReadThread = Thread({
            try {
                val outcome = service.getScreenContent(mode)
                if (Thread.currentThread().isInterrupted || generation != screenReadGeneration) return@Thread
                when (outcome) {
                    is ScreenReadOutcome.Unavailable -> runOnUiThread {
                        if (generation != screenReadGeneration) return@runOnUiThread
                        screenReadThread = null
                        redesignScreenReading = AuraScreenReadingState(
                            status = ScreenReadStatus.Unavailable,
                            detail = screenReadFailureMessage(outcome.reason)
                        )
                        refreshRedesignApp()
                    }
                    is ScreenReadOutcome.Content -> {
                        val summary = summarizeContent(outcome.text, mode)
                        runOnUiThread {
                            if (generation != screenReadGeneration) return@runOnUiThread
                            screenReadThread = null
                            redesignScreenReading = AuraScreenReadingState(
                                status = ScreenReadStatus.Ready,
                                preview = outcome.text.take(280),
                                summary = summary
                            )
                            refreshRedesignApp()
                            speechTool.speak(summary)
                        }
                    }
                }
            } catch (exception: RuntimeException) {
                Log.e("AuraScreenReading", "SCREEN_READ_FAILED exception=${exception.javaClass.simpleName}")
                runOnUiThread {
                    if (generation != screenReadGeneration) return@runOnUiThread
                    screenReadThread = null
                    redesignScreenReading = AuraScreenReadingState(
                        status = ScreenReadStatus.Unavailable,
                        detail = "I can't access readable content in this app."
                    )
                    refreshRedesignApp()
                }
            }
        }, "AuraScreenRead").also(Thread::start)
    }

    private fun stopRedesignScreenRead() {
        screenReadGeneration += 1
        screenReadThread?.interrupt()
        screenReadThread = null
        speechTool.stop()
        redesignScreenReading = AuraScreenReadingState()
        refreshRedesignApp()
    }

    private fun dismissAuraOverlay() {
        cancelCompanionTimeout()
        companionGeneration++
        companionModeActive = false
        companionModePaused = false
        updateCompanionOverlayState()
        speechTool.stop()
        voiceInputTool.cancelCurrentRecognition()
        AuraAudioCoordinator.setHotwordState(
            if (canRunHotwordMode()) AuraHotwordState.IDLE else AuraHotwordState.DISABLED
        )
        AuraOverlayService.hide(this)
        if (canRunHotwordMode()) requestHotwordRearm("overlay-dismissed")
    }

    private fun applySettingsPreferences() {
        val preferredActivationSource = activationManager.preferredSource()
        Log.d("AuraActivation", "AVAILABLE_SOURCES=${activationManager.availableSources().joinToString { "${it.source}:${it.available}" }} preferred=$preferredActivationSource")
        val themeMode = when (AuraPreferences.getTheme(this)) {
            AuraTheme.DARK -> AuraThemeMode.DARK
            AuraTheme.LIGHT -> AuraThemeMode.LIGHT
            AuraTheme.SYSTEM -> AuraThemeMode.SYSTEM
        }
        val textSize = when (AuraPreferences.getTextSize(this)) {
            AuraTextSize.SMALL -> com.aura.ui.theme.AuraTextSize.SMALL
            AuraTextSize.LARGE -> com.aura.ui.theme.AuraTextSize.LARGE
            else -> com.aura.ui.theme.AuraTextSize.DEFAULT
        }
        AuraRuntime.settings = AuraSettings(themeMode = themeMode, textSize = textSize)
        voiceActivationMode = AuraPreferences.getVoiceActivationMode(this)
        isHotwordEnabled = AuraPreferences.isHotwordEnabled(this)
        Log.i(
            "AuraHotword",
            "HOTWORD_SETTINGS enabled=$isHotwordEnabled mode=$voiceActivationMode microphoneGranted=${ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED}"
        )
        updateCompanionOverlayState()
        if (!AuraPreferences.isCompanionEnabled(this) && companionModeActive) {
            endCompanionMode("Companion Mode is off in Settings.")
        }
        speechTool.setMuted(settingsPrefs.getBoolean(AuraPreferences.KEY_SPEECH_MUTED, false))
        auraScreen.setTapToTalkVisible(true)

        if (!canRunHotwordMode()) {
           Log.d("AuraVoice", "Hotword disabled or microphone permission missing - stopping hotword listener")
            if (companionModeActive) {
                val phase = AuraAudioCoordinator.currentHotwordState()
                if (companionModePaused) AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
                else if (AuraAudioCoordinator.currentOwner() == AuraAudioOwner.NONE &&
                    phase !in setOf(AuraHotwordState.PROCESSING, AuraHotwordState.SPEAKING_RESPONSE, AuraHotwordState.SPEAKING_ACTIVATION)
                ) AuraAudioCoordinator.setHotwordState(AuraHotwordState.STOPPING)
            } else {
                voiceInputTool.stopHotwordListening()
                AuraAudioCoordinator.setHotwordState(AuraHotwordState.DISABLED)
            }
        } else if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.DISABLED) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        }

        if (canRunHotwordMode()) {
            AuraOverlayService.keepAlive(this, audioRequired = true)
            Log.i("AuraHotword", "HOTWORD_RUNTIME_AVAILABLE foregroundService=true owner=${AuraAudioCoordinator.currentOwner()} state=${AuraAudioCoordinator.currentHotwordState()}")
        }

        if (settingsPrefs.getBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false) && AuraOverlayPermission.has(this)) {
            AuraOverlayService.keepAlive(this, audioRequired = canRunHotwordMode() || companionModeActive)
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingOverlayEnableAfterPermission) {
            pendingOverlayEnableAfterPermission = false
            if (AuraOverlayPermission.has(this)) {
                AuraPreferences.prefs(this).edit()
                    .putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, true)
                    .apply()
            } else {
                AuraPreferences.prefs(this).edit()
                    .putBoolean(AuraPreferences.KEY_OVERLAY_ENABLED, false)
                    .apply()
            }
        }
        val currentTheme = AuraPreferences.getTheme(this)
        val currentTextSize = AuraPreferences.getTextSize(this)
        appliedAuraTheme = currentTheme
        appliedAuraTextSize = currentTextSize
        if (AuraAccessibilityService.isEnabled(this) && voiceDialogueState is VoiceDialogueState.AwaitingAccessibilityConfirmation) {
            auraScreen.hideAccessibilityConfirmation()
            clearVoiceDialogue()
        }
        auraScreen.setAccessibilityEnabled(AuraAccessibilityService.isEnabled(this))
        applySettingsPreferences()
        AuraRuntime.activationHandler = activationHandler
        pendingOverlayPermissionActivation?.let { source ->
            pendingOverlayPermissionActivation = null
            if (AuraOverlayPermission.has(this)) {
                handleActivation(source)
            } else {
                val message = "Aura still needs Display over other apps permission. Enable it in Android Settings to summon the overlay."
                auraScreen.showStatus(message)
                AuraRuntime.store.update {
                    it.copy(
                        state = AuraUiState.ERROR,
                        statusOverride = message,
                        notice = AuraNotice(message)
                    )
                }
            }
        }
        resumeAudioAfterInterruption("activity-resume")
        loadAuraMemories()
        loadFollowThroughTasks()
        schedulePendingTaskReminders()
        refreshRedesignApp()
    }

    override fun onPause() {
        super.onPause()
    }

    private fun toggleHotword(enabled: Boolean) {
        AuraPreferences.setHotwordEnabled(this, enabled)
        isHotwordEnabled = enabled
        applySettingsPreferences()
        if (enabled && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            requestHotwordRearm("hotword-toggle-on")
        }
    }

    override fun onDestroy() {
        isDestroyedForAura = true
        shouldAutoListen = false
        cancelCompanionTimeout()
        companionHandler.removeCallbacksAndMessages(null)
        unregisterReceiver(screenStateReceiver)
        shareIntakeGeneration += 1
        shareIntakeThread?.interrupt()
        shareIntakeThread = null
        attachmentGeneration += 1
        attachmentIntakeThread?.interrupt()
        attachmentIntakeThread = null
        selectedLocalAttachment = null
        if (AuraRuntime.activationHandler === activationHandler) {
            AuraRuntime.activationHandler = null
            AuraRuntime.callbacks = AuraCallbacks.None
        }
        flashlightTool.release()
        speechTool.release()
        voiceInputTool.release()
        AuraDatabaseExecutor.execute { auraMemoryRepository.close() }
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
        if (companionModeActive) {
            if (companionModePaused) resumeCompanionMode() else auraScreen.showStatus("Companion Mode is already active.")
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) startVoiceInput(AuraAudioOwner.TAP_TO_TALK) else microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun requestStartCompanionMode() {
        if (!AuraPreferences.isCompanionEnabled(this)) {
            renderState(AssistantUiState.Error("Companion Mode is turned off in Settings."))
            return
        }
        if (companionModeActive) {
            if (companionModePaused) resumeCompanionMode() else auraScreen.showStatus("Companion Mode is already active.")
            return
        }
        if (!AuraOverlayPermission.has(this)) {
            requestOverlayPermission(ActivationSource.COMPANION_MODE)
            return
        }
        val phase = AuraAudioCoordinator.currentHotwordState()
        if (phase == AuraHotwordState.SPEAKING_ACTIVATION || phase == AuraHotwordState.SPEAKING_RESPONSE) {
            renderState(AssistantUiState.Error("Finish the current response before starting Companion Mode."))
            return
        }
        if (AuraAudioCoordinator.currentOwner() in setOf(AuraAudioOwner.COMMAND, AuraAudioOwner.TAP_TO_TALK)) {
            renderState(AssistantUiState.Error("Finish the current listening session before starting Companion Mode."))
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            activateCompanionMode()
        } else {
            pendingCompanionStartAfterPermission = true
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun activateCompanionMode() {
        companionModeActive = true
        companionModePaused = false
        AuraOverlayService.show(this)
        AuraOverlayService.keepAlive(this, audioRequired = true)
        companionGeneration++
        cancelCompanionTimeout()
        isHotwordTriggered = false
        activationUtteranceId = null
        voiceInputTool.cancelCurrentRecognition()
        updateCompanionOverlayState()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_LISTENING)
        AuraRuntime.store.update {
            it.copy(state = AuraUiState.SPEAKING, statusOverride = "Companion Mode started")
        }
        speakCompanionStatus("Companion Mode started. I’m listening.")
    }

    private fun startCompanionListening() {
        if (!companionModeActive || companionModePaused || isDestroyedForAura) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingCompanionStartAfterPermission = true
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (AuraAudioCoordinator.currentOwner() != AuraAudioOwner.NONE) return
        markUserInteraction()
        AuraOverlayService.show(this)
        AuraOverlayService.keepAlive(this, audioRequired = true)
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_LISTENING)
        updateCompanionOverlayState()
        voiceInputTool.startListening(AuraAudioOwner.COMMAND)
        if (AuraAudioCoordinator.currentOwner() == AuraAudioOwner.COMMAND) scheduleCompanionTimeout()
    }

    private fun pauseCompanionMode() {
        if (!companionModeActive) {
            auraScreen.showStatus("Companion Mode is not active.")
            return
        }
        companionModePaused = true
        companionGeneration++
        cancelCompanionTimeout()
        voiceInputTool.cancelCurrentRecognition()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
        updateCompanionOverlayState()
        speakCompanionStatus("Companion Mode paused. Say Resume when you’re ready.")
    }

    private fun resumeCompanionMode() {
        if (!companionModeActive) {
            auraScreen.showStatus("Companion Mode is not active.")
            return
        }
        companionModePaused = false
        companionGeneration++
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_LISTENING)
        updateCompanionOverlayState()
        speakCompanionStatus("Resuming Companion Mode. I’m listening.")
    }

    private fun endCompanionMode(message: String, timedOut: Boolean = false) {
        companionGeneration++
        cancelCompanionTimeout()
        voiceInputTool.cancelCurrentRecognition()
        companionModeActive = false
        companionModePaused = false
        updateCompanionOverlayState()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        speakCompanionStatus(if (timedOut) "Companion Mode ended after inactivity." else message)
    }

    private fun speakCompanionStatus(message: String) {
        auraScreen.showStatus(message)
        if (speechTool.isMuted()) {
            if (companionModeActive && !companionModePaused) {
                Log.i("AuraCompanion", "COMPANION_STATUS_MUTED action=continue-listening")
                startCompanionListening()
            } else if (!companionModeActive) {
                requestHotwordRearm("companion-status-muted")
            }
            return
        }
        val request = speechTool.speakForResult(message)
        if (request.result != SpeechRequestResult.QUEUED) {
            if (companionModeActive) pauseCompanionAfterSpeechFailure()
            else requestHotwordRearm("companion-ended-without-tts")
        }
    }

    private fun pauseCompanionAfterSpeechFailure() {
        if (!companionModeActive) return
        companionModePaused = true
        companionGeneration++
        cancelCompanionTimeout()
        voiceInputTool.cancelCurrentRecognition()
        AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
        updateCompanionOverlayState()
        auraScreen.showStatus("Companion Mode is paused because Aura could not finish speaking.")
    }

    private fun updateCompanionOverlayState() {
        auraScreen.setCompanionMode(active = companionModeActive, paused = companionModePaused)
        AuraRuntime.store.update {
            it.copy(
                companionModeActive = companionModeActive,
                companionModePaused = companionModePaused,
            )
        }
        Log.i(
            "AuraCompanion",
            "COMPANION_STATE active=$companionModeActive paused=$companionModePaused timeoutSeconds=${AuraPreferences.getCompanionTimeoutSeconds(this)}"
        )
    }

    private fun scheduleCompanionTimeout() {
        cancelCompanionTimeout()
        val timeoutSeconds = AuraPreferences.getCompanionTimeoutSeconds(this)
        if (timeoutSeconds <= 0) return
        val generation = companionGeneration
        companionTimeoutRunnable = Runnable {
            if (generation == companionGeneration && companionModeActive && !companionModePaused) {
                endCompanionMode("Conversation ended.", timedOut = true)
            }
        }.also { companionHandler.postDelayed(it, timeoutSeconds * 1_000L) }
    }

    private fun cancelCompanionTimeout() {
        companionTimeoutRunnable?.let(companionHandler::removeCallbacks)
        companionTimeoutRunnable = null
    }

    private fun scheduleHotwordRearmAfterFailure(reason: String) {
        companionHandler.postDelayed({
            if (!isDestroyedForAura &&
                !companionModeActive &&
                canRunHotwordMode() &&
                AuraAudioCoordinator.currentOwner() == AuraAudioOwner.NONE &&
                AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.ERROR_BACKOFF
            ) {
                Log.i("AuraHotword", "HOTWORD_AUDIO_FAILURE_RETRY reason=$reason")
                AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
                requestHotwordRearm(reason)
            }
        }, 2_000L)
    }

    private fun matchesCompanionEndPhrase(input: String): Boolean {
        return CompanionModePolicy.matchesEndPhrase(input, AuraPreferences.getCompanionEndPhrase(this))
    }

    private fun resumeAudioAfterInterruption(reason: String) {
        if (companionModeActive) {
            if (companionModePaused) {
                AuraAudioCoordinator.setHotwordState(AuraHotwordState.COMPANION_PAUSED)
                updateCompanionOverlayState()
            } else if (AuraAudioCoordinator.currentHotwordState() in setOf(
                    AuraHotwordState.SPEAKING_ACTIVATION,
                    AuraHotwordState.SPEAKING_RESPONSE,
                    AuraHotwordState.PROCESSING
                )
            ) {
                return
            } else if (AuraAudioCoordinator.currentOwner() == AuraAudioOwner.NONE) {
                startCompanionListening()
            }
            return
        }
        if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.STOPPING && canRunHotwordMode()) {
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        }
        if (AuraAudioCoordinator.currentHotwordState() == AuraHotwordState.UNAVAILABLE && canRunHotwordMode()) {
            Log.i("AuraHotword", "HOTWORD_RETRY_ON_RESUME reason=$reason")
            AuraAudioCoordinator.setHotwordState(AuraHotwordState.IDLE)
        }
        requestHotwordRearm(reason)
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
        AuraOverlayService.updateOverlayState(AuraUiState.ACTIVATING, "Hey Aura")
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
        Log.w("AuraHotword", "TTS_ACTIVATION_NOT_QUEUED result=${request.result}; starting command recognition without prompt")
        startVoiceInput(AuraAudioOwner.COMMAND)
    }

    private fun canRunHotword(): Boolean {
        return canRunHotwordRearm()
    }

    private fun canRunHotwordMode(): Boolean {
        return !companionModeActive &&
            isHotwordListeningAllowed(
                isHotwordEnabled,
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            ) &&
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
        if (!canRunHotwordMode() || !AuraAudioCoordinator.canRearmHotword(companionModeActive)) {
            Log.d("AuraVoice", "HOTWORD_REARM_SKIPPED_STATE reason=$reason owner=$owner state=$state mode=false")
            return
        }
        if (state != AuraHotwordState.IDLE || isHotwordTriggered || activationUtteranceId != null) {
            Log.d("AuraVoice", "HOTWORD_REARM_SKIPPED_STATE reason=$reason owner=$owner state=$state")
            return
        }
        Log.d("AuraVoice", "HOTWORD_REARM_STARTED reason=$reason owner=$owner state=$state")
        AuraOverlayService.keepAlive(this, audioRequired = true)
        voiceInputTool.startHotwordListening()
    }

    private fun scheduleAutomaticListening() {
        if (companionModeActive) {
            shouldAutoListen = false
            return
        }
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
        if (companionModeActive) {
            if (matchesCompanionEndPhrase(transcript)) {
                endCompanionMode("Conversation ended.")
                return
            }
            when (voiceCommandNormalizer.normalize(transcript)) {
                "pause aura", "pause companion mode", "pause companion" -> {
                    pauseCompanionMode()
                    return
                }
                "resume", "resume aura", "resume companion mode" -> {
                    resumeCompanionMode()
                    return
                }
                "end conversation", "end companion mode", "stop companion mode" -> {
                    endCompanionMode("Conversation ended.")
                    return
                }
            }
        }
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
        if (state is VoiceDialogueState.AwaitingMemoryChoice) {
            handleMemoryChoiceResponse(transcript)
            return
        }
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
            is VoiceDialogueState.AwaitingMemoryChoice -> {
                val memory = pendingMemoryChoices.getOrNull(choiceIndex)
                if (memory == null) {
                    val lastChoice = choiceWord(minOf(state.choiceCount, 5))
                    repeatDialoguePrompt("That choice is unavailable. Say first through $lastChoice, or enter the memory text.")
                } else {
                    pendingMemoryChoices = emptyList()
                    clearVoiceDialogue()
                    confirmForgetMemory(memory)
                }
            }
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

    private fun handleMemoryChoiceResponse(transcript: String) {
        when (val response = voiceDialogueInterpreter.interpret(transcript)) {
            is VoiceDialogueResponse.Choice -> handleVoiceChoice(response.index)
            VoiceDialogueResponse.Cancel, VoiceDialogueResponse.No -> cancelCurrentDialogue()
            VoiceDialogueResponse.Repeat -> repeatDialoguePrompt()
            else -> {
                val normalized = transcript.trim().trim('"', '\'')
                val memory = pendingMemoryChoices.firstOrNull {
                    it.id.toString() == normalized || it.content.equals(normalized, ignoreCase = true)
                }
                if (memory != null) {
                    pendingMemoryChoices = emptyList()
                    clearVoiceDialogue()
                    confirmForgetMemory(memory)
                } else {
                    repeatDialoguePrompt("I couldn't match that to a saved memory. Choose one of the listed memories.")
                }
            }
        }
    }

    private fun handleUnknownDialogueResponse() {
        when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingContactChoice,
            is VoiceDialogueState.AwaitingAppChoice,
            is VoiceDialogueState.AwaitingMessageContactChoice,
            is VoiceDialogueState.AwaitingMemoryChoice -> repeatDialoguePrompt("Please say first, second, third, fourth, fifth, cancel, or repeat.")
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
        is VoiceDialogueState.AwaitingMemoryChoice -> state.prompt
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
            is VoiceDialogueState.AwaitingMemoryChoice -> {
                pendingMemoryChoices = emptyList()
                clearVoiceDialogue()
                renderState(AssistantUiState.Success("Memory selection cancelled."))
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
        pendingMemoryChoices = emptyList()
        AuraRuntime.store.update { it.copy(confirmation = null) }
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
        if (companionModeActive && matchesCompanionEndPhrase(input)) {
            endCompanionMode("Conversation ended.")
            return
        }
        when (val suggestion = AuraTaskSuggestionParser.parse(input, source = "Aura voice/text command")) {
            TaskSuggestion.NotATask -> Unit
            is TaskSuggestion.Proposed -> {
                showFollowThroughTaskEditor(null, suggestion.task)
                return
            }
            is TaskSuggestion.NeedsClarification -> {
                showTaskClarification(input, suggestion)
                return
            }
        }
        val dialogueState = voiceDialogueState
        if (dialogueState is VoiceDialogueState.AwaitingMemoryChoice) {
            handleMemoryChoiceResponse(input)
            return
        }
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
                AuraCommand.StartCompanionMode -> {
                    auraScreen.clearCommandInput()
                    requestStartCompanionMode()
                }
                AuraCommand.PauseCompanionMode -> {
                    auraScreen.clearCommandInput()
                    pauseCompanionMode()
                }
                AuraCommand.ResumeCompanionMode -> {
                    auraScreen.clearCommandInput()
                    resumeCompanionMode()
                }
                AuraCommand.EndCompanionMode -> {
                    auraScreen.clearCommandInput()
                    endCompanionMode("Conversation ended.")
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
            renderState(AssistantUiState.Error(AuraResponseCopy.MISSING_INFORMATION))
            return
        }
        renderState(AssistantUiState.Error(AuraResponseCopy.UNSUPPORTED))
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
        val request = validateSmsRequest(phoneNumber, message)
        if (request == null) {
            renderState(AssistantUiState.Error("I need a valid phone number and message to send."))
            return
        }
        pendingMessagePhoneNumber = request.phoneNumber
        pendingMessageContactName = contactName
        pendingMessageText = request.message
        val target = if (contactName == null) request.phoneNumber else "$contactName (${request.phoneNumber})"
        val prompt = "Send this message to $target? ${request.message} Say yes or no."
        voiceDialogueState = VoiceDialogueState.AwaitingSmsConfirmation(prompt)
        auraScreen.showSmsConfirmation("Send this message to $target?\n\n${request.message}\n\nSay yes or no.")
        renderDialoguePrompt(prompt)
    }

    private fun confirmPendingSms() {
        if (pendingSmsSendInProgress) return
        val number = pendingMessagePhoneNumber
        val message = pendingMessageText
        val confirmed = number?.let { candidate ->
            message?.let { text -> validateSmsRequest(candidate, text) }
        }
        if (confirmed == null) {
            clearPendingMessage()
            clearVoiceDialogue()
            renderState(AssistantUiState.Error("I need a valid phone number and message to send."))
            return
        }

        confirmedSmsRequest = confirmed
        pendingSmsSendInProgress = true
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
        if (granted) sendConfirmedSms() else smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
    }

    private fun sendConfirmedSms() {
        val number = pendingMessagePhoneNumber
        val message = pendingMessageText
        val validated = if (number != null && message != null) validateSmsRequest(number, message) else null
        if (validated == null || validated != confirmedSmsRequest) {
            pendingSmsSendInProgress = false
            clearVoiceDialogue()
            auraScreen.hideSmsConfirmation()
            clearPendingMessage()
            renderState(AssistantUiState.Error("The SMS details changed. Please confirm again."))
            return
        }

        auraScreen.hideSmsConfirmation()
        pendingMessagePhoneNumber = null
        pendingMessageContactName = null
        pendingMessageText = null
        clearVoiceDialogue()
        when (val result = smsTool.sendSms(validated.phoneNumber, validated.message)) {
            is ToolResult.Success -> renderState(AssistantUiState.Success(result.message))
            is ToolResult.Failure -> {
                Log.e("AuraSMS", "SMS send failure: ${result.message}")
                renderState(AssistantUiState.Error(result.message))
            }
        }
        confirmedSmsRequest = null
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
        confirmedSmsRequest = null
    }

    private fun requestAddContactConfirmation(name: String, number: String) {
        if (!isValidContactData(name, number)) {
            renderState(AssistantUiState.Error("I need a valid contact name and phone number."))
            return
        }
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
        if (!isValidContactData(name, number)) {
            renderState(AssistantUiState.Error("I need a valid contact name and phone number."))
            return
        }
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
                        Log.w("AuraContacts", "CONTACT_RESULT status=failure operation=applyBatch")
                        runOnUiThread { renderState(AssistantUiState.Error(result.message)) }
                    }
                }
            } catch (e: Exception) {
                Log.e("AuraContacts", "CONTACT_RESULT status=failure operation=applyBatch exception=${e.javaClass.simpleName}")
                runOnUiThread { renderState(AssistantUiState.Error("I couldn't complete that.")) }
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
        requestRedesignConfirmation(
            title = "Set usage limit?",
            message = "Limit ${app.label} to $thresholdMinutes minutes today?",
            confirmLabel = "Set limit",
            onConfirm = {
                val confirmedApp = pendingUsageLimitApp
                pendingUsageLimitApp = null
                if (confirmedApp != null) saveUsageLimitForApp(confirmedApp, thresholdMinutes)
            },
            onCancel = {
                pendingUsageLimitApp = null
                renderState(AssistantUiState.Idle)
            }
        )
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
        requestRedesignConfirmation(
            title = "Clear notes?",
            message = "This will delete all saved notes.",
            confirmLabel = "Clear",
            onConfirm = ::clearNotes
        )
    }

    private fun requestAutomationCreation(command: AuraCommand.CreateAutomation) {
        requestRedesignConfirmation(
            title = "Create automation?",
            message = "When you say \"${command.triggerPhrase}\", run ${command.actions.size} action(s).",
            confirmLabel = "Create",
            onConfirm = {
                when (val result = auraAutomationService.create(NewAuraAutomation(command.name, command.triggerPhrase, command.actions))) {
                    is AutomationResult.Created -> renderState(AssistantUiState.Success("Automation ${result.automation.name} was created."))
                    is AutomationResult.Rejected -> renderState(AssistantUiState.Error(result.message))
                    is AutomationResult.Executed -> Unit
                }
            }
        )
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
        requestRedesignConfirmation(
            title = "Delete automation?",
            message = automation.name,
            confirmLabel = "Delete",
            onConfirm = {
                renderState(if (auraAutomationService.delete(automation.id)) {
                    AssistantUiState.Success("Automation ${automation.name} was deleted.")
                } else {
                    AssistantUiState.Error("That automation was already deleted.")
                })
            }
        )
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
        requestRedesignConfirmation(
            title = "Remember this?",
            message = content,
            confirmLabel = "Remember",
            onConfirm = {
                auraMemoryService.createAsync(content, source = "user_command") { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is MemoryResult.Success -> {
                                loadAuraMemories()
                                renderState(AssistantUiState.Success("I will remember that."))
                            }
                            MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off."))
                            is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                        }
                    }
                }
            }
        )
    }

    private fun searchMemories(query: String) {
        auraMemoryService.searchAsync(query) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is MemoryResult.Success -> showMemoryResults(result.value, query)
                    MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to search memories."))
                    is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                }
            }
        }
    }

    private fun listMemories() {
        auraMemoryService.listAsync { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is MemoryResult.Success -> showMemoryResults(result.value, null)
                    MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to view memories."))
                    is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                }
            }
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
        auraMemoryService.searchAsync(query) { result ->
            runOnUiThread {
                if (isDestroyedForAura) return@runOnUiThread
                when (result) {
                    is MemoryResult.Success -> when (memoryMatchState(result.value)) {
                        MemoryMatchState.NO_MATCH -> renderState(AssistantUiState.Success("I could not find a memory matching $query."))
                        MemoryMatchState.UNIQUE -> confirmForgetMemory(result.value.single())
                        MemoryMatchState.AMBIGUOUS -> {
                            pendingMemoryChoices = result.value
                            val availableChoices = minOf(result.value.size, 5)
                            val choicePrompt = if (availableChoices == 1) "Say first" else "Say first through ${choiceWord(availableChoices)}"
                            val prompt = "I found ${result.value.size} matching memories. $choicePrompt to choose, or enter the memory text, cancel, or repeat."
                            val displayMessage = result.value.mapIndexed { index, memory ->
                                "${index + 1}. ${memory.content}"
                            }.joinToString(separator = "\n", prefix = "Choose a memory to forget:\n\n")
                            voiceDialogueState = VoiceDialogueState.AwaitingMemoryChoice(prompt, result.value.size)
                            renderDialoguePrompt(prompt, displayMessage)
                        }
                    }
                    MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off. Enable it in Settings to forget a memory."))
                    is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                }
            }
        }
    }

    private fun confirmForgetMemory(memory: AuraMemory) {
        requestRedesignConfirmation(
            title = "Forget this memory?",
            message = memory.content,
            confirmLabel = "Forget",
            onConfirm = {
                auraMemoryService.deleteAsync(memory.id) { result ->
                    runOnUiThread {
                        if (isDestroyedForAura) return@runOnUiThread
                        when (result) {
                            is MemoryResult.Success -> {
                                loadAuraMemories()
                                renderState(AssistantUiState.Success(if (result.value) "I forgot that memory." else "That memory was already removed."))
                            }
                            MemoryResult.Disabled -> renderState(AssistantUiState.Error("Local memory is turned off."))
                            is MemoryResult.Failure -> renderState(AssistantUiState.Error(result.message))
                        }
                    }
                }
            }
        )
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

    private fun renderDialoguePrompt(message: String, displayMessage: String = message) {
        markUserInteraction()
        shouldAutoListen = true
        auraScreen.showStatus(displayMessage)
        val isConfirmation = when (voiceDialogueState) {
            is VoiceDialogueState.AwaitingAlarmConfirmation,
            is VoiceDialogueState.AwaitingCallConfirmation,
            is VoiceDialogueState.AwaitingAppManagementConfirmation,
            is VoiceDialogueState.AwaitingMessageConfirmation,
            is VoiceDialogueState.AwaitingSmsConfirmation,
            is VoiceDialogueState.AwaitingAddContactConfirmation,
            is VoiceDialogueState.AwaitingDirectContactCreationConfirmation,
            is VoiceDialogueState.AwaitingReminderConfirmation,
            is VoiceDialogueState.AwaitingUsageAccessConfirmation,
            is VoiceDialogueState.AwaitingAccessibilityConfirmation -> true
            else -> false
        }
        if (isConfirmation) {
            speechReturnUiState = AuraUiState.CONFIRMING
            AuraRuntime.store.update {
                it.copy(
                    state = AuraUiState.CONFIRMING,
                    statusOverride = message,
                    confirmation = AuraConfirmation(title = message)
                )
            }
        } else if (voiceDialogueState is VoiceDialogueState.AwaitingMemoryChoice) {
            speechReturnUiState = AuraUiState.SUCCESS
            AuraRuntime.store.update {
                it.copy(
                    state = AuraUiState.SUCCESS,
                    statusOverride = displayMessage,
                    confirmation = null,
                    notice = null
                )
            }
            AuraOverlayService.updateOverlayState(AuraUiState.SUCCESS, displayMessage)
        }
        if (speechTool.isMuted()) {
            scheduleAutomaticListening()
        } else {
            speechTool.speakAndListen(message)
        }
    }

    private fun requestRedesignConfirmation(
        title: String,
        message: String,
        confirmLabel: String,
        onConfirm: () -> Unit,
        onCancel: () -> Unit = { renderState(AssistantUiState.Idle) }
    ) {
        pendingRedesignConfirmation = PendingRedesignConfirmation(onConfirm, onCancel)
        speechReturnUiState = AuraUiState.CONFIRMING
        AuraRuntime.store.update {
            it.copy(
                state = AuraUiState.CONFIRMING,
                statusOverride = message,
                confirmation = AuraConfirmation(
                    title = title,
                    description = message,
                    confirmLabel = confirmLabel,
                    cancelLabel = "Cancel"
                ),
                notice = null
            )
        }
        AuraOverlayService.updateOverlayState(AuraUiState.CONFIRMING, message)
    }

    private fun renderState(state: AssistantUiState) {
        pendingRedesignConfirmation = null
        val visualState = when (state) {
            AssistantUiState.Idle -> AuraVisualState.IDLE
            is AssistantUiState.Processing -> AuraVisualState.THINKING
            is AssistantUiState.Success -> AuraVisualState.SUCCESS
            is             AssistantUiState.Error -> AuraVisualState.ERROR
        }
        auraScreen.setVisualState(visualState)
        val message = when (state) {
            AssistantUiState.Idle -> "Ready to help."
            is AssistantUiState.Processing -> state.message
            is AssistantUiState.Success -> state.message
            is AssistantUiState.Error -> AuraResponseCopy.forError(state.message)
        }
        auraScreen.showStatus(message)
        val overlayState = when (state) {
            AssistantUiState.Idle -> AuraUiState.DORMANT
            is AssistantUiState.Processing -> AuraUiState.THINKING
            is AssistantUiState.Success -> AuraUiState.SUCCESS
            is AssistantUiState.Error -> AuraUiState.ERROR
        }
        speechReturnUiState = overlayState
        AuraRuntime.store.update { it.copy(confirmation = null) }
        AuraOverlayService.updateOverlayState(overlayState, message)

        if (state is AssistantUiState.Success) {
            auraScreen.showToast(message)
            AuraRuntime.store.addMessage(AuraAuthor.AURA, message)
        }
        if (state is AssistantUiState.Error) AuraRuntime.store.addMessage(AuraAuthor.AURA, message)

        // Only speak for meaningful outcomes or errors, not for purely internal status updates
        val shouldSpeak = state is AssistantUiState.Success || 
                         state is AssistantUiState.Error || 
                         (state is AssistantUiState.Processing && !message.contains("Listening", ignoreCase = true))

        if (shouldSpeak && shouldSpeakForCurrentInteraction()) {
            if (companionModeActive && speechTool.isMuted()) {
                Log.i("AuraCompanion", "COMPANION_TTS_SKIPPED reason=muted action=continue-listening")
                startCompanionListening()
            } else {
                val utteranceId = speechTool.speak(message, listenAfterSpeech = false)
                if (companionModeActive && utteranceId == null) {
                    pauseCompanionAfterSpeechFailure()
                }
            }
        }

        // Automatically return to Idle after a success/error message to re-arm hotword detection
        if (state is AssistantUiState.Success || state is AssistantUiState.Error) {
            auraScreen.rootView.postDelayed({
                if (!isDestroyedForAura && !companionModeActive && voiceDialogueState == VoiceDialogueState.None) {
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
        val service = AuraAccessibilityService.get()
        if (service == null) {
            renderState(AssistantUiState.Error("Aura Accessibility is enabled in Settings but is not currently connected. Reopen Accessibility settings or restart Aura."))
            return
        }

        pendingScreenReadRemainder = null
        renderState(AssistantUiState.Processing("Reading your screen..."))
        
        Thread {
            when (val outcome = service.getScreenContent(readMode)) {
                is ScreenReadOutcome.Unavailable -> runOnUiThread {
                    renderState(AssistantUiState.Error(screenReadFailureMessage(outcome.reason)))
                }
                is ScreenReadOutcome.Content -> {
                    val summary = summarizeContent(outcome.text, readMode)
                    runOnUiThread {
                        renderState(AssistantUiState.Success(summary))
                    }
                }
            }
        }.start()
    }

    private fun screenReadFailureMessage(reason: ScreenReadUnavailableReason): String = when (reason) {
        ScreenReadUnavailableReason.ServiceDisconnected ->
            "Aura Accessibility is enabled in Settings but is not currently connected."
        ScreenReadUnavailableReason.WindowRetrievalFailed ->
            "Android did not provide the current app window to Aura."
        ScreenReadUnavailableReason.NoTargetApplicationWindow ->
            "Aura could not identify the app window you asked it to read."
        ScreenReadUnavailableReason.TargetWindowUnavailable ->
            "The selected app window is no longer available."
        ScreenReadUnavailableReason.NoReadableContent ->
            "This app did not expose readable, accessible text on the current screen."
        ScreenReadUnavailableReason.TraversalFailed ->
            "Aura could not safely retrieve readable content from this screen."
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
        redesignDialog = AuraFormDialogSpec(
            title = "Before enabling Aura Accessibility",
            message = "When you explicitly ask Aura to read a screen, it may retrieve accessible visible text and descriptions from the current app. Password-marked fields are skipped. Aura uses the content for an on-device summary and does not write it to Aura storage or send it to an Aura cloud/AI provider. If spoken output is enabled, the resulting summary is passed to Android's selected text-to-speech engine. Reading does not run automatically, and some apps expose little or no readable text.",
            confirmLabel = "Continue to Settings",
            cancelLabel = "Cancel",
            onConfirm = { openAndroidAccessibilitySettings() }
        )
    }

    private fun openAndroidAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            renderState(AssistantUiState.Error("Android did not provide Accessibility settings on this device."))
        } catch (_: SecurityException) {
            renderState(AssistantUiState.Error("Could not open accessibility settings."))
        }
    }
}
