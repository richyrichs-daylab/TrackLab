package com.example.audiomix.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.audiomix.data.AutoBackup

@Composable
fun AutoBackupDialog(onClose: () -> Unit) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val prefs = remember { AutoBackup.prefs(context) }
    var unit by rememberSaveable { mutableStateOf(prefs.getInt("unit", 0)) }
    var every by rememberSaveable { mutableStateOf(prefs.getInt("every", 1).toString()) }
    var all by rememberSaveable { mutableStateOf(prefs.getInt("keep", 1) == 0) }
    var keep by rememberSaveable { mutableStateOf(prefs.getInt("keep", 1).coerceAtLeast(1).toString()) }
    val fg = colors.onBackground
    val grey = fg.copy(alpha = 0.35f)

    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            AutoBackup.enable(
                context.applicationContext, uri, unit,
                every.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                if (all) 0 else keep.toIntOrNull()?.coerceAtLeast(1) ?: 1
            )
            Toast.makeText(context, "Automatisches Backup aktiviert", Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    @Composable
    fun Title(text: String) = Text(
        text, color = fg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
    )

    @Composable
    fun NumberBox(value: String, color: Color, onFocus: () -> Unit, onValue: (String) -> Unit) {
        var focused by remember { mutableStateOf(false) }
        BasicTextField(
            value = value,
            onValueChange = { t -> onValue(t.filter { it.isDigit() }.take(3)) },
            singleLine = true,
            textStyle = TextStyle(color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(fg),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.size(63.dp).border(1.5.dp, color).onFocusChanged {
                if (it.isFocused && !focused) {
                    onFocus()
                    onValue("")
                } else if (!it.isFocused && focused && (value.toIntOrNull() ?: 0) < 1) onValue("1")
                focused = it.isFocused
            },
            decorationBox = { inner -> Box(contentAlignment = Alignment.Center) { inner() } }
        )
    }

    @Composable
    fun RowScope.Action(text: String, onClick: () -> Unit) = Box(
        Modifier.weight(1f).height(40.dp).border(1.dp, fg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            Modifier.fillMaxWidth(0.8f).background(colors.background, shape).border(1.dp, fg, shape)
                .verticalScroll(rememberScrollState()).padding(14.dp)
        ) {
            Title("Backup automatisieren")
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberBox(every, if (every == "1") grey else fg, {}) { every = it }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Täglich", "Wöchentlich", "Monatlich", "Jährlich").forEachIndexed { i, label ->
                        Box(
                            Modifier.fillMaxWidth().height(34.dp).border(if (unit == i) 3.dp else 1.dp, fg)
                                .clickable { unit = i; focus.clearFocus() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = fg, fontSize = 14.sp, fontWeight = if (unit == i) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Title("Wie viele Backups behalten?")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Box(
                    Modifier.size(63.dp).border(1.5.dp, if (all) fg else grey)
                        .clickable { all = true; focus.clearFocus() },
                    contentAlignment = Alignment.Center
                ) { Text("alle", color = if (all) fg else grey, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                NumberBox(keep, if (all) grey else fg, { all = false }) { keep = it }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Action("Abbruch", onClose)
                Action("Deaktivieren") {
                    AutoBackup.disable(context.applicationContext)
                    Toast.makeText(context, "Automatisches Backup deaktiviert", Toast.LENGTH_SHORT).show()
                    onClose()
                }
                Action("Ordnerwahl") { folder.launch(null) }
            }
        }
    }
}
