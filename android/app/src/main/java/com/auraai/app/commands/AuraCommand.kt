package com.auraai.app.commands

import com.auraai.app.automation.AutomationAction

sealed interface AuraCommand {

    data object TurnFlashlightOn : AuraCommand

    data object TurnFlashlightOff : AuraCommand

    data class OpenApp(
        val appAlias: String
    ) : AuraCommand

    data class ManageApp(
        val appAlias: String
    ) : AuraCommand

    data object CloseAura : AuraCommand

    data class SetAlarm(
        val time: AlarmTime
    ) : AuraCommand

    data class CreateReminder(
        val request: ReminderRequest
    ) : AuraCommand

    data class CallNumber(
        val phoneNumber: String
    ) : AuraCommand

    data class CallContact(
        val contactName: String
    ) : AuraCommand

    data class SendMessageToNumber(
        val phoneNumber: String,
        val message: String
    ) : AuraCommand

    data class SendMessageToContact(
        val contactName: String,
        val message: String
    ) : AuraCommand

    data class AddContact(
        val displayName: String,
        val phoneNumber: String
    ) : AuraCommand

    data class CreateContactDirect(
        val displayName: String,
        val phoneNumber: String
    ) : AuraCommand

    data class ScreenTimeQuery(
        val appName: String?,
        val isWeekly: Boolean
    ) : AuraCommand

    data class ScreenTimeSummaryQuery(
        val isWeekly: Boolean
    ) : AuraCommand

    data class TopAppsQuery(
        val isWeekly: Boolean
    ) : AuraCommand

    data class AppLaunchCountQuery(
        val appName: String,
        val isWeekly: Boolean
    ) : AuraCommand

    data object SocialMediaComparisonQuery : AuraCommand

    data class OpenUrl(
        val url: String
    ) : AuraCommand

    data class OpenSettings(
        val screen: String
    ) : AuraCommand

    data class ToggleRadio(
        val target: String,
        val action: String
    ) : AuraCommand

    data class SetUsageLimit(
        val appName: String,
        val thresholdMinutes: Int
    ) : AuraCommand

    data class AskReminderTime(
        val title: String
    ) : AuraCommand

    data object AskMessageRecipient : AuraCommand

    data class AskMessageBody(
        val recipient: String
    ) : AuraCommand

    data object AskContactName : AuraCommand

    data class AskContactPhone(
        val displayName: String
    ) : AuraCommand

    data object AskScreenTimeApp : AuraCommand

    data object AskAppName : AuraCommand

    data object AskTimerDuration : AuraCommand

    data class StartTimer(
        val durationMinutes: Int
    ) : AuraCommand

    data object StartStopwatch : AuraCommand

    data object StopStopwatch : AuraCommand

    data object ResetStopwatch : AuraCommand

    data object StopwatchElapsed : AuraCommand

    data class AddNote(
        val text: String
    ) : AuraCommand

    data object ShowNotes : AuraCommand

    data object ClearNotes : AuraCommand

    data object StartCompanionMode : AuraCommand

    data object PauseCompanionMode : AuraCommand

    data object ResumeCompanionMode : AuraCommand

    data object EndCompanionMode : AuraCommand

    data class RememberMemory(
        val content: String
    ) : AuraCommand

    data class SearchMemories(
        val query: String
    ) : AuraCommand

    data object ListMemories : AuraCommand

    data class ForgetMemory(
        val query: String
    ) : AuraCommand

    data class CreateAutomation(
        val name: String,
        val triggerPhrase: String,
        val actions: List<AutomationAction>
    ) : AuraCommand

    data object ListAutomations : AuraCommand

    data class SetAutomationEnabled(
        val name: String,
        val enabled: Boolean
    ) : AuraCommand

    data class DeleteAutomation(
        val name: String
    ) : AuraCommand

    data class TriggerAutomation(
        val triggerPhrase: String
    ) : AuraCommand

    data object CurrentTime : AuraCommand

    data object CurrentDate : AuraCommand

    data object PhoneHealthReport : AuraCommand

    data class Clarify(
        val message: String
    ) : AuraCommand

    data class ReadScreen(
        val mode: ScreenReadMode
    ) : AuraCommand

    data object StopReading : AuraCommand

    data object ContinueReading : AuraCommand

    data object OpenPowerMenu : AuraCommand

    data class ScreenTimeReport(
        val isWeekly: Boolean
    ) : AuraCommand

    data object EnableFocusMode : AuraCommand

    data object DisableFocusMode : AuraCommand

    data class SetFocusModeWindow(
        val startMinutes: Int,
        val endMinutes: Int
    ) : AuraCommand

    data object Empty : AuraCommand

    data object Unsupported : AuraCommand
}

enum class ScreenReadMode {
    FULL,
    MAIN_CONTENT,
    HEADINGS_ONLY,
    LINKS_ONLY
}
