package com.auraai.app.commands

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

    data object ReadScreen : AuraCommand

    data object StopReading : AuraCommand

    data object Empty : AuraCommand

    data object Unsupported : AuraCommand
}