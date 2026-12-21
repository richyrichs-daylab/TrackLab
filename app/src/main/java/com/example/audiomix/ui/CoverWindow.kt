package com.example.audiomix.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.R

/** Bild-Symbol oben rechts: öffnet das Vorschaubild-Fenster. */
@Composable
fun CoverIcon(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Image(painter = painterResource(R.drawable.ic_img_blob), contentDescription = null, modifier = Modifier.size(36.dp))
        Image(
            painter = painterResource(R.drawable.ic_img_frame),
            contentDescription = "Vorschaubild",
            colorFilter = ColorFilter.tint(colors.onBackground),
            modifier = Modifier.size(36.dp)
        )
    }
}

/**
 * Vorschaubild-Fenster direkt unter dem Symbol: Bildfläche (Plus zum Auswählen), "Löschen", "Wechseln"
 * und ein Zurück-Knopf. Tippen neben das Fenster schließt es.
 */
@Composable
fun CoverOverlay(
    image: ImageBitmap?,
    topOffset: androidx.compose.ui.unit.Dp,
    onPick: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAppColors.current
    val close by rememberUpdatedState(onClose)
    val none = remember { MutableInteractionSource() }
    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = none, indication = null, onClick = onClose)
    )
    Box(
        modifier = Modifier.fillMaxSize().systemBarsPadding().padding(top = topOffset, start = 8.dp, end = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.background)
                .border(2.dp, colors.onBackground, RoundedCornerShape(14.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                // Nach oben wischen schließt das Fenster
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onVerticalDrag = { _, delta -> total += delta },
                        onDragEnd = { if (total < -20.dp.toPx()) close() }
                    )
                }
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Vorschaubild",
                color = colors.onBackground,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(2.dp, colors.onBackground, RoundedCornerShape(8.dp))
                    .clickable(onClick = onPick),
                contentAlignment = Alignment.Center
            ) {
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = "Vorschaubild",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val line = colors.onBackground
                    Canvas(modifier = Modifier.size(96.dp)) {
                        val w = size.width
                        drawCircle(
                            color = line,
                            radius = w * 0.46f,
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawLine(line, Offset(w * 0.28f, w * 0.5f), Offset(w * 0.72f, w * 0.5f), 4.dp.toPx(), StrokeCap.Round)
                        drawLine(line, Offset(w * 0.5f, w * 0.28f), Offset(w * 0.5f, w * 0.72f), 4.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Löschen",
                    color = colors.onBackground.copy(alpha = if (image != null) 1f else 0.35f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = image != null, onClick = onDelete)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Text(
                    text = "Wechseln",
                    color = colors.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onPick)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.onBackground)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    val arrow = colors.background
                    Canvas(modifier = Modifier.size(44.dp)) {
                        val w = size.width
                        val path = Path().apply {
                            moveTo(w * 0.30f, w * 0.44f)
                            lineTo(w * 0.62f, w * 0.44f)
                            quadraticBezierTo(w * 0.74f, w * 0.44f, w * 0.74f, w * 0.56f)
                            quadraticBezierTo(w * 0.74f, w * 0.68f, w * 0.62f, w * 0.68f)
                            lineTo(w * 0.40f, w * 0.68f)
                            moveTo(w * 0.42f, w * 0.31f)
                            lineTo(w * 0.29f, w * 0.44f)
                            lineTo(w * 0.42f, w * 0.57f)
                        }
                        drawPath(path, arrow, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
