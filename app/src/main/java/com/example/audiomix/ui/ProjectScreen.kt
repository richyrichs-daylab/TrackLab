package com.example.audiomix.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.composed
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.R
import com.example.audiomix.data.AudioFiles
import com.example.audiomix.data.AudioImport
import com.example.audiomix.data.BlockClipboard
import com.example.audiomix.data.Clip
import com.example.audiomix.data.ClipboardEntry
import com.example.audiomix.data.ExportFormat
import com.example.audiomix.data.Exporter
import com.example.audiomix.data.MixPlayer
import com.example.audiomix.data.MixRenderer
import com.example.audiomix.data.Project
import com.example.audiomix.data.EditorCache
import com.example.audiomix.data.ProjectEditor
import com.example.audiomix.data.SoundPreview
import com.example.audiomix.data.Sounds
import com.example.audiomix.data.StretchFiles
import com.example.audiomix.data.TrackType
import com.example.audiomix.data.formatBpm
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectScreen(
    project: Project,
    onSave: (Project) -> Unit,
    exportFormat: ExportFormat,
    onExportFormatChange: (ExportFormat) -> Unit,
    onClose: () -> Unit,
    design: String = "beta"
) {
    val atomic = design == "atomic"
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val editor = remember(project.id) { EditorCache.get(project, onSave) }
    val timeline = remember { TimelineState(with(density) { 66.dp.toPx() }, density) }
    val peaks = remember(project.id) { mutableStateMapOf<String, ByteArray>() }
    val player = remember { MixPlayer() }

    val selectedRows = editor.tracks.withIndex().filter { it.value.id in editor.selectedTrackIds }
    val selectedBlock = editor.selectedBlock()
    val patternBlock = selectedBlock?.takeIf { it.first.type != TrackType.AUDIO }

    var editingName by remember { mutableStateOf(false) }
    var nameText by remember(editingName) {
        mutableStateOf(TextFieldValue(editor.project.name, TextRange(editor.project.name.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(editingName) { if (editingName) focus.requestFocus() }

    var editingBpm by remember { mutableStateOf(false) }
    var bpmText by remember(editingBpm) {
        mutableStateOf(
            TextFieldValue(editor.project.bpm.toString(), TextRange(editor.project.bpm.toString().length))
        )
    }
    val bpmFocus = remember { FocusRequester() }
    LaunchedEffect(editingBpm) { if (editingBpm) bpmFocus.requestFocus() }

    var playing by remember { mutableStateOf(false) }
    var restartKey by remember { mutableIntStateOf(0) }
    var plusMenu by remember { mutableStateOf(false) }
    var bpmWheel by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var formatMenu by remember { mutableStateOf(false) }
    var pendingBar by remember { mutableDoubleStateOf(0.0) }
    var volumeOpen by remember { mutableStateOf(false) }
    var rollOpen by remember { mutableStateOf(false) }
    var fadeOpen by remember { mutableStateOf(false) }
    var prepPercent by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            val v = AudioImport.progress.get()
            prepPercent = if (v >= 0) v else null
            kotlinx.coroutines.delay(10)
        }
    }
    var effectsOpen by remember { mutableStateOf(false) }
    var effectTab by remember { mutableIntStateOf(0) }
    var fxVerlauf by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedRows.isEmpty()) {
        if (selectedRows.isEmpty()) {
            volumeOpen = false
            effectsOpen = false
            fxVerlauf = null
        }
    }

    // Ohne ausgewählten Block gibt es keine Ein-/Ausblenden-Zeile
    LaunchedEffect(selectedBlock == null) {
        if (selectedBlock == null) fadeOpen = false
    }

    // Ohne ausgewählten Effekt-/Synth-Block gibt es keine Musikrolle
    LaunchedEffect(patternBlock == null) {
        if (patternBlock == null) rollOpen = false
    }

    // Beim Schließen der Rolle zählen alle Änderungen darin als ein Rückgängig-Schritt
    LaunchedEffect(rollOpen) {
        if (!rollOpen) editor.endPatternEdit()
    }

    // Dehnen-Modus endet, wenn sich die Auswahl ändert
    LaunchedEffect(editor.selectedClipId, editor.selectedTrackIds) {
        if (timeline.stretchMode) {
            timeline.stretchMode = false
            timeline.ghostClip = null
            timeline.ghostTrackId = null
        }
    }

    // Stumm, Lautstärke, Block-Stumm und Effekt-Regler wirken auch während des Abspielens
    val mixKey = editor.tracks.map { t ->
        listOf(
            t.muted, t.volume, t.clips.map { it.muted },
            t.eqGain, t.fxOff, t.delay, t.reverbLevel, t.reverbPreset,
            t.radio, t.threeDPos, t.threeDAcid, t.acidSync,
            t.tremolo, t.filter, t.tape
        )
    }

    var busyPercent by remember { mutableStateOf<Int?>(null) }
    var bpmQuestion by remember { mutableStateOf<Int?>(null) }
    var pendingImport by remember { mutableStateOf<AudioImport.Imported?>(null) }
    var importTempoText by remember { mutableStateOf("") }
    var importTarget by remember { mutableDoubleStateOf(100.0) }

    DisposableEffect(Unit) {
        onDispose {
            player.stop()
            editor.endPatternEdit()
        }
    }

    fun speedRangeOk(targetBpm: Double, sourceBpm: Double): Boolean =
        targetBpm / sourceBpm in 0.25..4.0

    fun tempoRange(clips: List<Clip>): Pair<Double, Double> = Pair(
        clips.maxOf { it.sourceBpm * 0.25 / it.stretch },
        clips.minOf { it.sourceBpm * 4.0 / it.stretch }
    )

    fun cleanupStretched() {
        val projectBpm = editor.project.bpm
        val keep = editor.tracks
            .filter { it.type == TrackType.AUDIO }
            .flatMap { t ->
                t.clips.mapNotNull { c ->
                    c.sourceFile?.let { StretchFiles.fileNameFor(it, c.speed(t.tempo(projectBpm))) }
                }
            }
            .toSet()
        // Auch Dateien aus dem Rückgängig-/Wiederholen-Verlauf bleiben erhalten
        val history = editor.historySnaps()
        scope.launch(Dispatchers.IO) {
            val all = keep.toMutableSet()
            for (snap in history) {
                for (t in snap.tracks) {
                    if (t.type != TrackType.AUDIO) continue
                    for (c in t.clips) {
                        c.sourceFile?.let { all.add(StretchFiles.fileNameFor(it, c.speed(t.tempo(snap.bpm)))) }
                    }
                }
            }
            StretchFiles.cleanup(context, project.id, all)
        }
    }

    fun runStretchJob(needed: List<Pair<String, Double>>, onSuccess: () -> Unit) {
        busyPercent = 0
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                var done = 0
                var allOk = true
                for (item in needed) {
                    val file = StretchFiles.ensure(
                        context,
                        project.id,
                        item.first,
                        item.second,
                        { f -> busyPercent = ((done + f) / needed.size * 100f).toInt() },
                        { !isActive }
                    )
                    if (file == null) {
                        allOk = false
                        break
                    }
                    done++
                }
                allOk
            }
            if (ok) {
                onSuccess()
                cleanupStretched()
            } else {
                Toast.makeText(context, "Die Änderung ist fehlgeschlagen", Toast.LENGTH_LONG).show()
            }
            busyPercent = null
        }
    }

    // ---- Projekt-BPM ändern ----
    fun runBpmChange(newBpm: Int, includeDiffering: Boolean) {
        playing = false
        val projectBpm = editor.project.bpm
        val p = projectBpm.toDouble()
        val changed = editor.tracks.filter {
            it.type == TrackType.AUDIO && (includeDiffering || abs(it.tempo(projectBpm) - p) < 0.0005)
        }
        val changedIds = changed.map { it.id }.toSet()
        val clips = changed.flatMap { it.clips }.filter { it.sourceFile != null }

        if (clips.isNotEmpty()) {
            val (lo, hi) = tempoRange(clips)
            if (newBpm < lo || newBpm > hi) {
                val low = maxOf(6, ceil(lo).toInt())
                val high = minOf(400, floor(hi).toInt())
                Toast.makeText(
                    context,
                    "Mit den betroffenen Audio-Dateien sind nur $low–$high bpm möglich",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }
        val needed = clips
            .map { Pair(it.sourceFile!!, newBpm / it.sourceBpm * it.stretch) }
            .distinctBy { "${it.first}|${StretchFiles.key(it.second)}" }

        if (needed.isEmpty()) {
            editor.applyProjectBpm(newBpm, changedIds)
            cleanupStretched()
            return
        }
        runStretchJob(needed) { editor.applyProjectBpm(newBpm, changedIds) }
    }

    fun startBpmChange(newBpm: Int) {
        if (newBpm == editor.project.bpm) return
        val projectBpm = editor.project.bpm
        val p = projectBpm.toDouble()
        val hasDiffering = editor.tracks.any {
            it.type == TrackType.AUDIO && abs(it.tempo(projectBpm) - p) > 0.0005
        }
        if (hasDiffering) bpmQuestion = newBpm else runBpmChange(newBpm, false)
    }

    fun commitBpmField() {
        editingBpm = false
        val typed = bpmText.text.toIntOrNull() ?: return
        val value = typed.coerceIn(6, 400)
        if (value != typed) {
            Toast.makeText(context, "BPM auf 6–400 begrenzt", Toast.LENGTH_SHORT).show()
        }
        startBpmChange(value)
    }

    fun commitRowBpm(trackId: String, text: String) {
        val typed = text.replace(',', '.').toDoubleOrNull() ?: return
        val value = typed.coerceIn(6.0, 400.0)
        val track = editor.tracks.firstOrNull { it.id == trackId } ?: return
        if (abs(value - track.tempo(editor.project.bpm)) < 0.0005) return
        playing = false

        val clips = track.clips.filter { it.sourceFile != null }
        if (clips.isNotEmpty()) {
            val (lo, hi) = tempoRange(clips)
            if (value < lo || value > hi) {
                val low = maxOf(6, ceil(lo).toInt())
                val high = minOf(400, floor(hi).toInt())
                Toast.makeText(context, "Für diese Zeile sind nur $low–$high bpm möglich", Toast.LENGTH_LONG).show()
                return
            }
        }
        val needed = clips
            .map { Pair(it.sourceFile!!, value / it.sourceBpm * it.stretch) }
            .distinctBy { "${it.first}|${StretchFiles.key(it.second)}" }
        if (needed.isEmpty()) {
            editor.applyRowBpm(trackId, value)
            cleanupStretched()
            return
        }
        runStretchJob(needed) { editor.applyRowBpm(trackId, value) }
    }

    // ---- Audio importieren (nach der Tempo-Frage) ----
    fun confirmImport(imported: AudioImport.Imported, adapt: Boolean) {
        val projectBpm = editor.project.bpm
        val selected = editor.tracks.firstOrNull {
            it.id == editor.selectedTrackId && it.type == TrackType.AUDIO
        }
        val typed = importTempoText.replace(',', '.').toDoubleOrNull()
        if (typed == null || typed < 6.0 || typed > 400.0) {
            Toast.makeText(context, "Bitte ein Tempo zwischen 6 und 400 eingeben", Toast.LENGTH_SHORT).show()
            return
        }
        val rowBpm: Double
        val join: Boolean
        if (adapt) {
            if (!speedRangeOk(importTarget, typed)) {
                Toast.makeText(context, "Das Tempo weicht zu stark ab (höchstens Faktor 4)", Toast.LENGTH_LONG).show()
                return
            }
            rowBpm = importTarget
            join = selected != null
        } else {
            rowBpm = typed
            join = selected != null && abs(selected.tempo(projectBpm) - typed) < 0.0005
            if (selected != null && !join) {
                Toast.makeText(
                    context,
                    "Anderes Tempo als die gewählte Zeile: Die Datei kommt in eine neue Zeile",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        pendingImport = null

        val startBar = pendingBar
        val speed = rowBpm / typed
        if (StretchFiles.isOriginal(speed)) {
            editor.addAudioClip(imported.fileName, imported.durationSec, startBar, typed, rowBpm, join)
            return
        }
        runStretchJob(listOf(Pair(imported.fileName, speed))) {
            editor.addAudioClip(imported.fileName, imported.durationSec, startBar, typed, rowBpm, join)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                Toast.makeText(context, "Datei wird importiert …", Toast.LENGTH_SHORT).show()
                val imported = withContext(Dispatchers.IO) {
                    AudioImport.importAudio(context, uri, project.id)
                }
                if (imported == null) {
                    Toast.makeText(
                        context,
                        "Diese Datei konnte nicht gelesen werden (MP3, WAV und Opus gehen)",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val selected = editor.tracks.firstOrNull {
                        it.id == editor.selectedTrackId && it.type == TrackType.AUDIO
                    }
                    importTarget = selected?.tempo(editor.project.bpm) ?: editor.project.bpm.toDouble()
                    importTempoText = formatBpm(importTarget)
                    pendingImport = imported
                }
            }
        }
    }

    // ---- Block-Werkzeuge ----
    fun copyBlock(cut: Boolean) {
        val (track, clip) = editor.selectedBlock() ?: return
        val tempo = track.tempo(editor.project.bpm)
        val pBpm = editor.project.bpm
        val type = track.type
        scope.launch {
            withContext(Dispatchers.IO) {
                BlockClipboard.store(context, project.id, type, clip, tempo, pBpm)
            }
            if (cut) editor.deleteSelection()
            Toast.makeText(context, if (cut) "Ausgeschnitten" else "Kopiert", Toast.LENGTH_SHORT).show()
        }
    }

    fun pasteBlock(entry: ClipboardEntry) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                BlockClipboard.restoreFiles(context, project.id, entry.clip)
            }
            if (!ok) {
                Toast.makeText(context, "Die kopierte Audiodatei fehlt", Toast.LENGTH_LONG).show()
            } else {
                editor.pasteClip(entry)
            }
        }
    }

    fun cancelStretch() {
        timeline.stretchMode = false
        timeline.ghostClip = null
        timeline.ghostTrackId = null
    }

    fun confirmStretch() {
        val ghost = timeline.ghostClip
        val track = editor.tracks.firstOrNull { it.id == timeline.ghostTrackId }
        val original = track?.clips?.firstOrNull { it.id == ghost?.id }
        cancelStretch()
        if (ghost == null || track == null || original == null || ghost == original) return
        val file = ghost.sourceFile
        if (track.type == TrackType.AUDIO && file != null) {
            val speed = ghost.speed(track.tempo(editor.project.bpm))
            if (speed < 0.25 || speed > 4.0) {
                Toast.makeText(context, "So stark lässt sich der Block nicht dehnen (höchstens Faktor 4)", Toast.LENGTH_LONG).show()
                return
            }
            playing = false
            runStretchJob(listOf(Pair(file, speed))) { editor.replaceClip(track.id, ghost) }
        } else {
            editor.replaceClip(track.id, ghost)
        }
    }

    fun runExport(snapshot: Project) {
        if (editor.endBar() <= 0.0) {
            Toast.makeText(context, "Noch kein Audio vorhanden", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(context, "Export läuft …", Toast.LENGTH_SHORT).show()
        scope.launch {
            val name = withContext(Dispatchers.IO) { Exporter.export(context, snapshot, exportFormat) }
            val message = if (name != null) "Gespeichert in Downloads: $name" else if (Exporter.cancelled) "Export abgebrochen" else "Export fehlgeschlagen"
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    // Wellenform-Daten laden
    LaunchedEffect(editor.project.tracks) {
        var tries = 0
        while (tries < 900) {
            val needed = editor.tracks
                .flatMap { it.clips }
                .mapNotNull { it.sourceFile }
                .distinct()
                .filter { it !in peaks }
            if (needed.isEmpty()) break
            for (name in needed) {
                val data = withContext(Dispatchers.IO) { AudioFiles.loadPeaks(context, project.id, name) }
                if (data != null) peaks[name] = data
            }
            // Wellenform kommt, sobald die Datei im Hintergrund fertig ist
            if (needed.all { it in peaks }) break
            kotlinx.coroutines.delay(500)
            tries++
        }
    }

    // Abspielen: Ton läuft, der Cursor folgt dem Ton
    LaunchedEffect(playing, restartKey, mixKey) {
        if (playing) {
            if (AudioImport.preparing.get() > 0) {
                Toast.makeText(context, "Audio wird noch vorbereitet …", Toast.LENGTH_SHORT).show()
            }
            val renderer = MixRenderer(context, project.id, editor.tracks, editor.project.bpm)
            try {
                val ok = withContext(Dispatchers.IO) { renderer.prepare() }
                if (!ok) {
                    Toast.makeText(context, "Eine Audio-Datei fehlt oder ist unlesbar", Toast.LENGTH_LONG).show()
                    playing = false
                    return@LaunchedEffect
                }
                val startBar = editor.cursorBar
                player.start(renderer, (startBar * renderer.framesPerBar).toLong())
                var lastSet = startBar
                val endBarNow = editor.endBar()
                while (true) {
                    withFrameNanos { }
                    if (editor.cursorBar != lastSet) {
                        restartKey += 1
                        return@LaunchedEffect
                    }
                    val newBar = minOf(
                        startBar + player.playedFrames() / renderer.framesPerBar,
                        endBarNow
                    )
                    editor.cursorBar = newBar
                    lastSet = newBar
                    if (player.finished) {
                        editor.cursorBar = endBarNow
                        playing = false
                        return@LaunchedEffect
                    }
                }
            } finally {
                player.stop()
                renderer.close()
            }
        }
    }

    // ---- Vorschaubild (Cover) für MP3, WAV und Opus ----
    var coverOpen by remember { mutableStateOf(false) }
    var coverVersion by remember { mutableIntStateOf(0) }
    val coverImage = remember(editor.project.id, coverVersion) { com.example.audiomix.data.Cover.load(context, editor.project.id) }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { com.example.audiomix.data.Cover.save(context, editor.project.id, uri) }
                if (ok) coverVersion++ else Toast.makeText(context, "Das Bild konnte nicht gelesen werden", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val division = timeline.division(density)
    // ---- Titelzeile: wird zweimal gebaut, damit der Name über dem Lade-Glanz liegen können ----
    @Composable
    fun TitleRow(topLayer: Boolean) {
        Mirrored {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .scrubBlur(scrubbing)
                .padding(start = GAP, end = GAP, top = GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.size(36.dp))
            Box(
                modifier = Modifier.weight(1f).height(20.dp).wrapContentHeight(unbounded = true),
                contentAlignment = Alignment.Center
            ) {
                if (editingName && !topLayer) {
                    BasicTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = LocalAppFont.current,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(colors.onBackground),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            editingName = false
                            editor.rename(nameText.text)
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    )
                } else {
                    Text(
                        text = editor.project.name,
                        color = colors.onBackground,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (topLayer) {
                            Modifier
                        } else {
                            Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = { editingName = true }
                            )
                        }
                    )
                }
            }
            CoverIcon(
                onClick = { if (!topLayer) coverOpen = true },
                modifier = Modifier.swipeVertical(onDown = { if (!topLayer) coverOpen = true })
            )
        }
        }
    }

    val grayAmount by animateFloatAsState(if (scrubbing) 0.12f else 0f, tween(150), label = "scrubGray")
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(lerp(colors.background, Color(0xFF808080), grayAmount))
    ) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {

            TitleRow(topLayer = false)

            // ---- Button-Zeile: alle Abstände gleich (GAP) ----
            Mirrored {
Row(
                modifier = Modifier.fillMaxWidth().padding(GAP),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GAP)
            ) {
Unmirrored {
                Box(modifier = Modifier.scrubBlur(scrubbing).swipeVertical(onDown = { plusMenu = true })) {
                    PlaceholderButton(label = "+", size = 44.dp, onClick = { plusMenu = true })
                    DropdownMenu(
                        expanded = plusMenu,
                        onDismissRequest = { plusMenu = false },
                        modifier = Modifier.swipeVertical(onUp = { plusMenu = false })
                    ) {
                        // Nur anbieten, was in die ausgewählte Zeile passt (ohne Auswahl: alles)
                        val row = editor.tracks.firstOrNull { it.id == editor.selectedTrackId }
                        val type = row?.type
                        if (type == null || type == TrackType.AUDIO) {
                            DropdownMenuItem(
                                text = { Text("Datei") },
                                onClick = {
                                    plusMenu = false
                                    pendingBar = editor.cursorBar
                                    picker.launch(arrayOf("audio/*", "application/ogg"))
                                }
                            )
                        }
                        if (type == null || type == TrackType.EFFECT) {
                            DropdownMenuItem(
                                text = { Text("Effekt") },
                                onClick = {
                                    plusMenu = false
                                    editor.addPatternClip(TrackType.EFFECT)
                                    rollOpen = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mix 1") },
                                onClick = {
                                    plusMenu = false
                                    editor.addPatternClip(TrackType.EFFECT, Sounds.MIX1)
                                    rollOpen = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Mix 2") },
                                onClick = {
                                    plusMenu = false
                                    editor.addPatternClip(TrackType.EFFECT, Sounds.MIX2)
                                    rollOpen = true
                                }
                            )
                        }
                        if (type == null || type == TrackType.SYNTH) {
                            DropdownMenuItem(
                                text = { Text("Synth") },
                                onClick = {
                                    plusMenu = false
                                    editor.addPatternClip(TrackType.SYNTH)
                                    rollOpen = true
                                }
                            )
                        }
                        val copied = BlockClipboard.entry
                        // Audio passt nur bei gleichem Tempo in die Zeile
                        val fits = row == null || (copied != null && copied.type == row.type &&
                            (row.type != TrackType.AUDIO ||
                                kotlin.math.abs(row.tempo(editor.project.bpm) - copied.trackTempo) < 0.0005))
                        if (fits) {
                            DropdownMenuItem(
                                text = { Text(if (copied != null) "kopierter Block" else "keine Kopie vorhanden") },
                                enabled = copied != null,
                                onClick = {
                                    plusMenu = false
                                    if (copied != null) pasteBlock(copied)
                                }
                            )
                        }
                    }
                }
                if (editingBpm) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        BasicTextField(
                            value = bpmText,
                            onValueChange = { v ->
                                if (v.text.length <= 3 && v.text.all { it.isDigit() }) bpmText = v
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color(0xFFE8607A),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = LocalAppFont.current
                            ),
                            cursorBrush = SolidColor(Color(0xFFE8607A)),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { commitBpmField() }),
                            modifier = Modifier.width(36.dp).focusRequester(bpmFocus)
                        )
                        Text(
                            text = " bpm",
                            maxLines = 1,
                            softWrap = false,
                            color = Color(0xFFE8607A),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).swipeVertical(onDown = { bpmWheel = true })) {
                        PillButton(
                            text = "${editor.project.bpm} bpm",
                            onClick = { editingBpm = true },
                            onLongClick = { editingBpm = true },
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        )
                        if (bpmWheel) {
                            Box(Modifier.align(Alignment.TopCenter).width(60.dp)) { BpmWheel(
                                current = editor.project.bpm,
                                onConfirm = {
                                    bpmWheel = false
                                    startBpmChange(it)
                                },
                                onDismiss = { bpmWheel = false }
                            ) }
                        }
                    }
                }

                // Export-Format
                Box(modifier = Modifier.weight(1f).scrubBlur(scrubbing).swipeVertical(onDown = { formatMenu = true })) {
                    PillButton(
                        text = exportFormat.label,
                        onClick = { formatMenu = true },
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    )
                    DropdownMenu(
                        expanded = formatMenu,
                        onDismissRequest = { formatMenu = false },
                        modifier = Modifier.swipeVertical(onUp = { formatMenu = false })
                    ) {
                        ExportFormat.values().filter { it != exportFormat }.forEach { f ->
                            DropdownMenuItem(
                                text = { Text(f.label) },
                                onClick = {
                                    formatMenu = false
                                    onExportFormatChange(f)
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).scrubBlur(scrubbing)) {
                    PillButton(
                        text = "Exp.",
                        onClick = { runExport(editor.project) },
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    )
                }
            }
}
}

            // ---- Zeitleiste (mit der Musikrolle als Fläche darüber) ----
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Timeline(
                    editor = editor,
                    state = timeline,
                    peaks = peaks,
                    modifier = Modifier.fillMaxSize()
                )
                val prep = prepPercent
                if (prep != null) {
                    ProgressBar(
                        percent = prep,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .width(280.dp)
                            .height(34.dp)
                    )
                }
                if (rollOpen && patternBlock != null) {
                    PatternRoll(
                        type = patternBlock.first.type,
                        clip = patternBlock.second,
                        muted = patternBlock.first.muted || patternBlock.second.muted,
                        instrument = patternBlock.second.instrument,
                        overviewDivision = division,
                        onInstrument = { inst ->
                            editor.setClipInstrument(patternBlock.first.id, patternBlock.second.id, inst)
                            SoundPreview.play(Sounds.lane(patternBlock.first.type, 5, inst))
                        },
                        onToggle = { lane, cell ->
                            val on = editor.togglePatternCell(
                                patternBlock.first.id,
                                patternBlock.second.id,
                                lane,
                                cell
                            )
                            if (on) SoundPreview.play(Sounds.lane(patternBlock.first.type, lane, patternBlock.second.instrument))
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            // ---- Unterer Bereich ----
            Column(modifier = Modifier.fillMaxWidth().background(colors.timelineBg)) {
                if (selectedRows.isNotEmpty()) {
                    val line = Modifier.fillMaxWidth().height(1.dp).background(Color.Gray.copy(alpha = 0.6f))

                    if (effectsOpen) {
                        // ---- Effekte-Fenster ----
                        val fx = selectedRows[0].value
                        EffectsPanel(
                            track = fx,
                            extentLength = fx.extentEnd - fx.extentStart,
                            editor = editor,
                            tab = effectTab,
                            onTab = {
                                effectTab = it
                                fxVerlauf = null
                            },
                            verlauf = fxVerlauf,
                            onVerlauf = { fxVerlauf = it }
                        )
                        Box(line)
                    } else {
                        // Ein-/Ausblenden-Zeile (über den Block-Werkzeugen)
                        if (selectedBlock != null && fadeOpen && !timeline.stretchMode) {
                            val c = selectedBlock.second
                            val blockLen = c.endBar - c.startBar
                            val inF = (c.fadeIn / blockLen).toFloat().coerceIn(0f, 1f)
                            val outF = (c.fadeOut / blockLen).toFloat().coerceIn(0f, 1f - inF)
                            Box(Modifier.fillMaxWidth().background(colors.rowBg)) {
                                FadeSlider(
                                    inFrac = inF,
                                    outFrac = outF,
                                    onChange = { i, o ->
                                        editor.setClipFade(selectedBlock.first.id, c.id, i * blockLen, o * blockLen)
                                    },
                                    onFinished = { editor.endPatternEdit() }
                                )
                            }
                            Box(line)
                        }

                        // Block-Werkzeuge (nur bei einem ausgewählten Block)
                        if (selectedBlock != null) {
                            BlockToolsBar(
                                stretchMode = timeline.stretchMode,
                                clipMuted = selectedBlock.second.muted,
                                fadeActive = fadeOpen,
                                onMute = { editor.toggleClipMute() },
                                onSplit = {
                                    val error = editor.splitSelectedClip()
                                    if (error != null) Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                                },
                                onCopy = { copyBlock(false) },
                                onDuplicate = { editor.duplicateSelectedClip() },
                                onCut = { copyBlock(true) },
                                onStretch = { timeline.stretchMode = true },
                                onStretchCancel = { cancelStretch() },
                                onStretchConfirm = { confirmStretch() },
                                onFade = { fadeOpen = !fadeOpen }
                            )
                            Box(line)
                        }

                        // Lautstärke-Regler
                        if (volumeOpen) {
                            Box(Modifier.fillMaxWidth().background(colors.rowBg)) {
                                VolumeSlider(
                                    percent = selectedRows[0].value.volume,
                                    onChange = { editor.setVolume(it) }
                                )
                            }
                            Box(line)
                        }

                        // Name/BPM-Zeile oder (bei mehreren Zeilen) schmale Lautstärke-Leiste
                        if (selectedRows.size == 1) {
                            val row = selectedRows[0].value
                            RowInfoBar(
                                trackId = row.id,
                                name = row.displayName(selectedRows[0].index),
                                bpmText = formatBpm(row.tempo(editor.project.bpm)),
                                bpmEditable = row.type == TrackType.AUDIO,
                                volumeActive = volumeOpen,
                                onVolume = { volumeOpen = !volumeOpen },
                                onRename = { editor.renameTrack(row.id, it) },
                                onBpmCommit = { commitRowBpm(row.id, it) },
                                onBpmLocked = {
                                    Toast.makeText(
                                        context,
                                        "Effekt und Synth folgen immer dem Projekt-Tempo",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onDuplicate = { editor.duplicateTrack(row.id) }
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.rowBg)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_speaker),
                                    contentDescription = "Lautstärke",
                                    tint = if (volumeOpen) Color(0xFFE8607A) else colors.onBackground,
                                    modifier = Modifier.size(28.dp).clickable { volumeOpen = !volumeOpen }
                                )
                                Text(
                                    text = "  ${selectedRows.size} Zeilen ausgewählt",
                                    color = colors.onBackground,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Unten: Aktionen (bei Auswahl) und darunter Zurück, Play/Pause, Vor
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                if (editor.selectedTrackIds.size == 1) editor.clearSelection()
                            }
                        }
                        .padding(vertical = GAP),
                    verticalArrangement = Arrangement.spacedBy(GAP)
                ) {
                    if (selectedRows.isNotEmpty() || patternBlock != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().scrubBlur(scrubbing).padding(horizontal = GAP),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedRows.isNotEmpty()) {
                                if (atomic) AtomicTrash(
                                    Modifier.clickable { editor.deleteSelection() },
                                    colors.onBackground
                                ) else Image(
                                    painter = painterResource(R.drawable.ic_trash),
                                    contentDescription = "Löschen",
                                    modifier = Modifier.clickable { editor.deleteSelection() }.size(40.dp)
                                )
                            }
                            // "Reset" (Effekte-Fenster offen) bzw. "Bearbeiten" (Effekt- und Synth-Blöcke)
                            if (effectsOpen && selectedRows.isNotEmpty()) {
                                BottomPill("Reset", false) {
                                    editor.resetEffect(FX_KEYS[effectTab.coerceIn(0, FX_KEYS.size - 1)])
                                    fxVerlauf = null
                                }
                            } else if (patternBlock != null) {
                                BottomPill("Bearbeiten", rollOpen) { rollOpen = !rollOpen }
                            }
                            if (selectedRows.isNotEmpty()) {
                                BottomPill("Effekte", effectsOpen) { effectsOpen = !effectsOpen }
                                Icon(
                                    painter = painterResource(R.drawable.ic_speaker_muted),
                                    contentDescription = "Stummschalten",
                                    tint = if (selectedRows.all { it.value.muted }) Color(0xFFE8607A) else colors.onBackground,
                                    modifier = Modifier.clickable { editor.toggleMute() }.size(40.dp)
                                )
                            }
                        }
                    }

                    // Die Pfeile sitzen genau mittig zwischen Bildschirmrand und Play-Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_history_arrow),
                                contentDescription = "Rückgängig",
                                modifier = Modifier
                                    .scrubArrow(canStep = { editor.canUndo }, step = { editor.undo() }, onScrubbing = { scrubbing = it })
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .alpha(if (editor.canUndo) 1f else 0.25f)
                                    .size(width = 40.dp, height = 37.5.dp)
                                    .scale(scaleX = -1f, scaleY = 1f)
                            )
                        }
                        val playHaptics = LocalHapticsOn.current
                        Box(
                            modifier = Modifier
                                .scrubBlur(scrubbing)
                                .size(72.dp)
                                .then(if (atomic) Modifier else Modifier.clip(CircleShape).background(Color.Black))
                                .clickable {
                                    if (playHaptics) playTick(context)
                                    if (playing) {
                                        playing = false
                                    } else {
                                        val end = editor.endBar()
                                        if (end <= 0.0) {
                                            Toast.makeText(context, "Noch kein Audio vorhanden", Toast.LENGTH_SHORT).show()
                                        } else {
                                            if (editor.cursorBar >= end) editor.cursorBar = 0.0
                                            playing = true
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (atomic) Image(
                                painter = painterResource(if (playing) R.drawable.pause_button else R.drawable.play_button),
                                contentDescription = if (playing) "Pause" else "Abspielen",
                                modifier = Modifier.size(72.dp)
                            ) else Box(
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (playing) "⏸" else "▶",
                                    fontSize = 28.sp,
                                    color = if (playing) Color(0xFFFF9800) else Color(0xFFB02060)
                                )
                            }
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.ic_history_arrow),
                                contentDescription = "Wiederholen",
                                modifier = Modifier
                                    .scrubArrow(canStep = { editor.canRedo }, step = { editor.redo() }, onScrubbing = { scrubbing = it })
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .alpha(if (editor.canRedo) 1f else 0.25f)
                                    .size(width = 40.dp, height = 37.5.dp)
                            )
                        }
                    }
                }
            }
        }

        // ---- Lade-Fenster über dem ganzen Bildschirm; Projektname und Zurück-Pfeil bleiben obenauf ----
        val percent = busyPercent
        if (percent != null) {
            LoadingLayer(percent = percent)
            Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                TitleRow(topLayer = true)
            }
        }

        // ---- Vorschaubild-Fenster direkt unter dem Bild-Symbol ----
        if (coverOpen) {
            CoverOverlay(
                image = coverImage,
                topOffset = GAP + 40.dp,
                onPick = { coverPicker.launch("image/*") },
                onDelete = {
                    com.example.audiomix.data.Cover.delete(context, editor.project.id)
                    coverVersion++
                },
                onClose = { coverOpen = false }
            )
        }
    }

    // ---- Rückfrage: abweichende Zeilen beim Ändern der Projekt-BPM ----
    val question = bpmQuestion
    if (question != null) {
        val projectBpm = editor.project.bpm
        val differing = editor.tracks.withIndex().filter {
            it.value.type == TrackType.AUDIO && abs(it.value.tempo(projectBpm) - projectBpm) > 0.0005
        }
        val questionText = if (differing.size == 1) {
            "Soll die BPM von „${differing[0].value.displayName(differing[0].index)}“ auch geändert werden?"
        } else {
            "Soll die BPM von mehreren Musikzeilen auch geändert werden?"
        }
        AlertDialog(
            onDismissRequest = { bpmQuestion = null },
            title = { Text("BPM auf $question ändern") },
            text = { Text(questionText) },
            confirmButton = {
                TextButton(onClick = {
                    bpmQuestion = null
                    runBpmChange(question, true)
                }) { Text("Ja") }
            },
            dismissButton = {
                TextButton(onClick = {
                    bpmQuestion = null
                    runBpmChange(question, false)
                }) { Text("Nein") }
            }
        )
    }

    // ---- Tempo-Frage nach dem Import ----
    val pending = pendingImport
    if (pending != null) {
        AlertDialog(
            onDismissRequest = {
                pendingImport = null
                scope.launch(Dispatchers.IO) {
                    StretchFiles.deleteAll(context, project.id, pending.fileName)
                }
            },
            title = { Text("An das Tempo anpassen?") },
            text = {
                Column {
                    Text(
                        "Soll die Datei an das vorhandene Tempo (${formatBpm(importTarget)} bpm) " +
                            "angepasst werden? „Nein“ lässt sie im Originaltempo. " +
                            "Außerhalb tippen bricht den Import ab."
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = importTempoText,
                        onValueChange = { importTempoText = it },
                        label = { Text("Tempo der Datei (bpm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmImport(pending, true) }) { Text("Ja, anpassen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport(pending, false) }) { Text("Nein") }
            }
        )
    }
}

/** Lade-Fenster mit holografischem Glanz, der schräg (45°) mehrmals von links nach rechts über die Fläche fährt. */
@Composable
private fun LoadingLayer(percent: Int) {
    val colors = LocalAppColors.current
    val transition = rememberInfiniteTransition(label = "shine")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shinePhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background.copy(alpha = 0.82f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val d = w * 0.45f * 0.7071f
            val a = -d + ((w + h) / 2f + 2f * d) * phase
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF8AD8).copy(alpha = 0f),
                    Color(0xFFFF8AD8).copy(alpha = 0.40f),
                    Color(0xFF80F0FF).copy(alpha = 0.40f),
                    Color(0xFFB7FF9A).copy(alpha = 0.32f),
                    Color(0xFFFFF08A).copy(alpha = 0.36f),
                    Color(0xFFC79CFF).copy(alpha = 0.40f),
                    Color(0xFFC79CFF).copy(alpha = 0f)
                ),
                start = Offset(a, a),
                end = Offset(a + d, a + d)
            )
            drawRect(brush)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ProgressBar(
                percent = percent,
                modifier = Modifier.width(300.dp).height(46.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Beim Schließen vor dem Ende der Bearbeitung bricht die BPM-Änderung ab.",
                color = colors.onBackground,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp)
            )
        }
    }
}

/** Einheitlicher Abstand zwischen Titel, Buttons und Bildschirmrand. */
private val GAP = 12.dp

/** Kleiner Textbutton im unteren Bereich. */
@Composable
private fun BottomPill(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFFE8607A) else colors.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black
        )
    }
}

/** Ladebalken mit dem Prozentwert in der Mitte. */
@Composable
private fun ProgressBar(percent: Int, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val p = percent.coerceIn(0, 100)
    val fill by animateFloatAsState(
        targetValue = (p / 100f).coerceIn(0.02f, 1f),
        animationSpec = tween(durationMillis = 60, easing = LinearEasing),
        label = "fill"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(colors.onBackground.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(fill)
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFFFFB3C7), Color(0xFFE8607A), Color(0xFF8E2C75)))
                )
        )
        // Die nächste Zahl wird weich eingeblendet, während die alte ausblendet
        Crossfade(targetState = p, animationSpec = tween(durationMillis = 60), label = "pct") { shown ->
            Text(
                text = "$shown %",
                color = colors.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}


/** Nach unten ziehen = Fenster öffnen, nach oben schieben = schließen (Tippen bleibt unberührt). */
private fun Modifier.swipeVertical(onDown: (() -> Unit)? = null, onUp: (() -> Unit)? = null): Modifier = composed {
    val down = rememberUpdatedState(onDown)
    val up = rememberUpdatedState(onUp)
    pointerInput(Unit) {
        val threshold = 20.dp.toPx()
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onVerticalDrag = { _, delta -> total += delta },
            onDragEnd = {
                if (total > threshold) down.value?.invoke() else if (total < -threshold) up.value?.invoke()
            }
        )
    }
}


/** Beim Gedrückthalten von Rückgängig/Wiederholen: oberer Bereich unscharf und blasser (ab Android 12 mit Blur). */
@Composable
private fun Modifier.scrubBlur(active: Boolean): Modifier {
    val radius by animateDpAsState(if (active) 10.dp else 0.dp, tween(150), label = "scrubBlur")
    val alpha by animateFloatAsState(if (active) 0.55f else 1f, tween(150), label = "scrubAlpha")
    return (if (radius > 0.dp) this.blur(radius) else this).alpha(alpha)
}

/**
 * Pfeil für Rückgängig/Wiederholen: Tippen = ein Schritt, Gedrückthalten = Zurück-/Vorspulen
 * (immer schneller, bis nichts mehr da ist oder losgelassen wird).
 */
@Composable
private fun Modifier.scrubArrow(canStep: () -> Boolean, step: () -> Unit, onScrubbing: (Boolean) -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val can = rememberUpdatedState(canStep)
    val doStep = rememberUpdatedState(step)
    val scrub = rememberUpdatedState(onScrubbing)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val slop = viewConfiguration.touchSlop
            val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.changedToUp()) {
                        change?.consume()
                        return@withTimeoutOrNull true
                    }
                    if ((change.position - down.position).getDistance() > slop) return@withTimeoutOrNull false
                }
                @Suppress("UNREACHABLE_CODE")
                false
            }
            when (early) {
                true -> if (can.value()) doStep.value()
                false -> Unit
                null -> {
                    if (!can.value()) return@awaitEachGesture
                    val job = scope.launch {
                        scrub.value(true)
                        var wait = 320L
                        while (can.value()) {
                            doStep.value()
                            delay(wait)
                            wait = (wait * 0.82).toLong().coerceAtLeast(35L)
                        }
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.changedToUp()) {
                            change?.consume()
                            break
                        }
                    }
                    job.cancel()
                    scrub.value(false)
                }
            }
        }
    }
}
