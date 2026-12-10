package com.example.audiomix

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.audiomix.data.EditorCache
import com.example.audiomix.data.ExportFormat
import com.example.audiomix.data.Exporter
import com.example.audiomix.data.ProjectRepository
import com.example.audiomix.data.SettingsStore
import com.example.audiomix.ui.AudioMixTheme
import com.example.audiomix.ui.DesignFonts
import com.example.audiomix.ui.LocalAnimationsOn
import com.example.audiomix.ui.LocalAppFont
import com.example.audiomix.ui.LocalHapticsOn
import com.example.audiomix.ui.NAV_FADE_MS
import com.example.audiomix.ui.ProjectScreen
import com.example.audiomix.ui.SettingsScreen
import com.example.audiomix.ui.StartScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AudioMixApp(repo: ProjectRepository, settings: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var darkMode by remember { mutableStateOf(settings.darkMode) }
    var design by remember { mutableStateOf(settings.design) }
    var haptics by remember { mutableStateOf(settings.haptics) }
    var animations by remember { mutableStateOf(settings.animations) }
    var exportFormat by remember { mutableStateOf(settings.exportFormat) }
    var screen by rememberSaveable { mutableStateOf("start") }
    var openProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    val mono = remember { DesignFonts.family(context, "spacemono") }
    var spinIn by remember { mutableStateOf(false) }
    var whiteIn by remember { mutableStateOf(false) }
    var projects by remember { mutableStateOf(repo.loadAll()) }

    var reloadToken by remember { mutableStateOf(0) }
    fun reload() {
        reloadToken++
        projects = repo.loadAll()
    }

    // Laden im Hintergrund: Zurück-Tap reagiert sofort, Liste aktualisiert sich kurz danach
    fun reloadAsync() {
        val token = ++reloadToken
        scope.launch {
            val list = withContext(Dispatchers.IO) { repo.loadAll() }
            if (token == reloadToken) projects = list
        }
    }

    val openProject = projects.firstOrNull { it.id == openProjectId }
    val currentScreen = if (screen == "project" && openProject == null) "start" else screen

    BackHandler(enabled = currentScreen != "start") {
        spinIn = currentScreen == "settings"
        screen = "start"
        reloadAsync()
    }

    AudioMixTheme(darkMode) {
        CompositionLocalProvider(
            LocalHapticsOn provides haptics,
            LocalAnimationsOn provides animations
        ) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                if (setOf(initialState, targetState) == setOf("start", "settings")) {
                    fadeIn(tween(if (animations) NAV_FADE_MS else 0)) togetherWith fadeOut(tween(if (animations) NAV_FADE_MS else 0))
                } else if (initialState == "start" && targetState == "project" && whiteIn) {
                    fadeIn(tween(700)) togetherWith ExitTransition.None
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "nav"
        ) { shown ->
        when (shown) {
            "settings" -> SettingsScreen(
                darkMode = darkMode,
                onDarkModeChange = {
                    darkMode = it
                    settings.darkMode = it
                },
                design = design,
                onDesignChange = {
                    design = it
                    settings.design = it
                },
                hapticsOn = haptics,
                onHapticsChange = {
                    haptics = it
                    settings.haptics = it
                },
                animationsOn = animations,
                onAnimationsChange = {
                    animations = it
                    settings.animations = it
                },
                onBackupRestored = {
                    EditorCache.clear()
                    reload()
                },
                onClose = {
                    spinIn = true
                    screen = "start"
                    reloadAsync()
                }
            )

            "project" -> CompositionLocalProvider(
                LocalAppFont provides (if (design == "atomic") mono else null),
                LocalTextStyle provides (if (design == "atomic") LocalTextStyle.current.copy(fontFamily = mono) else LocalTextStyle.current)
            ) { ProjectScreen(
                project = openProject!!,
                onSave = { repo.save(it) },
                exportFormat = exportFormat,
                onExportFormatChange = {
                    exportFormat = it
                    settings.exportFormat = it
                },
                onClose = {
                    spinIn = false
                    screen = "start"
                    reloadAsync()
                },
                design = design
            ) }

            else -> StartScreen(
                design = design,
                projects = projects,
                onNewProject = {
                    whiteIn = design == "atomic"
                    val project = repo.create()
                    reload()
                    openProjectId = project.id
                    screen = "project"
                },
                onOpenProject = { id ->
                    whiteIn = false
                    openProjectId = id
                    screen = "project"
                },
                onRename = { id, newName ->
                    repo.rename(id, newName)
                    reload()
                },
                onCopy = { id ->
                    repo.copy(id)
                    reload()
                },
                onDelete = { id ->
                    EditorCache.remove(id)
                    repo.delete(id)
                    reload()
                },
                onExport = { id ->
                    val project = repo.get(id)
                    if (exportFormat == ExportFormat.MP3) {
                        Toast.makeText(
                            context,
                            "MP3-Export folgt in der nächsten Etappe. Bitte WAV oder Opus wählen (im Projekt).",
                            Toast.LENGTH_LONG
                        ).show()
                    } else if (project == null || project.tracks.all { it.clips.isEmpty() }) {
                        Toast.makeText(context, "Noch kein Audio vorhanden", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Export läuft …", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            val name = withContext(Dispatchers.IO) {
                                Exporter.export(context, project, exportFormat)
                            }
                            val message = if (name != null) {
                                "Gespeichert in Downloads: $name"
                            } else {
                                if (Exporter.cancelled) "Export abgebrochen" else "Export fehlgeschlagen"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onOpenSettings = {
                    spinIn = false
                    screen = "settings"
                },
                spinIn = spinIn
            )
        }
        }
        }
    }
}
