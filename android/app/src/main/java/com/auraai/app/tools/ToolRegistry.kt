package com.auraai.app.tools

import com.auraai.app.commands.IntentRiskLevel
import com.auraai.app.commands.ParsedIntent
import java.util.concurrent.CancellationException

enum class ToolValueType {
    STRING,
    INTEGER,
    BOOLEAN
}

enum class ToolConfirmationPolicy {
    NEVER,
    MEDIUM_OR_HIGH_RISK,
    ALWAYS
}

data class ToolParameterDefinition(
    val type: ToolValueType,
    val required: Boolean = true,
    val validate: (Any) -> String? = { null }
)

data class ToolInputSchema(
    val parameters: Map<String, ToolParameterDefinition>,
    val allowAdditionalProperties: Boolean = false,
    val validateArguments: (Map<String, Any>) -> String? = { null }
) {
    fun validate(arguments: Map<String, Any>): String? {
        val extra = arguments.keys - parameters.keys
        if (!allowAdditionalProperties && extra.isNotEmpty()) {
            return "Unexpected argument: ${extra.sorted().first()}"
        }

        for ((name, definition) in parameters) {
            val value = arguments[name]
            if (value == null) {
                if (definition.required) return "Missing required argument: $name"
                continue
            }

            val matchesType = when (definition.type) {
                ToolValueType.STRING -> value is String
                ToolValueType.INTEGER -> value is Int
                ToolValueType.BOOLEAN -> value is Boolean
            }
            if (!matchesType) return "Invalid type for argument: $name"
            definition.validate(value)?.let { return "$name: $it" }
        }
        return validateArguments(arguments)
    }
}

enum class ToolStepStatus {
    SUCCESS,
    FAILED,
    CANCELLED,
    TIMED_OUT
}

data class ToolStepResult(
    val name: String,
    val status: ToolStepStatus,
    val message: String
)

data class ToolExecutionReport(
    val message: String,
    val steps: List<ToolStepResult> = emptyList(),
    val failed: Boolean = false
) {
    val partialSuccess: Boolean
        get() = failed && steps.any { it.status == ToolStepStatus.SUCCESS }

    fun userMessage(): String = if (steps.isEmpty()) {
        message
    } else {
        steps.mapIndexed { index, step ->
            "Step ${index + 1} ${step.status}: ${step.message}"
        }.joinToString(" ")
    }
}

data class ToolExecutionContext(
    val hasPermission: (String) -> Boolean = { true },
    val isCancelled: () -> Boolean = { false },
    val deadlineMillis: Long = Long.MAX_VALUE,
    val currentTimeMillis: () -> Long = System::currentTimeMillis
)

fun interface ToolExecutor {
    fun execute(arguments: Map<String, Any>, context: ToolExecutionContext): ToolExecutionReport
}

fun interface ToolVerificationHandler {
    fun verify(arguments: Map<String, Any>, report: ToolExecutionReport, context: ToolExecutionContext): Boolean
}

data class ToolContract(
    val name: String,
    val inputSchema: ToolInputSchema,
    val riskLevel: IntentRiskLevel,
    val requiredPermissions: Set<String>,
    val confirmationPolicy: ToolConfirmationPolicy,
    val offlineCapable: Boolean,
    val executor: ToolExecutor,
    val verificationHandler: ToolVerificationHandler
)

enum class ToolFailureReason {
    UNKNOWN_TOOL,
    INVALID_ARGUMENTS,
    MISSING_PARAMETER,
    INVALID_PARAMETER,
    AMBIGUOUS,
    SPEECH_NO_RESULT,
    LOW_CONFIDENCE,
    CLARIFICATION_REQUIRED,
    CONFIRMATION_REQUIRED,
    PERMISSION_DENIED,
    CANCELLED,
    TIMEOUT,
    EXECUTION_FAILED,
    VERIFICATION_FAILED,
    UNSUPPORTED_COMMAND
}

sealed interface ToolRegistryResult {
    data class Rejected(val reason: ToolFailureReason, val message: String) : ToolRegistryResult
    data class Completed(val report: ToolExecutionReport, val verified: Boolean) : ToolRegistryResult
}

class ToolRegistry(contracts: Collection<ToolContract>) {
    private val contractsByName = contracts.associateBy(ToolContract::name)

    init {
        require(contractsByName.size == contracts.size) { "Tool names must be unique." }
        require(contracts.all { it.name.isNotBlank() }) { "Tool names must be stable and non-empty." }
    }

    fun execute(
        name: String,
        arguments: Map<String, Any>,
        confidence: Float,
        confirmed: Boolean = false,
        context: ToolExecutionContext = ToolExecutionContext()
    ): ToolRegistryResult = executeInternal(name, arguments, confidence, confirmed, false, null, context)

    fun execute(
        intent: ParsedIntent,
        confirmed: Boolean = false,
        context: ToolExecutionContext = ToolExecutionContext()
    ): ToolRegistryResult {
        if (intent.clarificationReason != null) {
            return rejected(ToolFailureReason.CLARIFICATION_REQUIRED, intent.clarificationReason)
        }
        if (intent.errorReason != null || intent.command == null) {
            return rejected(ToolFailureReason.UNSUPPORTED_COMMAND, intent.errorReason ?: "Unsupported command.")
        }
        return executeInternal(
            intent.intentType,
            intent.parameters,
            intent.confidence,
            confirmed,
            intent.requiresConfirmation,
            intent.riskLevel,
            context
        )
    }

    private fun executeInternal(
        name: String,
        arguments: Map<String, Any>,
        confidence: Float,
        confirmed: Boolean,
        intentRequiresConfirmation: Boolean,
        intentRiskLevel: IntentRiskLevel?,
        context: ToolExecutionContext
    ): ToolRegistryResult {
        val contract = contractsByName[name]
            ?: return rejected(ToolFailureReason.UNKNOWN_TOOL, "Unsupported tool: $name")
        if (confidence !in 0f..1f) {
            return rejected(ToolFailureReason.INVALID_ARGUMENTS, "Confidence must be between 0 and 1.")
        }
        contract.inputSchema.validate(arguments)?.let {
            return rejected(validationFailureReason(it), it)
        }
        if (confidence < 0.4f) {
            return rejected(ToolFailureReason.LOW_CONFIDENCE, "Please rephrase that command.")
        }
        if (confidence < 0.75f) {
            return rejected(ToolFailureReason.CLARIFICATION_REQUIRED, "Please clarify what you want me to do.")
        }

        val effectiveRisk = maxOf(contract.riskLevel, intentRiskLevel ?: IntentRiskLevel.LOW)
        val confirmationRequired = intentRequiresConfirmation ||
            contract.confirmationPolicy == ToolConfirmationPolicy.ALWAYS ||
            effectiveRisk >= IntentRiskLevel.HIGH ||
            (contract.confirmationPolicy == ToolConfirmationPolicy.MEDIUM_OR_HIGH_RISK && effectiveRisk >= IntentRiskLevel.MEDIUM)
        if (confirmationRequired && !confirmed) {
            return rejected(ToolFailureReason.CONFIRMATION_REQUIRED, "This action needs your confirmation.")
        }

        val missingPermission = contract.requiredPermissions.firstOrNull { !context.hasPermission(it) }
        if (missingPermission != null) {
            return rejected(ToolFailureReason.PERMISSION_DENIED, "Permission denied: $missingPermission")
        }
        if (context.isCancelled()) return rejected(ToolFailureReason.CANCELLED, "The action was cancelled.")
        if (context.currentTimeMillis() >= context.deadlineMillis) {
            return rejected(ToolFailureReason.TIMEOUT, "The action timed out before it started.")
        }

        val report = try {
            contract.executor.execute(arguments, context)
        } catch (_: CancellationException) {
            return rejected(ToolFailureReason.CANCELLED, "The action was cancelled.")
        } catch (exception: Exception) {
            return rejected(ToolFailureReason.EXECUTION_FAILED, exception.message ?: "Tool execution failed.")
        }

        if (context.isCancelled()) return rejected(ToolFailureReason.CANCELLED, "The action was cancelled.")
        if (context.currentTimeMillis() >= context.deadlineMillis) {
            return rejected(ToolFailureReason.TIMEOUT, "The action timed out.")
        }
        if (report.failed) {
            return ToolRegistryResult.Completed(report, verified = false)
        }

        val verified = try {
            contract.verificationHandler.verify(arguments, report, context)
        } catch (_: Exception) {
            false
        }
        return if (verified) {
            ToolRegistryResult.Completed(report, verified = true)
        } else {
            rejected(ToolFailureReason.VERIFICATION_FAILED, "The tool result could not be verified.")
        }
    }

    fun validate(name: String, arguments: Map<String, Any>): ToolRegistryResult.Rejected? {
        val contract = contractsByName[name]
            ?: return rejected(ToolFailureReason.UNKNOWN_TOOL, "Unsupported tool: $name")
        val validationError = contract.inputSchema.validate(arguments) ?: return null
        return rejected(validationFailureReason(validationError), validationError)
    }

    fun names(): Set<String> = contractsByName.keys

    fun isOfflineCapable(name: String): Boolean = contractsByName[name]?.offlineCapable == true

    private fun rejected(reason: ToolFailureReason, message: String) =
        ToolRegistryResult.Rejected(reason, ErrorRecovery.message(reason, message))

    private fun validationFailureReason(message: String) = when {
        message.startsWith("Missing required argument:") -> ToolFailureReason.MISSING_PARAMETER
        message.startsWith("Unexpected argument:") -> ToolFailureReason.INVALID_ARGUMENTS
        else -> ToolFailureReason.INVALID_PARAMETER
    }
}

object ErrorRecovery {
    fun message(reason: ToolFailureReason, detail: String? = null): String = when (reason) {
        ToolFailureReason.UNKNOWN_TOOL,
        ToolFailureReason.UNSUPPORTED_COMMAND -> "I do not support that command yet. Please try another command."
        ToolFailureReason.MISSING_PARAMETER -> "I need one more detail. ${detail.orEmpty()}"
        ToolFailureReason.INVALID_PARAMETER,
        ToolFailureReason.INVALID_ARGUMENTS -> "Those details are not valid. ${detail.orEmpty()}"
        ToolFailureReason.AMBIGUOUS -> detail ?: "I found more than one match. Which one do you mean?"
        ToolFailureReason.SPEECH_NO_RESULT -> "I did not hear a command. Please try again."
        ToolFailureReason.LOW_CONFIDENCE -> "I am not sure what you mean. Please rephrase that command."
        ToolFailureReason.CLARIFICATION_REQUIRED -> detail ?: "Please clarify what you want me to do."
        ToolFailureReason.CONFIRMATION_REQUIRED -> "This action needs your confirmation."
        ToolFailureReason.PERMISSION_DENIED -> detail ?: "The required permission was denied."
        ToolFailureReason.CANCELLED -> "The action was cancelled."
        ToolFailureReason.TIMEOUT -> "The action timed out. Please try again."
        ToolFailureReason.EXECUTION_FAILED -> detail ?: "The action failed before it could complete."
        ToolFailureReason.VERIFICATION_FAILED -> "I could not verify that the action succeeded. Please check before trying again."
    }
}