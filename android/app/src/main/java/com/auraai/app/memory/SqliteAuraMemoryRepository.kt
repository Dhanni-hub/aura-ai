package com.auraai.app.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class SqliteAuraMemoryRepository(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
), AuraMemoryRepository {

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
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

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
        const val DATABASE_VERSION = 1
        const val TABLE_MEMORIES = "memories"
        const val COLUMN_ID = "id"
        const val COLUMN_CONTENT = "content"
        const val COLUMN_CATEGORY = "category"
        const val COLUMN_SOURCE = "source"
        const val COLUMN_CONFIDENCE = "confidence"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_UPDATED_AT = "updated_at"
        const val COLUMN_ENABLED = "enabled"
    }
}