package com.auraai.app.tools

import com.auraai.app.commands.IntentRiskLevel

object AuraToolContracts {
    private data class Definition(
        val name: String,
        val parameters: Map<String, ToolParameterDefinition> = emptyMap(),
        val risk: IntentRiskLevel = IntentRiskLevel.LOW,
        val permissions: Set<String> = emptySet(),
        val confirmation: ToolConfirmationPolicy = ToolConfirmationPolicy.NEVER,
        val offline: Boolean = true,
        val validateArguments: (Map<String, Any>) -> String? = { null }
    )

    private fun text(required: Boolean = true, validate: (String) -> String? = { null }) =
        ToolParameterDefinition(ToolValueType.STRING, required) { value -> validate(value as String) }

    private fun number(required: Boolean = true, validate: (Int) -> String? = { null }) =
        ToolParameterDefinition(ToolValueType.INTEGER, required) { value -> validate(value as Int) }

    private fun flag(required: Boolean = true) = ToolParameterDefinition(ToolValueType.BOOLEAN, required)

    private val definitions = listOf(
        Definition("flashlight.on", risk = IntentRiskLevel.MEDIUM, permissions = setOf("android.permission.CAMERA")),
        Definition("flashlight.off", risk = IntentRiskLevel.MEDIUM, permissions = setOf("android.permission.CAMERA")),
        Definition("apps.open", mapOf("app" to text(validate = ::nonBlank))),
        Definition("apps.manage", mapOf("app" to text(validate = ::nonBlank)), IntentRiskLevel.MEDIUM),
        Definition("assistant.close"),
        Definition("companion.start"),
        Definition("companion.pause"),
        Definition("companion.resume"),
        Definition("companion.end"),
        Definition("alarms.set", mapOf("hour" to number(validate = ::alarmHour), "minute" to number(validate = ::minutesOfHour)), IntentRiskLevel.HIGH, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("reminders.create", mapOf("title" to text(validate = ::nonBlank), "scheduledAt" to text(validate = ::dateTime)), IntentRiskLevel.MEDIUM, setOf("android.permission.WRITE_CALENDAR"), ToolConfirmationPolicy.ALWAYS),
        Definition("calls.place", mapOf("phoneNumber" to text(false, ::validPhone), "contactName" to text(false, ::nonBlank)), IntentRiskLevel.HIGH, setOf("android.permission.CALL_PHONE"), ToolConfirmationPolicy.ALWAYS, validateArguments = ::exactlyOneRecipient),
        Definition("messages.send", mapOf("phoneNumber" to text(false, ::validPhone), "contactName" to text(false, ::nonBlank), "message" to text(validate = ::nonBlank)), IntentRiskLevel.HIGH, setOf("android.permission.SEND_SMS"), ToolConfirmationPolicy.ALWAYS, validateArguments = ::exactlyOneRecipient),
        Definition("contacts.add", mapOf("displayName" to text(validate = ::nonBlank), "phoneNumber" to text(validate = ::validPhone)), IntentRiskLevel.MEDIUM, setOf("android.permission.WRITE_CONTACTS"), ToolConfirmationPolicy.ALWAYS),
        Definition("contacts.create", mapOf("displayName" to text(validate = ::nonBlank), "phoneNumber" to text(validate = ::validPhone)), IntentRiskLevel.MEDIUM, setOf("android.permission.WRITE_CONTACTS"), ToolConfirmationPolicy.ALWAYS),
        Definition("screen_time.query", mapOf("appName" to text(false), "weekly" to flag()), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("screen_time.summary", mapOf("weekly" to flag()), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("screen_time.top_apps", mapOf("weekly" to flag()), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("apps.launch_count", mapOf("appName" to text(validate = ::nonBlank), "weekly" to flag()), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("screen_time.social_comparison", risk = IntentRiskLevel.MEDIUM, permissions = setOf("usage_access")),
        Definition("system.open_url", mapOf("url" to text(validate = ::validUrl)), IntentRiskLevel.MEDIUM, offline = false),
        Definition("system.open_settings", mapOf("screen" to text(validate = ::nonBlank))),
        Definition("system.radio_settings", mapOf("target" to text(validate = ::supportedRadioTarget), "action" to text(validate = ::onOff)), IntentRiskLevel.MEDIUM),
        Definition("screen_time.set_limit", mapOf("appName" to text(validate = ::nonBlank), "thresholdMinutes" to number(validate = ::positive)), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("timer.start", mapOf("durationMinutes" to number(validate = ::timerDuration))),
        Definition("stopwatch.start"),
        Definition("stopwatch.stop"),
        Definition("stopwatch.reset"),
        Definition("stopwatch.elapsed"),
        Definition("notes.add", mapOf("text" to text(validate = ::nonBlank)), IntentRiskLevel.MEDIUM),
        Definition("notes.show"),
        Definition("notes.clear", risk = IntentRiskLevel.HIGH, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("memory.create", mapOf("content" to text(validate = ::nonBlank), "category" to text(false), "source" to text(), "confidence" to number(validate = ::confidencePercent)), IntentRiskLevel.MEDIUM, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("memory.search", mapOf("query" to text(validate = ::nonBlank))),
        Definition("memory.list"),
        Definition("memory.delete", mapOf("query" to text(validate = ::nonBlank)), IntentRiskLevel.HIGH, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("memory.clear", risk = IntentRiskLevel.HIGH, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("automation.create", mapOf("name" to text(validate = ::nonBlank), "triggerPhrase" to text(validate = ::nonBlank), "actionCount" to number(validate = ::positive)), IntentRiskLevel.MEDIUM, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("automation.list"),
        Definition("automation.set_enabled", mapOf("name" to text(validate = ::nonBlank), "enabled" to flag()), IntentRiskLevel.MEDIUM, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("automation.delete", mapOf("name" to text(validate = ::nonBlank)), IntentRiskLevel.HIGH, confirmation = ToolConfirmationPolicy.ALWAYS),
        Definition("automation.run", mapOf("triggerPhrase" to text(validate = ::nonBlank))),
        Definition("time.current"),
        Definition("date.current"),
        Definition("phone.health_report"),
        Definition("screen.read", mapOf("mode" to text(validate = ::screenReadMode)), IntentRiskLevel.MEDIUM, setOf("accessibility")),
        Definition("screen.stop_reading"),
        Definition("screen.continue_reading"),
        Definition("system.power_menu", risk = IntentRiskLevel.MEDIUM),
        Definition("screen_time.report", mapOf("weekly" to flag()), IntentRiskLevel.MEDIUM, setOf("usage_access")),
        Definition("focus_mode.enable", risk = IntentRiskLevel.MEDIUM, permissions = setOf("usage_access")),
        Definition("focus_mode.disable", risk = IntentRiskLevel.MEDIUM, permissions = setOf("usage_access")),
        Definition("focus_mode.set_window", mapOf("startMinutes" to number(validate = ::minutesOfDay), "endMinutes" to number(validate = ::minutesOfDay)), IntentRiskLevel.MEDIUM, setOf("usage_access"))
    )

    fun names(): Set<String> = definitions.mapTo(linkedSetOf(), Definition::name)

    fun createRegistry(
        executor: (String) -> ToolExecutor,
        verifier: (String) -> ToolVerificationHandler
    ): ToolRegistry = ToolRegistry(
        definitions.map { definition ->
            ToolContract(
                name = definition.name,
                inputSchema = ToolInputSchema(definition.parameters, validateArguments = definition.validateArguments),
                riskLevel = definition.risk,
                requiredPermissions = definition.permissions,
                confirmationPolicy = definition.confirmation,
                offlineCapable = definition.offline,
                executor = executor(definition.name),
                verificationHandler = verifier(definition.name)
            )
        }
    )

    fun validateIntent(name: String, arguments: Map<String, Any>): String? {
        if (name in setOf("clarification", "empty", "unsupported")) return null
        val definition = definitions.firstOrNull { it.name == name } ?: return "Unknown tool: $name"
        return ToolInputSchema(definition.parameters, validateArguments = definition.validateArguments).validate(arguments)
    }

    private fun nonBlank(value: String) = if (value.isBlank()) "must not be blank" else null
    private fun exactlyOneRecipient(arguments: Map<String, Any>): String? {
        val hasPhone = (arguments["phoneNumber"] as? String)?.isNotBlank() == true
        val hasContact = (arguments["contactName"] as? String)?.isNotBlank() == true
        return if (hasPhone xor hasContact) null else "provide exactly one contact name or phone number"
    }
    private fun validPhone(value: String): String? {
        val digits = value.count(Char::isDigit)
        return if (digits in 7..15 && value.matches(Regex("[+0-9(). \\-]+"))) null else "must be a valid number with 7 to 15 digits"
    }
    private fun validUrl(value: String) = if (value.startsWith("https://") || value.startsWith("http://")) null else "must use http or https"
    private fun supportedRadioTarget(value: String) = if (value in setOf("bluetooth", "wifi", "mobile data", "airplane")) null else "is not supported"
    private fun onOff(value: String) = if (value in setOf("on", "off")) null else "must be on or off"
    private fun positive(value: Int) = if (value > 0) null else "must be positive"
    private fun confidencePercent(value: Int) = if (value in 0..100) null else "must be between 0 and 100"
    private fun timerDuration(value: Int) = if (value in 1..1440) null else "must be between 1 and 1440 minutes"
    private fun minutesOfDay(value: Int) = if (value in 0..1439) null else "must be between 0 and 1439"
    private fun alarmHour(value: Int) = if (value in 0..23) null else "must be between 0 and 23"
    private fun minutesOfHour(value: Int) = if (value in 0..59) null else "must be between 0 and 59"
    private fun dateTime(value: String) = runCatching { java.time.LocalDateTime.parse(value); null }
        .getOrElse { "must be a valid local date and time" }
    private fun screenReadMode(value: String) = if (value in setOf("FULL", "MAIN_CONTENT", "HEADINGS_ONLY", "LINKS_ONLY")) null else "is not supported"
}