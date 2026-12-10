package com.example.audiomix.data

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Hält den Export am Leben und mit voller Geschwindigkeit, auch wenn die App
 * in den Hintergrund wechselt (Foreground-Service + Wakelock).
 */
class ExportService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TrackLab:export").apply {
                setReferenceCounted(false)
                acquire(2 * 60 * 60 * 1000L)
            }
        } catch (e: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val n = ExportNotifier.initial(this)
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                startForeground(ExportNotifier.NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(ExportNotifier.NOTIF_ID, n)
            }
        } catch (e: Exception) {
        }
        if (endRequested) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (e: Exception) {
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    fun detachAndStop() {
        try {
            stopForeground(STOP_FOREGROUND_DETACH)
        } catch (e: Exception) {
        }
        stopSelf()
    }

    override fun onDestroy() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (e: Exception) {
        }
        wakeLock = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: ExportService? = null
        @Volatile private var endRequested = false

        fun begin(context: Context) {
            endRequested = false
            try {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context.applicationContext, ExportService::class.java)
                )
            } catch (e: Exception) {
            }
        }

        fun end() {
            val s = instance
            if (s != null) s.detachAndStop() else endRequested = true
        }
    }
}
