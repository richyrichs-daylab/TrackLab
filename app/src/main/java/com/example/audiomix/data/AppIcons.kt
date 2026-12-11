package com.example.audiomix.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Wechselt das App-Icon über Aliase, ohne die App zu schließen. */
object AppIcons {
    const val COUNT = 6

    private fun alias(context: Context, index: Int) =
        ComponentName(context, "com.example.audiomix.IconAlias${index + 1}")

    /** Index (0 bis 5) des aktuell aktiven Icons. */
    fun current(context: Context): Int {
        val pm = context.packageManager
        for (i in 0 until COUNT) {
            val state = pm.getComponentEnabledSetting(alias(context, i))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return i
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && i == 0) return 0
        }
        return 0
    }

    fun set(context: Context, index: Int) {
        val pm = context.packageManager
        // Erst das neue einschalten, dann die anderen ausschalten
        pm.setComponentEnabledSetting(
            alias(context, index),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        for (i in 0 until COUNT) {
            if (i == index) continue
            pm.setComponentEnabledSetting(
                alias(context, i),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
