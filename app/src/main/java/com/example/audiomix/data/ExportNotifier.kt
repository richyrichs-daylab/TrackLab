package com.example.audiomix.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.audiomix.MainActivity
import com.example.audiomix.R
import java.util.Random

/** Fortschritts-Benachrichtigung beim Export mit "Abbrechen" und "Vorfreude" (Konfetti). */
object ExportNotifier {
    const val ACTION_CANCEL = "com.example.audiomix.EXPORT_CANCEL"
    const val ACTION_CONFETTI = "com.example.audiomix.EXPORT_CONFETTI"
    private const val CHANNEL = "export"
    const val NOTIF_ID = 4711
    private const val CONFETTI_MS = 3500L

    private val lock = Any()
    private val rnd = Random()
    private val pieces = listOf("🎉", "🎊", "✨", "🥳", "⭐", "💥", "🎈")

    @Volatile private var running = false
    @Volatile private var confettiUntil = 0L
    @Volatile private var title = "Export"
    private var lastP = -1
    private var wasParty = false

    fun start(context: Context, fileName: String) {
        val ctx = context.applicationContext
        title = "Export: $fileName"
        confettiUntil = 0L
        lastP = -1
        wasParty = false
        running = true
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Export", NotificationManager.IMPORTANCE_LOW)
            )
        } catch (e: Exception) {
        }
        val t = Thread {
            while (running) {
                postProgress(ctx)
                try {
                    Thread.sleep(250)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
        }
        t.isDaemon = true
        t.start()
    }

    fun ensureChannel(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Export", NotificationManager.IMPORTANCE_LOW)
            )
        } catch (e: Exception) {
        }
    }

    /** Erste Benachrichtigung für den Foreground-Service. */
    fun initial(context: Context): android.app.Notification {
        val ctx = context.applicationContext
        ensureChannel(ctx)
        return base(ctx)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, 0, false)
            .setContentTitle("Export")
            .setContentText("0 %")
            .addAction(0, "Abbrechen", action(ctx, 1, ACTION_CANCEL))
            .build()
    }

    fun confetti() {
        confettiUntil = System.currentTimeMillis() + CONFETTI_MS
    }

    fun finish(context: Context, savedName: String?, cancelled: Boolean) {
        val ctx = context.applicationContext
        synchronized(lock) {
            running = false
            try {
                val nm = NotificationManagerCompat.from(ctx)
                if (cancelled) {
                    nm.cancel(NOTIF_ID)
                } else {
                    val text = if (savedName != null) "Gespeichert in Downloads: $savedName" else "Export fehlgeschlagen"
                    val b = base(ctx, if (savedName != null) R.drawable.ic_stat_done else R.drawable.ic_stat_export)
                        .setContentTitle(if (savedName != null) "YES! Export fertig 🎉" else "Export fehlgeschlagen")
                        .setContentText(text)
                        .setOngoing(false)
                        .setAutoCancel(true)
                        .setOnlyAlertOnce(false)
                    nm.notify(NOTIF_ID, b.build())
                }
            } catch (e: Exception) {
            }
        }
    }

    private fun line(len: Int): String {
        val sb = StringBuilder()
        repeat(len) {
            sb.append(pieces[rnd.nextInt(pieces.size)])
            if (rnd.nextInt(3) == 0) sb.append(' ')
        }
        return sb.toString()
    }

    private fun base(ctx: Context, icon: Int = R.drawable.ic_stat_export): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(icon)
            .setContentIntent(open)
    }

    private fun action(ctx: Context, code: Int, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, ExportActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun postProgress(ctx: Context) {
        synchronized(lock) {
            if (!running) return
            val p = AudioImport.progress.get().coerceIn(0, 100)
            val party = System.currentTimeMillis() < confettiUntil
            if (!party && p == lastP && !wasParty) return
            lastP = p
            wasParty = party
            val b = base(ctx)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, p, false)
                .addAction(0, "Abbrechen", action(ctx, 1, ACTION_CANCEL))
                .addAction(0, "Vorfreude", action(ctx, 2, ACTION_CONFETTI))
            if (party) {
                b.setContentTitle(line(9))
                    .setContentText("$p %  " + line(6))
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .bigText(line(10) + "\n" + line(10) + "\n" + "$p %  " + line(6))
                    )
            } else {
                b.setContentTitle(title).setContentText("$p %")
            }
            try {
                NotificationManagerCompat.from(ctx).notify(NOTIF_ID, b.build())
            } catch (e: Exception) {
            }
        }
    }
}

class ExportActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ExportNotifier.ACTION_CANCEL -> Exporter.cancelRequested = true
            ExportNotifier.ACTION_CONFETTI -> ExportNotifier.confetti()
        }
    }
}
