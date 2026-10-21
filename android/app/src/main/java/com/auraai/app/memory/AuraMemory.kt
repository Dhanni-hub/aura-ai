package com.auraai.app.memory

import com.auraai.app.persistence.AuraDatabaseExecutor
import java.util.concurrent.Executor

data class AuraMemory(
    val id: Long,
    val content: String,
    val category: String?,
    val source: String,
    val confidence: Float,
    val createdAt: Long,
    val updatedAt: Long,
    val enabled: Boolean
)

data class NewAuraMemory(
    val content: String,
    val category: String? = null,
    val source: String,
    val confidence: Float
)

enum class MemoryMatchState {
    NO_MATCH,
    UNIQUE,
    AMBIGUOUS
}

fun memoryMatchState(memories: List<AuraMemory>): MemoryMatchState = when (memories.size) {
    0 -> MemoryMatchState.NO_MATCH
    1 -> MemoryMatchState.UNIQUE
    else -> MemoryMatchState.AMBIGUOUS
}

interface AuraMemoryRepository {
    fun insert(memory: NewAuraMemory, timestamp: Long): AuraMemory
    fun listEnabled(): List<AuraMemory>
    fun searchEnabled(query: String): List<AuraMemory>
    fun get(id: Long): AuraMemory?
    fun update(id: Long, content: String, category: String?, timestamp: Long): Boolean
    fun delete(id: Long): Boolean
    fun clear(): Int
}

sealed interface MemoryResult<out T> {
    data class Success<T>(val value: T) : MemoryResult<T>
    data object Disabled : MemoryResult<Nothing>
    data class Failure(val message: String) : MemoryResult<Nothing>
}

class AuraMemoryService(
    private val repository: AuraMemoryRepository,
    private val isMemoryEnabled: () -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioExecutor: Executor = Executor { operation ->
        AuraDatabaseExecutor.execute(operation::run)
    }
) {
    fun create(content: String, source: String, category: String? = null, confidence: Float = 0.95f): MemoryResult<AuraMemory> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        val cleanContent = content.trim()
        val cleanSource = source.trim()
        if (cleanContent.isBlank()) return MemoryResult.Failure("Memory content cannot be empty.")
        if (cleanContent.length > MAX_CONTENT_LENGTH) return MemoryResult.Failure("Memory content is too long.")
        if (cleanSource.isBlank()) return MemoryResult.Failure("Memory source is required.")
        if (confidence !in 0f..1f) return MemoryResult.Failure("Memory confidence must be between 0 and 1.")
        return runCatching {
            val now = clock()
            repository.insert(NewAuraMemory(cleanContent, category?.trim()?.ifBlank { null }, cleanSource, confidence), now)
        }.fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not save that memory locally.") })
    }

    fun search(query: String): MemoryResult<List<AuraMemory>> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return MemoryResult.Failure("Tell me what to search your memories for.")
        return runCatching { repository.searchEnabled(cleanQuery) }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not search local memories.") })
    }

    fun list(): MemoryResult<List<AuraMemory>> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        return runCatching { repository.listEnabled() }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not load local memories.") })
    }

    fun get(id: Long): MemoryResult<AuraMemory?> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        return runCatching { repository.get(id) }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not load that memory.") })
    }

    fun edit(id: Long, content: String, category: String?): MemoryResult<Boolean> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return MemoryResult.Failure("Memory content cannot be empty.")
        if (cleanContent.length > MAX_CONTENT_LENGTH) return MemoryResult.Failure("Memory content is too long.")
        return runCatching { repository.update(id, cleanContent, category?.trim()?.ifBlank { null }, clock()) }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not update that memory.") })
    }

    fun delete(id: Long): MemoryResult<Boolean> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        return runCatching { repository.delete(id) }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not delete that memory.") })
    }

    fun clear(): MemoryResult<Int> {
        if (!isMemoryEnabled()) return MemoryResult.Disabled
        return runCatching { repository.clear() }
            .fold({ MemoryResult.Success(it) }, { MemoryResult.Failure("I could not clear local memories.") })
    }

    fun createAsync(
        content: String,
        source: String,
        category: String? = null,
        confidence: Float = 0.95f,
        callback: (MemoryResult<AuraMemory>) -> Unit
    ) = ioExecutor.execute { callback(create(content, source, category, confidence)) }

    fun searchAsync(query: String, callback: (MemoryResult<List<AuraMemory>>) -> Unit) =
        ioExecutor.execute { callback(search(query)) }

    fun listAsync(callback: (MemoryResult<List<AuraMemory>>) -> Unit) =
        ioExecutor.execute { callback(list()) }

    fun getAsync(id: Long, callback: (MemoryResult<AuraMemory?>) -> Unit) =
        ioExecutor.execute { callback(get(id)) }

    fun editAsync(
        id: Long,
        content: String,
        category: String?,
        callback: (MemoryResult<Boolean>) -> Unit
    ) = ioExecutor.execute { callback(edit(id, content, category)) }

    fun deleteAsync(id: Long, callback: (MemoryResult<Boolean>) -> Unit) =
        ioExecutor.execute { callback(delete(id)) }

    fun clearAsync(callback: (MemoryResult<Int>) -> Unit) =
        ioExecutor.execute { callback(clear()) }

    companion object {
        const val MAX_CONTENT_LENGTH = 2_000
    }
}