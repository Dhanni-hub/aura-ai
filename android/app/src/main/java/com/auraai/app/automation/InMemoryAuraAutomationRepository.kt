package com.auraai.app.automation

class InMemoryAuraAutomationRepository : AuraAutomationRepository {
    private val automations = linkedMapOf<Long, AuraAutomation>()
    private var nextId = 1L

    override fun insert(automation: NewAuraAutomation, timestamp: Long): AuraAutomation {
        val saved = AuraAutomation(nextId++, automation.name, automation.triggerPhrase, automation.actions, true, 0, null, timestamp, timestamp)
        automations[saved.id] = saved
        return saved
    }

    override fun list(): List<AuraAutomation> = automations.values.toList()

    override fun findById(id: Long): AuraAutomation? = automations[id]

    override fun findByTriggerPhrase(triggerPhrase: String): AuraAutomation? = automations.values
        .firstOrNull { it.enabled && it.triggerPhrase.equals(triggerPhrase.trim(), ignoreCase = true) }

    override fun update(id: Long, automation: NewAuraAutomation, timestamp: Long): Boolean {
        val current = automations[id] ?: return false
        automations[id] = current.copy(
            name = automation.name,
            triggerPhrase = automation.triggerPhrase,
            actions = automation.actions,
            updatedAt = timestamp
        )
        return true
    }

    override fun setEnabled(id: Long, enabled: Boolean, timestamp: Long): Boolean {
        val current = automations[id] ?: return false
        automations[id] = current.copy(enabled = enabled, updatedAt = timestamp)
        return true
    }

    override fun delete(id: Long): Boolean = automations.remove(id) != null

    override fun recordExecution(id: Long, timestamp: Long): Boolean {
        val current = automations[id] ?: return false
        automations[id] = current.copy(executionCount = current.executionCount + 1, lastExecutedAt = timestamp, updatedAt = timestamp)
        return true
    }
}