package com.example.audiomix.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.data.Backup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    design: String,
    onDesignChange: (String) -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onBackupRestored: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val russo = remember { DesignFonts.family(context, "russoone") }
    val atomic = design == "atomic"
    val mono = remember { DesignFonts.family(context, "spacemono") }
    val smallFont: FontFamily = if (atomic) mono else FontFamily.Default
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFE8607A), Color(0xFF8E2C75)))

    val headingStyle = TextStyle(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFE8607A), Color(0xFF8E2C75))
        ),
        fontSize = 32.sp,
        fontWeight = FontWeight.Black
    )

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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding()
    ) {
        val third = maxHeight / 3

        // ---- Titelzeile mit Zurück-Pfeil (wie auf der Projektseite) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (atomic) {
                    BoxWithConstraints(contentAlignment = Alignment.Center) {
                        val pitch = minOf(5.dp, maxWidth / dotColumns("Einstellungen"))
                        DotText("Einstellungen", SolidColor(colors.onBackground), pitch)
                    }
                } else Text(
                    text = "Einstellungen",
                    color = colors.onBackground,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Text(
                text = "↑",
                color = colors.onBackground,
                fontSize = 40.sp,
                modifier = Modifier
                    .clickable(onClick = onClose)
                    .padding(8.dp)
            )
        }

        // ---- Dark mode: Mitte bei einem Drittel der Höhe ----
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = third)
                .graphicsLayer { translationY = -size.height / 2f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (atomic) DotText("Dark mode?", gradient, 5.dp) else Text(text = "Dark mode?", style = headingStyle)
            Spacer(Modifier.height(16.dp))
            Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
        }

        // ---- Backup: Mitte bei zwei Dritteln der Höhe ----
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = third * 2)
                .graphicsLayer { translationY = -size.height / 2f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (atomic) DotText("Backup", gradient, 5.dp) else Text(text = "Backup", style = headingStyle)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Importieren",
                    color = colors.onBackground,
                    fontSize = 24.sp,
                    fontFamily = smallFont,
                    modifier = Modifier
                        .clickable {
                            picker.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream"
                                )
                            )
                        }
                        .padding(vertical = 8.dp)
                )
                Text(
                    text = " / ",
                    color = colors.onBackground,
                    fontSize = 24.sp,
                    fontFamily = smallFont
                )
                Text(
                    text = "Exportieren",
                    color = colors.onBackground,
                    fontSize = 24.sp,
                    fontFamily = smallFont,
                    modifier = Modifier
                        .clickable {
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
                        .padding(vertical = 8.dp)
                )
            }
        }

        // ---- Designs ----
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = maxHeight * 0.08f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DesignWord("atomic", 28.sp, if (atomic) mono else russo, colors.onBackground) { onDesignChange("atomic") }
            DesignWord("water", 34.sp, if (atomic) mono else russo, colors.onBackground) { onDesignChange("water") }
            DesignWord("Beta", 38.sp, if (atomic) mono else russo, colors.onBackground) { onDesignChange("beta") }
        }
    }
}

@Composable
private fun DesignWord(text: String, size: TextUnit, font: FontFamily, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = size,
        fontFamily = font,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 12.dp)
    )
}
