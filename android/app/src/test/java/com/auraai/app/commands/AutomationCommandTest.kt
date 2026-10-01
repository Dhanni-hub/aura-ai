package com.auraai.app.commands

import org.junit.Assert.*
import org.junit.Test

class AutomationCommandTest {
    private val router = CommandRouter()

    @Test
    fun `parses automation creation with registered actions`() {
        val command = router.route("create an automation called study mode when I say study mode then start a 50 minute timer and open my study notes")

        assertTrue(command is AuraCommand.CreateAutomation)
        command as AuraCommand.CreateAutomation
        assertEquals("study mode", command.name)
        assertEquals("study mode", command.triggerPhrase)
        assertEquals(listOf("timer.start", "apps.open"), command.actions.map { it.toolName })
    }

    @Test
    fun `parses automation management commands`() {
        assertEquals(AuraCommand.ListAutomations, router.route("show my automations"))
        assertEquals(AuraCommand.SetAutomationEnabled("study mode", false), router.route("disable automation study mode"))
        assertEquals(AuraCommand.DeleteAutomation("study mode"), router.route("delete automation study mode"))
    }
}