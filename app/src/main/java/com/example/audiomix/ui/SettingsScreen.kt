package com.example.audiomix.ui

import androidx.compose.ui.draw.blur
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.R
import com.example.audiomix.data.AppIcons
import com.example.audiomix.data.Backup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Accent = Color(0xFFE8607A)
private val SmallSp = 22.sp
private val SideMargin = 32.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    design: String,
    onDesignChange: (String) -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    hapticsOn: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    fastTapOn: Boolean,
    onFastTapChange: (Boolean) -> Unit,
    animationsOn: Boolean,
    onAnimationsChange: (Boolean) -> Unit,
    onBackupRestored: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val atomic = design == "atomic"
    val mono = remember { DesignFonts.family(context, "spacemono") }
    val smallFont: FontFamily = if (atomic) mono else FontFamily.Default
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFE8607A), Color(0xFF8E2C75)))
    val headingStyle = TextStyle(brush = gradient, fontSize = 38.sp, fontWeight = FontWeight.Black)

    var blurred by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                Toast.makeText(context, "Backup wird eingelesen …", Toast.LENGTH_SHORT).show()
                val count = withContext(Dispatchers.IO) { Backup.restore(context, uri) }
                val message = when {
                    count < 0 -> "Das Backup konnte nicht gelesen werden"
                    count == 0 -> "Keine neuen Projekte gefunden"
                    count == 1 -> "1 Projekt wiederhergestellt"
                    else -> "$count Projekte wiederhergestellt"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onBackupRestored()
            }
        }
    }

    // Große Überschrift: Punktschrift (atomic) oder Verlaufsschrift
    @Composable
    fun Heading(text: String) {
        if (atomic) DotText(text, gradient, 4.5.dp) else Text(text = text, style = headingStyle)
    }

    // Kleine Zeile mit Text links und Schalter rechts (alle Schalter bündig am rechten Rand)
    @Composable
    fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (Lefty.on) Arrangement.Start else Arrangement.SpaceBetween
        ) {
            val label = @Composable {
            Text(
                text = label,
                color = colors.onBackground,
                fontSize = SmallSp,
                fontFamily = smallFont
            )
            }
            val toggle = @Composable {
            if (atomic) AtomicRadToggle(checked, onChange) else Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = Color(0xFFB02040),
                    checkedThumbColor = Color(0xFFE6E6E6),
                    checkedBorderColor = Color(0xFFE0703C)
                )
            )
            }
            if (Lefty.on) {
                toggle()
                Spacer(Modifier.width(12.dp))
                label()
            } else {
                label()
                toggle()
            }
        }
    }

    // Kleine, antippbare Zeile
    @Composable
    fun Item(text: String, onClick: () -> Unit) {
        Text(
            text = text,
            color = colors.onBackground,
            fontSize = SmallSp,
            fontFamily = smallFont,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .wrapMiddle()
        )
    }

    @Composable
    fun DesignWord(name: String, key: String) {
        Text(
            text = name,
            color = if (design == key) Accent else colors.onBackground,
            fontSize = SmallSp,
            fontFamily = smallFont,
            fontWeight = if (design == key) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier
                .clickable { onDesignChange(key) }
                .padding(vertical = 14.dp)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .blur(if (blurred) 8.dp else 0.dp)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = SideMargin, end = SideMargin, top = 64.dp, bottom = 32.dp)
        ) {
            // ---- Design ----
            Heading("Design")
            Spacer(Modifier.height(8.dp))
            SwitchRow("Linkshänder?", Lefty.on, Lefty::set)
            SwitchRow("Dark mode?", darkMode, onDarkModeChange)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DesignWord("beta", "beta")
                Text("|", color = colors.onBackground, fontSize = SmallSp, fontFamily = smallFont)
                DesignWord("water", "water")
                Text("|", color = colors.onBackground, fontSize = SmallSp, fontFamily = smallFont)
                DesignWord("atomic", "atomic")
            }

            // ---- App-Icon (Tippen oder Gedrückthalten) ----
            Spacer(Modifier.height(16.dp))
            val iconRes = listOf(R.drawable.app_icon_1, R.drawable.app_icon_2, R.drawable.app_icon_3, R.drawable.app_icon_5, R.drawable.app_icon_6, R.drawable.app_icon_7, R.drawable.app_icon_8)
            var activeIcon by remember { mutableStateOf(AppIcons.current(context)) }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            iconRes.chunked(4).forEachIndexed { rowIndex, rowIcons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowIcons.forEachIndexed { col, res ->
                    val pos = rowIndex * 4 + col
                    val i = if (pos < 3) pos else pos + 1 // Icon 4 entfernt
                    val choose = {
                        if (i != activeIcon) {
                            AppIcons.set(context, i)
                            activeIcon = i
                        }
                    }
                    // Verkleinert laden: große Bilder bremsen sonst das Scrollen
                    val thumb = remember(res) {
                        BitmapFactory.decodeResource(
                            context.resources, res, BitmapFactory.Options().apply { inSampleSize = 2 }
                        ).asImageBitmap()
                    }
                    Image(
                        bitmap = thumb,
                        contentDescription = null,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (i == activeIcon) 2.dp else 0.dp,
                                color = if (i == activeIcon) Accent else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .combinedClickable(onClick = choose, onLongClick = choose)
                    )
                }
                repeat(4 - rowIcons.size) { Spacer(Modifier.weight(1f)) }
            }
            }
            }

            Spacer(Modifier.height(40.dp))

            // ---- Funktionen ----
            Heading("Funktionen")
            Spacer(Modifier.height(8.dp))
            SwitchRow("haptisches\nFeedback", hapticsOn, onHapticsChange)
            SwitchRow("schnelles\nTippen ($RESPONSE_MS ms)", fastTapOn, onFastTapChange)
            SwitchRow("Animationen", animationsOn, onAnimationsChange)

            Spacer(Modifier.height(40.dp))

            // ---- Backup ----
            Heading("Backup")
            Spacer(Modifier.height(8.dp))
            Item("Import") {
                picker.launch(
                    arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "application/octet-stream"
                    )
                )
            }
            Item("Export") {
                Toast.makeText(context, "Backup wird erstellt …", Toast.LENGTH_SHORT).show()
                scope.launch {
                    val name = withContext(Dispatchers.IO) { Backup.export(context) }
                    val message = if (name != null) {
                        "Backup gespeichert in Downloads: $name"
                    } else {
                        "Kein Backup erstellt (gibt es schon Projekte?)"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
            Item("Automatik") {
                Toast.makeText(context, "Automatik ist noch ohne Funktion", Toast.LENGTH_SHORT).show()
            }

            Spacer(Modifier.height(40.dp))

            // ---- Sounds ----
            Heading("Sounds")
            Spacer(Modifier.height(8.dp))
            SoundSection(SmallSp, smallFont) { blurred = it }
        }

        // ---- Zurück-Pfeil oben rechts ----
        Text(
            text = "↑",
            color = colors.onBackground,
            fontSize = 40.sp,
            modifier = Modifier
                .align(if (Lefty.on) Alignment.TopStart else Alignment.TopEnd)
                .padding(top = 12.dp, start = 8.dp, end = 8.dp)
                .clickable(onClick = onClose)
                .padding(8.dp)
        )
    }
}

/** Text vertikal mittig in einer Zeile mit Mindesthöhe. */
private fun Modifier.wrapMiddle(): Modifier = this.then(Modifier.padding(vertical = 14.dp))
