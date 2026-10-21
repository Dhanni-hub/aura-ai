package com.auraai.app.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.auraai.app.tasks.AuraTask
import com.auraai.app.tasks.AuraTaskRepository
import com.auraai.app.tasks.AuraTaskStatus

class SqliteAuraMemoryRepository(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
), AuraMemoryRepository, AuraTaskRepository {

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            """CREATE TABLE $TABLE_MEMORIES (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_CONTENT TEXT NOT NULL,
                $COLUMN_CATEGORY TEXT,
                $COLUMN_SOURCE TEXT NOT NULL,
                $COLUMN_CONFIDENCE REAL NOT NULL,
                $COLUMN_CREATED_AT INTEGER NOT NULL,
                $COLUMN_UPDATED_AT INTEGER NOT NULL,
                $COLUMN_ENABLED INTEGER NOT NULL DEFAULT 1
            )""".trimIndent()
        )
        database.execSQL("CREATE INDEX memories_enabled_updated ON $TABLE_MEMORIES ($COLUMN_ENABLED, $COLUMN_UPDATED_AT DESC)")
        createTasksTable(database)
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createTasksTable(database)
    }

    override fun insert(memory: NewAuraMemory, timestamp: Long): AuraMemory {
        val values = ContentValues().apply {
            put(COLUMN_CONTENT, memory.content)
            put(COLUMN_CATEGORY, memory.category)
            put(COLUMN_SOURCE, memory.source)
            put(COLUMN_CONFIDENCE, memory.confidence)
            put(COLUMN_CREATED_AT, timestamp)
            put(COLUMN_UPDATED_AT, timestamp)
            put(COLUMN_ENABLED, 1)
        }
        val id = writableDatabase.insertOrThrow(TABLE_MEMORIES, null, values)
        return AuraMemory(id, memory.content, memory.category, memory.source, memory.confidence, timestamp, timestamp, true)
    }

    override fun listEnabled(): List<AuraMemory> = queryMemories(
        "$COLUMN_ENABLED = 1",
        emptyArray(),
        "$COLUMN_UPDATED_AT DESC, $COLUMN_ID DESC"
    )

    override fun searchEnabled(query: String): List<AuraMemory> = queryMemories(
        "$COLUMN_ENABLED = 1 AND (instr(lower($COLUMN_CONTENT), lower(?)) > 0 OR instr(lower(coalesce($COLUMN_CATEGORY, '')), lower(?)) > 0)",
        arrayOf(query, query),
        "$COLUMN_UPDATED_AT DESC, $COLUMN_ID DESC"
    )

    override fun get(id: Long): AuraMemory? = queryMemories("$COLUMN_ID = ?", arrayOf(id.toString()), null).firstOrNull()

    override fun update(id: Long, content: String, category: String?, timestamp: Long): Boolean {
        val values = ContentValues().apply {
            put(COLUMN_CONTENT, content)
            put(COLUMN_CATEGORY, category)
            put(COLUMN_UPDATED_AT, timestamp)
        }
        return writableDatabase.update(TABLE_MEMORIES, values, "$COLUMN_ID = ? AND $COLUMN_ENABLED = 1", arrayOf(id.toString())) > 0
    }

    override fun delete(id: Long): Boolean =
        writableDatabase.delete(TABLE_MEMORIES, "$COLUMN_ID = ?", arrayOf(id.toString())) > 0

    override fun clear(): Int = writableDatabase.delete(TABLE_MEMORIES, null, null)

    override fun create(task: AuraTask): AuraTask {
        val database = writableDatabase
        database.beginTransaction()
        try {
            findDuplicateTask(database, task.title)?.let {
                database.setTransactionSuccessful()
                return it
            }
            database.insertOrThrow(TABLE_TASKS, null, task.toContentValues())
            database.setTransactionSuccessful()
            return task
        } finally {
            database.endTransaction()
        }
    }

    override fun findDuplicatePending(title: String): AuraTask? =
        findDuplicateTask(readableDatabase, title)

    override fun list(status: AuraTaskStatus): List<AuraTask> {
        val tasks = mutableListOf<AuraTask>()
        readableDatabase.query(
            TABLE_TASKS,
            null,
            "$TASK_STATUS = ?",
            arrayOf(status.name),
            null,
            null,
            "$TASK_DUE_AT IS NULL, $TASK_DUE_AT ASC, $TASK_CREATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) tasks += cursor.toAuraTask()
        }
        return tasks
    }

    override fun find(id: String): AuraTask? {
        readableDatabase.query(
            TABLE_TASKS,
            null,
            "$TASK_ID = ?",
            arrayOf(id),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) return cursor.toAuraTask()
        }
        return null
    }

    override fun update(task: AuraTask): Boolean =
        writableDatabase.update(
            TABLE_TASKS,
            task.toContentValues(),
            "$TASK_ID = ?",
            arrayOf(task.id)
        ) > 0

    override fun delete(id: String): Boolean =
        writableDatabase.delete(TABLE_TASKS, "$TASK_ID = ?", arrayOf(id)) > 0

    private fun findDuplicateTask(database: SQLiteDatabase, title: String): AuraTask? {
        database.query(
            TABLE_TASKS,
            null,
            "lower(trim($TASK_TITLE)) = lower(trim(?)) AND $TASK_STATUS = ?",
            arrayOf(title, AuraTaskStatus.PENDING.name),
            null,
            null,
            "$TASK_CREATED_AT DESC",
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) return cursor.toAuraTask()
        }
        return null
    }

    private fun createTasksTable(database: SQLiteDatabase) {
        database.execSQL(
            """CREATE TABLE IF NOT EXISTS $TABLE_TASKS (
                $TASK_ID TEXT PRIMARY KEY NOT NULL,
                $TASK_TITLE TEXT NOT NULL,
                $TASK_DESCRIPTION TEXT,
                $TASK_DUE_AT INTEGER,
                $TASK_SOURCE TEXT NOT NULL,
                $TASK_SOURCE_CONTEXT TEXT,
                $TASK_CREATED_AT INTEGER NOT NULL,
                $TASK_STATUS TEXT NOT NULL,
                $TASK_REMINDER_AT INTEGER
            )""".trimIndent()
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS tasks_status_due ON $TABLE_TASKS ($TASK_STATUS, $TASK_DUE_AT)"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS tasks_reminder ON $TABLE_TASKS ($TASK_STATUS, $TASK_REMINDER_AT)"
        )
    }

    private fun AuraTask.toContentValues() = ContentValues().apply {
        put(TASK_ID, id)
        put(TASK_TITLE, title)
        put(TASK_DESCRIPTION, description)
        put(TASK_DUE_AT, dueAt)
        put(TASK_SOURCE, source)
        put(TASK_SOURCE_CONTEXT, sourceContext)
        put(TASK_CREATED_AT, createdAt)
        put(TASK_STATUS, status.name)
        put(TASK_REMINDER_AT, reminderAt)
    }

    private fun android.database.Cursor.toAuraTask() = AuraTask(
        id = getString(getColumnIndexOrThrow(TASK_ID)),
        title = getString(getColumnIndexOrThrow(TASK_TITLE)),
        description = getString(getColumnIndexOrThrow(TASK_DESCRIPTION)),
        dueAt = getLong(getColumnIndexOrThrow(TASK_DUE_AT)).takeUnless {
            isNull(getColumnIndexOrThrow(TASK_DUE_AT))
        },
        source = getString(getColumnIndexOrThrow(TASK_SOURCE)),
        sourceContext = getString(getColumnIndexOrThrow(TASK_SOURCE_CONTEXT)),
        createdAt = getLong(getColumnIndexOrThrow(TASK_CREATED_AT)),
        status = runCatching {
            AuraTaskStatus.valueOf(getString(getColumnIndexOrThrow(TASK_STATUS)))
        }.getOrDefault(AuraTaskStatus.PENDING),
        reminderAt = getLong(getColumnIndexOrThrow(TASK_REMINDER_AT)).takeUnless {
            isNull(getColumnIndexOrThrow(TASK_REMINDER_AT))
        }
    )

    private fun queryMemories(selection: String, arguments: Array<String>, orderBy: String?): List<AuraMemory> {
        val memories = mutableListOf<AuraMemory>()
        readableDatabase.query(TABLE_MEMORIES, null, selection, arguments, null, null, orderBy).use { cursor ->
            while (cursor.moveToNext()) {
                memories += AuraMemory(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    content = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CONTENT)),
                    category = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CATEGORY)),
                    source = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SOURCE)),
                    confidence = cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_CONFIDENCE)),
                    createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT)),
                    updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_UPDATED_AT)),
                    enabled = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ENABLED)) != 0
                )
            }
        }
        return memories
    }

    private companion object {
        const val DATABASE_NAME = "aura_memory.db"
        const val DATABASE_VERSION = 2
        const val TABLE_MEMORIES = "memories"
        const val COLUMN_ID = "id"
        const val COLUMN_CONTENT = "content"
        const val COLUMN_CATEGORY = "category"
        const val COLUMN_SOURCE = "source"
        const val COLUMN_CONFIDENCE = "confidence"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_UPDATED_AT = "updated_at"
        const val COLUMN_ENABLED = "enabled"
        const val TABLE_TASKS = "follow_through_tasks"
        const val TASK_ID = "id"
        const val TASK_TITLE = "title"
        const val TASK_DESCRIPTION = "description"
        const val TASK_DUE_AT = "due_at"
        const val TASK_SOURCE = "source"
        const val TASK_SOURCE_CONTEXT = "source_context"
        const val TASK_CREATED_AT = "created_at"
        const val TASK_STATUS = "status"
        const val TASK_REMINDER_AT = "reminder_at"
    }
}