package com.example.audiomix.ui

import com.example.audiomix.data.CustomSounds
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.R
import com.example.audiomix.data.CELL_BASE
import com.example.audiomix.data.PATTERN_RES
import com.example.audiomix.data.Clip
import com.example.audiomix.data.Sounds
import com.example.audiomix.data.TrackType
import kotlin.math.abs
import kotlin.math.roundToInt

private const val CELL_W_DP = 34
private const val CELL_GAP_DP = 4
private const val LANE_H_DP = 52
private const val LANE_MIN_DP = 22f
private const val HEADER_H_DP = 28
private const val LABEL_W_DP = 160
private val DEPTHS = doubleArrayOf(0.5, 1.0, 2.0, 4.0, 8.0, 16.0, 32.0, 64.0)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DepthChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(colors.onBackground.copy(alpha = 0.12f))
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = colors.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

private val EFFECT_ICONS = intArrayOf(
    R.drawable.ic_drum,
    R.drawable.ic_hihat,
    R.drawable.ic_hihat2,
    R.drawable.ic_knaller,
    R.drawable.ic_whip,
    R.drawable.ic_marble,
    R.drawable.ic_pen,
    R.drawable.ic_krach,
    R.drawable.ic_zap,
    R.drawable.ic_drum,
    R.drawable.ic_drum,
    R.drawable.ic_drumkit,
    R.drawable.ic_drum,
    R.drawable.ic_whoosh1,
    R.drawable.ic_whoosh2,
    R.drawable.ic_mouse,
    R.drawable.ic_pop,
    R.drawable.ic_cashier,
    R.drawable.ic_correct,
    R.drawable.ic_wrong,
    R.drawable.ic_beep,
    R.drawable.ic_garage,
    R.drawable.ic_glass,
    R.drawable.ic_drum
)

private fun laneIcon(type: TrackType, lane: Int): Int =
    if (type == TrackType.SYNTH) {
        R.drawable.ic_keyboard
    } else {
        EFFECT_ICONS[lane.coerceIn(0, EFFECT_ICONS.size - 1)]
    }

/**
 * Die Musikrolle: wählbare Takttiefe (2/1 bis 1/64), gesetzte Felder sind pink.
 * Zeigt genau so viele Felder, wie der Block lang ist.
 */
@Composable
fun PatternRoll(
    type: TrackType,
    clip: Clip,
    muted: Boolean,
    instrument: Int = 0,
    onInstrument: (Int) -> Unit = {},
    onToggle: (lane: Int, cell: Int) -> Unit,
    overviewDivision: Double = 16.0,
    modifier: Modifier = Modifier
) {
    val fast = LocalFastTap.current
    val colors = LocalAppColors.current
    val appFont = LocalAppFont.current
    val measurer = rememberTextMeasurer()
    val names = Sounds.laneNames(type, instrument)
    val custom = if (type == TrackType.EFFECT && instrument != 0) CustomSounds.list(instrument) else null
    val laneCount = Sounds.laneCount(type, instrument)
    val ownLists = CustomSounds.lists.filter { it.sounds.isNotEmpty() }
    // Auswahl erst, sobald eine eigene Liste Sounds hat
    val showLists = type == TrackType.EFFECT && (ownLists.isNotEmpty() || instrument != 0)
    val chips: List<Pair<Int, String>> =
        if (type == TrackType.SYNTH) Sounds.INSTRUMENTS.mapIndexed { i, n -> i to n }
        else listOf(0 to "Effekte") + ownLists.map { it.id to it.name }
    var depth by remember { mutableStateOf(overviewDivision.coerceIn(0.5, 64.0)) }
    fun nextDepth() {
        val i = DEPTHS.indexOfFirst { it == depth }
        depth = DEPTHS[if (i < 0) 0 else (i + 1) % DEPTHS.size]
    }
    val depthLabel = when {
        depth < 1.0 -> "2/1"
        depth == 1.0 -> "1"
        else -> "1/${depth.toInt()}"
    }
    val step = (PATTERN_RES / depth).roundToInt()
    val cells = maxOf(1, (clip.lengthBar * depth * clip.stretch).roundToInt())
    val cellBars = 1.0 / (depth * clip.stretch)
    val groupSize = maxOf(1, (depth / 4).toInt())
    val hScroll = rememberScrollState()
    // Synth startet beim mittleren Bereich: die 10 höchsten Töne liegen darüber
    val startScroll = with(LocalDensity.current) {
        if (type == TrackType.SYNTH) (10 * LANE_H_DP).dp.roundToPx() else 0
    }
    var laneDp by remember { mutableStateOf(LANE_H_DP.toFloat()) }
    val vScroll = remember(type) { ScrollState(startScroll) }
    val latestToggle = rememberUpdatedState(onToggle)

    val activeColor = if (muted) Color(0xFFBDBDBD) else Color(0xFFE8607A)
    val lightCell = colors.onBackground.copy(alpha = 0.07f)
    val darkCell = colors.onBackground.copy(alpha = 0.17f)

    val totalWidth = (cells * (CELL_W_DP + CELL_GAP_DP)).dp
    val canvasHeight = (HEADER_H_DP + laneCount * laneDp).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 250.dp)
            .background(colors.timelineBg)
            // Zwei Finger senkrecht zusammenziehen: Zeilen schmaler (nie höher als Standard)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var prev = 0f
                    do {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val down = ev.changes.filter { it.pressed }
                        if (down.size >= 2) {
                            val d = abs(down[0].position.y - down[1].position.y)
                            if (prev > 20f && d > 20f) {
                                laneDp = (laneDp * d / prev).coerceIn(LANE_MIN_DP, LANE_H_DP.toFloat())
                            }
                            prev = d
                            ev.changes.forEach { it.consume() }
                        } else prev = 0f
                    } while (ev.changes.any { it.pressed })
                }
            }
    ) {
      Column {
        if (type == TrackType.SYNTH || showLists) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DepthChip(depthLabel, onClick = { nextDepth() })
                chips.forEach { (i, label) ->
                    val sel = i == instrument
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) Color.Black else colors.onBackground.copy(alpha = 0.12f))
                            .fastClickable(fast) { onInstrument(i) }
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (sel) Color(0xFFE8607A) else colors.onBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(vScroll)
                .padding(vertical = 6.dp)
        ) {
            Row {
                // Symbol und Name der Tonzeilen
                Column(Modifier.width(LABEL_W_DP.dp)) {
                    if (type == TrackType.SYNTH || showLists) {
                        Spacer(Modifier.height(HEADER_H_DP.dp))
                    } else {
                        Box(Modifier.height(HEADER_H_DP.dp).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                            DepthChip(depthLabel, onClick = { nextDepth() })
                        }
                    }
                    for (row in 0 until laneCount) {
                        val lane = Sounds.laneAtRow(type, row, instrument)
                        val own = custom?.sounds?.getOrNull(row)
                        val name = if (type == TrackType.EFFECT && instrument != 0) own?.name.orEmpty() else names[lane]
                        Row(
                            modifier = Modifier.height(laneDp.dp).padding(start = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (own != null) SoundIcon(own, minOf(30f, laneDp - 6f)) else
                            Box(
                                modifier = Modifier.size(minOf(30f, laneDp - 6f).dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(laneIcon(type, lane)),
                                    contentDescription = null,
                                    modifier = Modifier.size(minOf(22f, laneDp - 14f).coerceAtLeast(8f).dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = name,
                                color = colors.onBackground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Felder (horizontal scrollbar)
                Box(Modifier.weight(1f).horizontalScroll(hScroll)) {
                    Canvas(
                        modifier = Modifier
                            .width(totalWidth)
                            .height(canvasHeight)
                            .pointerInput(cells, laneCount, depth, laneDp, fast, instrument, custom) {
                                val onCellTap: (androidx.compose.ui.geometry.Offset) -> Unit = { off ->
                                    val cw = (CELL_W_DP + CELL_GAP_DP).dp.toPx()
                                    val headerH = HEADER_H_DP.dp.toPx()
                                    val laneH = laneDp.dp.toPx()
                                    if (off.y >= headerH) {
                                        val row = ((off.y - headerH) / laneH).toInt()
                                        val cell = (off.x / cw).toInt()
                                        if (row in 0 until laneCount && cell in 0 until cells) {
                                            latestToggle.value(Sounds.laneAtRow(type, row, instrument), cell * step)
                                        }
                                    }
                                }
                                if (fast) detectFastTap(onCellTap) else detectTapGestures(onTap = onCellTap)
                            }
                    ) {
                        val cw = (CELL_W_DP + CELL_GAP_DP).dp.toPx()
                        val cellW = CELL_W_DP.dp.toPx()
                        val headerH = HEADER_H_DP.dp.toPx()
                        val laneH = laneDp.dp.toPx()

                        // Taktzahlen (wie in der Taktzeile)
                        for (i in 0 until cells) {
                            val pos = clip.startBar + i * cellBars
                            val rounded = Math.round(pos).toDouble()
                            if (abs(pos - rounded) < 1e-6) {
                                val label = measurer.measure(
                                    (rounded.toInt() + 1).toString(),
                                    style = TextStyle(color = colors.rulerText, fontSize = 15.sp, fontFamily = appFont)
                                )
                                drawText(label, topLeft = Offset(i * cw + 2.dp.toPx(), 4.dp.toPx()))
                            }
                        }

                        // Felder
                        for (row in 0 until laneCount) {
                            val lane = Sounds.laneAtRow(type, row, instrument)
                            val y = headerH + row * laneH + 3.dp.toPx()
                            for (cell in 0 until cells) {
                                val on = (lane * CELL_BASE + cell * step) in clip.pattern
                                val color = when {
                                    on -> activeColor
                                    (cell / groupSize) % 2 == 0 -> lightCell
                                    else -> darkCell
                                }
                                drawRoundRect(
                                    color,
                                    Offset(cell * cw, y),
                                    Size(cellW, (laneH - 6.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                                    CornerRadius(6.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }
      }
    }
}
