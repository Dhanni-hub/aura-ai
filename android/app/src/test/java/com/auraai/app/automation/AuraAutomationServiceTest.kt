package com.auraai.app.automation

import com.auraai.app.commands.IntentRiskLevel
import com.auraai.app.tools.*
import org.junit.Assert.*
import org.junit.Test

class AuraAutomationServiceTest {
    @Test
    fun `create validates registered offline actions and trigger executes sequentially`() {
        val calls = mutableListOf<String>()
        val registry = ToolRegistry(listOf(
            contract("first", calls),
            contract("second", calls)
        ))
        val repository = InMemoryAuraAutomationRepository()
        val service = AuraAutomationService(repository, registry, now = { 42L })

        val created = service.create(NewAuraAutomation("Study mode", "study mode", listOf(
            AutomationAction("first", emptyMap()),
            AutomationAction("second", emptyMap())
        ))) as AutomationResult.Created
        val executed = service.execute("STUDY MODE") as AutomationResult.Executed

        assertEquals(created.automation.id, executed.automation.id)
        assertEquals(listOf("first", "second"), calls)
        assertEquals(1, repository.findById(created.automation.id)?.executionCount)
    }

    @Test
    fun `unknown or offline actions are rejected`() {
        val registry = ToolRegistry(listOf(contract("known", mutableListOf(), offline = false)))
        val service = AuraAutomationService(InMemoryAuraAutomationRepository(), registry)

        val result = service.create(NewAuraAutomation("Bad", "bad", listOf(AutomationAction("missing", emptyMap()))))

        assertTrue(result is AutomationResult.Rejected)
    }

    @Test
    fun `update validates action and preserves execution metadata`() {
        val calls = mutableListOf<String>()
        val repository = InMemoryAuraAutomationRepository()
        val service = AuraAutomationService(repository, ToolRegistry(listOf(contract("first", calls), contract("second", calls))), now = { 42L })
        val created = (service.create(NewAuraAutomation("Study", "study", listOf(AutomationAction("first", emptyMap())))) as AutomationResult.Created).automation
        service.execute("study")

        val updated = service.update(created.id, NewAuraAutomation("Focus", "focus", listOf(AutomationAction("second", emptyMap())))) as AutomationResult.Created

        assertEquals("Focus", updated.automation.name)
        assertEquals("focus", updated.automation.triggerPhrase)
        assertEquals("second", updated.automation.actions.single().toolName)
        assertEquals(1, updated.automation.executionCount)
        assertEquals(created.createdAt, updated.automation.createdAt)
        assertEquals(42L, updated.automation.updatedAt)
    }

    private fun contract(name: String, calls: MutableList<String>, offline: Boolean = true) = ToolContract(
        name = name,
        inputSchema = ToolInputSchema(emptyMap()),
        riskLevel = IntentRiskLevel.LOW,
        requiredPermissions = emptySet(),
        confirmationPolicy = ToolConfirmationPolicy.NEVER,
        offlineCapable = offline,
        executor = ToolExecutor { _, _ -> calls += name; ToolExecutionReport("ok") },
        verificationHandler = ToolVerificationHandler { _, _, _ -> true }
    )
}