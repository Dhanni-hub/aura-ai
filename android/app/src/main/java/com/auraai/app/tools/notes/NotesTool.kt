package com.auraai.app.tools.notes

import android.content.Context
import org.json.JSONArray

class NotesTool(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("aura_notes", Context.MODE_PRIVATE)

    fun add(note: String) {
        val notes = getAll().toMutableList()
        notes.add(note.trim())
        save(notes)
    }

    fun getAll(): List<String> {
        val raw = prefs.getString("notes", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index -> array.optString(index).trim() }
                .filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun clear() {
        prefs.edit().putString("notes", "[]").apply()
    }

    private fun save(notes: List<String>) {
        val array = JSONArray()
        notes.filter { it.isNotBlank() }.forEach { array.put(it) }
        prefs.edit().putString("notes", array.toString()).apply()
    }
}
