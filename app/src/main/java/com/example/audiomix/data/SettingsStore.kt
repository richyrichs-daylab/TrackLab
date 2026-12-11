package com.example.audiomix.data

import android.content.Context

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var darkMode: Boolean
        get() = prefs.getBoolean("darkMode", false)
        set(value) {
            prefs.edit().putBoolean("darkMode", value).apply()
        }

    var haptics: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(value) {
            prefs.edit().putBoolean("haptics", value).apply()
        }

    var fastTap: Boolean
        get() = prefs.getBoolean("fastTap", true)
        set(value) {
            prefs.edit().putBoolean("fastTap", value).apply()
        }

    var animations: Boolean
        get() = prefs.getBoolean("animations", true)
        set(value) {
            prefs.edit().putBoolean("animations", value).apply()
        }

    var design: String
        get() = prefs.getString("design", "beta") ?: "beta"
        set(value) {
            prefs.edit().putString("design", value).apply()
        }

    var exportFormat: ExportFormat
        get() = try {
            ExportFormat.valueOf(prefs.getString("exportFormat", "WAV") ?: "WAV")
        } catch (e: Exception) {
            ExportFormat.WAV
        }
        set(value) {
            prefs.edit().putString("exportFormat", value.name).apply()
        }
}
