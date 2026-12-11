package com.example.audiomix.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

private const val MIN_BPM = 6
private const val MAX_BPM = 400
private val ITEM_H = 40.dp
private const val SIDE_ITEMS = 4

/**
 * BPM-Rad: öffnet sich beim Herunterziehen der BPM-Anzeige.
 * Die Zahlen werden zum Rand hin schnell kleiner und verschwinden im Nebel.
 * Rosa Rahmen = gewählte Zahl, schwarzer Haken-Balken = übernehmen. Außen tippen = abbrechen.
 */
@Composable
fun BpmWheel(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    val pink = Color(0xFFE8607A)
    val density = LocalDensity.current
    val itemPx = with(density) { ITEM_H.toPx() }
    val count = MAX_BPM - MIN_BPM + 1
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (current - MIN_BPM).coerceIn(0, count - 1))
    val fling = rememberSnapFlingBehavior(state)
    val scope = rememberCoroutineScope()
    val selected by remember {
        derivedStateOf {
            val extra = if (state.firstVisibleItemScrollOffset > itemPx / 2f) 1 else 0
            (state.firstVisibleItemIndex + extra).coerceIn(0, count - 1)
        }
    }
    val panel = colors.background

    // Sanftes Einrasten: bei jeder neuen Zahl ein kaum spürbarer Tick (nur mit "haptisches Feedback" an)
    val context = LocalContext.current
    val hapticsOn = LocalHapticsOn.current
    val last = remember { intArrayOf(-1) }
    LaunchedEffect(selected) {
        val before = last[0]
        last[0] = selected
        if (before >= 0 && hapticsOn) softTick(context)
    }
    val wheelHeight = ITEM_H * (SIDE_ITEMS * 2 + 1)

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, with(density) { 48.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Box(Modifier.width(128.dp).height(wheelHeight)) {
            // Rad mit Nebel an den Enden
            Box(
                Modifier
                    .width(68.dp)
                    .fillMaxHeight()
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(panel)
            ) {
                LazyColumn(
                    state = state,
                    flingBehavior = fling,
                    contentPadding = PaddingValues(vertical = ITEM_H * SIDE_ITEMS),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(count) { i ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ITEM_H)
                                .graphicsLayer {
                                    val info = state.layoutInfo
                                    val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                                    if (item == null) {
                                        alpha = 0f
                                    } else {
                                        val middle = info.viewportSize.height / 2f
                                        val dist = abs(item.offset + item.size / 2f - middle) / itemPx
                                        val s = exp(-0.5 * dist).toFloat()
                                        scaleX = s
                                        scaleY = s
                                        alpha = (1f - dist / (SIDE_ITEMS + 0.4f)).coerceIn(0f, 1f).pow(1.6f)
                                    }
                                }
                                .clickable { scope.launch { state.animateScrollToItem(i) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (MIN_BPM + i).toString(),
                                color = colors.onBackground,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = LocalAppFont.current,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                // Nebel oben und unten
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to panel,
                                0.32f to panel.copy(alpha = 0f),
                                0.68f to panel.copy(alpha = 0f),
                                1f to panel
                            )
                        )
                )
            }

            // Übernehmen-Balken (schwarz, rosa Haken) hinter dem Rahmen
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 40.dp)
                    .width(88.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
                    .background(Color.Black)
                    .clickable { onConfirm(MIN_BPM + selected) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    color = pink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(start = 30.dp)
                )
            }

            // Rosa Rahmen um die gewählte Zahl
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(68.dp)
                    .height(42.dp)
                    .border(3.dp, pink, RoundedCornerShape(14.dp))
            )
        }
    }
}

/** Ein extrem leichter Tick: kurz und schwach, gerade noch spürbar. */
private fun softTick(context: Context) {
    val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    if (!vib.hasVibrator()) return
    val effect = if (vib.hasAmplitudeControl()) {
        VibrationEffect.createOneShot(6, 22)
    } else {
        VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    }
    vib.vibrate(effect)
}
