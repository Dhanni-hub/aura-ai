package com.auraai.app.tasks

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.UUID
import java.util.concurrent.Executor
import com.auraai.app.persistence.AuraDatabaseExecutor

enum class AuraTaskStatus {
    PENDING,
    COMPLETED,
    DISMISSED
}

data class AuraTask(
    val id: String,
    val title: String,
    val description: String?,
    val dueAt: Long?,
    val source: String,
    val sourceContext: String?,
    val createdAt: Long,
    val status: AuraTaskStatus,
    val reminderAt: Long?
)

data class NewAuraTask(
    val title: String,
    val description: String? = null,
    val dueAt: Long? = null,
    val source: String,
    val sourceContext: String? = null,
    val reminderAt: Long? = null
)

enum class ReminderEligibility {
    READY,
    NOT_CONFIGURED,
    PERMISSION_REQUIRED,
    INVALID_TIME
}

enum class ReminderRestoreAction {
    NONE,
    SCHEDULE,
    SHOW_OVERDUE
}

fun reminderRestoreAction(reminderAt: Long?, now: Long): ReminderRestoreAction = when {
    reminderAt == null -> ReminderRestoreAction.NONE
    reminderAt > now -> ReminderRestoreAction.SCHEDULE
    else -> ReminderRestoreAction.SHOW_OVERDUE
}

fun taskReminderEligibility(reminderAt: Long?, now: Long, notificationsAllowed: Boolean): ReminderEligibility = when {
    reminderAt == null -> ReminderEligibility.NOT_CONFIGURED
    reminderAt <= now -> ReminderEligibility.INVALID_TIME
    !notificationsAllowed -> ReminderEligibility.PERMISSION_REQUIRED
    else -> ReminderEligibility.READY
}

sealed interface TaskSuggestion {
    data object NotATask : TaskSuggestion
    data class NeedsClarification(val message: String, val title: String? = null) : TaskSuggestion
    data class Proposed(val task: NewAuraTask) : TaskSuggestion
}

object AuraTaskSuggestionParser {
    private val explicitTaskPrefix = Regex("^(?:task|add task|create task)\\s*:\\s*", RegexOption.IGNORE_CASE)
    private val duePattern = Regex("\\s+due\\s*:\\s*(\\S+)(?:\\s+at\\s+(\\S+))?\\s*$", RegexOption.IGNORE_CASE)

    fun parse(
        input: String,
        source: String,
        now: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TaskSuggestion {
        val clean = input.trim()
        val prefix = explicitTaskPrefix.find(clean) ?: return TaskSuggestion.NotATask
        val body = clean.substring(prefix.range.last + 1).trim()
        if (body.isBlank()) return TaskSuggestion.NeedsClarification("What task would you like Aura to save?")

        val dueMatch = duePattern.find(body)
        val title = (if (dueMatch == null) body else body.removeRange(dueMatch.range)).trim()
        if (title.isBlank()) return TaskSuggestion.NeedsClarification("Add a short title for this task.")
        if (title.length > 200) return TaskSuggestion.NeedsClarification("Keep the task title under 200 characters.")

        var dueAt: Long? = null
        if (dueMatch != null) {
            val date = try {
                LocalDate.parse(dueMatch.groupValues[1])
            } catch (_: DateTimeParseException) {
                return TaskSuggestion.NeedsClarification("Use an unambiguous due date such as 2026-09-14.", title)
            }
            if (dueMatch.groupValues[2].isBlank()) {
                return TaskSuggestion.NeedsClarification(
                    "Include an explicit 24-hour due time, for example 2026-09-14 at 14:30.",
                    title
                )
            }
            val time = try {
                LocalTime.parse(dueMatch.groupValues[2])
            } catch (_: DateTimeParseException) {
                return TaskSuggestion.NeedsClarification("Use 24-hour time, such as 14:30.", title)
            }
            val instant = LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
            if (instant <= now) {
                return TaskSuggestion.NeedsClarification("That due date is in the past. Choose a future date or remove the due date.", title)
            }
            dueAt = instant
        }

        return TaskSuggestion.Proposed(
            NewAuraTask(
                title = title,
                dueAt = dueAt,
                source = source,
                sourceContext = clean
            )
        )
    }
}

interface AuraTaskRepository {
    fun create(task: AuraTask): AuraTask
    fun findDuplicatePending(title: String): AuraTask?
    fun list(status: AuraTaskStatus): List<AuraTask>
    fun find(id: String): AuraTask?
    fun update(task: AuraTask): Boolean
    fun delete(id: String): Boolean
}

sealed interface TaskOperation<out T> {
    data class Success<T>(val value: T) : TaskOperation<T>
    data class Failure(val message: String) : TaskOperation<Nothing>
}

class AuraTaskService(
    private val repository: AuraTaskRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val ioExecutor: Executor = Executor { operation ->
        AuraDatabaseExecutor.execute(operation::run)
    }
) {
    data class CreateResult(val task: AuraTask, val alreadyExisted: Boolean)

    fun create(task: NewAuraTask): TaskOperation<CreateResult> {
        val title = task.title.trim()
        val source = task.source.trim()
        if (title.isBlank()) return TaskOperation.Failure("A task title is required.")
        if (title.length > MAX_TITLE_LENGTH) return TaskOperation.Failure("Task titles must be 200 characters or fewer.")
        if (source.isBlank()) return TaskOperation.Failure("The task source is required.")
        val now = clock.millis()
        if (task.dueAt != null && task.dueAt <= now) return TaskOperation.Failure("The due date must be in the future.")
        if (task.reminderAt != null && task.reminderAt <= now) return TaskOperation.Failure("The reminder time must be in the future.")
        if (task.dueAt != null && task.reminderAt != null && task.reminderAt > task.dueAt) {
            return TaskOperation.Failure("A reminder cannot be later than its due date.")
        }
        return runCatching {
            val duplicate = repository.findDuplicatePending(title)
            if (duplicate != null) CreateResult(duplicate, alreadyExisted = true)
            else {
                val candidate = AuraTask(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    description = task.description?.trim()?.ifBlank { null },
                    dueAt = task.dueAt,
                    source = source,
                    sourceContext = task.sourceContext?.trim()?.ifBlank { null },
                    createdAt = now,
                    status = AuraTaskStatus.PENDING,
                    reminderAt = task.reminderAt
                )
                val stored = repository.create(candidate)
                CreateResult(stored, alreadyExisted = stored.id != candidate.id)
            }
        }.fold(
            onSuccess = { TaskOperation.Success(it) },
            onFailure = { TaskOperation.Failure("The task could not be saved locally.") }
        )
    }

    fun list(status: AuraTaskStatus): TaskOperation<List<AuraTask>> =
        runCatching { repository.list(status) }.fold(
            onSuccess = { TaskOperation.Success(it) },
            onFailure = { TaskOperation.Failure("Tasks could not be loaded from this device.") }
        )

    fun find(id: String): TaskOperation<AuraTask?> =
        runCatching { repository.find(id) }.fold(
            onSuccess = { TaskOperation.Success(it) },
            onFailure = { TaskOperation.Failure("The task could not be loaded.") }
        )

    fun update(task: AuraTask): TaskOperation<Boolean> {
        if (task.title.isBlank()) return TaskOperation.Failure("A task title is required.")
        if (task.title.length > MAX_TITLE_LENGTH) return TaskOperation.Failure("Task titles must be 200 characters or fewer.")
        if (task.dueAt != null && task.dueAt <= clock.millis() && task.status == AuraTaskStatus.PENDING) {
            return TaskOperation.Failure("A pending task cannot have a due date in the past.")
        }
        if (task.reminderAt != null && task.reminderAt <= clock.millis()) {
            return TaskOperation.Failure("The reminder time must be in the future.")
        }
        if (task.reminderAt != null && task.dueAt != null && task.reminderAt > task.dueAt) {
            return TaskOperation.Failure("A reminder cannot be later than its due date.")
        }
        return runCatching { repository.update(task) }.fold(
            onSuccess = { TaskOperation.Success(it) },
            onFailure = { TaskOperation.Failure("The task could not be updated.") }
        )
    }

    fun delete(id: String): TaskOperation<Boolean> =
        runCatching { repository.delete(id) }.fold(
            onSuccess = { TaskOperation.Success(it) },
            onFailure = { TaskOperation.Failure("The task could not be deleted from this device.") }
        )

    fun createAsync(task: NewAuraTask, callback: (TaskOperation<CreateResult>) -> Unit) =
        ioExecutor.execute { callback(create(task)) }

    fun listAsync(status: AuraTaskStatus, callback: (TaskOperation<List<AuraTask>>) -> Unit) =
        ioExecutor.execute { callback(list(status)) }

    fun findAsync(id: String, callback: (TaskOperation<AuraTask?>) -> Unit) =
        ioExecutor.execute { callback(find(id)) }

    fun updateAsync(task: AuraTask, callback: (TaskOperation<Boolean>) -> Unit) =
        ioExecutor.execute { callback(update(task)) }

    fun deleteAsync(id: String, callback: (TaskOperation<Boolean>) -> Unit) =
        ioExecutor.execute { callback(delete(id)) }

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
