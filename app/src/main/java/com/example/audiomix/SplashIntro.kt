package com.example.audiomix

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.audiomix.data.AppIcons

/** Oranger Start-Bildschirm mit Animation, nur für App-Icon 5 (ab Android 13). */
object SplashIntro {
    private const val ICON = 4 // Index von Icon 5
    private const val DURATION = 1000L

    private fun prefs(context: Context) =
        context.getSharedPreferences("splash_intro", Context.MODE_PRIVATE)

    /** Legt fest, wie der Start-Bildschirm beim NÄCHSTEN Öffnen aussieht. */
    fun remember(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        val orange = AppIcons.current(activity) == ICON
        activity.splashScreen.setSplashScreenTheme(if (orange) R.style.Theme_AudioMix_Orange else 0)
        prefs(activity).edit().putBoolean("orange", orange).apply()
    }

    fun attach(activity: Activity) {
        if (Build.VERSION.SDK_INT < 33) return
        if (!prefs(activity).getBoolean("orange", false)) return

        activity.splashScreen.setOnExitAnimationListener { splash ->
            val icon = splash.iconView
            if (icon == null || icon.height == 0) {
                splash.remove()
                return@setOnExitAnimationListener
            }
            // Sichtbarer Kreis = 2/3 der Icon-Fläche
            val distance = icon.height * 2f / 3f

            val title = ImageView(activity).apply {
                setImageResource(R.drawable.splash_title)
                adjustViewBounds = true
                alpha = 0f
                translationY = distance
            }
            val width = (splash.width * 0.47f).toInt()
            splash.addView(
                title,
                FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            )

            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = DURATION
                interpolator = LinearInterpolator()
                addUpdateListener {
                    val t = it.animatedValue as Float
                    icon.translationY = -distance * t
                    icon.alpha = 1f - t
                    title.translationY = distance * (1f - t)
                    title.alpha = t
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) = splash.remove()
                })
                start()
            }
        }
    }
}
