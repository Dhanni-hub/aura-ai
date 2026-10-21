package com.auraai.app.tools

import com.auraai.app.commands.IntentRiskLevel
import com.auraai.app.commands.CommandRouter
import com.auraai.app.commands.AuraCommand
import com.auraai.app.commands.ParsedIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

class ToolRegistryTest {
    private val validArguments = mapOf("minutes" to 10)

    @Test
    fun rejectsUnknownToolsAndExtraOrInvalidArguments() {
        val registry = registry()

        assertRejected(ToolFailureReason.UNKNOWN_TOOL, registry.execute("missing", validArguments, 0.95f))
        assertRejected(ToolFailureReason.MISSING_PARAMETER, registry.execute("timer.start", emptyMap(), 0.95f))
        assertRejected(ToolFailureReason.INVALID_ARGUMENTS, registry.execute("timer.start", validArguments + ("extra" to 1), 0.95f))
        assertRejected(ToolFailureReason.INVALID_PARAMETER, registry.execute("timer.start", mapOf("minutes" to -1), 0.95f))
    }

    @Test
    fun confidenceAndRiskRequireClarificationOrConfirmation() {
        val ambiguous = registry().execute("timer.start", validArguments, 0.6f)
        assertRejected(ToolFailureReason.CLARIFICATION_REQUIRED, ambiguous)

        val highRisk = registry(risk = IntentRiskLevel.HIGH).execute("timer.start", validArguments, 0.99f)
        assertRejected(ToolFailureReason.CONFIRMATION_REQUIRED, highRisk)
    }

    @Test
    fun permissionDenialStopsBeforeExecutor() {
        var executed = false
        val result = registry(
            permissions = setOf("android.permission.TEST"),
            executor = { _, _ -> executed = true; success() }
        ).execute("timer.start", validArguments, 0.95f, confirmed = true, context = ToolExecutionContext(hasPermission = { false }))

        assertRejected(ToolFailureReason.PERMISSION_DENIED, result)
        assertFalse(executed)
    }

    @Test
    fun cancellationAndTimeoutDoNotReportSuccess() {
        val cancelled = registry().execute("timer.start", validArguments, 0.95f, context = ToolExecutionContext(isCancelled = { true }))
        assertRejected(ToolFailureReason.CANCELLED, cancelled)

        var now = 1L
        val timedOut = registry(executor = { _, _ -> now = 10L; success() }).execute(
            "timer.start",
            validArguments,
            0.95f,
            context = ToolExecutionContext(deadlineMillis = 5L, currentTimeMillis = { now })
        )
        assertRejected(ToolFailureReason.TIMEOUT, timedOut)
    }

    @Test
    fun executionAndVerificationFailuresAreSurfaced() {
        val failed = registry(executor = { _, _ -> throw IllegalStateException("no service") })
            .execute("timer.start", validArguments, 0.95f)
        assertRejected(ToolFailureReason.EXECUTION_FAILED, failed)

        val unverified = registry(verifier = { _, _, _ -> false })
            .execute("timer.start", validArguments, 0.95f)
        assertRejected(ToolFailureReason.VERIFICATION_FAILED, unverified)

        val cancelled = registry(executor = { _, _ -> throw CancellationException() })
            .execute("timer.start", validArguments, 0.95f)
        assertRejected(ToolFailureReason.CANCELLED, cancelled)
    }

    @Test
    fun partialSuccessKeepsCompletedAndFailedSteps() {
        val report = ToolExecutionReport(
            message = "Timer started, but notification could not be scheduled.",
            steps = listOf(
                ToolStepResult("create_timer", ToolStepStatus.SUCCESS, "Timer started."),
                ToolStepResult("schedule_notification", ToolStepStatus.FAILED, "Notification permission denied.")
            ),
            failed = true
        )
        val result = registry(executor = { _, _ -> report }).execute("timer.start", validArguments, 0.95f)
        assertTrue(report.partialSuccess)
        assertTrue(result is ToolRegistryResult.Completed)
        assertEquals(report.steps, (result as ToolRegistryResult.Completed).report.steps)
        assertFalse(result.verified)
        assertEquals("Step 1 SUCCESS: Timer started. Step 2 FAILED: Notification permission denied.", report.userMessage())
    }

    @Test
    fun auraCatalogRejectsUnknownAndMalformedIntentArguments() {
        val catalog = AuraToolContracts.createRegistry(
            executor = { ToolExecutor { _, _ -> success() } },
            verifier = { ToolVerificationHandler { _, _, _ -> true } }
        )

        assertTrue(catalog.names().containsAll(AuraToolContracts.names()))
        assertEquals(null, AuraToolContracts.validateIntent("calls.place", mapOf("contactName" to "Jane")))
        assertTrue(AuraToolContracts.validateIntent("calls.place", emptyMap()) != null)
        assertTrue(AuraToolContracts.validateIntent("calls.place", mapOf("contactName" to "Jane", "phoneNumber" to "+12025550123")) != null)
        assertTrue(AuraToolContracts.validateIntent("timer.start", mapOf("durationMinutes" to -2)) != null)
        assertTrue(AuraToolContracts.validateIntent("not.registered", emptyMap()) != null)
        assertEquals(null, AuraToolContracts.validateIntent("alarms.set", mapOf("hour" to 18, "minute" to 30)))
        assertTrue(AuraToolContracts.validateIntent("alarms.set", mapOf("hour" to 26, "minute" to 30)) != null)
        assertTrue(AuraToolContracts.validateIntent("calls.place", mapOf("phoneNumber" to "abc12345678")) != null)
    }

    @Test
    fun allMemoryToolsAreRegisteredOfflineWithValidatedArguments() {
        val registry = AuraToolContracts.createRegistry(
            executor = { ToolExecutor { _, _ -> success() } },
            verifier = { ToolVerificationHandler { _, _, _ -> true } }
        )
        val memoryTools = setOf("memory.create", "memory.search", "memory.list", "memory.delete", "memory.clear")

        assertTrue(registry.names().containsAll(memoryTools))
        assertTrue(memoryTools.all(registry::isOfflineCapable))
        assertEquals(null, AuraToolContracts.validateIntent("memory.create", mapOf("content" to "charger bedroom", "source" to "user_command", "confidence" to 95)))
        assertEquals(null, AuraToolContracts.validateIntent("memory.delete", mapOf("query" to "charger")))
        assertTrue(AuraToolContracts.validateIntent("memory.create", mapOf("content" to " ", "source" to "user_command", "confidence" to 95)) != null)
        assertTrue(AuraToolContracts.validateIntent("memory.delete", emptyMap()) != null)
    }

    @Test
    fun parsedIntentExecutionHonorsClarificationAndIntentConfirmation() {
        val registry = AuraToolContracts.createRegistry(
            executor = { ToolExecutor { _, _ -> success() } },
            verifier = { ToolVerificationHandler { _, _, _ -> true } }
        )
        val router = CommandRouter()

        assertRejected(ToolFailureReason.CLARIFICATION_REQUIRED, registry.execute(router.parseIntent("Set a timer.")))
        assertRejected(ToolFailureReason.UNSUPPORTED_COMMAND, registry.execute(router.parseIntent("sing a song")))
        assertRejected(ToolFailureReason.CONFIRMATION_REQUIRED, registry.execute(router.parseIntent("call +12025550123")))
        val confirmed = registry.execute(router.parseIntent("call +12025550123"), confirmed = true)
        assertTrue(confirmed is ToolRegistryResult.Completed && confirmed.verified)
    }

    @Test
    fun recoveryMessagesCoverSpeechPermissionsAndAmbiguity() {
        assertEquals(AuraResponseCopy.NO_SPEECH, ErrorRecovery.message(ToolFailureReason.SPEECH_NO_RESULT))
        assertEquals(AuraResponseCopy.PERMISSION_REQUIRED, ErrorRecovery.message(ToolFailureReason.PERMISSION_DENIED, "Contacts"))
        assertEquals(AuraResponseCopy.UNSUPPORTED, ErrorRecovery.message(ToolFailureReason.UNSUPPORTED_COMMAND))
        assertEquals(AuraResponseCopy.MISSING_INFORMATION, ErrorRecovery.message(ToolFailureReason.MISSING_PARAMETER, "duration"))
        assertEquals(AuraResponseCopy.EXECUTION_FAILED, ErrorRecovery.message(ToolFailureReason.EXECUTION_FAILED, "details"))
        assertTrue(ErrorRecovery.message(ToolFailureReason.AMBIGUOUS).contains("more than one"))
        assertTrue(ErrorRecovery.message(ToolFailureReason.CANCELLED).contains("cancelled"))
    }

    @Test
    fun overlayErrorsUseConciseProfessionalCopy() {
        assertEquals(AuraResponseCopy.NO_SPEECH, AuraResponseCopy.forError("Speech timeout: no speech detected"))
        assertEquals(AuraResponseCopy.UNCLEAR_SPEECH, AuraResponseCopy.forError("Couldn't understand the command"))
        assertEquals(AuraResponseCopy.UNSUPPORTED, AuraResponseCopy.forError("Unsupported command"))
        assertEquals(AuraResponseCopy.MISSING_INFORMATION, AuraResponseCopy.forError("Missing required argument"))
        assertEquals(AuraResponseCopy.PERMISSION_REQUIRED, AuraResponseCopy.forError("Microphone permission denied"))
        assertEquals(AuraResponseCopy.EXECUTION_FAILED, AuraResponseCopy.forError("Unexpected tool failure"))
    }

    @Test
    fun parsedIntentRiskCanRequireConfirmationEvenWhenContractIsLowRisk() {
        val intent = ParsedIntent(
            intentType = "timer.start",
            parameters = mapOf("durationMinutes" to 10),
            confidence = 0.99f,
            requiresConfirmation = false,
            riskLevel = IntentRiskLevel.CRITICAL,
            command = AuraCommand.StartTimer(10)
        )

        val catalog = AuraToolContracts.createRegistry(
            executor = { ToolExecutor { _, _ -> success() } },
            verifier = { ToolVerificationHandler { _, _, _ -> true } }
        )
        assertRejected(ToolFailureReason.CONFIRMATION_REQUIRED, catalog.execute(intent))
    }

    private fun registry(
        risk: IntentRiskLevel = IntentRiskLevel.LOW,
        permissions: Set<String> = emptySet(),
        executor: ToolExecutor = ToolExecutor { _, _ -> success() },
        verifier: ToolVerificationHandler = ToolVerificationHandler { _, report, _ -> !report.failed }
    ) = ToolRegistry(
        listOf(
            ToolContract(
                name = "timer.start",
                inputSchema = ToolInputSchema(
                    mapOf(
                        "minutes" to ToolParameterDefinition(ToolValueType.INTEGER) { value ->
                            if ((value as Int) in 1..1440) null else "must be between 1 and 1440"
                        }
                    )
                ),
                riskLevel = risk,
                requiredPermissions = permissions,
                confirmationPolicy = ToolConfirmationPolicy.MEDIUM_OR_HIGH_RISK,
                offlineCapable = true,
                executor = executor,
                verificationHandler = verifier
            )
        )
    )

    private fun success() = ToolExecutionReport("Timer started.")

    private fun assertRejected(reason: ToolFailureReason, result: ToolRegistryResult) {
        assertTrue(result is ToolRegistryResult.Rejected)
        assertEquals(reason, (result as ToolRegistryResult.Rejected).reason)
    }
}