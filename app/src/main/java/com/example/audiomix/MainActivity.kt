package com.example.audiomix

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.audiomix.data.AppHooks
import com.example.audiomix.data.ProjectRepository
import com.example.audiomix.data.SettingsStore

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Entferntes Icon 4 noch aktiv? Dann zurück auf Icon 1
        if (com.example.audiomix.data.AppIcons.current(this) == 3) {
            com.example.audiomix.data.AppIcons.set(this, 0)
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        com.example.audiomix.data.CustomSounds.init(applicationContext)
        com.example.audiomix.ui.Lefty.init(applicationContext)
        com.example.audiomix.data.AutoBackup.schedule(applicationContext)
        enableEdgeToEdge()
        SplashIntro.remember(this)
        val repo = ProjectRepository(applicationContext)
        val settings = SettingsStore(applicationContext)
        setContent {
            AudioMixApp(repo, settings)
        }
    }

    override fun onStop() {
        super.onStop()
        SplashIntro.remember(this) // Icon evtl. gewechselt
        AppHooks.onStop?.invoke()
    }
}
