package com.auraai.app.automation

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class SqliteAuraAutomationRepository(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
), AuraAutomationRepository {

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            """CREATE TABLE $TABLE_AUTOMATIONS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NAME TEXT NOT NULL,
                $COLUMN_TRIGGER TEXT NOT NULL UNIQUE,
                $COLUMN_ACTIONS TEXT NOT NULL,
                $COLUMN_ENABLED INTEGER NOT NULL DEFAULT 1,
                $COLUMN_EXECUTION_COUNT INTEGER NOT NULL DEFAULT 0,
                $COLUMN_LAST_EXECUTED_AT INTEGER,
                $COLUMN_CREATED_AT INTEGER NOT NULL,
                $COLUMN_UPDATED_AT INTEGER NOT NULL
            )""".trimIndent()
        )
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    override fun insert(automation: NewAuraAutomation, timestamp: Long): AuraAutomation {
        val values = ContentValues().apply {
            put(COLUMN_NAME, automation.name)
            put(COLUMN_TRIGGER, automation.triggerPhrase)
            put(COLUMN_ACTIONS, encodeActions(automation.actions))
            put(COLUMN_ENABLED, 1)
            put(COLUMN_EXECUTION_COUNT, 0)
            put(COLUMN_CREATED_AT, timestamp)
            put(COLUMN_UPDATED_AT, timestamp)
        }
        val id = writableDatabase.insertOrThrow(TABLE_AUTOMATIONS, null, values)
        return AuraAutomation(id, automation.name, automation.triggerPhrase, automation.actions, true, 0, null, timestamp, timestamp)
    }

    override fun list(): List<AuraAutomation> = query(null, emptyArray(), "$COLUMN_UPDATED_AT DESC, $COLUMN_ID DESC")

    override fun findById(id: Long): AuraAutomation? = query("$COLUMN_ID = ?", arrayOf(id.toString()), null).firstOrNull()

    override fun findByTriggerPhrase(triggerPhrase: String): AuraAutomation? = query(
        "$COLUMN_ENABLED = 1 AND lower($COLUMN_TRIGGER) = lower(?)",
        arrayOf(triggerPhrase.trim()),
        null
    ).firstOrNull()

    override fun update(id: Long, automation: NewAuraAutomation, timestamp: Long): Boolean {
        val values = ContentValues().apply {
            put(COLUMN_NAME, automation.name)
            put(COLUMN_TRIGGER, automation.triggerPhrase)
            put(COLUMN_ACTIONS, encodeActions(automation.actions))
            put(COLUMN_UPDATED_AT, timestamp)
        }
        return writableDatabase.update(TABLE_AUTOMATIONS, values, "$COLUMN_ID = ?", arrayOf(id.toString())) > 0
    }

    override fun setEnabled(id: Long, enabled: Boolean, timestamp: Long): Boolean {
        val values = ContentValues().apply {
            put(COLUMN_ENABLED, if (enabled) 1 else 0)
            put(COLUMN_UPDATED_AT, timestamp)
        }
        return writableDatabase.update(TABLE_AUTOMATIONS, values, "$COLUMN_ID = ?", arrayOf(id.toString())) > 0
    }

    override fun delete(id: Long): Boolean = writableDatabase.delete(TABLE_AUTOMATIONS, "$COLUMN_ID = ?", arrayOf(id.toString())) > 0

    override fun recordExecution(id: Long, timestamp: Long): Boolean {
        val values = ContentValues().apply {
            put(COLUMN_LAST_EXECUTED_AT, timestamp)
            put(COLUMN_UPDATED_AT, timestamp)
        }
        val updated = writableDatabase.update(
            TABLE_AUTOMATIONS,
            values,
            "$COLUMN_ID = ?",
            arrayOf(id.toString())
        )
        if (updated == 0) return false
        writableDatabase.execSQL(
            "UPDATE $TABLE_AUTOMATIONS SET $COLUMN_EXECUTION_COUNT = $COLUMN_EXECUTION_COUNT + 1 WHERE $COLUMN_ID = ?",
            arrayOf(id)
        )
        return true
    }

    private fun query(selection: String?, arguments: Array<String>, orderBy: String?): List<AuraAutomation> {
        val result = mutableListOf<AuraAutomation>()
        readableDatabase.query(TABLE_AUTOMATIONS, null, selection, arguments, null, null, orderBy).use { cursor ->
            while (cursor.moveToNext()) {
                result += AuraAutomation(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
                    name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME)),
                    triggerPhrase = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TRIGGER)),
                    actions = decodeActions(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_ACTIONS))),
                    enabled = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_ENABLED)) != 0,
                    executionCount = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_EXECUTION_COUNT)),
                    lastExecutedAt = cursor.getLongOrNull(COLUMN_LAST_EXECUTED_AT),
                    createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT)),
                    updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_UPDATED_AT))
                )
            }
        }
        return result
    }

    private fun encodeActions(actions: List<AutomationAction>): String = JSONArray().apply {
        actions.forEach { action ->
            put(JSONObject().apply {
                put("toolName", action.toolName)
                put("arguments", JSONObject(action.arguments))
            })
        }
    }.toString()

    private fun decodeActions(encoded: String): List<AutomationAction> {
        val actions = JSONArray(encoded)
        return (0 until actions.length()).map { index ->
            val item = actions.getJSONObject(index)
            val argumentsJson = item.getJSONObject("arguments")
            AutomationAction(item.getString("toolName"), argumentsJson.keys().asSequence().associateWith { key -> argumentsJson.get(key) })
        }
    }

    private fun android.database.Cursor.getLongOrNull(column: String): Long? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getLong(index)
    }

    private companion object {
        const val DATABASE_NAME = "aura_automations.db"
        const val DATABASE_VERSION = 1
        const val TABLE_AUTOMATIONS = "automations"
        const val COLUMN_ID = "id"
        const val COLUMN_NAME = "name"
        const val COLUMN_TRIGGER = "trigger_phrase"
        const val COLUMN_ACTIONS = "actions"
        const val COLUMN_ENABLED = "enabled"
        const val COLUMN_EXECUTION_COUNT = "execution_count"
        const val COLUMN_LAST_EXECUTED_AT = "last_executed_at"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_UPDATED_AT = "updated_at"
    }
}