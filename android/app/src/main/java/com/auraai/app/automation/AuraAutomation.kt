package com.auraai.app.automation

data class AutomationAction(
    val toolName: String,
    val arguments: Map<String, Any>
)

data class AuraAutomation(
    val id: Long,
    val name: String,
    val triggerPhrase: String,
    val actions: List<AutomationAction>,
    val enabled: Boolean,
    val executionCount: Int,
    val lastExecutedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class NewAuraAutomation(
    val name: String,
    val triggerPhrase: String,
    val actions: List<AutomationAction>
)

interface AuraAutomationRepository {
    fun insert(automation: NewAuraAutomation, timestamp: Long): AuraAutomation
    fun list(): List<AuraAutomation>
    fun findById(id: Long): AuraAutomation?
    fun findByTriggerPhrase(triggerPhrase: String): AuraAutomation?
    fun update(id: Long, automation: NewAuraAutomation, timestamp: Long): Boolean
    fun setEnabled(id: Long, enabled: Boolean, timestamp: Long): Boolean
    fun delete(id: Long): Boolean
    fun recordExecution(id: Long, timestamp: Long): Boolean
}