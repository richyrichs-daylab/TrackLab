package com.example.audiomix.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
private val ITEM_H = 27.dp
private const val SIDE_ITEMS = 5

/**
 * BPM-Rad: öffnet sich beim Herunterziehen der BPM-Anzeige.
 * Die Zahlen werden zum Rand hin kleiner und verblassen.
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
        offset = IntOffset(0, with(density) { 38.dp.roundToPx() }),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Box(Modifier.width(98.dp).height(wheelHeight)) {
            // Weißer Streifen
            Box(
                Modifier
                    .offset(x = 4.5.dp)
                    .width(51.dp)
                    .fillMaxHeight()
                    .background(panel, RoundedCornerShape(7.dp))
            )

            // Übernehmen-Balken (schwarz, rosa Haken) hinter dem Rahmen
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 40.dp)
                    .width(58.dp)
                    .height(33.dp)
                    .clip(RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp))
                    .background(Color.Black)
                    .clickable { onConfirm(MIN_BPM + selected) }
            ) {
                Canvas(Modifier.align(Alignment.CenterEnd).padding(end = 9.dp).size(20.dp)) {
                    val u = size.width / 60f
                    val check = Path().apply {
                        moveTo(0f, 40f * u)
                        lineTo(8f * u, 30f * u)
                        lineTo(17f * u, 40f * u)
                        lineTo(42f * u, 0f)
                        lineTo(55f * u, 9f * u)
                        lineTo(17f * u, 58f * u)
                        close()
                    }
                    translate(5f * u, 7f * u) { drawPath(check, Color(0xFF15150C)) }
                    drawPath(check, pink)
                }
            }

            // Rosa Rahmen mit weißem Feld
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .width(60.dp)
                    .height(33.dp)
                    .background(pink, RoundedCornerShape(9.dp))
                    .padding(horizontal = 4.5.dp, vertical = 3.dp)
                    .background(panel, RoundedCornerShape(7.dp))
            )

            // Die Zahlen: nach oben und unten kleiner und blasser
            LazyColumn(
                state = state,
                flingBehavior = fling,
                contentPadding = PaddingValues(vertical = ITEM_H * SIDE_ITEMS),
                modifier = Modifier.offset(x = 4.5.dp).width(51.dp).fillMaxHeight()
            ) {
                items(count) { i ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ITEM_H)
                            .graphicsLayer {
                                val item = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
                                // offset 0 = Mitte (der obere Innenabstand ist schon abgezogen)
                                val dist = if (item == null) SIDE_ITEMS + 1f else abs(item.offset) / itemPx
                                val f = (1f - dist / (SIDE_ITEMS + 0.6f)).coerceIn(0f, 1f)
                                val s = f.pow(0.8f)
                                scaleX = s
                                scaleY = s
                                alpha = f.pow(1.1f)
                            }
                            .clickable { scope.launch { state.animateScrollToItem(i) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (MIN_BPM + i).toString(),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                color = colors.onBackground,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.SansSerif,
                                textGeometricTransform = TextGeometricTransform(scaleX = 1.08f)
                            )
                        )
                    }
                }
            }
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
