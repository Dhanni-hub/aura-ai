package com.auraai.app.commands

import com.auraai.app.automation.AutomationAction
import com.auraai.app.commands.ScreenReadMode
import java.util.Locale

class CommandRouter {

    private val reminderParser = ReminderParser()

    fun parseIntent(input: String): ParsedIntent = ParsedIntent.fromCommand(route(input))

    fun route(input: String): AuraCommand {
        val command = normalizeInput(input)

        if (command.isBlank()) {
            return AuraCommand.Empty
        }

        return when {
            command == "read" -> AuraCommand.ReadScreen(ScreenReadMode.FULL)

            isCurrentTimeCommand(command) -> AuraCommand.CurrentTime

            isCurrentDateCommand(command) -> AuraCommand.CurrentDate

            isPhoneDoctorCommand(command) -> AuraCommand.PhoneHealthReport

            command in setOf("start companion mode", "start companion", "begin companion mode") -> AuraCommand.StartCompanionMode

            command in setOf("pause aura", "pause companion mode", "pause companion") -> AuraCommand.PauseCompanionMode

            command in setOf("resume", "resume companion mode", "resume aura") -> AuraCommand.ResumeCompanionMode

            command in setOf("end conversation", "end companion mode", "stop companion mode") -> AuraCommand.EndCompanionMode

            command.startsWith("remember") -> parseRememberMemory(command)

            command in setOf("show my memories", "show memories", "list my memories", "list memories", "what do you remember") -> AuraCommand.ListMemories

            command.startsWith("what do you remember about ") -> parseMemorySearch(command)

            command.startsWith("forget") -> parseForgetMemory(command)

            command in setOf("show my automations", "show automations", "list my automations", "list automations") -> AuraCommand.ListAutomations

            command.startsWith("create an automation") || command.startsWith("create automation") -> parseCreateAutomation(command)

            command.startsWith("enable automation ") -> AuraCommand.SetAutomationEnabled(command.removePrefix("enable automation ").trim(), true)

            command.startsWith("disable automation ") -> AuraCommand.SetAutomationEnabled(command.removePrefix("disable automation ").trim(), false)

            command.startsWith("delete automation ") -> AuraCommand.DeleteAutomation(command.removePrefix("delete automation ").trim())

            command.startsWith("run automation ") -> AuraCommand.TriggerAutomation(command.removePrefix("run automation ").trim())

            isNoteAddCommand(command) -> parseAddNoteCommand(command)

            command in setOf("show my notes", "show notes", "read my notes", "list my notes") -> AuraCommand.ShowNotes

            command in setOf("clear my notes", "clear notes", "delete my notes") -> AuraCommand.ClearNotes

            command in setOf("start stopwatch", "start a stopwatch") -> AuraCommand.StartStopwatch

            command in setOf("stop stopwatch", "stop the stopwatch") -> AuraCommand.StopStopwatch

            command in setOf("reset stopwatch", "reset the stopwatch") -> AuraCommand.ResetStopwatch

            command in setOf("how much time", "how much time elapsed", "stopwatch time") -> AuraCommand.StopwatchElapsed

            isTimerCommand(command) -> parseTimerCommand(command)

            command in setOf("set a timer", "set timer", "start a timer", "start timer") -> AuraCommand.AskTimerDuration

            isReadScreenCommand(command) -> AuraCommand.ReadScreen(parseScreenReadMode(command))

            isStopReadingCommand(command) -> AuraCommand.StopReading

            isContinueReadingCommand(command) -> AuraCommand.ContinueReading

            isPowerMenuCommand(command) -> AuraCommand.OpenPowerMenu

            isDailyOrWeeklyReportCommand(command) -> AuraCommand.ScreenTimeReport(command.contains("week"))

            isFocusModeOnCommand(command) -> AuraCommand.EnableFocusMode

            isFocusModeOffCommand(command) -> AuraCommand.DisableFocusMode

            parseFocusModeWindowCommand(command) != null -> parseFocusModeWindowCommand(command) ?: AuraCommand.Unsupported

            isIncompleteScreenTimeCommand(command) -> AuraCommand.AskScreenTimeApp

            command.startsWith("remind me if i use ") || command.contains("spend more than") || command.startsWith("limit my ") -> {
                parseUsageLimitCommand(command) ?: AuraCommand.Unsupported
            }

            isFlashlightOnCommand(command) -> {
                AuraCommand.TurnFlashlightOn
            }

            isFlashlightOffCommand(command) -> {
                AuraCommand.TurnFlashlightOff
            }

            isRadioCommand(command) -> {
                parseRadioCommand(command)
            }

            isSettingsCommand(command) -> {
                parseSettingsCommand(command)
            }

            command in setOf("open", "launch", "start", "run") -> AuraCommand.AskAppName

            startsWithAny(command, "go to ") -> {
                AuraCommand.OpenUrl(normalizeUrl(command.removePrefix("go to ").trim()))
            }

            isUrlOpenCommand(command) -> {
                AuraCommand.OpenUrl(normalizeUrl(command.removePrefix("open ").trim()))
            }

            isCloseAuraCommand(command) -> {
                AuraCommand.CloseAura
            }

            isContactCreationStarter(command) -> {
                parseIncompleteContactCommand(command) ?: AuraCommand.AskContactName
            }

            startsWithAny(command, "create contact ", "create contacts ", "create a contact ", "create new contact ", "new contact ", "new contacts ") -> {
                parseDirectContactCommand(command)
            }

            startsWithAny(command, "add contact ", "add contacts ", "add a contact ", "add new contact ") -> {
                if (command.contains(" number ")) parseDirectContactCommand(command) else parseAddContactCommand(command)
            }

            startsWithAny(command, "save contact ", "save contacts ", "save a contact ", "save new contact ") -> {
                parseAddContactCommand(command)
            }

            startsWithAny(
                command,
                "remind me to ",
                "create reminder to ",
                "create a reminder to ",
                "set reminder to ",
                "set a reminder to "
            ) -> {
                parseReminderCommand(command)
            }

            startsWithAny(command, "remind me ") -> {
                AuraCommand.Clarify("What should I remind you about, and at what time?")
            }

            startsWithAny(
                command,
                "close ",
                "manage ",
                "stop ",
                "force stop ",
                "app info ",
                "open settings for "
            ) -> {
                parseManageAppCommand(command)
            }

            startsWithAny(
                command,
                "open ",
                "launch ",
                "start ",
                "run "
            ) -> {
                parseOpenAppCommand(command)
            }

            startsWithAny(
                command,
                "set alarm",
                "set an alarm",
                "create alarm",
                "create an alarm",
                "wake me",
                "wake me up"
            ) -> {
                parseAlarmCommand(command)
            }

            startsWithAny(
                command,
                "call ",
                "call my ",
                "call the "
            ) -> {
                parseCallCommand(command)
            }

            startsWithAny(
                command,
                "dial ",
                "dial the number ",
                "phone ",
                "phone number "
            ) -> {
                parseDialCommand(command)
            }

            isIncompleteMessageCommand(command) -> {
                parseIncompleteMessageCommand(command)
            }

            startsWithAny(
                command,
                "text ",
                "text my ",
                "message ",
                "message my ",
                "sms ",
                "send sms ",
                "send a text to ",
                "send text to ",
                "send a message to ",
                "send message to "
            ) -> {
                parseMessageCommand(command)
            }

            startsWithAny(
                command,
                "how long did i use ",
                "how much time did i spend on ",
                "screen time for ",
                "show my screen time for "
            ) -> {
                parseScreenTimeCommand(command)
            }

            isSocialMediaComparisonCommand(command) -> {
                AuraCommand.SocialMediaComparisonQuery
            }

            startsWithAny(
                command,
                "how many times did i open ",
                "how often did i open "
            ) -> {
                parseAppLaunchCountCommand(command)
            }

            startsWithAny(
                command,
                "give me a screen time summary",
                "give me a screen-time summary",
                "screen time summary",
                "screen-time summary",
                "how much screen time"
            ) -> {
                AuraCommand.ScreenTimeSummaryQuery(command.contains("week"))
            }

            startsWithAny(
                command,
                "which apps did i use most ",
                "what are my top apps "
            ) -> {
                parseTopAppsCommand(command)
            }

            else -> {
                AuraCommand.Unsupported
            }
        }
    }

    private fun parseScreenTimeCommand(command: String): AuraCommand {
        val isWeekly = command.contains("week")
        val appName = command
            .replace(Regex("^(how long did i use|how much time did i spend on|screen time for|show my screen time for)\\s+"), "")
            .replace(Regex("\\s+(today|this week)$"), "")
            .trim()
        
        return AuraCommand.ScreenTimeQuery(if (appName.isNotEmpty()) appName else null, isWeekly)
    }

    private fun parseTopAppsCommand(command: String): AuraCommand {
        return AuraCommand.TopAppsQuery(command.contains("week"))
    }

    private fun isCurrentTimeCommand(command: String): Boolean {
        return command in setOf("what time is it", "what's the time", "whats the time", "tell me the time")
    }

    private fun isCurrentDateCommand(command: String): Boolean {
        return command in setOf(
            "what's today's date",
            "whats todays date",
            "what is today's date",
            "what is todays date",
            "what day is it",
            "what's the date",
            "whats the date"
        )
    }

    private fun isPhoneDoctorCommand(command: String): Boolean {
        return command in setOf(
            "what is wrong with my phone",
            "what's wrong with my phone",
            "whats wrong with my phone",
            "how is my phone doing",
            "why is my phone slow",
            "how much storage do i have",
            "how much memory is being used",
            "what's my battery level",
            "whats my battery level",
            "is my phone connected to the internet",
            "give me a phone health report",
            "phone health report"
        )
    }

    private fun isNoteAddCommand(command: String): Boolean {
        return command.startsWith("note ") ||
            command.startsWith("note:") ||
            command.startsWith("add note ") ||
            command.startsWith("add note:")
    }

    private fun parseRememberMemory(command: String): AuraCommand {
        val content = command.replaceFirst(Regex("^remember(?:\\s+that)?\\s*"), "").trim()
        return if (content.isBlank()) AuraCommand.Clarify("What should I remember?") else AuraCommand.RememberMemory(content)
    }

    private fun parseMemorySearch(command: String): AuraCommand {
        val query = command.removePrefix("what do you remember about ").trim()
        return if (query.isBlank()) AuraCommand.Clarify("What should I search your memories for?") else AuraCommand.SearchMemories(query)
    }

    private fun parseForgetMemory(command: String): AuraCommand {
        val query = command
            .replaceFirst(Regex("^forget\\s+(?:(?:my|the)\\s+)?(?:memory\\b\\s*)?(?:about\\s+)?"), "")
            .replace(Regex("\\s+memory$"), "")
            .trim()
        return if (query.isBlank()) AuraCommand.Clarify("Which memory should I forget?") else AuraCommand.ForgetMemory(query)
    }

    private fun parseCreateAutomation(command: String): AuraCommand {
        val match = Regex("^create (?:an )?automation(?: called| named)?\\s+(.+?)\\s+(?:that says|when i say|:)\\s*(.+?)\\s+(?:then|and then)\\s+(.+)$").find(command)
            ?: return AuraCommand.Clarify("Tell me the automation name, trigger phrase, and actions.")
        val name = match.groupValues[1].trim()
        val trigger = match.groupValues[2].trim()
        val actionPhrases = match.groupValues[3].split(Regex("\\s+and then\\s+|\\s+then\\s+|\\s+and\\s+"))
        val actions = actionPhrases.mapNotNull { phrase ->
            val action = route(phrase.trim())
            val intent = ParsedIntent.fromCommand(action)
            if (intent.intentType in setOf("timer.start", "apps.open", "time.current", "date.current")) {
                AutomationAction(intent.intentType, intent.parameters)
            } else null
        }
        return if (name.isBlank() || trigger.isBlank() || actions.size != actionPhrases.size) {
            AuraCommand.Clarify("I only support registered offline actions in automations.")
        } else {
            AuraCommand.CreateAutomation(name, trigger, actions)
        }
    }

    private fun parseAddNoteCommand(command: String): AuraCommand {
        val note = command
            .replaceFirst(Regex("^add\\s+note\\s*:?\\s*"), "")
            .replaceFirst(Regex("^note\\s*:?\\s*"), "")
            .trim()
        return if (note.isBlank()) {
            AuraCommand.Clarify("What should I write in the note?")
        } else {
            AuraCommand.AddNote(note)
        }
    }

    private fun isTimerCommand(command: String): Boolean {
        return Regex("^(set|start)\\s+(?:a\\s+)?\\d+\\s*(second|seconds|minute|minutes|hour|hours)\\s+timer$").matches(command) ||
            Regex("^(set|start)\\s+(?:a\\s+)?timer\\s+for\\s+\\d+\\s*(second|seconds|minute|minutes|hour|hours)$").matches(command) ||
            Regex("^(set|start)\\s+(?:a\\s+)?timer\\s+\\d+\\s*(second|seconds|minute|minutes|hour|hours)$").matches(command)
    }

    private fun parseTimerCommand(command: String): AuraCommand {
        val match = Regex("\\b(\\d+)\\s*(second|seconds|minute|minutes|hour|hours)\\b").find(command)
            ?: return AuraCommand.AskTimerDuration
        val value = match.groupValues[1].toIntOrNull() ?: return AuraCommand.AskTimerDuration
        val unit = match.groupValues[2]
        val minutes = when {
            unit.startsWith("hour") -> value * 60
            unit.startsWith("second") -> if (value <= 0) 0 else 1
            else -> value
        }
        return if (minutes <= 0) AuraCommand.AskTimerDuration else AuraCommand.StartTimer(minutes)
    }

    private fun parseAppLaunchCountCommand(command: String): AuraCommand {
        val appName = command
            .replaceFirst(Regex("^(how many times did i open|how often did i open)\\s+"), "")
            .replace(Regex("\\s+(today|this week)$"), "")
            .trim()

        return if (appName.isBlank()) {
            AuraCommand.Unsupported
        } else {
            AuraCommand.AppLaunchCountQuery(appName, command.contains("week"))
        }
    }

    private fun isSocialMediaComparisonCommand(command: String): Boolean {
        return command.contains("compare") &&
            command.contains("social media") &&
            command.contains("today") &&
            command.contains("week")
    }


    private fun parseReminderCommand(
        command: String
    ): AuraCommand {
        return try {
            val request = reminderParser.parse(command)
            if (request != null) {
                AuraCommand.CreateReminder(request)
            } else {
                val title = reminderTitle(command)
                if (title.isBlank()) AuraCommand.Unsupported else AuraCommand.AskReminderTime(title)
            }
        } catch (e: Exception) {
            AuraCommand.Unsupported
        }
    }

    private fun reminderTitle(command: String): String {
        return command
            .replaceFirst(Regex("^(remind me to|create reminder to|create a reminder to|set reminder to|set a reminder to)\\s+"), "")
            .replace(Regex("\\s+at\\s+\\d{1,2}$"), "")
            .replace(Regex("\\s+(at|by|on|today|tomorrow)\\s*$"), "")
            .trim()
    }

    private fun normalizeInput(input: String): String {
        return input
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9+:/?&=#%._'\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(Regex("[.!?]+$"), "")
    }

    private fun isRadioCommand(command: String): Boolean {
        return Regex("^(turn|switch) (on|off) (bluetooth|wifi|wi-fi|mobile data|airplane mode)$").matches(command) ||
            Regex("^(enable|disable) (bluetooth|wifi|wi-fi|mobile data|airplane mode)$").matches(command)
    }

    private fun parseRadioCommand(command: String): AuraCommand {
        val match = Regex("^(?:turn|switch) (on|off) (bluetooth|wifi|wi-fi|mobile data|airplane mode)$").find(command)
            ?: Regex("^(enable|disable) (bluetooth|wifi|wi-fi|mobile data|airplane mode)$").find(command)
            ?: return AuraCommand.Unsupported
        val rawAction = match.groupValues[1]
        val target = match.groupValues[2].replace("wi-fi", "wifi")
        val action = if (rawAction == "enable") "on" else if (rawAction == "disable") "off" else rawAction
        return AuraCommand.ToggleRadio(target, action)
    }

    private fun isSettingsCommand(command: String): Boolean {
        return command in setOf(
            "open wifi settings", "open wi-fi settings", "open bluetooth settings",
            "open location settings", "open battery settings", "open language settings",
            "open mobile data settings", "open network settings", "open airplane mode settings",
            "open wireless settings"
        ) || command.startsWith("open app info for ")
    }

    private fun isUrlOpenCommand(command: String): Boolean {
        if (!command.startsWith("open ")) return false
        val target = command.removePrefix("open ").trim()
        return target.startsWith("http://") || target.startsWith("https://") ||
            target.contains(".")
    }

    private fun parseSettingsCommand(command: String): AuraCommand {
        if (command.startsWith("open app info for ")) {
            return AuraCommand.OpenSettings("app_info:${command.removePrefix("open app info for ").trim()}")
        }
        val screen = when {
            command.contains("wifi") || command.contains("wi-fi") -> "wifi"
            command.contains("bluetooth") -> "bluetooth"
            command.contains("location") -> "location"
            command.contains("battery") -> "battery"
            command.contains("language") -> "language"
            command.contains("mobile data") -> "mobile_data"
            command.contains("airplane") -> "airplane"
            else -> "network"
        }
        return AuraCommand.OpenSettings(screen)
    }

    private fun normalizeUrl(target: String): String {
        val trimmed = target.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val knownDomain = when (trimmed) {
            "youtube" -> "youtube.com"
            "wikipedia" -> "wikipedia.org"
            "google" -> "google.com"
            else -> trimmed
        }
        return "https://$knownDomain"
    }

    private fun isFlashlightOnCommand(command: String): Boolean {
        return command in setOf(
            "turn on flashlight",
            "turn on the flashlight",
            "turn flashlight on",
            "flashlight on",
            "flash light on",
            "turn on torch",
            "turn on the torch",
            "turn torch on",
            "torch on",
            "switch on flashlight",
            "switch on the flashlight",
            "switch on torch",
            "switch on the torch",
            "light on"
        )
    }

    private fun isFlashlightOffCommand(command: String): Boolean {
        return command in setOf(
            "turn off flashlight",
            "turn off the flashlight",
            "turn flashlight off",
            "flashlight off",
            "flash light off",
            "turn off torch",
            "turn off the torch",
            "turn torch off",
            "torch off",
            "switch off flashlight",
            "switch off the flashlight",
            "switch off torch",
            "switch off the torch",
            "put off flashlight",
            "put off the flashlight",
            "put off torch",
            "put off the torch",
            "light off"
        )
    }

    private fun isCloseAuraCommand(command: String): Boolean {
        return command in setOf(
            "close aura",
            "close the aura app",
            "close yourself",
            "close assistant",
            "exit aura",
            "exit assistant",
            "quit aura",
            "quit assistant",
            "quit",
            "exit"
        )
    }

    private fun parseAddContactCommand(
        command: String
    ): AuraCommand {
        val content = command
            .replaceFirst(
                Regex(
                    "^(add|create|save)\\s+(?:a\\s+|new\\s+)?contacts?\\s+"
                ),
                ""
            )
            .trim()

        val lastSpaceIndex = content.lastIndexOf(" ")

        if (lastSpaceIndex <= 0 || lastSpaceIndex >= content.length - 1) {
            return AuraCommand.Unsupported
        }

        val displayName = content
            .substring(0, lastSpaceIndex)
            .trim()

        val rawPhoneNumber = content
            .substring(lastSpaceIndex + 1)
            .trim()

        val phoneNumber = normalizePhoneNumber(rawPhoneNumber)

        if (displayName.isBlank() || phoneNumber == null) {
            return AuraCommand.Unsupported
        }

        return AuraCommand.AddContact(
            displayName = displayName,
            phoneNumber = phoneNumber
        )
    }

    private fun isContactCreationStarter(command: String): Boolean {
        return command in setOf("add contact", "add a contact", "create contact", "create a contact", "new contact", "save contact") ||
            Regex("^(add|create|save|new)\\s+(?:a\\s+|new\\s+)?contacts?\\s+[^+\\d]+$").matches(command)
    }

    private fun parseIncompleteContactCommand(command: String): AuraCommand? {
        val content = command
            .replaceFirst(Regex("^(add|create|save|new)\\s+(?:a\\s+|new\\s+)?contacts?\\s*"), "")
            .trim()

        if (content.isBlank()) return AuraCommand.AskContactName
        val maybeNumber = normalizePhoneNumber(content)
        return if (maybeNumber == null) AuraCommand.AskContactPhone(content) else null
    }

    private fun parseDirectContactCommand(command: String): AuraCommand {
        val content = command
            .replaceFirst(
                Regex("^(add|create|new)\\s+(?:a\\s+|new\\s+)?contacts?\\s+"),
                ""
            )
            .trim()

        val numberMarkerIndex = content.lastIndexOf(" number ")
        val contentWithoutMarker = if (numberMarkerIndex >= 0) {
            content.removeRange(numberMarkerIndex, numberMarkerIndex + " number ".length).trim()
        } else {
            content
        }

        val match = Regex("^(.+?)\\s+([+]?\\d[\\d\\s]*)$").find(contentWithoutMarker)
            ?: return AuraCommand.Unsupported

        val displayName = match.groupValues[1].trim()
        val phoneNumber = match.groupValues[2].trim().replace(Regex("\\s+"), " ")

        if (displayName.isBlank() || phoneNumber.isBlank()) {
            return AuraCommand.Unsupported
        }

        return AuraCommand.CreateContactDirect(
            displayName = displayName,
            phoneNumber = phoneNumber
        )
    }

    private fun parseManageAppCommand(
        command: String
    ): AuraCommand {
        val appAlias = command
            .replaceFirst(
                Regex(
                    "^(close|manage|stop|force stop|app info|open settings for)\\s+"
                ),
                ""
            )
            .replaceFirst(
                Regex("^the\\s+"),
                ""
            )
            .replaceFirst(
                Regex("^my\\s+"),
                ""
            )
            .replace(Regex("\\s+app$"), "")
            .trim()

        if (appAlias.isBlank()) {
            return AuraCommand.Unsupported
        }

        return AuraCommand.ManageApp(appAlias)
    }

    private fun parseOpenAppCommand(
        command: String
    ): AuraCommand {
        val appAlias = command
            .replaceFirst(
                Regex("^(open|launch|start|run)\\s+"),
                ""
            )
            .replaceFirst(
                Regex("^the\\s+"),
                ""
            )
            .replaceFirst(
                Regex("^my\\s+"),
                ""
            )
            .replace(Regex("\\s+app$"), "")
            .trim()

        if (appAlias.isBlank()) {
            return AuraCommand.Unsupported
        }

        return AuraCommand.OpenApp(appAlias)
    }

    private fun parseAlarmCommand(
        command: String
    ): AuraCommand {
        val normalizedAlarmCommand = command
            .replaceFirst(
                Regex("^wake me up\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replaceFirst(
                Regex("^wake me\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replaceFirst(
                Regex("^create an alarm\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replaceFirst(
                Regex("^create alarm\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replaceFirst(
                Regex("^set an alarm\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replaceFirst(
                Regex("^set alarm\\s*(?:at|for)?\\s*"),
                "set alarm for "
            )
            .replace(Regex("\\s+"), " ")
            .trim()

        val time = AlarmTime.parse(normalizedAlarmCommand)

        return if (time != null) {
            AuraCommand.SetAlarm(time)
        } else {
            AuraCommand.Unsupported
        }
    }

    private fun parseCallCommand(
        command: String
    ): AuraCommand {
        val target = command
            .replaceFirst(Regex("^call\\s+"), "")
            .replaceFirst(Regex("^my\\s+"), "")
            .replaceFirst(Regex("^the\\s+"), "")
            .replaceFirst(Regex("^number\\s+"), "")
            .trim()

        if (target.isBlank()) {
            return AuraCommand.Unsupported
        }

        val phoneNumber = normalizePhoneNumber(target)

        return when {
            phoneNumber != null -> AuraCommand.CallNumber(phoneNumber)
            target.any(Char::isDigit) -> AuraCommand.Unsupported
            else -> AuraCommand.CallContact(target)
        }
    }

    private fun parseDialCommand(
        command: String
    ): AuraCommand {
        val rawNumber = command
            .replaceFirst(
                Regex("^(dial|phone)\\s+"),
                ""
            )
            .replaceFirst(
                Regex("^the\\s+"),
                ""
            )
            .replaceFirst(
                Regex("^number\\s+"),
                ""
            )
            .trim()

        val phoneNumber = normalizePhoneNumber(rawNumber)

        if (phoneNumber != null) {
            return AuraCommand.CallNumber(phoneNumber)
        }

        return AuraCommand.Unsupported
    }

    private fun parseMessageCommand(
        command: String
    ): AuraCommand {
        val content = command
            .replaceFirst(
                Regex(
                    "^(text|message|sms)\\s+(?:my\\s+)?"
                ),
                ""
            )
            .replaceFirst(
                Regex(
                    "^send\\s+(?:an?\\s+)?(?:sms|text|message)\\s+to\\s+"
                ),
                ""
            )
            .replaceFirst(
                Regex("^to\\s+"),
                ""
            )
            .trim()

        val splitIndex = content.indexOf(" ")

        if (splitIndex <= 0 || splitIndex >= content.length - 1) {
            return AuraCommand.Unsupported
        }

        val recipient = content
            .substring(0, splitIndex)
            .trim()

        val message = content
            .substring(splitIndex + 1)
            .trim()

        if (recipient.isBlank() || message.isBlank()) {
            return AuraCommand.Unsupported
        }

        val phoneNumber = normalizePhoneNumber(recipient)

        return if (phoneNumber != null) {
            AuraCommand.SendMessageToNumber(
                phoneNumber = phoneNumber,
                message = message
            )
        } else {
            AuraCommand.SendMessageToContact(
                contactName = recipient,
                message = message
            )
        }
    }

    private fun isIncompleteMessageCommand(command: String): Boolean {
        return command in setOf(
            "text",
            "message",
            "sms",
            "send message",
            "send a message",
            "send message to",
            "send a message to",
            "send text to",
            "send a text to"
        ) || Regex("^(text|message|sms)\\s+(?:my\\s+)?\\S+$").matches(command)
    }

    private fun parseIncompleteMessageCommand(command: String): AuraCommand {
        val recipient = command
            .replaceFirst(Regex("^(text|message|sms)\\s+(?:my\\s+)?"), "")
            .replaceFirst(Regex("^send\\s+(?:an?\\s+)?(?:sms|text|message)\\s*(?:to\\s*)?"), "")
            .trim()

        return if (recipient.isBlank()) {
            AuraCommand.AskMessageRecipient
        } else {
            AuraCommand.AskMessageBody(recipient)
        }
    }

    private fun normalizePhoneNumber(rawNumber: String): String? {
        val trimmed = rawNumber.trim()

        if (trimmed.isBlank()) {
            return null
        }

        val hasLeadingPlus = trimmed.startsWith("+")

        val digits = trimmed.filter { character ->
            character.isDigit()
        }

        if (digits.length !in 7..15 || !trimmed.matches(Regex("[+0-9(). \\-]+"))) {
            return null
        }

        return if (hasLeadingPlus) {
            "+$digits"
        } else {
            digits
        }
    }

    private fun startsWithAny(
        value: String,
        vararg prefixes: String
    ): Boolean {
        return prefixes.any { prefix ->
            value.startsWith(prefix)
        }
    }

    private fun parseUsageLimitCommand(command: String): AuraCommand? {
        val p1 = Regex("remind me if i use (.+?) for more than (\\d+)\\s*(minute|minutes|hour|hours) today")
        val p2 = Regex("if i spend more than (\\d+)\\s*(minute|minutes|hour|hours) on (.+?) today remind me")
        val p3 = Regex("limit my (.+?) time to (\\d+)\\s*(minute|minutes|hour|hours) today and remind me")

        val m1 = p1.matchEntire(command)
        if (m1 != null) {
            val appName = m1.groupValues[1].trim()
            val value = m1.groupValues[2].toIntOrNull() ?: return null
            val unit = m1.groupValues[3]
            val minutes = if (unit.startsWith("hour")) value * 60 else value
            return AuraCommand.SetUsageLimit(appName, minutes)
        }

        val m2 = p2.matchEntire(command)
        if (m2 != null) {
            val value = m2.groupValues[1].toIntOrNull() ?: return null
            val unit = m2.groupValues[2]
            val appName = m2.groupValues[3].trim()
            val minutes = if (unit.startsWith("hour")) value * 60 else value
            return AuraCommand.SetUsageLimit(appName, minutes)
        }

        val m3 = p3.matchEntire(command)
        if (m3 != null) {
            val appName = m3.groupValues[1].trim()
            val value = m3.groupValues[2].toIntOrNull() ?: return null
            val unit = m3.groupValues[3]
            val minutes = if (unit.startsWith("hour")) value * 60 else value
            return AuraCommand.SetUsageLimit(appName, minutes)
        }

        return null
    }

    private fun isReadScreenCommand(command: String): Boolean {
        return command in setOf(
            "read this screen",
            "read screen",
            "what's on my screen",
            "what's on the screen",
            "summarize this page",
            "summarize the page",
            "read the article out loud",
            "read the page",
            "read only the main content",
            "skip navigation",
            "read headings only",
            "read links only"
        )
    }

    private fun isStopReadingCommand(command: String): Boolean {
        return command in setOf(
            "stop reading",
            "cancel reading",
            "be quiet",
            "shut up",
            "stop"
        )
    }

    private fun isContinueReadingCommand(command: String): Boolean {
        return command in setOf("read more", "continue", "continue reading")
    }

    private fun isIncompleteScreenTimeCommand(command: String): Boolean {
        return command in setOf(
            "how long did i use",
            "how much time did i spend on",
            "screen time for",
            "show my screen time for"
        )
    }

    private fun parseScreenReadMode(command: String): ScreenReadMode {
        return when {
            command in setOf("read only the main content", "skip navigation") -> ScreenReadMode.MAIN_CONTENT
            command == "read headings only" -> ScreenReadMode.HEADINGS_ONLY
            command == "read links only" -> ScreenReadMode.LINKS_ONLY
            else -> ScreenReadMode.FULL
        }
    }

    private fun isPowerMenuCommand(command: String): Boolean {
        return command in setOf(
            "turn off phone",
            "reboot phone",
            "power off device",
            "restart phone"
        )
    }

    private fun isDailyOrWeeklyReportCommand(command: String): Boolean {
        return command in setOf(
            "how was my screen time today",
            "give me a daily screen time report",
            "give me a daily screen-time report",
            "how was my screen time this week",
            "give me a weekly screen time report",
            "give me a weekly screen-time report"
        )
    }

    private fun isFocusModeOnCommand(command: String): Boolean {
        return command in setOf("turn on focus mode", "enable focus mode")
    }

    private fun isFocusModeOffCommand(command: String): Boolean {
        return command in setOf("turn off focus mode", "disable focus mode")
    }

    private fun parseFocusModeWindowCommand(command: String): AuraCommand.SetFocusModeWindow? {
        val match = Regex("^set focus mode from (.+?) to (.+)$").matchEntire(command) ?: return null
        val start = parseTimeToMinutes(match.groupValues[1].trim()) ?: return null
        val end = parseTimeToMinutes(match.groupValues[2].trim()) ?: return null
        return AuraCommand.SetFocusModeWindow(start, end)
    }

    private fun parseTimeToMinutes(value: String): Int? {
        val match = Regex("^(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?$").matchEntire(value) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
        val suffix = match.groupValues[3]
        if (hour !in 0..23 || minute !in 0..59) return null
        if (suffix == "am" && hour == 12) hour = 0
        if (suffix == "pm" && hour < 12) hour += 12
        return hour * 60 + minute
    }
}
