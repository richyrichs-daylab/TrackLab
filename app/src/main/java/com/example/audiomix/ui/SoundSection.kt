package com.example.audiomix.ui

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.audiomix.R
import com.example.audiomix.data.CustomSound
import com.example.audiomix.data.CustomSounds
import com.example.audiomix.data.SoundPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Symbol eines eigenen Sounds: eigenes Bild oder das Beat-Symbol, auf weißem Kreis. */
@Composable
fun SoundIcon(sound: CustomSound?, size: Float, modifier: Modifier = Modifier) {
    val bitmap: ImageBitmap? = remember(sound?.icon) {
        sound?.icon?.takeIf { it.isNotEmpty() }
            ?.let { BitmapFactory.decodeFile(CustomSounds.file(it).path)?.asImageBitmap() }
    }
    Box(modifier.size(size.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        val inner = Modifier.size((size * 0.72f).dp)
        if (bitmap != null) Image(bitmap, null, inner)
        else Image(painterResource(R.drawable.beat_icon), null, inner)
    }
}

@Composable
private fun Window(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalAppColors.current
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.background).padding(20.dp),
            content = content
        )
    }
}

@Composable
private fun Ask(question: String, onNo: () -> Unit, onYes: () -> Unit) {
    val colors = LocalAppColors.current
    Window(onNo) {
        Text(question, color = colors.onBackground, fontSize = 18.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("ja", color = colors.onBackground, fontSize = 20.sp, modifier = Modifier.clickable(onClick = onYes).padding(16.dp))
            Text("nein", color = colors.onBackground, fontSize = 20.sp, modifier = Modifier.clickable(onClick = onNo).padding(16.dp))
        }
    }
}

/** Einstellungs-Abschnitt: eigene Sound-Listen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoundSection(size: TextUnit, font: FontFamily?, onBlur: (Boolean) -> Unit) {
    val colors = LocalAppColors.current
    var naming by remember { mutableStateOf(false) }
    var openId by remember { mutableStateOf<Int?>(null) }
    var deleteId by remember { mutableStateOf<Int?>(null) }
    val visible = naming || openId != null || deleteId != null
    LaunchedEffect(visible) { onBlur(visible) }

    Text(
        "Liste hinzufügen", color = colors.onBackground, fontSize = size, fontFamily = font,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { naming = true }.padding(vertical = 14.dp)
    )
    CustomSounds.lists.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { l ->
                Text(
                    l.name, color = colors.onBackground, fontSize = size, fontFamily = font,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                        .combinedClickable(onClick = { openId = l.id }, onLongClick = { deleteId = l.id })
                        .padding(vertical = 14.dp)
                )
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }

    if (naming) {
        var name by remember { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        Window({ naming = false }) {
            Text("Name der Liste", color = colors.onBackground, fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(color = colors.onBackground, fontSize = 22.sp),
                cursorBrush = SolidColor(colors.onBackground),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (name.isNotBlank()) {
                        CustomSounds.addList(name.trim())
                        naming = false
                    }
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    .background(colors.onBackground.copy(alpha = 0.1f), RoundedCornerShape(12.dp)).padding(12.dp)
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
    }
    deleteId?.let { id ->
        Ask("„${CustomSounds.list(id)?.name}“ löschen?", { deleteId = null }) {
            CustomSounds.deleteList(id)
            deleteId = null
        }
    }
    openId?.let { id -> ListWindow(id) { openId = null } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListWindow(id: Int, onClose: () -> Unit) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = CustomSounds.list(id) ?: return
    var loading by remember { mutableStateOf(false) }
    var iconSlot by rememberSaveableSlot()
    var deleting by remember { mutableStateOf<CustomSound?>(null) }
    val rowPx = with(LocalDensity.current) { 56.dp.toPx() }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            loading = true
            val skipped = withContext(Dispatchers.IO) { uris.count { !CustomSounds.addSound(context, id, it) } }
            loading = false
            if (skipped > 0) {
                Toast.makeText(context, "$skipped übersprungen (über 5 Sek. oder nicht lesbar)", Toast.LENGTH_LONG).show()
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) CustomSounds.setIcon(context, id, iconSlot, uri)
    }

    Window(onClose) {
        Text(
            list.name, color = colors.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            list.sounds.forEach { s ->
                key(s.slot) {
                    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                        val pickIcon = { iconSlot = s.slot; imagePicker.launch("image/*") }
                        SoundIcon(s, 36f, Modifier.combinedClickable(onClick = pickIcon, onLongClick = pickIcon))
                        Text(
                            s.name, color = colors.onBackground, fontSize = 16.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                        )
                        Image(
                            painterResource(R.drawable.ic_trash), "Löschen",
                            Modifier.size(40.dp).clickable {
                                if (CustomSounds.usedInProjects(context, id, s.slot)) deleting = s
                                else CustomSounds.deleteSound(id, s)
                            }.padding(9.dp)
                        )
                        Text(
                            "▶", color = colors.onBackground, fontSize = 20.sp,
                            modifier = Modifier.clickable { SoundPreview.play(CustomSounds.pcm(s)) }.padding(10.dp)
                        )
                        Text(
                            "≡", color = colors.onBackground, fontSize = 26.sp,
                            modifier = Modifier.pointerInput(s.slot) {
                                var sum = 0f
                                detectDragGestures(onDragStart = { sum = 0f }) { change, drag ->
                                    change.consume()
                                    sum += drag.y
                                    if (sum > rowPx) { CustomSounds.move(id, s.slot, 1); sum -= rowPx }
                                    if (sum < -rowPx) { CustomSounds.move(id, s.slot, -1); sum += rowPx }
                                }
                            }.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Text(
                if (loading) "lädt …" else "+", color = colors.onBackground, fontSize = 32.sp,
                modifier = Modifier.fillMaxWidth().clickable(enabled = !loading) {
                    audioPicker.launch(arrayOf("audio/*", "application/ogg"))
                }.padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
    deleting?.let { s ->
        Ask("Wird in Projekten benutzt und ist dort dann stumm. Löschen?", { deleting = null }) {
            CustomSounds.deleteSound(id, s)
            deleting = null
        }
    }
}

@Composable
private fun rememberSaveableSlot() = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
