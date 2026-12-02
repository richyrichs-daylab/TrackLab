package com.example.audiomix.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audiomix.R
import com.example.audiomix.data.Project
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Lädt Schriften aus res/font (werden beim APK-Bau geladen). Fehlt eine, wird die Standardschrift genommen. */
object DesignFonts {
    @OptIn(ExperimentalTextApi::class)
    fun family(ctx: Context, name: String, variableWeight: Int? = null): FontFamily {
        val id = ctx.resources.getIdentifier(name, "font", ctx.packageName)
        if (id == 0) return FontFamily.Default
        return try {
            if (variableWeight != null) {
                FontFamily(
                    Font(
                        id,
                        FontWeight(variableWeight),
                        variationSettings = FontVariation.Settings(FontVariation.weight(variableWeight))
                    )
                )
            } else {
                FontFamily(Font(id))
            }
        } catch (e: Exception) {
            FontFamily.Default
        }
    }
}

private val AtomGrey = Color(0xFF404040)

private val DOT_GLYPHS = mapOf(
    'S' to listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
    't' to listOf("..#..", "..#..", "#####", "..#..", "..#..", "..#..", "...##"),
    'a' to listOf(".....", ".###.", "....#", ".####", "#...#", "#...#", ".####"),
    'r' to listOf(".....", "#.##.", "##..#", "#....", "#....", "#....", "#...."),
    's' to listOf(".....", ".####", "#....", ".###.", "....#", "....#", "####."),
    'e' to listOf(".....", ".###.", "#...#", "#####", "#....", "#...#", ".###."),
    'i' to listOf("..#..", ".....", ".##..", "..#..", "..#..", "..#..", ".###.")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesignedStart(
    design: String,
    projects: List<Project>,
    editingId: String?,
    onEditingChange: (String?) -> Unit,
    onCopyClick: (Project) -> Unit,
    onDeleteClick: (Project) -> Unit,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onExport: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val atomic = design == "atomic"
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val fredoka = remember { DesignFonts.family(ctx, "fredoka", 500) }
    val fredokaBold = remember { DesignFonts.family(ctx, "fredoka", 600) }
    val spaceMono = remember { DesignFonts.family(ctx, "spacemono") }

    val bg = if (atomic) {
        Modifier.background(Color.White)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xFF00FFEE), Color(0xFF0094C7))))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().then(bg)) {
        // 1 Einheit u = 1 Pixel des Design-Bildes (1220 Pixel Breite)
        val u = maxWidth / 1220f
        fun fs(v: Float): TextUnit = with(density) { (u * v).toSp() }

        // ---------- Hintergrund (Atomic: Halbton-Punkte oben rechts) ----------
        if (atomic) {
            Canvas(Modifier.fillMaxSize()) {
                val s = u.toPx()
                val pitch = 55f * s
                val maxR = 11f * s
                var row = 0
                var y = 0f
                while (y < 700f * s) {
                    var x = if (row % 2 == 0) 0f else pitch / 2f
                    while (x < size.width + pitch) {
                        val d = hypot((size.width - x) / (760f * s), y / (680f * s))
                        if (d < 1f) {
                            val r = maxR * (1f - d)
                            if (r > 0.8f * s) drawCircle(Color(0xFFB4B4B4), r, Offset(x, y))
                        }
                        x += pitch
                    }
                    y += pitch * 0.9f
                    row++
                }
            }
        }

        // ---------- Oben: Titel, Untertitel, Plus ----------
        Box(Modifier.fillMaxWidth().height(u * 1160f)) {
            if (atomic) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = u * 165f)
                        .height(u * 115f)
                ) {
                    val s = u.toPx()
                    val pitch = 15.6f * s
                    val text = "Startseite"
                    val cols = text.length * 6 - 1
                    val startX = (size.width - cols * pitch) / 2f
                    text.forEachIndexed { i, ch ->
                        val glyph = DOT_GLYPHS[ch] ?: return@forEachIndexed
                        glyph.forEachIndexed { r, line ->
                            line.forEachIndexed { c, bit ->
                                if (bit == '#') {
                                    drawCircle(
                                        Color.Black,
                                        pitch * 0.49f,
                                        Offset(startX + (i * 6 + c + 0.5f) * pitch, (r + 0.5f) * pitch)
                                    )
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().offset(y = u * 350f).height(u * 100f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "be creative, mix!",
                        color = Color.Black,
                        fontSize = fs(66f),
                        fontFamily = fredokaBold
                    )
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = u * 510f)
                        .height(u * 640f)
                        .clickable(onClick = onNewProject)
                ) {
                    val s = size.width / 1220f
                    val c = Offset(609f * s, 320f * s)
                    for (ang in listOf(90f, 30f, -30f)) {
                        rotate(ang, c) {
                            drawOval(
                                color = AtomGrey,
                                topLeft = Offset(c.x - 300f * s, c.y - 90f * s),
                                size = Size(600f * s, 180f * s),
                                style = Stroke(7f * s)
                            )
                        }
                    }
                    listOf(Offset(145f, -158f), Offset(-205f, -46f), Offset(62f, 199f)).forEach { d ->
                        val p = Offset(c.x + d.x * s, c.y + d.y * s)
                        drawCircle(Color.White, 30f * s, p)
                        drawCircle(AtomGrey, 16f * s, p)
                    }
                    drawLine(AtomGrey, Offset(c.x - 28f * s, c.y), Offset(c.x + 28f * s, c.y), 18f * s, StrokeCap.Round)
                    drawLine(AtomGrey, Offset(c.x, c.y - 28f * s), Offset(c.x, c.y + 28f * s), 18f * s, StrokeCap.Round)
                }
            } else {
                // Bogen + Sterne
                Canvas(Modifier.fillMaxWidth().height(u * 540f)) {
                    val s = size.width / 1220f
                    val arc = Path().apply {
                        moveTo(575f * s, 92f * s)
                        cubicTo(460f * s, 0f, 90f * s, 10f * s, 90f * s, 215f * s)
                        cubicTo(90f * s, 255f * s, 108f * s, 290f * s, 137f * s, 313f * s)
                        cubicTo(112f * s, 285f * s, 107f * s, 250f * s, 107f * s, 215f * s)
                        cubicTo(107f * s, 55f * s, 430f * s, 8f * s, 575f * s, 92f * s)
                        close()
                    }
                    drawPath(arc, Color.Black)
                    drawPath(starPath(1072f * s, 318f * s, 223f * s, 382f * s, 0.14f), Color.Black)
                    drawPath(starPath(150f * s, 323f * s, 87f * s, 83f * s, 0.16f), Color.Black)
                }
                Box(
                    Modifier.fillMaxWidth().offset(y = u * 150f).height(u * 140f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Startseite",
                        color = Color.Black,
                        fontSize = fs(163f),
                        fontFamily = fredoka
                    )
                }
                Box(
                    Modifier.fillMaxWidth().offset(y = u * 350f).height(u * 100f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "mix up, be creative",
                        color = Color.Black,
                        fontSize = fs(70f),
                        fontFamily = fredokaBold
                    )
                }
                Canvas(
                    Modifier
                        .offset(x = u * 407f, y = u * 631f)
                        .size(u * 400f)
                        .clickable(onClick = onNewProject)
                ) {
                    val s = size.width / 400f
                    val c = Offset(200f * s, 200f * s)
                    drawCircle(Color.Black, 161f * s, c, style = Stroke(24f * s))
                    drawLine(Color.Black, Offset(c.x - 76f * s, c.y), Offset(c.x + 76f * s, c.y), 36f * s, StrokeCap.Round)
                    drawLine(Color.Black, Offset(c.x, c.y - 76f * s), Offset(c.x, c.y + 76f * s), 36f * s, StrokeCap.Round)
                }
            }
        }

        // ---------- Unten: Projektliste + Zahnrad ----------
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight / 2),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fade = 215f * u.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                1f to Color.Transparent,
                                startY = size.height - fade,
                                endY = size.height
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .padding(horizontal = u * 56f),
                verticalArrangement = Arrangement.spacedBy(u * 23f)
            ) {
                items(projects, key = { it.id }) { project ->
                    DesignCard(
                        project = project,
                        editing = editingId == project.id,
                        atomic = atomic,
                        u = u,
                        font = if (atomic) spaceMono else fredokaBold,
                        textSize = fs(if (atomic) 72f else 75f),
                        onOpen = { onOpenProject(project.id) },
                        onStartEdit = { onEditingChange(project.id) },
                        onCommit = { newName ->
                            onEditingChange(null)
                            onRename(project.id, newName)
                        },
                        onCopyClick = { onCopyClick(project) },
                        onDeleteClick = { onDeleteClick(project) },
                        onExportClick = { onExport(project.id) }
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(u * 346f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    Modifier
                        .size(u * 240f)
                        .clickable(onClick = onOpenSettings)
                ) {
                    if (atomic) drawHalftoneGear(this) else drawSketchGear(this)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesignCard(
    project: Project,
    editing: Boolean,
    atomic: Boolean,
    u: Dp,
    font: FontFamily,
    textSize: TextUnit,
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

    val shape = RoundedCornerShape(u * 65f)
    val style = TextStyle(color = Color.Black, fontSize = textSize, fontFamily = font)
    val glow = if (atomic) Color(0x55000000) else Color.White

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(u * 232f)
            .shadow(if (atomic) 8.dp else 14.dp, shape, ambientColor = glow, spotColor = glow)
            .background(Color.White, shape)
            .then(
                if (atomic) {
                    Modifier.drawBehind {
                        val s = u.toPx()
                        val rnd = java.util.Random(7)
                        repeat(300) {
                            val x = (45f + rnd.nextFloat() * (size.width / s - 90f)) * s
                            val y = (12f + rnd.nextFloat() * (size.height / s - 24f)) * s
                            drawCircle(Color(0xB31F5F4F), 1.4f * s, Offset(x, y))
                        }
                    }
                } else Modifier
            )
            .combinedClickable(
                onClick = { if (!editing) onOpen() },
                onLongClick = { if (!editing) onStartEdit() }
            )
            .padding(start = u * 80f, end = u * 68f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (editing) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(Color.Black),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onCommit(text.text) }),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            Image(
                painter = painterResource(R.drawable.ic_copy),
                contentDescription = "Kopieren",
                colorFilter = ColorFilter.tint(Color.Black),
                modifier = Modifier.clickable(onClick = onCopyClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            Image(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = "Löschen",
                modifier = Modifier.clickable(onClick = onDeleteClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "📁",
                fontSize = 28.sp,
                modifier = Modifier.clickable(onClick = onExportClick).padding(6.dp)
            )
        } else {
            Text(
                text = project.name,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "BPM ${project.bpm}  ${formatDur(project.durationMs)}",
                style = style
            )
        }
    }
}

private fun formatDur(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

private fun starPath(cx: Float, cy: Float, w: Float, h: Float, k: Float): Path = Path().apply {
    moveTo(cx, cy - h / 2f)
    quadraticBezierTo(cx + w * k, cy - h * k, cx + w / 2f, cy)
    quadraticBezierTo(cx + w * k, cy + h * k, cx, cy + h / 2f)
    quadraticBezierTo(cx - w * k, cy + h * k, cx - w / 2f, cy)
    quadraticBezierTo(cx - w * k, cy - h * k, cx, cy - h / 2f)
    close()
}

private fun gearPath(cx: Float, cy: Float, r: Float, teeth: Int, wobble: Boolean): Path {
    val p = Path()
    val step = 360f / teeth
    var first = true
    var n = 0
    fun pt(rad: Float, deg: Float): Offset {
        val a = Math.toRadians(deg.toDouble())
        val w = if (wobble) 1f + 0.012f * ((n++ % 5) - 2) else 1f
        return Offset(cx + (rad * w * r * cos(a)).toFloat(), cy + (rad * w * r * sin(a)).toFloat())
    }
    fun add(o: Offset) {
        if (first) {
            p.moveTo(o.x, o.y)
            first = false
        } else {
            p.lineTo(o.x, o.y)
        }
    }
    for (i in 0 until teeth) {
        val a = -90f + i * step
        add(pt(0.80f, a - step * 0.38f))
        add(pt(1f, a - step * 0.22f))
        add(pt(1f, a + step * 0.22f))
        add(pt(0.80f, a + step * 0.38f))
        add(pt(0.80f, a + step * 0.5f))
    }
    p.close()
    return p
}

/** Atomic: Zahnrad aus Halbton-Punkten (außen dunkel, innen hell). */
private fun drawHalftoneGear(scope: DrawScope) = with(scope) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.width / 2f
    val path = gearPath(c.x, c.y, r, 10, false)
    clipPath(path) {
        val g = r * 0.045f
        var row = 0
        var y = 0f
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else g / 2f
            while (x < size.width) {
                val d = hypot(x - c.x, y - c.y) / r
                val f = ((d - 0.5f) / 0.5f).coerceIn(0f, 1f)
                val rad = g * 0.62f * f
                if (rad > 0.25f) drawCircle(Color(0xFF1E1E1E), rad, Offset(x, y))
                x += g
            }
            y += g * 0.87f
            row++
        }
    }
    // kleiner Ring in der Mitte
    drawCircle(Color(0xFF8A8A8A), r * 0.16f, c, style = Stroke(r * 0.07f))
    drawCircle(Color(0xFFBDBDBD), r * 0.09f, c)
}

/** Water: handgezeichnetes Zahnrad, schwarze Linie. */
private fun drawSketchGear(scope: DrawScope) = with(scope) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.width / 2f * 0.96f
    val sw = size.width * 0.026f
    drawPath(
        gearPath(c.x, c.y, r, 8, true),
        Color.Black,
        style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawArc(
        color = Color.Black,
        startAngle = 20f,
        sweepAngle = 330f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.42f, c.y - r * 0.42f),
        size = Size(r * 0.84f, r * 0.84f),
        style = Stroke(sw, cap = StrokeCap.Round)
    )
}
