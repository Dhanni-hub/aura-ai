package com.auraai.app.tasks

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraTaskServiceTest {
    private val zone = ZoneId.of("UTC")
    private val now = Instant.parse("2026-09-01T12:00:00Z").toEpochMilli()
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), zone)

    @Test
    fun parserOnlyProposesExplicitTaskRequests() {
        assertEquals(TaskSuggestion.NotATask, AuraTaskSuggestionParser.parse("I have a report due soon", "voice", now, zone))
        assertEquals(
            TaskSuggestion.NotATask,
            AuraTaskSuggestionParser.parse("annual-report.pdf", "shared attachment metadata", now, zone)
        )
        val proposed = AuraTaskSuggestionParser.parse(
            "task: Submit the report due: 2026-09-14 at 14:30",
            "voice",
            now,
            zone
        ) as TaskSuggestion.Proposed
        assertEquals("Submit the report", proposed.task.title)
        assertEquals(
            Instant.parse("2026-09-14T14:30:00Z").toEpochMilli(),
            proposed.task.dueAt
        )
        assertEquals("task: Submit the report due: 2026-09-14 at 14:30", proposed.task.sourceContext)

        val repository = FakeTaskRepository()
        assertTrue(repository.list(AuraTaskStatus.PENDING).isEmpty())
        AuraTaskService(repository, clock).create(proposed.task)
        assertEquals(1, repository.list(AuraTaskStatus.PENDING).size)
    }

    @Test
    fun ambiguousOrInvalidDueDatesRequireClarification() {
        val missingTime = AuraTaskSuggestionParser.parse(
            "task: Submit report due: 2026-09-14",
            "text",
            now,
            zone
        ) as TaskSuggestion.NeedsClarification
        assertTrue(missingTime.message.contains("explicit 24-hour due time"))
        assertEquals("Submit report", missingTime.title)

        val invalid = AuraTaskSuggestionParser.parse(
            "task: Submit report due: next-Friday",
            "text",
            now,
            zone
        ) as TaskSuggestion.NeedsClarification
        assertTrue(invalid.message.contains("unambiguous due date"))

        val past = AuraTaskSuggestionParser.parse(
            "task: Submit report due: 2026-08-31 at 14:30",
            "text",
            now,
            zone
        ) as TaskSuggestion.NeedsClarification
        assertTrue(past.message.contains("past"))
    }

    @Test
    fun createPreventsDuplicatePendingTasksAndStatusChangesArePersisted() {
        val repository = FakeTaskRepository()
        val service = AuraTaskService(repository, clock)
        val first = service.create(NewAuraTask("  Call the clinic ", source = "manual"))
            as TaskOperation.Success
        val second = service.create(NewAuraTask("call the clinic", source = "voice"))
            as TaskOperation.Success
        assertFalse(first.value.alreadyExisted)
        assertTrue(second.value.alreadyExisted)
        assertEquals(first.value.task.id, second.value.task.id)

        val completed = first.value.task.copy(status = AuraTaskStatus.COMPLETED)
        assertEquals(TaskOperation.Success(true), service.update(completed))
        assertEquals(listOf(completed), (service.list(AuraTaskStatus.COMPLETED) as TaskOperation.Success).value)
        assertNull((service.list(AuraTaskStatus.PENDING) as TaskOperation.Success).value.firstOrNull())

        val edited = completed.copy(title = "Call the clinic about the appointment")
        assertEquals(TaskOperation.Success(true), service.update(edited))
        assertEquals(edited, (service.find(edited.id) as TaskOperation.Success).value)
    }

    @Test
    fun invalidReminderAndRepositoryFailuresAreReported() {
        val repository = FakeTaskRepository()
        val service = AuraTaskService(repository, clock)
        val pastReminder = service.create(
            NewAuraTask("Pay bill", source = "manual", reminderAt = now - 1)
        )
        assertTrue(pastReminder is TaskOperation.Failure)

        repository.failWrites = true
        val failedSave = service.create(NewAuraTask("Pay bill", source = "manual"))
        assertEquals(TaskOperation.Failure("The task could not be saved locally."), failedSave)
    }

    @Test
    fun taskDeletionIsVisibleToRecreatedServiceWithSharedRepository() {
        val repository = FakeTaskRepository()
        val firstService = AuraTaskService(repository, clock)
        val task = (firstService.create(NewAuraTask("Remove old account", source = "manual")) as TaskOperation.Success).value.task
        assertEquals(TaskOperation.Success(true), firstService.delete(task.id))

        val restartedService = AuraTaskService(repository, clock)
        assertEquals(TaskOperation.Success(null), restartedService.find(task.id))
        assertTrue((restartedService.list(AuraTaskStatus.PENDING) as TaskOperation.Success).value.isEmpty())
    }

    @Test
    fun asyncTaskOperationsRunDatabaseCallsOnBackgroundExecutor() {
        val callerThread = Thread.currentThread()
        val repository = FakeTaskRepository()
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "AuraTaskDatabaseTest") }
        val service = AuraTaskService(repository, clock, executor)
        val finished = CountDownLatch(1)
        var executedThread: Thread? = null
        try {
            service.createAsync(NewAuraTask("Submit invoice", source = "manual")) {
                executedThread = Thread.currentThread()
                finished.countDown()
            }
            assertTrue(finished.await(2, TimeUnit.SECONDS))
            assertTrue(executedThread !== callerThread)
            assertEquals("AuraTaskDatabaseTest", executedThread?.name)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun reminderSchedulingRequiresFutureTimeAndNotificationPermission() {
        assertEquals(ReminderEligibility.NOT_CONFIGURED, taskReminderEligibility(null, now, true))
        assertEquals(ReminderEligibility.INVALID_TIME, taskReminderEligibility(now, now, true))
        assertEquals(ReminderEligibility.PERMISSION_REQUIRED, taskReminderEligibility(now + 1, now, false))
        assertEquals(ReminderEligibility.READY, taskReminderEligibility(now + 1, now, true))
    }

    @Test
    fun bootRecoverySchedulesFutureRemindersAndShowsMissedOnes() {
        assertEquals(ReminderRestoreAction.NONE, reminderRestoreAction(null, now))
        assertEquals(ReminderRestoreAction.SCHEDULE, reminderRestoreAction(now + 1, now))
        assertEquals(ReminderRestoreAction.SHOW_OVERDUE, reminderRestoreAction(now, now))
        assertEquals(ReminderRestoreAction.SHOW_OVERDUE, reminderRestoreAction(now - 1, now))
    }

    private class FakeTaskRepository : AuraTaskRepository {
        private val tasks = mutableMapOf<String, AuraTask>()
        var failWrites = false

        override fun create(task: AuraTask): AuraTask {
            check(!failWrites)
            findDuplicatePending(task.title)?.let { return it }
            tasks[task.id] = task
            return task
        }

        override fun findDuplicatePending(title: String): AuraTask? =
            tasks.values.firstOrNull {
                it.status == AuraTaskStatus.PENDING && it.title.equals(title.trim(), ignoreCase = true)
            }

        override fun list(status: AuraTaskStatus): List<AuraTask> =
            tasks.values.filter { it.status == status }

        override fun find(id: String): AuraTask? = tasks[id]

        override fun update(task: AuraTask): Boolean {
            check(!failWrites)
            if (task.id !in tasks) return false
            tasks[task.id] = task
            return true
        }

        override fun delete(id: String): Boolean = tasks.remove(id) != null
    }
}
