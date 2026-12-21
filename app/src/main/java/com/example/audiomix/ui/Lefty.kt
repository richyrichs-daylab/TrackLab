package com.example.audiomix.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/** Linkshänder-Einstellung (wird gespeichert). */
object Lefty {
    var on by mutableStateOf(false)
        private set
    private var app: Context? = null

    private fun prefs() = app?.getSharedPreferences("lefty", Context.MODE_PRIVATE)

    fun init(context: Context) {
        app = context.applicationContext
        on = prefs()?.getBoolean("on", false) ?: false
    }

    fun set(value: Boolean) {
        on = value
        prefs()?.edit()?.putBoolean("on", value)?.apply()
    }
}

/** Zeilen darin laufen bei Linkshändern von rechts nach links. */
@Composable
fun Mirrored(content: @Composable () -> Unit) {
    val direction = if (Lefty.on) LayoutDirection.Rtl else LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

/** Stellt innerhalb einer gespiegelten Zeile die normale Leserichtung wieder her. */
@Composable
fun Unmirrored(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}
