package com.example.audiomix.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.audiomix.R

/** Werkzeugzeile für den ausgewählten Block. */
@Composable
fun BlockToolsBar(
    stretchMode: Boolean,
    clipMuted: Boolean,
    fadeActive: Boolean,
    onMute: () -> Unit,
    onSplit: () -> Unit,
    onCopy: () -> Unit,
    onDuplicate: () -> Unit,
    onCut: () -> Unit,
    onStretch: () -> Unit,
    onStretchCancel: () -> Unit,
    onStretchConfirm: () -> Unit,
    onFade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.rowBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (stretchMode) Arrangement.spacedBy(18.dp) else Arrangement.SpaceBetween
    ) {
        if (stretchMode) {
            GradientSymbol(check = false, onClick = onStretchCancel)
            GradientSymbol(check = true, onClick = onStretchConfirm)
        } else {
            ToolIcon(R.drawable.ic_v_split, "Teilen", colors.onBackground, onSplit)
            ToolIcon(R.drawable.ic_v_cut, "Ausschneiden", colors.onBackground, onCut)
            ToolIcon(R.drawable.ic_v_stretch, "Dehnen", colors.onBackground, onStretch)
            ToolIcon(
                R.drawable.ic_v_fade, "Ein-/Ausblenden", colors.onBackground, onFade,
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (fadeActive) colors.onBackground.copy(alpha = 0.10f) else Color.Transparent
                    )
            )
            Icon(
                painter = painterResource(if (clipMuted) R.drawable.ic_speaker_muted else R.drawable.ic_speaker),
                contentDescription = "Block stummschalten",
                tint = if (clipMuted) Color(0xFFE8607A) else colors.onBackground,
                modifier = Modifier.size(28.dp).clickable(onClick = onMute)
            )
            ToolIcon(R.drawable.ic_v_copy, "Kopieren", colors.onBackground, onCopy)
            ToolIcon(R.drawable.ic_v_duplicate, "Duplizieren", colors.onBackground, onDuplicate)
        }
    }
}

@Composable
private fun ToolIcon(
    res: Int,
    desc: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(res),
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(width = 40.dp, height = 28.dp).clickable(onClick = onClick)
    )
}

/** X oder Haken mit rosa Farbverlauf und schwarzem Rahmen. */
@Composable
private fun GradientSymbol(check: Boolean, onClick: () -> Unit) {
    Canvas(modifier = Modifier.size(40.dp).clickable(onClick = onClick)) {
        val brush = Brush.linearGradient(
            listOf(Color(0xFFFFB3C7), Color(0xFFE8607A), Color(0xFF8E2C75)),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (check) {
                moveTo(w * 0.15f, h * 0.55f)
                lineTo(w * 0.40f, h * 0.80f)
                lineTo(w * 0.85f, h * 0.22f)
            } else {
                moveTo(w * 0.20f, h * 0.20f)
                lineTo(w * 0.80f, h * 0.80f)
                moveTo(w * 0.80f, h * 0.20f)
                lineTo(w * 0.20f, h * 0.80f)
            }
        }
        drawPath(
            path,
            Color.Black,
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path,
            brush,
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
