package com.example.audiomix.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.example.audiomix.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.data.Project

@Composable
fun StartScreen(
    design: String,
    projects: List<Project>,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onCopy: (String) -> Unit,
    onDelete: (String) -> Unit,
    onExport: (String) -> Unit,
    onOpenSettings: () -> Unit,
    spinIn: Boolean = false
) {
    val colors = LocalAppColors.current
    var editingId by remember { mutableStateOf<String?>(null) }
    val gear = remember { GearSpin(startVisible = !spinIn) }
    val gearScope = rememberCoroutineScope()
    val animOn = LocalAnimationsOn.current
    val navMs = if (animOn) NAV_FADE_MS else 0
    LaunchedEffect(spinIn) { if (spinIn) gear.playIn(navMs) }
    val hapticsOn = LocalHapticsOn.current
    val gearCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(gear) {
        var last = 0
        androidx.compose.runtime.snapshotFlow { (kotlin.math.abs(gear.rot.value) / 30f).toInt() }.collect { step ->
            if (hapticsOn && step != last && step != 0 && gear.busy) {
                gearTick(gearCtx, gear.rot.value < 0f)
            }
            last = step
        }
    }
    val openSettings: () -> Unit = {
        if (!gear.busy) {
            gearScope.launch { gear.playOut(navMs) }
            onOpenSettings()
        }
    }

    if (design != "beta") {
        DesignedStart(
            design = design,
            projects = projects,
            editingId = editingId,
            onEditingChange = { editingId = it },
            onCopyClick = {
                editingId = null
                onCopy(it.id)
            },
            onDeleteClick = {
                editingId = null
                onDelete(it.id)
            },
            onNewProject = onNewProject,
            onOpenProject = onOpenProject,
            onRename = onRename,
            onExport = onExport,
            onOpenSettings = openSettings,
            gear = gear
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFDC4358), Color(0xFF77EBDC))))
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 12.dp)
            ) {
                val half = maxHeight / 2

                // Oben: Titel und Plus
                Column(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "TRACKLAB",
                        color = Color(0xFF00FFFF),
                        fontSize = BETA_TITLE_SP.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(24.dp))
                    PlaceholderButton(label = "+", size = 110.dp, onClick = onNewProject)
                }

                // Unten: Projektliste, die nach oben nur bis zur Bildschirmhälfte reicht, und das Zahnrad
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(half),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(projects, key = { it.id }) { project ->
                            ProjectCard(
                                project = project,
                                editing = editingId == project.id,
                                colors = colors,
                                onOpen = { onOpenProject(project.id) },
                                onStartEdit = { editingId = project.id },
                                onCommit = { newName ->
                                    editingId = null
                                    onRename(project.id, newName)
                                },
                                onCopyClick = {
                                    editingId = null
                                    onCopy(project.id)
                                },
                                onDeleteClick = {
                                    editingId = null
                                    onDelete(project.id)
                                },
                                onExportClick = { onExport(project.id) }
                            )
                        }
                        item { FlyingParrot(120.dp) }
                    }
                    Text(
                        text = "⚙️",
                        fontSize = BETA_GEAR_SP.sp,
                        modifier = Modifier.gearSpin(gear).padding(16.dp).circleTap(openSettings) { minOf(it.width, it.height) / 2f }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectCard(
    project: Project,
    editing: Boolean,
    colors: AppColors,
    onOpen: () -> Unit,
    onStartEdit: () -> Unit,
    onCommit: (String) -> Unit,
    onCopyClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onExportClick: () -> Unit
) {
    var text by remember(editing) {
        mutableStateOf(TextFieldValue(project.name, TextRange(project.name.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(editing) { if (editing) focus.requestFocus() }

    val tap = rememberTripleTap(project.id, onOpen)

    Mirrored {
Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .background(colors.card)
            .combinedClickable(
                onClick = { if (!editing) tap() },
                onLongClick = { if (!editing) onStartEdit() }
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editing) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(color = colors.cardText, fontSize = 20.sp),
                cursorBrush = SolidColor(colors.cardText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCommit(text.text) }),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            Image(
                painter = painterResource(R.drawable.ic_copy2),
                contentDescription = "Kopieren",
                colorFilter = ColorFilter.tint(colors.cardText),
                modifier = Modifier.clickable(onClick = onCopyClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            Image(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = "Löschen",
                modifier = Modifier.clickable(onClick = onDeleteClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            Image(
                painter = painterResource(R.drawable.ic_save),
                contentDescription = "Speichern",
                colorFilter = ColorFilter.tint(colors.cardText),
                modifier = Modifier.clickable(onClick = onExportClick).padding(6.dp).size(28.dp)
            )
        } else {
            Text(
                text = project.name,
                color = colors.cardText,
                fontSize = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "${project.bpm} bpm", color = colors.cardText, fontSize = 13.sp)
                Text(
                    text = formatDuration(project.durationMs),
                    color = colors.cardText,
                    fontSize = 16.sp
                )
            }
        }
    }
}
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
