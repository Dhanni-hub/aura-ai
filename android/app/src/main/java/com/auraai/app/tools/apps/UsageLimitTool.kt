package com.auraai.app.tools.apps

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class UsageLimitRule(
    val packageName: String,
    val appLabel: String,
    val thresholdMinutes: Int,
    val date: String,
    var remindedFlag: Boolean
)

data class FocusModeSettings(
    val enabled: Boolean,
    val startMinutes: Int?,
    val endMinutes: Int?
)

class UsageLimitTool(private val context: Context) {
    private val prefs = context.getSharedPreferences("aura_usage_limits", Context.MODE_PRIVATE)

    fun getAllRules(): List<UsageLimitRule> {
        val jsonStr = prefs.getString("rules_list", "[]") ?: "[]"
        val rules = mutableListOf<UsageLimitRule>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                rules.add(
                    UsageLimitRule(
                        packageName = obj.getString("packageName"),
                        appLabel = obj.getString("appLabel"),
                        thresholdMinutes = obj.getInt("thresholdMinutes"),
                        date = obj.getString("date"),
                        remindedFlag = obj.optBoolean("remindedFlag", false)
                    )
                )
            }
        } catch (_: Exception) {}
        return rules
    }

    fun saveRule(rule: UsageLimitRule) {
        val currentRules = getAllRules().toMutableList()
        currentRules.removeAll { it.packageName == rule.packageName && it.date == rule.date }
        currentRules.add(rule)
        saveAllRules(currentRules)
    }

    fun updateRuleReminded(packageName: String, dateStr: String) {
        val currentRules = getAllRules()
        for (rule in currentRules) {
            if (rule.packageName == packageName && rule.date == dateStr) {
                rule.remindedFlag = true
            }
        }
        saveAllRules(currentRules)
    }

    fun getFocusModeSettings(): FocusModeSettings {
        val hasWindow = prefs.getBoolean("focus_has_window", false)
        return FocusModeSettings(
            enabled = prefs.getBoolean("focus_enabled", false),
            startMinutes = if (hasWindow) prefs.getInt("focus_start_minutes", 0) else null,
            endMinutes = if (hasWindow) prefs.getInt("focus_end_minutes", 0) else null
        )
    }

    fun setFocusModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("focus_enabled", enabled).apply()
    }

    fun setFocusModeWindow(startMinutes: Int, endMinutes: Int) {
        prefs.edit()
            .putBoolean("focus_enabled", true)
            .putBoolean("focus_has_window", true)
            .putInt("focus_start_minutes", startMinutes)
            .putInt("focus_end_minutes", endMinutes)
            .apply()
    }

    fun isFocusModeActive(nowMinutes: Int): Boolean {
        val settings = getFocusModeSettings()
        if (!settings.enabled) return false
        val start = settings.startMinutes ?: return true
        val end = settings.endMinutes ?: return true
        return if (start <= end) {
            nowMinutes in start until end
        } else {
            nowMinutes >= start || nowMinutes < end
        }
    }

    private fun saveAllRules(rules: List<UsageLimitRule>) {
        val jsonArray = JSONArray()
        for (rule in rules) {
            val obj = JSONObject()
            obj.put("packageName", rule.packageName)
            obj.put("appLabel", rule.appLabel)
            obj.put("thresholdMinutes", rule.thresholdMinutes)
            obj.put("date", rule.date)
            obj.put("remindedFlag", rule.remindedFlag)
            jsonArray.put(obj)
        }
        prefs.edit().putString("rules_list", jsonArray.toString()).apply()
    }
}
