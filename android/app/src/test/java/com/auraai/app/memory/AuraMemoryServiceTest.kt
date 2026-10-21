package com.auraai.app.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AuraMemoryServiceTest {
    private val repository = FakeAuraMemoryRepository()
    private var enabled = true
    private var now = 1_000L
    private fun service() = AuraMemoryService(repository, { enabled }, { now })

    @Test
    fun createsSearchesAndListsStructuredMemories() {
        val created = (service().create("My interview is Friday", "user_command", "schedule", 0.9f) as MemoryResult.Success).value

        assertEquals("My interview is Friday", created.content)
        assertEquals("schedule", created.category)
        assertEquals("user_command", created.source)
        assertEquals(0.9f, created.confidence)
        assertEquals(now, created.createdAt)
        assertEquals(now, created.updatedAt)
        assertTrue(created.enabled)
        assertEquals(listOf(created), (service().search("interview") as MemoryResult.Success).value)
        assertEquals(listOf(created), (service().list() as MemoryResult.Success).value)
    }

    @Test
    fun sharedRepositoryDataCanBeLoadedByNewServiceAndEdited() {
        val firstService = service()
        val created = (firstService.create("My charger is in the bedroom", "user_command") as MemoryResult.Success).value
        now += 5_000

        val restartedService = service()
        val retrieved = (restartedService.get(created.id) as MemoryResult.Success).value!!
        assertEquals(created, retrieved)
        assertTrue((restartedService.edit(created.id, "My charger is in the office", null) as MemoryResult.Success).value)
        val edited = (service().get(created.id) as MemoryResult.Success).value!!
        assertEquals("My charger is in the office", edited.content)
        assertEquals(now, edited.updatedAt)
        assertEquals(created.createdAt, edited.createdAt)
    }

    @Test
    fun deleteAndClearRemoveOnlyMemoryRecords() {
        val one = (service().create("Interview Friday", "user_command") as MemoryResult.Success).value
        service().create("Charger bedroom", "user_command")
        assertTrue((service().delete(one.id) as MemoryResult.Success).value)
        assertEquals(1, (service().list() as MemoryResult.Success).value.size)
        assertEquals(1, (service().clear() as MemoryResult.Success).value)
        assertTrue((service().list() as MemoryResult.Success).value.isEmpty())
    }

    @Test
    fun disabledMemoryRejectsOperationsWithoutWriting() {
        enabled = false
        assertEquals(MemoryResult.Disabled, service().create("secret", "user_command"))
        assertEquals(MemoryResult.Disabled, service().search("secret"))
        assertEquals(MemoryResult.Disabled, service().list())
        assertTrue(repository.listEnabled().isEmpty())
    }

    @Test
    fun ambiguousTargetsAreNeverResolvedToOneMemory() {
        service().create("Charger in the bedroom", "user_command")
        service().create("Spare charger in the office", "user_command")
        val matches = (service().search("charger") as MemoryResult.Success).value

        assertEquals(2, matches.size)
        assertEquals(MemoryMatchState.AMBIGUOUS, memoryMatchState(matches))
        assertEquals(MemoryMatchState.NO_MATCH, memoryMatchState(emptyList()))
        assertEquals(MemoryMatchState.UNIQUE, memoryMatchState(matches.take(1)))
    }

    @Test
    fun searchWithNoMatchReturnsAnEmptyResult() {
        assertEquals(emptyList<AuraMemory>(), (service().search("interview") as MemoryResult.Success).value)
    }

    @Test
    fun asyncMemoryReadsRunOffTheCallingThread() {
        val caller = Thread.currentThread()
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "AuraLocalDatabaseTest") }
        val asyncService = AuraMemoryService(repository, { enabled }, { now }, executor)
        val finished = CountDownLatch(1)
        try {
            asyncService.listAsync { finished.countDown() }
            assertTrue(finished.await(2, TimeUnit.SECONDS))
            assertTrue(repository.lastReadThread !== caller)
            assertEquals("AuraLocalDatabaseTest", repository.lastReadThread?.name)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun validationAndRepositoryFailuresAreReported() {
        assertTrue(service().create("  ", "user_command") is MemoryResult.Failure)
        assertTrue(service().create("valid", " ") is MemoryResult.Failure)

        repository.failWrites = true
        val result = service().create("valid content", "user_command")
        assertTrue(result is MemoryResult.Failure)
        assertFalse(repository.listEnabled().isNotEmpty())
    }
}

private class FakeAuraMemoryRepository : AuraMemoryRepository {
    private val records = linkedMapOf<Long, AuraMemory>()
    private var nextId = 1L
    var failWrites = false
    @Volatile
    var lastReadThread: Thread? = null

    override fun insert(memory: NewAuraMemory, timestamp: Long): AuraMemory {
        check(!failWrites)
        val stored = AuraMemory(nextId++, memory.content, memory.category, memory.source, memory.confidence, timestamp, timestamp, true)
        records[stored.id] = stored
        return stored
    }

    override fun listEnabled(): List<AuraMemory> {
        lastReadThread = Thread.currentThread()
        return records.values.filter(AuraMemory::enabled).sortedByDescending(AuraMemory::updatedAt)
    }

    override fun searchEnabled(query: String) = listEnabled().filter {
        it.content.contains(query, ignoreCase = true) || it.category?.contains(query, ignoreCase = true) == true
    }

    override fun get(id: Long) = records[id]

    override fun update(id: Long, content: String, category: String?, timestamp: Long): Boolean {
        check(!failWrites)
        val old = records[id] ?: return false
        records[id] = old.copy(content = content, category = category, updatedAt = timestamp)
        return true
    }

    override fun delete(id: Long): Boolean {
        check(!failWrites)
        return records.remove(id) != null
    }

    override fun clear(): Int {
        check(!failWrites)
        val count = records.size
        records.clear()
        return count
    }
}