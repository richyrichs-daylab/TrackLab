package com.example.audiomix

import android.app.Activity
import android.os.Build
import com.example.audiomix.data.AppIcons

/** Start-Bildschirm mit Schriftzug, passend zum App-Icon (ab Android 13). */
object SplashIntro {
    /** Legt fest, wie der Start-Bildschirm beim NÄCHSTEN Öffnen aussieht. */
    fun remember(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        val theme = when (AppIcons.current(activity)) {
            1 -> R.style.Theme_AudioMix_Start2
            2 -> R.style.Theme_AudioMix_Start3
            4 -> R.style.Theme_AudioMix_Start5
            5 -> R.style.Theme_AudioMix_Start6
            6 -> R.style.Theme_AudioMix_Start7
            7 -> R.style.Theme_AudioMix_Start8
            8 -> R.style.Theme_AudioMix_Start9
            else -> R.style.Theme_AudioMix_Start1
        }
        activity.splashScreen.setSplashScreenTheme(theme)
    }
}
