package com.auraai.app.commands

enum class IntentRiskLevel {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}

enum class CandidateResolution {
    NO_MATCH,
    UNIQUE_MATCH,
    AMBIGUOUS
}

fun candidateResolution(candidateCount: Int): CandidateResolution = when {
    candidateCount <= 0 -> CandidateResolution.NO_MATCH
    candidateCount == 1 -> CandidateResolution.UNIQUE_MATCH
    else -> CandidateResolution.AMBIGUOUS
}

data class ParsedIntent(
    val intentType: String,
    val parameters: Map<String, Any> = emptyMap(),
    val confidence: Float,
    val requiresConfirmation: Boolean,
    val riskLevel: IntentRiskLevel,
    val clarificationReason: String? = null,
    val errorReason: String? = null,
    val command: AuraCommand? = null
) {
    init {
        require(confidence in 0f..1f)
    }

    companion object {
        fun fromCommand(command: AuraCommand): ParsedIntent {
            val shape = when (command) {
                AuraCommand.TurnFlashlightOn -> Shape("flashlight.on")
                AuraCommand.TurnFlashlightOff -> Shape("flashlight.off")
                is AuraCommand.OpenApp -> Shape("apps.open", mapOf("app" to command.appAlias))
                is AuraCommand.ManageApp -> Shape("apps.manage", mapOf("app" to command.appAlias), IntentRiskLevel.MEDIUM, true)
                AuraCommand.CloseAura -> Shape("assistant.close")
                is AuraCommand.SetAlarm -> Shape("alarms.set", mapOf("hour" to command.time.hour, "minute" to command.time.minute), IntentRiskLevel.HIGH, true)
                is AuraCommand.CreateReminder -> Shape("reminders.create", mapOf("title" to command.request.title, "scheduledAt" to command.request.scheduledAt.toString()), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.CallNumber -> Shape("calls.place", mapOf("phoneNumber" to command.phoneNumber), IntentRiskLevel.HIGH, true)
                is AuraCommand.CallContact -> Shape("calls.place", mapOf("contactName" to command.contactName), IntentRiskLevel.HIGH, true)
                is AuraCommand.SendMessageToNumber -> Shape("messages.send", mapOf("phoneNumber" to command.phoneNumber, "message" to command.message), IntentRiskLevel.HIGH, true)
                is AuraCommand.SendMessageToContact -> Shape("messages.send", mapOf("contactName" to command.contactName, "message" to command.message), IntentRiskLevel.HIGH, true)
                is AuraCommand.AddContact -> Shape("contacts.add", mapOf("displayName" to command.displayName, "phoneNumber" to command.phoneNumber), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.CreateContactDirect -> Shape("contacts.create", mapOf("displayName" to command.displayName, "phoneNumber" to command.phoneNumber), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.ScreenTimeQuery -> Shape("screen_time.query", mapOfNotNull("appName" to command.appName, "weekly" to command.isWeekly))
                is AuraCommand.ScreenTimeSummaryQuery -> Shape("screen_time.summary", mapOf("weekly" to command.isWeekly))
                is AuraCommand.TopAppsQuery -> Shape("screen_time.top_apps", mapOf("weekly" to command.isWeekly))
                is AuraCommand.AppLaunchCountQuery -> Shape("apps.launch_count", mapOf("appName" to command.appName, "weekly" to command.isWeekly))
                AuraCommand.SocialMediaComparisonQuery -> Shape("screen_time.social_comparison")
                is AuraCommand.OpenUrl -> Shape("system.open_url", mapOf("url" to command.url), IntentRiskLevel.MEDIUM)
                is AuraCommand.OpenSettings -> Shape("system.open_settings", mapOf("screen" to command.screen))
                is AuraCommand.ToggleRadio -> Shape("system.radio_settings", mapOf("target" to command.target, "action" to command.action), IntentRiskLevel.MEDIUM)
                is AuraCommand.SetUsageLimit -> Shape("screen_time.set_limit", mapOf("appName" to command.appName, "thresholdMinutes" to command.thresholdMinutes), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.AskReminderTime -> Shape("clarification", mapOf("title" to command.title), clarification = "At what time should I remind you?")
                AuraCommand.AskMessageRecipient -> Shape("clarification", clarification = "Who should I message?")
                is AuraCommand.AskMessageBody -> Shape("clarification", mapOf("recipient" to command.recipient), clarification = "What message should I send to ${command.recipient}?")
                AuraCommand.AskContactName -> Shape("clarification", clarification = "What name should I save?")
                is AuraCommand.AskContactPhone -> Shape("clarification", mapOf("displayName" to command.displayName), clarification = "What phone number should I save for ${command.displayName}?")
                AuraCommand.AskScreenTimeApp -> Shape("clarification", clarification = "Which app's screen time should I check?")
                AuraCommand.AskAppName -> Shape("clarification", clarification = "Which app should I open?")
                AuraCommand.AskTimerDuration -> Shape("clarification", clarification = "For how many minutes?")
                is AuraCommand.StartTimer -> Shape("timer.start", mapOf("durationMinutes" to command.durationMinutes))
                AuraCommand.StartStopwatch -> Shape("stopwatch.start")
                AuraCommand.StopStopwatch -> Shape("stopwatch.stop")
                AuraCommand.ResetStopwatch -> Shape("stopwatch.reset", riskLevel = IntentRiskLevel.LOW)
                AuraCommand.StopwatchElapsed -> Shape("stopwatch.elapsed")
                is AuraCommand.AddNote -> Shape("notes.add", mapOf("text" to command.text), IntentRiskLevel.MEDIUM)
                AuraCommand.ShowNotes -> Shape("notes.show")
                AuraCommand.ClearNotes -> Shape("notes.clear", riskLevel = IntentRiskLevel.HIGH, confirmation = true)
                AuraCommand.StartCompanionMode -> Shape("companion.start")
                AuraCommand.PauseCompanionMode -> Shape("companion.pause")
                AuraCommand.ResumeCompanionMode -> Shape("companion.resume")
                AuraCommand.EndCompanionMode -> Shape("companion.end")
                is AuraCommand.RememberMemory -> Shape("memory.create", mapOf("content" to command.content, "source" to "user_command", "confidence" to 95), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.SearchMemories -> Shape("memory.search", mapOf("query" to command.query))
                AuraCommand.ListMemories -> Shape("memory.list")
                is AuraCommand.ForgetMemory -> Shape("memory.delete", mapOf("query" to command.query), IntentRiskLevel.HIGH, true)
                is AuraCommand.CreateAutomation -> Shape("automation.create", mapOf("name" to command.name, "triggerPhrase" to command.triggerPhrase, "actionCount" to command.actions.size), IntentRiskLevel.MEDIUM, true)
                AuraCommand.ListAutomations -> Shape("automation.list")
                is AuraCommand.SetAutomationEnabled -> Shape("automation.set_enabled", mapOf("name" to command.name, "enabled" to command.enabled), IntentRiskLevel.MEDIUM, true)
                is AuraCommand.DeleteAutomation -> Shape("automation.delete", mapOf("name" to command.name), IntentRiskLevel.HIGH, true)
                is AuraCommand.TriggerAutomation -> Shape("automation.run", mapOf("triggerPhrase" to command.triggerPhrase))
                AuraCommand.CurrentTime -> Shape("time.current")
                AuraCommand.CurrentDate -> Shape("date.current")
                AuraCommand.PhoneHealthReport -> Shape("phone.health_report")
                is AuraCommand.Clarify -> Shape("clarification", clarification = command.message)
                is AuraCommand.ReadScreen -> Shape("screen.read", mapOf("mode" to command.mode.name))
                AuraCommand.StopReading -> Shape("screen.stop_reading")
                AuraCommand.ContinueReading -> Shape("screen.continue_reading")
                AuraCommand.OpenPowerMenu -> Shape("system.power_menu", riskLevel = IntentRiskLevel.MEDIUM)
                is AuraCommand.ScreenTimeReport -> Shape("screen_time.report", mapOf("weekly" to command.isWeekly))
                AuraCommand.EnableFocusMode -> Shape("focus_mode.enable", riskLevel = IntentRiskLevel.MEDIUM)
                AuraCommand.DisableFocusMode -> Shape("focus_mode.disable", riskLevel = IntentRiskLevel.MEDIUM)
                is AuraCommand.SetFocusModeWindow -> Shape("focus_mode.set_window", mapOf("startMinutes" to command.startMinutes, "endMinutes" to command.endMinutes), IntentRiskLevel.MEDIUM)
                AuraCommand.Empty -> Shape("empty", error = "No command was provided.")
                AuraCommand.Unsupported -> Shape("unsupported", error = "Unsupported command.")
            }

            val confidence = when (command) {
                AuraCommand.Empty -> 0f
                AuraCommand.Unsupported -> 0.1f
                is AuraCommand.Clarify,
                is AuraCommand.AskReminderTime,
                AuraCommand.AskMessageRecipient,
                is AuraCommand.AskMessageBody,
                AuraCommand.AskContactName,
                is AuraCommand.AskContactPhone,
                AuraCommand.AskScreenTimeApp,
                AuraCommand.AskAppName,
                AuraCommand.AskTimerDuration -> 0.55f
                else -> 0.95f
            }

            return ParsedIntent(
                intentType = shape.intentType,
                parameters = shape.parameters,
                confidence = confidence,
                requiresConfirmation = shape.confirmation || shape.riskLevel >= IntentRiskLevel.HIGH,
                riskLevel = shape.riskLevel,
                clarificationReason = shape.clarification,
                errorReason = shape.error,
                command = command
            )
        }

        private fun mapOfNotNull(vararg entries: Pair<String, Any?>): Map<String, Any> =
            entries.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
    }

    private data class Shape(
        val intentType: String,
        val parameters: Map<String, Any> = emptyMap(),
        val riskLevel: IntentRiskLevel = IntentRiskLevel.LOW,
        val confirmation: Boolean = false,
        val clarification: String? = null,
        val error: String? = null
    )
}