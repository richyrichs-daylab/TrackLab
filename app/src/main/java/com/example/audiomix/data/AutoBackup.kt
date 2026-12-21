package com.example.audiomix.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Automatisches Backup: exakter Alarm, Ziel ist ein vom Nutzer gewählter Ordner. */
object AutoBackup {
    private const val PREFIX = "AudioMix-AutoBackup-"
    private const val DAY = 24L * 60 * 60 * 1000

    fun prefs(context: Context) = context.getSharedPreferences("autobackup", Context.MODE_PRIVATE)

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, AutoBackupReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Erster Termin nach „now“, immer vom Einrichtungszeitpunkt aus gerechnet. */
    private fun nextAfter(context: Context, anchor: Long, now: Long): Long {
        val p = prefs(context)
        val unit = p.getInt("unit", 0)
        val every = p.getInt("every", 1).coerceAtLeast(1).toLong()
        val start = Instant.ofEpochMilli(anchor).atZone(ZoneId.systemDefault())
        // Monatlich am Monatsletzten eingerichtet: immer am Monatsletzten
        val monthEnd = start.dayOfMonth == start.toLocalDate().lengthOfMonth()
        var k = 0L
        var time = anchor
        while (time <= now) {
            k++
            val n = k * every
            time = when {
                unit == 0 -> anchor + n * DAY
                unit == 1 -> anchor + n * 7 * DAY
                unit == 2 && monthEnd ->
                    start.plusMonths(n).with(TemporalAdjusters.lastDayOfMonth()).toInstant().toEpochMilli()
                unit == 2 -> anchor + n * 30 * DAY
                // Gleiches Datum im Folgejahr; 29.2. wird zum 28.2.
                else -> start.plusYears(n).toInstant().toEpochMilli()
            }
        }
        return time
    }

    /** keep = 0 bedeutet „alle“. Das erste Backup läuft sofort. */
    fun enable(context: Context, folder: Uri, unit: Int, every: Int, keep: Int) {
        prefs(context).edit().putString("folder", folder.toString()).putInt("unit", unit)
            .putInt("every", every).putInt("keep", keep)
            .putLong("next", System.currentTimeMillis())
            .putLong("anchor", System.currentTimeMillis()).apply()
        schedule(context)
    }

    fun disable(context: Context) {
        prefs(context).edit().remove("folder").apply()
        context.getSystemService(AlarmManager::class.java).cancel(alarm(context))
    }

    /** Stellt den Alarm (neu); überfällige Backups laufen sofort. */
    fun schedule(context: Context) {
        val p = prefs(context)
        if (p.getString("folder", null) == null) return
        val manager = context.getSystemService(AlarmManager::class.java)
        val next = p.getLong("next", System.currentTimeMillis())
        if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(context))
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(context))
        }
    }

    @Synchronized
    fun runIfDue(context: Context) {
        val p = prefs(context)
        val folder = p.getString("folder", null) ?: return
        val now = System.currentTimeMillis()
        val next = p.getLong("next", now)
        if (next <= now) {
            // Im festen Raster bleiben, verpasste Termine nicht einzeln nachholen
            val anchor = p.getLong("anchor", next)
            p.edit().putLong("anchor", anchor).putLong("next", nextAfter(context, anchor, now)).apply()
            schedule(context)
            runCatching { save(context, Uri.parse(folder), p.getInt("keep", 1)) }
        } else schedule(context)
    }

    private fun save(context: Context, tree: Uri, keep: Int) {
        val projects = File(context.filesDir, "projects").listFiles { f -> f.extension == "json" }
        if (projects.isNullOrEmpty()) return
        val resolver = context.contentResolver
        val dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val date = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.GERMANY).format(Date())
        val name = "$PREFIX$date.zip"
        // Erst als .part schreiben: ein abgebrochenes Backup verdrängt so kein gutes
        val part = DocumentsContract.createDocument(resolver, dir, "application/octet-stream", "$name.part") ?: return
        try {
            resolver.openOutputStream(part)!!.use { Backup.write(context, it) }
            DocumentsContract.renameDocument(resolver, part, name)
        } catch (e: Exception) {
            DocumentsContract.deleteDocument(resolver, part)
            throw e
        }
        if (keep > 0) prune(context, tree, keep)
    }

    /** Löscht nur die ältesten automatischen Backups, manuelle bleiben. */
    private fun prune(context: Context, tree: Uri, keep: Int) {
        val resolver = context.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val found = mutableListOf<Pair<String, String>>()
        resolver.query(children, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID), null, null, null)?.use {
            while (it.moveToNext()) {
                val name = it.getString(0) ?: continue
                if (name.startsWith(PREFIX) && name.endsWith(".zip")) found.add(name to it.getString(1))
            }
        }
        found.sortedByDescending { it.first }.drop(keep).forEach {
            DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, it.second))
        }
    }
}

class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        thread {
            try {
                AutoBackup.runIfDue(app)
            } finally {
                pending.finish()
            }
        }
    }
}
