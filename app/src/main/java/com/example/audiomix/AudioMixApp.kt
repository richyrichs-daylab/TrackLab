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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.audiomix.data.AppHooks
import com.example.audiomix.data.EditorCache
import com.example.audiomix.data.ExportFormat
import com.example.audiomix.data.Exporter
import com.example.audiomix.data.ProjectRepository
import com.example.audiomix.data.SettingsStore
import com.example.audiomix.ui.AudioMixTheme
import com.example.audiomix.ui.DesignFonts
import com.example.audiomix.ui.LocalAnimationsOn
import com.example.audiomix.ui.LocalAppFont
import com.example.audiomix.ui.LocalFastTap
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
    var fastTap by remember { mutableStateOf(settings.fastTap) }
    var exportFormat by remember { mutableStateOf(settings.exportFormat) }
    var screen by rememberSaveable { mutableStateOf("start") }
    var openProjectId by rememberSaveable { mutableStateOf<String?>(null) }
    val mono = remember { DesignFonts.family(context, "spacemono") }
    var spinIn by remember { mutableStateOf(false) }
    var whiteIn by remember { mutableStateOf(false) }
    // Liste im Speicher (nur Name, Datum, Dauer, BPM). Wird beim Start aus der winzigen Index-Datei gebaut.
    var projects by remember { mutableStateOf(repo.loadList()) }

    // Änderungen im Projekt werden erst nach 1 s Ruhe, beim Schließen oder beim Verlassen der App gespeichert
    val pending = remember { java.util.concurrent.ConcurrentHashMap<String, com.example.audiomix.data.Project>() }
    val ioLock = remember { Any() }
    var saveJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun flushBlocking(list: List<com.example.audiomix.data.Project>) {
        synchronized(ioLock) {
            pending.keys.toList().forEach { id -> pending.remove(id)?.let { repo.save(it) } }
            repo.saveIndex(list)
        }
    }

    fun flushAsync() {
        saveJob?.cancel()
        val snapshot = projects
        scope.launch(Dispatchers.IO) { flushBlocking(snapshot) }
    }

    DisposableEffect(Unit) {
        AppHooks.onStop = { flushBlocking(projects) }
        onDispose { AppHooks.onStop = null }
    }

    fun lightOf(p: com.example.audiomix.data.Project) = p.copy(tracks = emptyList())

    fun closeToStart() {
        projects = projects.sortedByDescending { it.lastModified }
        flushAsync()
    }

    val openProject = if (screen == "project") {
        remember(openProjectId) {
            openProjectId?.let { id -> EditorCache.peek(id)?.project ?: repo.get(id) }
        }
    } else {
        null
    }
    val currentScreen = if (screen == "project" && openProject == null) "start" else screen

    BackHandler(enabled = currentScreen != "start") {
        spinIn = currentScreen == "settings"
        screen = "start"
        closeToStart()
    }

    AudioMixTheme(darkMode) {
        CompositionLocalProvider(
            LocalHapticsOn provides haptics,
            LocalAnimationsOn provides animations,
            LocalFastTap provides fastTap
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
                fastTapOn = fastTap,
                onFastTapChange = {
                    fastTap = it
                    settings.fastTap = it
                },
                animationsOn = animations,
                onAnimationsChange = {
                    animations = it
                    settings.animations = it
                },
                onBackupRestored = {
                    EditorCache.clear()
                    pending.clear()
                    projects = repo.loadList()
                },
                onClose = {
                    spinIn = true
                    screen = "start"
                    closeToStart()
                }
            )

            "project" -> CompositionLocalProvider(
                LocalAppFont provides (if (design == "atomic") mono else null),
                LocalTextStyle provides (if (design == "atomic") LocalTextStyle.current.copy(fontFamily = mono) else LocalTextStyle.current)
            ) { ProjectScreen(
                project = openProject!!,
                onSave = { saved ->
                    // Zwischenlager: erst nach 1 s ohne Änderung auf die Festplatte
                    pending[saved.id] = saved
                    projects = projects.map { p ->
                        if (p.id == saved.id) {
                            p.copy(
                                name = saved.name,
                                lastModified = saved.lastModified,
                                durationMs = saved.durationMs,
                                bpm = saved.bpm
                            )
                        } else {
                            p
                        }
                    }
                    saveJob?.cancel()
                    saveJob = scope.launch {
                        kotlinx.coroutines.delay(1000)
                        withContext(Dispatchers.IO) {
                            synchronized(ioLock) {
                                pending.keys.toList().forEach { id -> pending.remove(id)?.let { repo.save(it) } }
                            }
                        }
                    }
                },
                exportFormat = exportFormat,
                onExportFormatChange = {
                    exportFormat = it
                    settings.exportFormat = it
                },
                onClose = {
                    spinIn = false
                    screen = "start"
                    closeToStart()
                },
                design = design
            ) }

            else -> StartScreen(
                design = design,
                projects = projects,
                onNewProject = {
                    whiteIn = design == "atomic"
                    val project = repo.create()
                    projects = listOf(lightOf(project)) + projects
                    openProjectId = project.id
                    screen = "project"
                },
                onOpenProject = { id ->
                    whiteIn = false
                    openProjectId = id
                    screen = "project"
                },
                onRename = { id, newName ->
                    flushBlocking(projects)
                    val renamed = repo.rename(id, newName)
                    if (renamed != null) {
                        EditorCache.peek(id)?.adopt(renamed)
                        projects = projects.map { if (it.id == id) lightOf(renamed) else it }
                            .sortedByDescending { it.lastModified }
                        flushAsync()
                    }
                },
                onCopy = { id ->
                    flushBlocking(projects)
                    val copied = repo.copy(id)
                    if (copied != null) {
                        projects = (listOf(lightOf(copied)) + projects).sortedByDescending { it.lastModified }
                        flushAsync()
                    }
                },
                onDelete = { id ->
                    EditorCache.remove(id)
                    pending.remove(id)
                    synchronized(ioLock) { repo.delete(id) }
                    projects = projects.filter { it.id != id }
                    flushAsync()
                },
                onExport = { id ->
                    flushBlocking(projects)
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
