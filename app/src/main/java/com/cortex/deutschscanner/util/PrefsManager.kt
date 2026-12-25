package com.cortex.deutschscanner.util

import android.content.Context
import com.cortex.deutschscanner.model.ScanResult
import org.json.JSONArray

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("deutsch_scanner_prefs_v3", Context.MODE_PRIVATE)

    var uiLang: String
        get() = prefs.getString("ui_lang", "ar") ?: "ar"
        set(value) = prefs.edit().putString("ui_lang", value).apply()

    var themeId: String
        get() = prefs.getString("theme_id", "obsidian_gold") ?: "obsidian_gold"
        set(value) = prefs.edit().putString("theme_id", value).apply()

    var autoSpeak: Boolean
        get() = prefs.getBoolean("auto_speak", false)
        set(value) = prefs.edit().putBoolean("auto_speak", value).apply()

    var offlineReady: Boolean
        get() = prefs.getBoolean("offline_ready", false)
        set(value) = prefs.edit().putBoolean("offline_ready", value).apply()

    var activationCode: String
        get() = prefs.getString("activation_code", "") ?: ""
        set(value) = prefs.edit().putString("activation_code", value.trim().uppercase()).apply()

    var askedOfflineOnce: Boolean
        get() = prefs.getBoolean("asked_offline_once", false)
        set(value) = prefs.edit().putBoolean("asked_offline_once", value).apply()

    fun saveHistoryItem(result: ScanResult) {
        val list = getHistory().toMutableList()
        list.removeAll { it.originalText.equals(result.originalText, ignoreCase = true) }
        list.add(0, result)
        val trimmed = list.take(100)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("scan_history", arr.toString()).apply()
    }

    fun getHistory(): List<ScanResult> {
        val raw = prefs.getString("scan_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ScanResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(ScanResult.fromJson(obj))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearHistory() {
        prefs.edit().remove("scan_history").apply()
    }
}
