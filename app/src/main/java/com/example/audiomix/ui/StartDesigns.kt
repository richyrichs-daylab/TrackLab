package com.example.audiomix.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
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
import kotlinx.coroutines.launch
import kotlin.math.atan2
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

/**
 * Rattern des Zahnrads (ein Zahn = ein Tick). Öffnen (links herum) = harter Schlag, danach leichter Klick;
 * Schließen (rechts herum) = leichter Klick, dann harter Schlag.
 * Nutzt zuerst die fertig abgestimmten Effekte des Handys (kräftig und knackig), sonst lange, volle Impulse.
 */
fun gearTick(ctx: Context, opening: Boolean) {
    try {
        val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (!vib.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 30 &&
            vib.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_THUD
            )
        ) {
            val c = VibrationEffect.startComposition()
            if (opening) {
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.6f, 20)
            } else {
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.6f)
                c.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 20)
            }
            vib.vibrate(c.compose())
            return
        }
        if (Build.VERSION.SDK_INT >= 29) {
            vib.vibrate(
                VibrationEffect.createPredefined(
                    if (opening) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
                )
            )
            return
        }
        // Ältere Handys: lange, volle Impulse (kurze unter ~20 ms spürt der Motor kaum)
        val t = longArrayOf(0L, 28L, 12L, 18L)
        val a = if (opening) intArrayOf(0, 255, 0, 120) else intArrayOf(0, 120, 0, 255)
        vib.vibrate(VibrationEffect.createWaveform(t, a, -1))
    } catch (e: Exception) {
    }
}

/** Atomares "Piiiiiuuuu": Vibration schwillt 0,7 s an (Elektron fliegt), Stoß beim Einschlag, klingt dann ~0,9 s ab. */
private fun playPiuuu(ctx: Context) {
    try {
        val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val t = ArrayList<Long>()
        val a = ArrayList<Int>()
        val up = 47
        for (i in 0 until up) {
            val x = i / (up - 1f)
            t.add(15L)
            a.add((8 + 100 * x * x).toInt())
        }
        t.add(60L)
        a.add(125)
        val down = 60
        for (i in 0 until down) {
            val f = 1f - i / (down - 1f)
            t.add(15L)
            a.add((105f * f * f * f).toInt().coerceAtLeast(1))
        }
        vib.vibrate(VibrationEffect.createWaveform(t.toLongArray(), a.toIntArray(), -1))
    } catch (e: Exception) {
    }
}

/** Atomic-Löschen: harter Knall, dann dichtes Prasseln (Dots schießen nach außen), wird nicht schwächer und endet abrupt. */
private fun playDeleteAtomic(ctx: Context) {
    try {
        val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val t = ArrayList<Long>()
        val a = ArrayList<Int>()
        t.add(0L); a.add(0)
        t.add(40L); a.add(255)
        val n = 60
        for (i in 0 until n) {
            t.add(5L); a.add(0)
            t.add(11L); a.add(150 + 70 * i / n)
        }
        vib.vibrate(VibrationEffect.createWaveform(t.toLongArray(), a.toIntArray(), -1))
    } catch (e: Exception) {
    }
}

/** Water-Löschen: weiches "Plups" (kein Platscher), danach ein paar kleine Blasen. */
private fun playDeleteWater(ctx: Context) {
    try {
        val vib = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val t = longArrayOf(0, 10, 18, 40, 10, 70, 8, 90, 6)
        val a = intArrayOf(0, 60, 140, 0, 80, 0, 55, 0, 38)
        vib.vibrate(VibrationEffect.createWaveform(t, a, -1))
    } catch (e: Exception) {
    }
}

private class DeleteFxData(
    val id: Int,
    val project: Project,
    val x: Float,
    val y: Float,
    val w: Int,
    val h: Int
)

private var fxCounter = 0

/** Atomic: die Zeile zerplatzt in tausende Dots, die gleichbleibend schnell nach außen schießen. */
@Composable
private fun AtomicBurst(fx: DeleteFxData, u: Dp, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(1100, easing = LinearEasing))
        onDone()
    }
    val dots = remember {
        val r = java.util.Random(fx.id * 31L + 5L)
        List(2200) {
            val sx = r.nextFloat()
            val sy = r.nextFloat()
            val ang = atan2((sy - 0.5f) * fx.h, (sx - 0.5f) * fx.w) + (r.nextFloat() - 0.5f) * 0.9f
            floatArrayOf(sx, sy, ang, 0.7f + 1.3f * r.nextFloat(), 3f + r.nextFloat() * 6f, r.nextInt(3).toFloat())
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val s = u.toPx()
        val diag = hypot(size.width, size.height)
        val q = p.value
        val t = q * 1.1f
        val alpha = if (q > 0.8f) ((1f - q) / 0.2f).coerceIn(0f, 1f) else 1f
        for (d in dots) {
            val dist = d[3] * diag * t
            val x = fx.x + d[0] * fx.w + cos(d[2]) * dist
            val y = fx.y + d[1] * fx.h + sin(d[2]) * dist
            if (x < -20f || y < -20f || x > size.width + 20f || y > size.height + 20f) continue
            val col = when (d[5].toInt()) {
                0 -> AtomGrey
                1 -> Color.Black
                else -> Color(0xFFB4B4B4)
            }
            drawCircle(col.copy(alpha = alpha), d[4] * s, Offset(x, y))
        }
    }
}

/** Water: die Zeile versinkt mit einem "Plups" im Hintergrund, Blasen steigen auf. */
@Composable
private fun WaterSink(fx: DeleteFxData, u: Dp, font: FontFamily, textSize: TextUnit, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
        onDone()
    }
    val bubbles = remember {
        val r = java.util.Random(fx.id * 17L + 3L)
        List(9) { floatArrayOf(0.15f + 0.7f * r.nextFloat(), 0.4f + 0.4f * r.nextFloat(), 0.6f + 0.8f * r.nextFloat(), 14f + 22f * r.nextFloat(), 0.3f * r.nextFloat()) }
    }
    val d = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset(fx.x.roundToInt(), fx.y.roundToInt()) }
                .size(with(d) { fx.w.toDp() }, with(d) { fx.h.toDp() })
                .graphicsLayer {
                    val q = p.value
                    val k = 1f - 0.5f * q
                    scaleX = k
                    scaleY = k
                    translationY = fx.h * 0.35f * q * q
                    alpha = (1f - q).coerceIn(0f, 1f)
                }
        ) {
            DesignCard(
                project = fx.project, editing = false, atomic = false, u = u, font = font, textSize = textSize,
                onOpen = {}, onStartEdit = {}, onCommit = {}, onCopyClick = {}, onDeleteClick = {}, onExportClick = {}
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val s = u.toPx()
            val q = p.value
            val cx = fx.x + fx.w / 2f
            val cy = fx.y + fx.h / 2f
            val rr = fx.w * (0.12f + 0.3f * q)
            drawOval(
                Color.White.copy(alpha = (1f - q).coerceIn(0f, 1f)),
                Offset(cx - rr, cy - rr * 0.35f), Size(rr * 2f, rr * 0.7f), style = Stroke(4f * s)
            )
            for (b in bubbles) {
                val lq = ((q - b[4]) / (1f - b[4])).coerceIn(0f, 1f)
                if (lq <= 0f) continue
                val bx = fx.x + b[0] * fx.w
                val by = fx.y + b[1] * fx.h - b[2] * fx.h * lq
                val al = (1f - lq) * 0.9f
                drawCircle(Color.White.copy(alpha = al * 0.25f), b[3] * s, Offset(bx, by))
                drawCircle(Color.White.copy(alpha = al), b[3] * s, Offset(bx, by), style = Stroke(2.5f * s))
            }
        }
    }
}

/** Dauer der Überblendung Start <-> Einstellungen und der Zahnrad-Drehung (ms). */
const val NAV_FADE_MS = 700

/** Zahnrad-Animation: einmal ganz drehen + aus-/einblenden. Dauer = Überblendung (0 ms ohne Animationen). */
class GearSpin(startVisible: Boolean) {
    val rot = Animatable(0f)
    val alpha = Animatable(if (startVisible) 1f else 0f)
    var busy = false
        private set
    private var gen = 0

    suspend fun playOut(ms: Int = NAV_FADE_MS) {
        val g = ++gen
        busy = true
        try {
            rot.snapTo(0f)
            alpha.snapTo(1f)
            kotlinx.coroutines.coroutineScope {
                launch { rot.animateTo(-360f, tween(ms, easing = LinearEasing)) }
                launch { alpha.animateTo(0f, tween(ms, easing = LinearEasing)) }
            }
        } finally {
            if (g == gen) busy = false
        }
    }

    suspend fun playIn(ms: Int = NAV_FADE_MS) {
        val g = ++gen
        busy = true
        try {
            rot.snapTo(0f)
            kotlinx.coroutines.coroutineScope {
                launch { rot.animateTo(360f, tween(ms, easing = LinearEasing)) }
                launch { alpha.animateTo(1f, tween(ms, easing = LinearEasing)) }
            }
        } finally {
            if (g == gen) busy = false
        }
    }
}

/** Klick nur innerhalb eines Kreises (Mitte relativ, Radius aus der Größe). */
fun Modifier.circleTap(
    onClick: () -> Unit,
    centerX: Float = 0.5f,
    centerY: Float = 0.5f,
    radiusOf: (androidx.compose.ui.unit.IntSize) -> Float
): Modifier = pointerInput(onClick) {
    detectTapGestures { o ->
        val c = Offset(size.width * centerX, size.height * centerY)
        if (hypot(o.x - c.x, o.y - c.y) <= radiusOf(size)) onClick()
    }
}

fun Modifier.gearSpin(g: GearSpin): Modifier = graphicsLayer {
    rotationZ = g.rot.value
    alpha = g.alpha.value
}

private val AtomGrey = Color(0xFF404040)

/** Überschrift "Startseite" aus dem Design-Bild: Punktmitten (x,y) in Bild-Pixeln (1800 breit), um die Mitte zentriert. Punkt-Radius 11.5. */
private val TITLE_DOTS = intArrayOf(
    -654,-48,-654,-24,-654,0,-654,48,-630,-72,-630,-48,-630,-24,-630,0,-630,48,-630,72,-606,-72,-606,0,
    -606,72,-582,-72,-582,0,-582,72,-558,-72,-558,-48,-558,0,-558,24,-558,48,-558,72,-534,-48,-534,0,
    -534,24,-534,48,-498,-24,-474,-72,-474,-48,-474,-24,-474,0,-474,24,-474,48,-474,72,-450,-72,-450,-48,
    -450,-24,-450,0,-450,24,-450,48,-450,72,-426,-24,-390,0,-390,24,-390,48,-366,-24,-366,0,-366,24,
    -366,48,-366,72,-342,-24,-342,72,-318,-24,-318,72,-294,-24,-294,0,-294,24,-294,48,-294,72,-270,-24,
    -270,0,-270,24,-270,48,-270,72,-234,0,-234,24,-234,48,-234,72,-210,-24,-210,0,-210,24,-210,48,
    -210,72,-186,-24,-162,-24,-138,-24,-138,0,-138,24,-114,0,-114,24,-78,-24,-54,-72,-54,-48,-54,-24,
    -54,0,-54,24,-54,48,-54,72,-30,-72,-30,-48,-30,-24,-30,0,-30,24,-30,48,-30,72,-6,-24,
    30,0,30,24,30,72,54,-24,54,0,54,24,54,72,78,-24,78,24,78,72,102,-24,102,24,
    102,48,102,72,126,-24,126,24,126,48,162,0,162,24,162,48,186,-24,186,0,186,24,186,48,
    186,72,210,-24,210,24,210,72,234,-24,234,24,234,72,258,-24,258,0,258,24,258,72,282,0,
    282,24,318,-24,318,72,342,-72,342,-24,342,0,342,24,342,48,342,72,366,-72,366,-24,366,0,
    366,24,366,48,366,72,390,-24,390,72,426,-24,450,-72,450,-48,450,-24,450,0,450,24,450,48,
    450,72,474,-72,474,-48,474,-24,474,0,474,24,474,48,474,72,498,-24,534,0,534,24,534,48,
    558,-24,558,0,558,24,558,48,558,72,582,-24,582,24,582,72,606,-24,606,24,606,72,630,-24,
    630,0,630,24,630,72,654,0,654,24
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
    onOpenSettings: () -> Unit,
    gear: GearSpin
) {
    val atomic = design == "atomic"
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val fredoka = remember { DesignFonts.family(ctx, "fredoka", 500) }
    val fredokaBold = remember { DesignFonts.family(ctx, "fredoka", 600) }
    val spaceMono = remember { DesignFonts.family(ctx, "spacemono") }
    val orbit = rememberInfiniteTransition(label = "orbit").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbitPhase"
    )

    val hapticsOn = LocalHapticsOn.current
    val animationsOn = LocalAnimationsOn.current
    val cardBounds = remember { HashMap<String, Pair<Offset, IntSize>>() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var effects by remember { mutableStateOf(listOf<DeleteFxData>()) }

    // ---------- Atomic: Explosion beim Klick auf das Atom ----------
    var blast by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(0) }
    val eIn = remember { Animatable(0f) }
    val boom = remember { Animatable(0f) }
    val whiteA = remember { Animatable(0f) }
    val sparks = remember {
        val r = java.util.Random(42)
        List(1000) {
            floatArrayOf(
                r.nextFloat() * 6.2832f,          // 0 Richtung
                0.2f + 0.8f * r.nextFloat(),      // 1 Reichweite (Anteil Bildschirm-Diagonale)
                6f + r.nextFloat() * 10f,         // 2 Radius (u)
                r.nextFloat() * 40f,              // 3 Startabstand vom Kern (u)
                r.nextInt(3).toFloat()            // 4 Farbton
            )
        }
    }
    LaunchedEffect(blast) {
        if (blast) {
            if (hapticsOn) playPiuuu(ctx)
            eIn.animateTo(1f, tween(700, easing = FastOutLinearInEasing))
            kotlinx.coroutines.coroutineScope {
                launch { boom.animateTo(1f, tween(1300, easing = LinearOutSlowInEasing)) }
                launch {
                    whiteA.animateTo(1f, tween(500, delayMillis = 450, easing = LinearEasing))
                    onNewProject()
                }
            }
        }
    }

    val bg = if (atomic) {
        Modifier.background(Color.White)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xFF00FFEE), Color(0xFF0094C7))))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().then(bg).onGloballyPositioned { rootOrigin = it.positionInWindow() }) {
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
                Box(
                    Modifier.fillMaxWidth().offset(y = u * 350f).height(u * 100f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "be creative, mix!",
                        color = Color.Black,
                        fontSize = fs(66f),
                        letterSpacing = fs(3f),
                        fontFamily = spaceMono,
                        modifier = Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                    )
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .offset(y = u * 510f)
                        .height(u * 640f)
                        .circleTap(
                            {
                                if (!animationsOn) onNewProject()
                                else if (!blast) { chosen = java.util.Random().nextInt(3); blast = true }
                            },
                            centerX = 609f / 1220f
                        ) { it.width / 1220f * 300f }
                ) {
                    val s = size.width / 1220f
                    val c = Offset(609f * s, 320f * s)
                    val fade = (1f - boom.value / 0.12f).coerceIn(0f, 1f)
                    for (ang in listOf(90f, 30f, -30f)) {
                        rotate(ang, c) {
                            drawOval(
                                color = AtomGrey.copy(alpha = fade),
                                topLeft = Offset(c.x - 300f * s, c.y - 90f * s),
                                size = Size(600f * s, 180f * s),
                                style = Stroke(7f * s)
                            )
                        }
                    }
                    // Elektronen laufen auf ihren Bahnen: (Bahnwinkel, Startpunkt, Tempo)
                    val electrons = listOf(
                        Triple(-30f, Offset(145f, -158f), 1f),
                        Triple(30f, Offset(-205f, -46f), -1f),
                        Triple(90f, Offset(62f, 199f), 1f)
                    )
                    electrons.forEachIndexed { idx, (ang, d, speed) ->
                        val rad = Math.toRadians(ang.toDouble())
                        val lx = (d.x * cos(rad) + d.y * sin(rad)).toFloat()
                        val ly = (-d.x * sin(rad) + d.y * cos(rad)).toFloat()
                        val th0 = atan2(ly / 90f, lx / 300f)
                        val th = th0 + Math.toRadians((orbit.value * speed).toDouble()).toFloat()
                        val ex = 300f * cos(th)
                        val ey = 90f * sin(th)
                        val wx = (ex * cos(rad) - ey * sin(rad)).toFloat()
                        val wy = (ex * sin(rad) + ey * cos(rad)).toFloat()
                        var p = Offset(c.x + wx * s, c.y + wy * s)
                        if (blast && idx == chosen) {
                            // dieses Elektron fliegt in den Kern
                            val t = eIn.value
                            p = Offset(p.x + (c.x - p.x) * t, p.y + (c.y - p.y) * t)
                            if (boom.value == 0f) {
                                drawCircle(Color.White, 30f * s * (1f - 0.5f * t), p)
                                drawCircle(AtomGrey, 16f * s * (1f - 0.5f * t), p)
                            }
                        } else {
                            drawCircle(Color.White.copy(alpha = fade), 30f * s, p)
                            drawCircle(AtomGrey.copy(alpha = fade), 16f * s, p)
                        }
                    }
                    if (boom.value == 0f) {
                        val k = if (blast) 1f + 0.6f * eIn.value * eIn.value else 1f
                        drawLine(AtomGrey, Offset(c.x - 28f * s * k, c.y), Offset(c.x + 28f * s * k, c.y), 18f * s * k, StrokeCap.Round)
                        drawLine(AtomGrey, Offset(c.x, c.y - 28f * s * k), Offset(c.x, c.y + 28f * s * k), 18f * s * k, StrokeCap.Round)
                    }
                }
            } else {
                // Bogen + Sterne
                Canvas(Modifier.fillMaxWidth().height(u * 540f)) {
                    val s = size.width / 1220f
                    val arc = Path().apply {
                        val cx = 370f
                        val cy = 215f
                        val a0 = -43f
                        val a1 = -214f
                        val n = 60
                        for (i in 0..n) {
                            val ang = Math.toRadians((a0 + (a1 - a0) * i / n).toDouble())
                            val x = (cx + 280f * cos(ang)).toFloat() * s
                            val y = (cy + 172f * sin(ang)).toFloat() * s
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        for (i in n downTo 0) {
                            val frac = i.toFloat() / n
                            val th = 27f * Math.pow(sin(Math.PI * frac), 0.45).toFloat()
                            val ang = Math.toRadians((a0 + (a1 - a0) * i / n).toDouble())
                            val x = (cx + (280f - th) * cos(ang)).toFloat() * s
                            val y = (cy + (172f - th * 0.62f) * sin(ang)).toFloat() * s
                            lineTo(x, y)
                        }
                        close()
                    }
                    drawPath(arc, Color.Black)
                    drawPath(starPath(1072f * s, 318f * s, 223f * s, 382f * s, 0.07f), Color.Black)
                    drawPath(starPath(150f * s, 323f * s, 87f * s, 83f * s, 0.08f), Color.Black)
                }
                Box(
                    Modifier.fillMaxWidth().offset(y = u * 350f).height(u * 100f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "mix up, be creative",
                        color = Color.Black,
                        fontSize = fs(70f),
                        letterSpacing = fs(2f),
                        fontFamily = fredoka,
                        modifier = Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true)
                    )
                }
                Canvas(
                    Modifier
                        .offset(x = u * 407f, y = u * 631f)
                        .size(u * 400f)
                        .circleTap(onNewProject) { it.width * 0.435f }
                ) {
                    val s = size.width / 400f
                    val c = Offset(200f * s, 200f * s)
                    drawCircle(Color.Black, 161f * s, c, style = Stroke(24f * s))
                    drawLine(Color.Black, Offset(c.x - 76f * s, c.y), Offset(c.x + 76f * s, c.y), 36f * s, StrokeCap.Round)
                    drawLine(Color.Black, Offset(c.x, c.y - 76f * s), Offset(c.x, c.y + 76f * s), 36f * s, StrokeCap.Round)
                }
            }
        }

        // ---------- Atomic: Titel + Zahnrad exakt auf Beta-Position/-Größe ----------
        // Unsichtbare Beta-Elemente (gleiche Modifier wie in StartScreen.kt) liefern Ort und Größe.
        if (atomic) {
            // Beta-Titel: systemBarsPadding, 12 dp oben, Text 40 sp Black, mittig
            Box(
                Modifier.fillMaxWidth().systemBarsPadding().padding(top = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(text = "STARTSEITE", color = Color.Transparent, fontSize = BETA_TITLE_SP.sp, fontWeight = FontWeight.Black)
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                    DotText("TrackLab", SolidColor(Color.Black), u * 15f, Modifier.offset(y = u * 22.5f))
                }
            }
            // Beta-Zahnrad: ⚙️ 44 sp, 16 dp Rand, unten mittig im System-Bereich
            Box(
                Modifier.align(Alignment.BottomCenter).systemBarsPadding(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(Modifier.gearSpin(gear).padding(16.dp)) {
                    Text(text = "⚙️", color = Color.Transparent, fontSize = BETA_GEAR_SP.sp)
                    Canvas(
                        Modifier.matchParentSize().circleTap(onOpenSettings) { minOf(it.width, it.height) / 2f }
                    ) { drawHalftoneGear(this) }
                }
            }
        }

        // ---------- Water: Titel exakt auf Beta-Position ----------
        if (!atomic) {
            Box(
                Modifier.fillMaxWidth().systemBarsPadding().padding(top = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(text = "STARTSEITE", color = Color.Transparent, fontSize = BETA_TITLE_SP.sp, fontWeight = FontWeight.Black)
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "TrackLab",
                        color = Color.Black,
                        fontSize = fs(163f),
                        letterSpacing = fs(11f),
                        fontFamily = fredoka,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.wrapContentSize(Alignment.Center, unbounded = true)
                    )
                }
            }
        }

        // ---------- Unten: Projektliste + Zahnrad ----------
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight / 2 + u * 100f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fb = 215f * u.toPx()
                        val ft = 100f * u.toPx()
                        val h = size.height
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                (ft / h).coerceIn(0f, 0.45f) to Color.Black,
                                (1f - fb / h).coerceIn(0.55f, 1f) to Color.Black,
                                1f to Color.Transparent,
                                startY = 0f,
                                endY = h
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .padding(horizontal = u * 56f),
                contentPadding = PaddingValues(top = u * 100f),
                verticalArrangement = Arrangement.spacedBy(u * 23f)
            ) {
                items(projects, key = { it.id }) { project ->
                    DesignCard(
                        modifier = Modifier
                            .animateItem()
                            .onGloballyPositioned { cardBounds[project.id] = it.positionInWindow() to it.size },
                        project = project,
                        editing = editingId == project.id,
                        atomic = atomic,
                        u = u,
                        font = if (atomic) spaceMono else fredokaBold,
                        textSize = fs(if (atomic) 56f else 75f),
                        onOpen = { onOpenProject(project.id) },
                        onStartEdit = { onEditingChange(project.id) },
                        onCommit = { newName ->
                            onEditingChange(null)
                            onRename(project.id, newName)
                        },
                        onCopyClick = { onCopyClick(project) },
                        onDeleteClick = {
                            if (hapticsOn) {
                                if (atomic) playDeleteAtomic(ctx) else playDeleteWater(ctx)
                            }
                            val b = cardBounds[project.id]
                            if (animationsOn && b != null) {
                                effects = effects + DeleteFxData(
                                    ++fxCounter, project, b.first.x - rootOrigin.x, b.first.y - rootOrigin.y, b.second.width, b.second.height
                                )
                            }
                            onDeleteClick(project)
                        },
                        onExportClick = { onExport(project.id) }
                    )
                }
                item { FlyingParrot(u * 300f, u * 215f) }
            }
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(u * 260f),
                contentAlignment = Alignment.Center
            ) {
                if (!atomic) Canvas(
                    Modifier
                        .size(u * 240f)
                        .gearSpin(gear)
                        .circleTap(onOpenSettings) { it.width / 2f * 0.96f }
                ) {
                    drawSketchGear(this)
                }
            }
        }

        // ---------- Atomic: Explosion (Punkte) + weißes Bild, über allem ----------
        if (atomic && blast) {
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
                val s = u.toPx()
                val cx = 609f * s
                val cy = 830f * s
                val b = boom.value
                if (b > 0f) {
                    val maxD = hypot(size.width, size.height)
                    for (sp in sparks) {
                        val dist = sp[3] * s + sp[1] * maxD * b
                        val col = when (sp[4].toInt()) {
                            0 -> AtomGrey
                            1 -> Color.Black
                            else -> Color(0xFFB4B4B4)
                        }
                        drawCircle(
                            col,
                            sp[2] * s * (1f - 0.6f * b),
                            Offset(cx + cos(sp[0]) * dist, cy + sin(sp[0]) * dist)
                        )
                    }
                }
                drawRect(Color.White.copy(alpha = whiteA.value))
            }
        }

        // ---------- Löschen-Effekt (Atomic: Dots, Water: Versinken) ----------
        effects.forEach { fx ->
            key(fx.id) {
                val done = { effects = effects.filter { it.id != fx.id } }
                if (atomic) AtomicBurst(fx, u, done)
                else WaterSink(fx, u, fredokaBold, fs(75f), done)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesignCard(
    modifier: Modifier = Modifier,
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
        modifier = modifier
            .fillMaxWidth()
            .height(u * 232f)
            .shadow(if (atomic) 8.dp else 14.dp, shape, ambientColor = glow, spotColor = glow)
            .background(Color.White, shape)
            .then(
                if (atomic) {
                    Modifier.drawBehind {
                        val s = u.toPx()
                        val rnd = java.util.Random(7)
                        repeat(800) {
                            val x = (45f + rnd.nextFloat() * (size.width / s - 90f)) * s
                            val y = (12f + rnd.nextFloat() * (size.height / s - 24f)) * s
                            drawCircle(Color(0x991F5F4F), 1.0f * s, Offset(x, y))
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
            if (atomic) AtomicFission(Modifier.clickable(onClick = onCopyClick).padding(6.dp))
            else Image(
                painter = painterResource(R.drawable.ic_copy),
                contentDescription = "Kopieren",
                colorFilter = ColorFilter.tint(Color.Black),
                modifier = Modifier.clickable(onClick = onCopyClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            if (atomic) AtomicWasteBarrel(Modifier.clickable(onClick = onDeleteClick).padding(4.dp))
            else Image(
                painter = painterResource(R.drawable.ic_trash),
                contentDescription = "Löschen",
                modifier = Modifier.clickable(onClick = onDeleteClick).padding(6.dp).size(28.dp)
            )
            Spacer(Modifier.width(4.dp))
            if (atomic) AtomicVault(Modifier.clickable(onClick = onExportClick).padding(3.dp))
            else Text(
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
    val W = w / 2f
    val H = h / 2f
    moveTo(cx, cy - H)
    cubicTo(cx + 0.04f * W, cy - 0.30f * H, cx + 0.30f * W, cy - 0.04f * H, cx + W, cy)
    cubicTo(cx + 0.30f * W, cy + 0.04f * H, cx + 0.04f * W, cy + 0.30f * H, cx, cy + H)
    cubicTo(cx - 0.04f * W, cy + 0.30f * H, cx - 0.30f * W, cy + 0.04f * H, cx - W, cy)
    cubicTo(cx - 0.30f * W, cy - 0.04f * H, cx - 0.04f * W, cy - 0.30f * H, cx, cy - H)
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

/** Atomic-Zahnrad aus dem Design-Bild: "x,y,Radius*10" je Punkt, um die Mitte zentriert (Bild-Pixel). Gesamtdurchmesser ~730. */
private const val GEAR_DOTS =
    "97,-358,62;115,-358,61;80,-357,61;-115,-357,58;-132,-343,61;-115,-343,62;-97,-343,62;80,-343,62;"+
    "96,-343,62;115,-343,62;132,-343,63;150,-343,62;167,-343,61;-149,-342,54;-168,-328,61;-149,-328,62;"+
    "-133,-328,62;-116,-328,62;-97,-328,62;-79,-328,62;80,-328,62;96,-328,62;115,-328,63;132,-328,63;"+
    "150,-328,63;166,-328,63;184,-328,63;63,-313,61;80,-313,61;96,-313,62;132,-313,61;150,-313,60;"+
    "167,-313,61;-187,-313,61;-169,-313,60;-149,-313,59;-133,-313,58;-115,-313,59;-97,-313,59;-79,-312,61;"+
    "115,-313,60;184,-313,62;-187,-298,61;-169,-298,61;-149,-298,61;-133,-298,61;-115,-298,61;-79,-298,61;"+
    "45,-298,62;63,-298,61;80,-298,61;96,-298,63;115,-298,63;132,-298,62;150,-298,61;167,-298,61;"+
    "-97,-298,59;-61,-297,60;10,-297,59;28,-297,60;182,-298,50;-8,-297,56;-25,-296,47;-187,-283,60;"+
    "-169,-283,59;-149,-283,61;-133,-283,60;-115,-283,60;-97,-283,59;-79,-283,61;-61,-283,59;-43,-283,60;"+
    "-26,-283,59;-8,-283,59;10,-283,60;28,-283,60;46,-283,61;63,-283,60;80,-283,60;96,-283,60;"+
    "115,-283,61;132,-283,61;150,-283,60;166,-283,60;-169,-268,59;-149,-268,61;-133,-268,61;-115,-268,60;"+
    "-97,-268,59;-79,-268,62;-61,-268,61;-43,-268,60;-26,-268,59;-8,-268,60;10,-268,60;28,-268,61;"+
    "45,-268,62;62,-268,61;80,-268,60;96,-268,60;115,-268,62;132,-268,62;150,-268,61;166,-268,60;"+
    "-169,-254,62;-149,-254,62;-133,-254,62;-116,-254,61;-97,-254,61;-79,-254,62;-61,-254,61;-43,-254,62;"+
    "-26,-254,62;-8,-254,62;10,-254,62;28,-254,62;46,-254,62;63,-254,62;80,-254,62;96,-254,63;"+
    "115,-254,63;132,-254,62;150,-254,62;166,-254,62;-169,-239,62;-149,-239,61;-133,-239,61;-116,-239,61;"+
    "-97,-239,61;-79,-239,61;-61,-239,60;-43,-239,61;-26,-239,61;-8,-239,61;10,-239,61;28,-239,62;"+
    "45,-239,62;63,-239,61;80,-239,61;96,-239,62;115,-239,62;132,-239,62;150,-239,61;166,-239,62;"+
    "184,-239,60;-187,-225,63;-169,-225,61;-149,-225,62;-133,-225,61;-115,-225,62;-97,-225,61;-79,-225,61;"+
    "-61,-225,61;-43,-225,61;-26,-225,62;-8,-225,61;10,-225,61;28,-225,62;46,-225,62;63,-225,61;"+
    "80,-225,61;96,-225,62;115,-225,63;132,-225,63;150,-225,62;167,-225,62;184,-225,62;201,-224,60;"+
    "-204,-210,60;-187,-210,59;-168,-210,59;-149,-210,60;-133,-210,59;-115,-210,59;-97,-210,59;-79,-210,59;"+
    "-61,-210,59;-43,-210,59;-26,-210,59;-8,-210,59;10,-210,59;28,-210,60;46,-210,60;63,-210,59;"+
    "79,-210,59;96,-210,61;115,-210,60;132,-210,61;150,-210,60;166,-210,60;184,-210,61;201,-210,59;"+
    "-221,-194,62;-204,-194,61;-187,-194,61;-168,-194,61;-149,-194,62;-133,-194,62;-115,-194,61;-97,-194,62;"+
    "-79,-194,62;-61,-194,61;-43,-194,62;-8,-194,61;10,-194,61;28,-194,61;46,-194,61;63,-194,62;"+
    "79,-194,61;96,-194,61;115,-194,62;132,-194,62;167,-194,62;184,-194,62;201,-194,62;306,-194,62;"+
    "-26,-194,61;150,-194,61;218,-194,60;323,-193,60;-308,-179,62;-187,-179,62;-168,-179,62;-133,-179,62;"+
    "-116,-179,61;-43,-178,62;-8,-178,61;10,-179,61;28,-179,62;46,-179,62;63,-179,62;80,-178,62;"+
    "96,-179,62;132,-179,62;149,-179,62;167,-179,62;184,-179,61;201,-178,62;218,-179,62;236,-179,63;"+
    "254,-179,61;271,-179,63;288,-179,63;-238,-178,61;-221,-178,61;-204,-178,61;-149,-178,60;-97,-178,60;"+
    "-79,-178,60;-61,-178,60;-26,-178,61;115,-178,61;305,-178,61;323,-178,61;338,-178,54;-326,-176,61;"+
    "-326,-162,61;-308,-162,61;-291,-162,60;-274,-162,60;-256,-162,61;-238,-162,61;-221,-162,60;-204,-162,60;"+
    "-187,-162,60;-168,-162,60;-149,-162,60;-133,-162,60;-115,-162,60;-97,-162,60;-79,-162,61;-61,-162,60;"+
    "-43,-162,60;-26,-162,60;-8,-162,61;10,-162,61;29,-162,60;46,-162,61;63,-162,60;79,-162,60;"+
    "96,-162,60;115,-162,61;132,-162,62;150,-162,61;167,-162,60;184,-162,61;201,-162,61;219,-162,60;"+
    "236,-162,61;254,-162,60;270,-162,60;288,-162,61;305,-162,61;323,-162,60;341,-162,61;-326,-147,62;"+
    "-308,-147,62;-291,-147,62;-274,-147,62;-256,-147,61;-238,-147,62;-221,-147,61;-204,-147,62;-187,-147,62;"+
    "-168,-147,62;-149,-147,62;-133,-147,62;-115,-147,62;-97,-147,61;-61,-147,62;-43,-147,62;80,-147,62;"+
    "97,-147,62;115,-147,63;132,-147,63;149,-147,62;167,-147,62;184,-147,63;201,-147,63;218,-147,62;"+
    "236,-147,62;254,-147,62;270,-147,62;288,-147,62;305,-147,63;323,-147,62;341,-147,63;-342,-146,56;"+
    "-79,-147,60;46,-146,62;63,-146,61;-343,-131,61;-326,-131,62;-308,-131,62;-291,-131,63;-274,-131,62;"+
    "-256,-131,62;-238,-131,63;-221,-131,62;-204,-131,62;-187,-131,62;-168,-131,62;-149,-131,62;-133,-131,62;"+
    "-115,-131,62;-97,-131,60;-79,-131,63;96,-131,62;115,-131,63;132,-131,63;150,-131,62;166,-131,63;"+
    "184,-131,63;201,-131,63;219,-131,62;236,-131,63;253,-131,61;270,-131,62;288,-131,62;305,-131,64;"+
    "323,-131,62;341,-131,63;359,-131,63;-308,-114,61;-274,-114,61;-238,-114,62;-204,-114,60;-115,-114,60;"+
    "-97,-114,62;132,-114,61;150,-114,62;166,-114,61;236,-114,63;253,-114,61;270,-114,61;288,-114,61;"+
    "305,-114,61;341,-114,62;-343,-114,60;-326,-114,61;-291,-114,61;-256,-114,60;-221,-114,61;-187,-114,61;"+
    "-168,-114,60;-149,-114,60;-133,-114,60;115,-114,62;184,-114,61;201,-114,61;218,-114,61;323,-114,62;"+
    "359,-114,62;-343,-99,59;-326,-99,60;-308,-99,60;-291,-99,61;-274,-99,60;-256,-99,60;-238,-99,61;"+
    "-221,-99,60;-204,-99,60;-187,-99,60;-169,-99,60;-149,-99,61;-133,-99,59;-115,-99,62;132,-99,60;"+
    "150,-99,60;166,-99,61;184,-99,60;201,-99,60;218,-99,61;236,-99,61;253,-99,61;270,-99,61;"+
    "288,-99,60;305,-99,60;323,-99,61;341,-99,60;359,-99,62;-359,-99,49;-343,-85,61;-326,-85,61;"+
    "-308,-85,61;-291,-85,61;-274,-85,61;-256,-85,61;-238,-85,63;-220,-85,61;-204,-85,61;-187,-85,61;"+
    "-168,-85,61;-149,-85,61;-132,-85,61;132,-85,63;150,-85,61;167,-85,61;184,-85,62;201,-85,62;"+
    "218,-85,62;236,-85,62;254,-85,61;270,-85,61;288,-85,61;305,-85,62;323,-85,61;341,-85,62;"+
    "-359,-85,54;-343,-70,62;-326,-70,60;-308,-70,60;-291,-70,60;-274,-71,60;-256,-70,60;-238,-70,60;"+
    "-221,-70,60;-204,-71,60;-187,-70,59;-169,-70,60;-149,-70,60;-132,-70,61;150,-70,60;166,-70,60;"+
    "184,-70,59;201,-70,60;218,-70,60;236,-70,61;253,-70,60;270,-70,60;288,-70,59;305,-70,61;"+
    "-308,-56,62;-291,-56,61;-274,-56,60;-256,-56,61;-238,-56,61;-221,-56,60;-204,-56,60;-187,-56,59;"+
    "-168,-56,59;-149,-56,61;150,-56,62;166,-56,60;184,-56,60;201,-56,60;218,-56,60;236,-56,61;"+
    "253,-56,61;270,-56,60;288,-56,61;305,-56,58;-291,-42,59;-274,-42,58;-256,-42,60;-238,-42,59;"+
    "-221,-42,59;-204,-42,58;-187,-42,58;-168,-42,58;-149,-41,60;166,-42,59;184,-42,59;201,-42,58;"+
    "218,-41,60;236,-42,59;253,-42,58;270,-42,59;288,-41,60;-291,-27,63;-274,-27,61;-256,-27,61;"+
    "-238,-27,62;-221,-27,62;-204,-27,61;-187,-27,60;-168,-27,61;-149,-27,62;166,-27,62;184,-27,63;"+
    "201,-27,63;218,-27,62;236,-27,63;254,-27,62;270,-27,62;288,-27,60;-291,-13,62;-274,-13,62;"+
    "-256,-13,61;-238,-13,61;-221,-13,60;-204,-13,59;-187,-13,61;-168,-13,61;-149,-13,61;167,-13,62;"+
    "184,-13,61;201,-13,62;218,-13,61;236,-13,62;254,-13,60;270,-13,62;288,-13,61;-291,4,63;"+
    "-273,4,62;-256,4,61;-238,4,61;-220,4,60;-204,4,62;-187,4,62;-168,4,62;-149,4,61;"+
    "166,4,62;184,4,61;201,4,62;218,4,61;236,4,62;254,4,60;271,4,61;288,4,62;"+
    "-291,20,64;167,19,62;-274,20,62;-256,20,61;-238,20,61;-221,20,63;-204,20,62;-187,20,61;"+
    "-168,20,61;-149,20,63;184,20,60;201,20,61;218,20,61;236,20,60;254,20,61;270,20,61;"+
    "288,20,61;305,20,59;-291,36,61;-274,36,60;-256,36,60;-238,36,61;-221,36,61;-204,36,61;"+
    "-187,36,60;-168,36,61;-149,36,62;167,36,60;184,36,62;201,36,60;219,36,61;236,36,61;"+
    "254,36,59;270,36,60;288,36,60;305,36,61;-291,53,60;-274,53,60;-256,53,59;-238,53,61;"+
    "-221,53,60;-204,53,60;-187,53,61;-168,53,59;-149,53,60;167,53,60;184,53,61;201,53,59;"+
    "219,53,60;236,53,61;254,53,60;271,53,60;288,53,60;305,53,60;-274,69,61;-256,69,61;"+
    "-238,69,62;-221,69,62;-204,69,61;-187,69,61;-168,69,62;-149,69,62;150,69,62;166,69,62;"+
    "184,69,63;201,69,62;219,69,62;236,69,62;253,69,62;270,69,62;288,69,61;305,69,62;"+
    "323,69,63;341,69,62;-291,69,61;-308,85,62;-291,85,62;-274,85,62;-256,85,61;-238,85,62;"+
    "-221,85,61;-204,85,61;-149,85,61;-132,85,62;167,85,61;184,85,62;201,85,62;236,85,62;"+
    "254,85,61;270,85,61;305,85,62;341,85,62;359,85,63;288,85,60;-326,86,61;-187,85,59;"+
    "-168,85,59;150,85,59;218,85,59;323,85,59;-343,101,62;-326,101,60;-274,101,61;-203,101,61;"+
    "-187,101,59;-115,101,62;132,101,62;150,101,60;166,101,61;219,101,60;-308,101,59;-291,101,58;"+
    "-256,101,58;-238,101,59;-221,101,58;-168,101,59;-149,101,59;-132,101,59;184,101,59;201,101,59;"+
    "236,101,59;254,101,58;271,101,59;288,101,58;306,101,59;323,101,59;341,101,60;359,101,60;"+
    "-343,117,63;-326,117,62;-308,117,63;-291,117,62;-274,117,63;-256,117,62;-238,117,63;-221,117,62;"+
    "-204,117,62;-187,117,62;-168,117,63;-149,117,63;-133,117,63;-115,117,63;-97,117,62;115,117,62;"+
    "132,117,64;149,117,62;167,117,62;184,117,62;201,117,63;218,117,62;236,117,62;254,117,62;"+
    "271,117,62;288,117,63;305,117,62;323,117,63;341,117,64;359,117,63;-343,135,61;-326,135,62;"+
    "-308,135,62;-291,135,62;-274,135,62;-256,135,62;-238,135,62;-221,135,62;-204,135,61;-187,135,61;"+
    "-169,135,62;-149,135,61;-133,135,62;-115,135,62;-97,135,61;-79,135,63;96,135,62;115,135,63;"+
    "132,135,62;150,135,62;166,135,62;184,135,62;201,135,62;219,135,61;236,135,62;253,135,61;"+
    "271,135,61;288,135,62;305,135,63;323,135,62;341,135,62;358,135,55;80,136,60;-326,153,60;"+
    "-308,153,61;-291,153,61;-274,153,60;-256,153,61;-238,153,61;-221,153,61;-204,153,61;-187,153,60;"+
    "-169,153,60;-149,153,61;-133,153,61;-115,153,61;-97,153,61;-79,153,60;-61,153,60;-43,153,62;"+
    "-26,153,61;46,153,61;63,153,61;79,153,60;96,153,61;115,153,60;132,153,62;149,153,61;"+
    "166,153,61;184,153,61;201,153,60;218,153,61;236,153,61;253,153,60;270,153,61;288,153,60;"+
    "305,153,60;323,153,60;341,153,61;-326,168,61;-308,168,60;-291,168,60;-274,168,60;-256,168,59;"+
    "-238,168,61;-221,168,60;-204,168,59;-187,168,58;-168,168,59;-149,168,59;-133,168,59;-115,168,59;"+
    "-97,168,59;-79,168,59;-61,168,59;-43,168,61;-26,168,60;-8,168,60;9,168,60;28,168,60;"+
    "46,168,60;63,168,59;80,168,59;96,168,60;115,168,61;132,168,61;150,168,59;166,168,60;"+
    "184,168,61;201,168,60;218,168,60;236,168,61;253,168,60;270,168,60;288,168,61;305,168,61;"+
    "323,168,61;341,168,62;-326,183,61;-308,183,60;-291,183,61;-274,183,60;-256,183,60;-238,183,61;"+
    "-221,183,61;-204,183,60;-187,183,60;-169,183,60;-149,183,61;-133,183,61;-116,183,61;-97,183,61;"+
    "-79,183,60;-61,183,60;-43,183,60;-26,183,61;-8,183,60;9,183,60;28,183,61;45,183,61;"+
    "63,183,61;79,183,60;96,183,61;115,183,60;132,183,61;150,183,61;166,183,60;184,183,60;"+
    "201,183,60;218,183,61;236,183,62;323,183,61;-308,198,62;-291,198,61;-221,197,60;-204,197,60;"+
    "-187,197,60;-168,197,60;-149,197,59;-132,197,60;-116,197,60;-97,197,60;-79,197,59;-61,197,60;"+
    "-43,197,61;-26,197,59;-8,197,59;10,197,59;28,197,59;46,197,60;63,197,59;80,197,59;"+
    "97,197,59;115,197,60;132,197,62;150,197,60;167,197,60;184,197,59;201,197,61;218,197,60;"+
    "-204,211,62;-187,211,61;-168,211,62;-149,211,62;-132,211,62;-115,211,61;-97,211,61;-79,211,61;"+
    "-61,211,61;-43,211,63;-26,211,61;-8,211,61;10,211,62;28,211,61;46,211,62;63,211,61;"+
    "80,211,62;96,211,62;115,211,61;132,211,63;150,211,62;167,211,62;184,211,62;201,211,63;"+
    "-187,225,61;-168,225,59;-149,225,59;-132,225,59;-115,225,59;-97,225,58;-79,225,59;-61,225,59;"+
    "-43,225,60;-26,225,58;-8,225,58;10,225,58;28,225,58;46,225,59;63,225,59;79,225,58;"+
    "97,225,59;115,225,58;132,225,60;150,225,59;167,225,59;184,225,59;201,225,59;-168,239,62;"+
    "-149,239,61;-132,239,62;-97,239,60;-79,239,62;-61,239,61;-43,239,62;-26,239,61;-8,239,61;"+
    "28,239,61;46,239,61;63,239,62;96,239,62;115,239,62;132,239,62;150,239,61;167,239,62;"+
    "-115,240,60;10,240,61;80,240,60;184,240,60;-168,254,60;-149,253,58;-133,254,60;-97,253,58;"+
    "-79,253,59;-61,254,59;-43,253,59;-26,253,59;-8,254,60;10,253,58;28,253,58;46,253,59;"+
    "63,254,61;80,254,60;96,254,61;115,254,61;132,254,61;167,253,58;-115,253,59;150,253,58;"+
    "184,254,60;-149,268,62;-133,268,61;-115,268,61;-97,268,61;-79,268,62;-61,268,61;-43,268,62;"+
    "-26,268,61;-8,268,61;10,268,61;28,268,62;46,268,61;63,268,62;80,268,61;96,268,62;"+
    "115,268,62;132,268,63;150,268,62;167,268,61;184,268,62;-149,282,62;-132,282,61;-116,282,61;"+
    "-97,282,59;-79,282,62;-61,282,59;-43,282,61;-26,282,60;-8,282,61;10,282,60;28,282,60;"+
    "46,282,61;63,282,62;80,282,60;97,282,61;115,282,62;132,282,63;150,282,61;167,282,60;"+
    "184,282,61;-168,298,62;-97,298,62;-43,298,61;29,298,61;97,298,62;150,298,62;167,298,61;"+
    "-149,298,60;-132,298,60;-115,298,60;-79,298,60;-61,298,60;-26,298,61;-8,298,62;10,298,60;"+
    "46,298,61;63,298,60;80,298,60;115,298,61;132,298,61;184,298,60;201,298,61;-168,313,62;"+
    "-149,313,62;-133,313,62;-116,313,62;-97,313,62;-79,313,63;-61,313,61;79,313,63;96,313,62;"+
    "115,313,63;132,313,63;150,313,61;166,313,62;184,313,62;201,313,63;97,328,62;166,328,61;"+
    "115,328,61;150,328,61;184,328,61;-168,328,59;-150,328,59;-133,328,59;-116,328,59;-97,328,59;"+
    "-79,328,59;-61,328,58;132,328,60;-149,343,63;-132,343,62;-116,343,62;-97,343,62;-79,343,62;"+
    "-61,343,62;96,343,64;115,343,64;132,343,63;150,343,63;166,343,63;-115,358,62;-97,358,63;"+
    "-79,358,64;115,358,64;132,358,64"

private const val GEAR_DIAMETER = 730f

private val gearDots: List<FloatArray> by lazy {
    GEAR_DOTS.split(";").filter { it.isNotBlank() }.map { p ->
        p.split(",").map { it.toFloat() }.toFloatArray()
    }
}

/** Atomic: Zahnrad aus dem Design-Bild; Größe = Beta-Zahnrad (kleinere Seite des ⚙️-Textfelds). */
private fun drawHalftoneGear(scope: DrawScope) = with(scope) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val k = minOf(size.width, size.height) / GEAR_DIAMETER
    for (p in gearDots) {
        drawCircle(Color.Black, p[2] / 10f * k, Offset(cx + p[0] * k, cy + p[1] * k))
    }
}

/** Water: handgezeichnetes Zahnrad, schwarze Linie. */
private fun drawSketchGear(scope: DrawScope) = with(scope) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.width / 2f * 0.96f
    val sw = size.width * 0.034f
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
