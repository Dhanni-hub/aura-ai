package com.auraai.app.automation

import com.auraai.app.tools.ToolExecutionContext
import com.auraai.app.tools.ToolExecutionReport
import com.auraai.app.tools.ToolRegistry
import com.auraai.app.tools.ToolRegistryResult

sealed interface AutomationResult {
    data class Created(val automation: AuraAutomation) : AutomationResult
    data class Executed(val automation: AuraAutomation, val report: ToolExecutionReport) : AutomationResult
    data class Rejected(val message: String) : AutomationResult
}

class AuraAutomationService(
    private val repository: AuraAutomationRepository,
    private val registry: ToolRegistry,
    private val now: () -> Long = System::currentTimeMillis
) {
    fun create(request: NewAuraAutomation): AutomationResult {
        val name = request.name.trim()
        val trigger = request.triggerPhrase.trim()
        if (name.isBlank() || trigger.isBlank() || request.actions.isEmpty()) {
            return AutomationResult.Rejected("An automation needs a name, trigger phrase, and at least one action.")
        }
        request.actions.forEach { action ->
            if (!registry.isOfflineCapable(action.toolName)) {
                return AutomationResult.Rejected("Automation action is not available offline: ${action.toolName}")
            }
            registry.validate(action.toolName, action.arguments)?.let { return AutomationResult.Rejected(it.message) }
        }
        if (repository.findByTriggerPhrase(trigger) != null) {
            return AutomationResult.Rejected("An enabled automation already uses that trigger phrase.")
        }
        return AutomationResult.Created(repository.insert(NewAuraAutomation(name, trigger, request.actions), now()))
    }

    fun update(id: Long, request: NewAuraAutomation): AutomationResult {
        val existing = repository.findById(id) ?: return AutomationResult.Rejected("That automation no longer exists.")
        val name = request.name.trim()
        val trigger = request.triggerPhrase.trim()
        if (name.isBlank() || trigger.isBlank() || request.actions.isEmpty()) {
            return AutomationResult.Rejected("An automation needs a name, trigger phrase, and at least one action.")
        }
        request.actions.forEach { action ->
            if (!registry.isOfflineCapable(action.toolName)) {
                return AutomationResult.Rejected("Automation action is not available offline: ${action.toolName}")
            }
            registry.validate(action.toolName, action.arguments)?.let { return AutomationResult.Rejected(it.message) }
        }
        val duplicate = repository.list().firstOrNull {
            it.id != id && it.triggerPhrase.equals(trigger, ignoreCase = true)
        }
        if (duplicate != null) return AutomationResult.Rejected("Another automation already uses that trigger phrase.")
        return if (repository.update(id, NewAuraAutomation(name, trigger, request.actions), now())) {
            AutomationResult.Created(repository.findById(id) ?: existing)
        } else {
            AutomationResult.Rejected("I could not update that automation.")
        }
    }

    fun execute(triggerPhrase: String, context: ToolExecutionContext = ToolExecutionContext()): AutomationResult {
        val automation = repository.findByTriggerPhrase(triggerPhrase)
            ?: return AutomationResult.Rejected("I could not find an enabled automation for that phrase.")
        val steps = mutableListOf<com.auraai.app.tools.ToolStepResult>()
        for (action in automation.actions) {
            when (val result = registry.execute(action.toolName, action.arguments, 1f, confirmed = true, context = context)) {
                is ToolRegistryResult.Completed -> {
                    steps += result.report.steps.ifEmpty {
                        listOf(com.auraai.app.tools.ToolStepResult(action.toolName, if (result.report.failed) com.auraai.app.tools.ToolStepStatus.FAILED else com.auraai.app.tools.ToolStepStatus.SUCCESS, result.report.message))
                    }
                    if (result.report.failed) break
                }
                is ToolRegistryResult.Rejected -> {
                    steps += com.auraai.app.tools.ToolStepResult(action.toolName, com.auraai.app.tools.ToolStepStatus.FAILED, result.message)
                    break
                }
            }
        }
        val failed = steps.any { it.status != com.auraai.app.tools.ToolStepStatus.SUCCESS }
        val report = ToolExecutionReport("Automation ${if (failed) "partially completed" else "completed"}.", steps, failed)
        if (!failed) repository.recordExecution(automation.id, now())
        return AutomationResult.Executed(repository.findById(automation.id) ?: automation, report)
    }

    fun delete(id: Long): Boolean = repository.delete(id)

    fun setEnabled(id: Long, enabled: Boolean): Boolean = repository.setEnabled(id, enabled, now())
}