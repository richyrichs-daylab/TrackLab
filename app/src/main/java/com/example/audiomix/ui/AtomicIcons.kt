package com.example.audiomix.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.random.Random
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.hypot
import kotlin.math.sqrt
import androidx.compose.ui.unit.dp

/** Schrift der Projekt-Seite: null = Standard, im Atomic-Design Space Mono. */
val LocalAppFont = staticCompositionLocalOf<FontFamily?> { null }

/** Einstellungen "haptisches Feedback" und "Animationen". */
val LocalHapticsOn = staticCompositionLocalOf { true }
val LocalAnimationsOn = staticCompositionLocalOf { true }

/** Beta-Größen (fehlten im Projekt): Titel 40 sp, Zahnrad 44 sp. */
const val BETA_TITLE_SP = 40
const val BETA_GEAR_SP = 44

/** Atomic-Papierkorb aus dem Design-Bild: "x,y,Radius*10" je Punkt, um die Mitte zentriert (Bild-Pixel, Höhe ~95). */
private const val TRASH_DOTS =
    "-8.8,-47.5,5;-3.8,-47.5,6;1.2,-47.5,6;6.2,-47.5,7;11.2,-47.5,6;-13.8,-42.5,8;-8.8,-42.5,9;-3.8,-42.5,10;1.2,-42.5,10;6.2,-42.5,12;11.2,-42.5,13;-13.8,-37.5,9;" +
    "-8.8,-37.5,7;6.2,-37.5,7;11.2,-37.5,13;-33.8,-32.5,6;-28.8,-32.5,7;-23.8,-32.5,9;-18.8,-32.5,10;-13.8,-32.5,11;-8.8,-32.5,12;-3.8,-32.5,12;1.2,-32.5,12;6.2,-32.5,14;" +
    "11.2,-32.5,16;16.2,-32.5,15;21.2,-32.5,15;26.2,-32.5,15;31.2,-32.5,9;-33.8,-27.5,7;-28.8,-27.5,8;-23.8,-27.5,10;-18.8,-27.5,11;-13.8,-27.5,12;-8.8,-27.5,14;-3.8,-27.5,15;" +
    "1.2,-27.5,15;6.2,-27.5,16;11.2,-27.5,17;16.2,-27.5,18;21.2,-27.5,18;26.2,-27.5,18;31.2,-27.5,18;-23.8,-22.5,5;-18.8,-22.5,6;-13.8,-22.5,6;-8.8,-22.5,7;-3.8,-22.5,7;" +
    "1.2,-22.5,7;6.2,-22.5,8;11.2,-22.5,8;16.2,-22.5,8;21.2,-22.5,8;26.2,-22.5,9;31.2,-22.5,7;-28.8,-17.5,6;-23.8,-17.5,6;-18.8,-17.5,7;-13.8,-17.5,8;-8.8,-17.5,8;" +
    "-3.8,-17.5,8;1.2,-17.5,8;6.2,-17.5,9;11.2,-17.5,9;16.2,-17.5,9;21.2,-17.5,10;26.2,-17.5,11;31.2,-17.5,9;-33.8,-12.5,5;-28.8,-12.5,12;-23.8,-12.5,13;-18.8,-12.5,14;" +
    "-13.8,-12.5,15;-8.8,-12.5,16;-3.8,-12.5,17;1.2,-12.5,17;6.2,-12.5,18;11.2,-12.5,19;16.2,-12.5,19;21.2,-12.5,20;26.2,-12.5,20;31.2,-12.5,12;-33.8,-7.5,5;-28.8,-7.5,13;" +
    "-23.8,-7.5,14;-18.8,-7.5,14;-13.8,-7.5,14;-8.8,-7.5,17;-3.8,-7.5,17;1.2,-7.5,16;6.2,-7.5,19;11.2,-7.5,18;16.2,-7.5,17;21.2,-7.5,20;26.2,-7.5,20;31.2,-7.5,12;" +
    "-33.8,-2.5,6;-28.8,-2.5,14;-23.8,-2.5,14;-13.8,-2.5,13;-8.8,-2.5,17;-3.8,-2.5,10;1.2,-2.5,8;6.2,-2.5,19;11.2,-2.5,18;21.2,-2.5,19;26.2,-2.5,20;31.2,-2.5,13;" +
    "-33.8,2.5,7;-28.8,2.5,15;-23.8,2.5,14;-13.8,2.5,13;-8.8,2.5,17;-3.8,2.5,10;1.2,2.5,9;6.2,2.5,20;11.2,2.5,19;21.2,2.5,19;26.2,2.5,20;31.2,2.5,13;" +
    "-33.8,7.5,7;-28.8,7.5,16;-23.8,7.5,15;-13.8,7.5,15;-8.8,7.5,19;-3.8,7.5,10;1.2,7.5,9;6.2,7.5,20;11.2,7.5,19;21.2,7.5,20;26.2,7.5,20;31.2,7.5,12;" +
    "-33.8,12.5,7;-28.8,12.5,17;-23.8,12.5,16;-13.8,12.5,15;-8.8,12.5,19;-3.8,12.5,10;1.2,12.5,9;6.2,12.5,20;11.2,12.5,19;21.2,12.5,20;26.2,12.5,20;31.2,12.5,12;" +
    "-33.8,17.5,7;-28.8,17.5,17;-23.8,17.5,16;-13.8,17.5,16;-8.8,17.5,20;-3.8,17.5,11;1.2,17.5,10;6.2,17.5,20;11.2,17.5,20;21.2,17.5,20;26.2,17.5,20;31.2,17.5,13;" +
    "-33.8,22.5,7;-28.8,22.5,17;-23.8,22.5,16;-13.8,22.5,17;-8.8,22.5,20;-3.8,22.5,12;1.2,22.5,11;6.2,22.5,20;11.2,22.5,20;21.2,22.5,20;26.2,22.5,20;31.2,22.5,13;" +
    "-33.8,27.5,8;-28.8,27.5,19;-23.8,27.5,17;-13.8,27.5,17;-8.8,27.5,20;-3.8,27.5,12;1.2,27.5,11;6.2,27.5,20;11.2,27.5,20;21.2,27.5,20;26.2,27.5,20;31.2,27.5,12;" +
    "-33.8,32.5,9;-28.8,32.5,19;-23.8,32.5,19;-18.8,32.5,10;-13.8,32.5,19;-8.8,32.5,20;-3.8,32.5,12;1.2,32.5,11;6.2,32.5,20;11.2,32.5,20;16.2,32.5,10;21.2,32.5,20;" +
    "26.2,32.5,20;31.2,32.5,12;-33.8,37.5,9;-28.8,37.5,20;-23.8,37.5,20;-18.8,37.5,20;-13.8,37.5,20;-8.8,37.5,20;-3.8,37.5,20;1.2,37.5,20;6.2,37.5,20;11.2,37.5,20;" +
    "16.2,37.5,20;21.2,37.5,20;26.2,37.5,20;31.2,37.5,13;-33.8,42.5,6;-28.8,42.5,18;-23.8,42.5,20;-18.8,42.5,20;-13.8,42.5,20;-8.8,42.5,20;-3.8,42.5,20;1.2,42.5,20;" +
    "6.2,42.5,20;11.2,42.5,20;16.2,42.5,20;21.2,42.5,20;26.2,42.5,20;31.2,42.5,9;-23.8,47.5,7;-18.8,47.5,7;-13.8,47.5,7;-8.8,47.5,8;-3.8,47.5,7;1.2,47.5,7;" +
    "6.2,47.5,7;11.2,47.5,8;16.2,47.5,7;21.2,47.5,7;26.2,47.5,6;-11.2,-45.0,7;-6.2,-45.0,7;-1.2,-45.0,8;3.8,-45.0,9;8.8,-45.0,10;-16.2,-40.0,6;-11.2,-40.0,11;" +
    "-6.2,-40.0,7;-1.2,-40.0,8;3.8,-40.0,9;8.8,-40.0,14;13.8,-40.0,6;-16.2,-35.0,7;-11.2,-35.0,10;-1.2,-35.0,5;3.8,-35.0,6;8.8,-35.0,14;13.8,-35.0,8;18.8,-35.0,6;" +
    "23.8,-35.0,6;-31.2,-30.0,8;-26.2,-30.0,8;-21.2,-30.0,10;-16.2,-30.0,11;-11.2,-30.0,12;-6.2,-30.0,13;-1.2,-30.0,14;3.8,-30.0,15;8.8,-30.0,16;13.8,-30.0,17;18.8,-30.0,17;" +
    "23.8,-30.0,18;28.8,-30.0,17;33.8,-30.0,6;-31.2,-25.0,9;-26.2,-25.0,9;-21.2,-25.0,11;-16.2,-25.0,12;-11.2,-25.0,13;-6.2,-25.0,14;-1.2,-25.0,14;3.8,-25.0,14;8.8,-25.0,16;" +
    "13.8,-25.0,16;18.8,-25.0,16;23.8,-25.0,17;28.8,-25.0,18;33.8,-25.0,7;-31.2,-15.0,10;-26.2,-15.0,10;-21.2,-15.0,11;-16.2,-15.0,11;-11.2,-15.0,12;-6.2,-15.0,13;-1.2,-15.0,13;" +
    "3.8,-15.0,13;8.8,-15.0,14;13.8,-15.0,15;18.8,-15.0,15;23.8,-15.0,17;28.8,-15.0,16;-31.2,-10.0,11;-26.2,-10.0,13;-21.2,-10.0,14;-16.2,-10.0,15;-11.2,-10.0,16;-6.2,-10.0,17;" +
    "-1.2,-10.0,17;3.8,-10.0,18;8.8,-10.0,19;13.8,-10.0,19;18.8,-10.0,20;23.8,-10.0,20;28.8,-10.0,17;-31.2,-5.0,13;-26.2,-5.0,14;-21.2,-5.0,11;-16.2,-5.0,11;-11.2,-5.0,17;" +
    "-6.2,-5.0,17;-1.2,-5.0,11;3.8,-5.0,18;8.8,-5.0,19;13.8,-5.0,13;18.8,-5.0,15;23.8,-5.0,20;28.8,-5.0,18;-31.2,0.0,13;-26.2,0.0,15;-21.2,0.0,7;-16.2,0.0,8;" +
    "-11.2,0.0,17;-6.2,0.0,15;3.8,0.0,18;8.8,0.0,20;13.8,0.0,8;18.8,0.0,12;23.8,0.0,20;28.8,0.0,19;-31.2,5.0,14;-26.2,5.0,16;-21.2,5.0,7;-16.2,5.0,9;" +
    "-11.2,5.0,18;-6.2,5.0,15;3.8,5.0,19;8.8,5.0,20;13.8,5.0,9;18.8,5.0,13;23.8,5.0,20;28.8,5.0,19;-31.2,10.0,15;-26.2,10.0,17;-21.2,10.0,8;-16.2,10.0,10;" +
    "-11.2,10.0,19;-6.2,10.0,16;3.8,10.0,18;8.8,10.0,20;13.8,10.0,10;18.8,10.0,13;23.8,10.0,20;28.8,10.0,18;-31.2,15.0,16;-26.2,15.0,17;-21.2,15.0,8;-16.2,15.0,10;" +
    "-11.2,15.0,19;-6.2,15.0,16;3.8,15.0,19;8.8,15.0,20;13.8,15.0,10;18.8,15.0,13;23.8,15.0,20;28.8,15.0,19;-31.2,20.0,16;-26.2,20.0,18;-21.2,20.0,7;-16.2,20.0,10;" +
    "-11.2,20.0,20;-6.2,20.0,17;3.8,20.0,20;8.8,20.0,20;13.8,20.0,11;18.8,20.0,13;23.8,20.0,20;28.8,20.0,20;-31.2,25.0,16;-26.2,25.0,18;-21.2,25.0,8;-16.2,25.0,11;" +
    "-11.2,25.0,20;-6.2,25.0,17;3.8,25.0,20;8.8,25.0,20;13.8,25.0,11;18.8,25.0,14;23.8,25.0,20;28.8,25.0,20;-31.2,30.0,17;-26.2,30.0,19;-21.2,30.0,9;-16.2,30.0,11;" +
    "-11.2,30.0,20;-6.2,30.0,17;3.8,30.0,20;8.8,30.0,20;13.8,30.0,12;18.8,30.0,15;23.8,30.0,20;28.8,30.0,20;-31.2,35.0,17;-26.2,35.0,20;-21.2,35.0,18;-16.2,35.0,17;" +
    "-11.2,35.0,20;-6.2,35.0,20;-1.2,35.0,11;3.8,35.0,20;8.8,35.0,20;13.8,35.0,19;18.8,35.0,20;23.8,35.0,20;28.8,35.0,20;-31.2,40.0,18;-26.2,40.0,20;-21.2,40.0,20;" +
    "-16.2,40.0,20;-11.2,40.0,20;-6.2,40.0,20;-1.2,40.0,20;3.8,40.0,20;8.8,40.0,20;13.8,40.0,20;18.8,40.0,20;23.8,40.0,20;28.8,40.0,20;-31.2,45.0,10;-26.2,45.0,16;" +
    "-21.2,45.0,17;-16.2,45.0,17;-11.2,45.0,17;-6.2,45.0,18;-1.2,45.0,18;3.8,45.0,18;8.8,45.0,19;13.8,45.0,19;18.8,45.0,19;23.8,45.0,19;28.8,45.0,11;"

/** Atomic-Play-Ring aus dem Design-Bild: "x,y,Radius*10" je Punkt, um die Mitte zentriert (Durchmesser ~155). */
private const val RING_DOTS =
    "0,-76,23;-12,-75,23;12,-75,23;-24,-72,22;23,-72,23;-35,-68,23;34,-68,23;-3,-66,21;9,-66,21;-15,-65,21;20,-63,21;45,-61,24;" +
    "-45,-61,23;-26,-61,22;31,-59,21;-37,-55,21;-6,-57,12;6,-57,12;-54,-54,23;-18,-54,12;54,-54,24;17,-54,12;41,-52,22;-28,-49,12;" +
    "28,-49,12;-46,-48,22;-61,-45,23;61,-45,24;50,-44,22;-38,-42,12;38,-42,12;-54,-39,22;-68,-34,23;68,-34,25;57,-34,22;-46,-33,12;" +
    "46,-33,13;-60,-29,21;-72,-23,23;62,-23,22;72,-23,25;-52,-23,13;52,-23,13;-64,-18,22;-75,-12,23;65,-12,22;75,-12,25;-56,-12,13;" +
    "56,-12,13;-66,-6,22;-47,-6,5;-76,0,24;-57,-0,13;57,0,13;66,0,22;76,0,26;47,0,5;-66,6,23;-47,6,5;75,12,26;" +
    "-75,12,24;-56,12,13;56,12,13;65,12,22;46,12,6;-64,18,23;-44,17,6;-72,24,24;62,23,23;72,24,26;-52,23,14;42,23,6;" +
    "52,23,14;-60,29,22;-38,28,6;-68,34,25;-46,33,14;34,32,6;46,33,14;57,34,23;68,34,26;-30,37,6;-54,39,23;25,40,6;" +
    "-38,42,14;38,42,14;-61,45,25;-20,43,6;50,44,23;61,45,26;15,45,6;-46,48,23;-9,47,6;3,47,6;-28,49,14;28,49,14;" +
    "41,52,23;-54,54,26;54,54,27;-37,55,23;-18,54,14;18,54,14;-6,57,14;6,57,14;31,59,23;-26,61,24;-45,61,26;45,61,27;" +
    "20,63,23;-15,65,23;9,66,23;-3,66,24;-35,68,26;34,68,27;-23,72,26;23,72,26;-12,75,26;0,76,26;12,75,27;"

private fun parseDots(s: String): List<FloatArray> =
    s.split(";").filter { it.isNotBlank() }.map { p -> p.split(",").map { it.toFloat() }.toFloatArray() }

private val trashDots: List<FloatArray> by lazy { parseDots(TRASH_DOTS) }
private val ringDots: List<FloatArray> by lazy { parseDots(RING_DOTS) }

@Composable
fun AtomicTrash(modifier: Modifier = Modifier, color: Color = Color.Black) {
    Canvas(modifier.size(46.dp, 64.dp)) {
        val k = minOf(size.width / 72f, size.height / 100f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (p in trashDots) {
            drawCircle(color, p[2] / 10f * k, Offset(cx + p[0] * k, cy + p[1] * k))
        }
    }
}

/** Atomic-Play/Pause: Punktring + schwarzes Dreieck (Play) bzw. zwei Balken (Pause). */
@Composable
fun AtomicPlay(playing: Boolean, modifier: Modifier = Modifier, color: Color = Color.Black) {
    Canvas(modifier) {
        val k = minOf(size.width, size.height) / 165f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (p in ringDots) {
            drawCircle(color, p[2] / 10f * k, Offset(cx + p[0] * k, cy + p[1] * k))
        }
        if (playing) {
            drawRect(color, Offset(cx - 19f * k, cy - 23.5f * k), Size(13f * k, 47f * k))
            drawRect(color, Offset(cx + 6f * k, cy - 23.5f * k), Size(13f * k, 47f * k))
        } else {
            val path = Path().apply {
                moveTo(cx - 16f * k, cy - 23.5f * k)
                lineTo(cx - 16f * k, cy + 23.5f * k)
                lineTo(cx + 21f * k, cy)
                close()
            }
            drawPath(path, color)
        }
    }
}

/** Atomic-Atommüll-Container (Fass aus Rasterpunkten + Strahlungszeichen) für die Projektliste. */
@Composable
fun AtomicWasteBarrel(modifier: Modifier = Modifier, color: Color = Color.Black) {
    Canvas(modifier.size(30.dp, 36.dp)) {
        val s = size.width / 12f
        val mid = size.width / 2f
        val cy0 = size.height * 0.53f
        val big = size.width * 0.26f
        val gap = big + s * 0.9f
        val rows = (size.height / s).toInt()
        val top = (size.height - rows * s) / 2f
        for (j in 0 until rows) {
            val y = top + (j + 0.5f) * s
            val rim = y < s * 1.3f || y > size.height - s * 1.3f
            for (i in 0 until 12) {
                val x = (i + 0.5f) * s
                if (hypot(x - mid, y - cy0) < gap) continue
                val t = (x - mid) / mid
                val shade = sqrt(1f - t * t * 0.85f)
                val r = s * 0.5f * (0.4f + 0.6f * shade) * (if (rim) 1f else 0.85f)
                drawCircle(color, r, Offset(x, y))
            }
        }
        val u = big / 5f
        drawCircle(color, u, Offset(mid, cy0))
        for (a in floatArrayOf(-120f, 0f, 120f)) {
            drawArc(
                color, a, 60f, false,
                Offset(mid - 3.5f * u, cy0 - 3.5f * u), Size(7f * u, 7f * u),
                style = Stroke(3f * u)
            )
        }
    }
}


/** Atomic-Duplizieren: Kernspaltung. Ein Neutron trifft den Kern, zwei Bruchstücke fliegen auseinander. */
@Composable
fun AtomicFission(modifier: Modifier = Modifier, color: Color = Color.Black) {
    Canvas(modifier.size(28.dp)) {
        val k = size.minDimension / 100f
        fun c(x: Float, y: Float) = Offset(x * k, y * k)
        // Neutron mit Punktspur
        drawCircle(color, 5f * k, c(8f, 50f))
        for (x in floatArrayOf(19f, 27f, 35f)) drawCircle(color, 2.2f * k, c(x, 50f))
        // Zwei Bruchstücke
        drawCircle(color, 18f * k, c(62f, 27f))
        drawCircle(color, 18f * k, c(62f, 73f))
        // Frei werdende Neutronen
        drawCircle(color, 4.5f * k, c(84f, 50f))
        drawCircle(color, 3.5f * k, c(95f, 50f))
        drawCircle(color, 3f * k, c(90f, 43f))
        drawCircle(color, 3f * k, c(90f, 57f))
    }
}

/** Atomic-Speichern: Atom (Kern + 3 Bahnen) im Tresor-Kreis mit Bolzen. */
@Composable
fun AtomicVault(modifier: Modifier = Modifier, color: Color = Color.Black) {
    Canvas(modifier.size(34.dp)) {
        val k = size.minDimension / 100f
        val cx = size.width / 2f
        val cy = size.height / 2f
        // Tresortür: dicker Ring + Bolzen
        drawCircle(color, 47f * k, Offset(cx, cy), style = Stroke(6f * k))
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0 + 22.5)
            drawCircle(
                color, 3.2f * k,
                Offset(cx + (38f * k) * Math.cos(a).toFloat(), cy + (38f * k) * Math.sin(a).toFloat())
            )
        }
        // Atom: drei Bahnen
        val rx = 29f * k
        val ry = 11f * k
        for (deg in floatArrayOf(0f, 60f, 120f)) {
            rotate(deg, Offset(cx, cy)) {
                drawOval(
                    color, Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f),
                    style = Stroke(3.4f * k)
                )
            }
        }
        drawCircle(color, 6.5f * k, Offset(cx, cy))
    }
}

/**
 * Atomic-Schalter: dreckiges Labor-Gelb mit Strahlungszeichen.
 * An = leuchtend gelb mit Schein, Aus = stumpf, dunkel und trüb.
 */
@Composable
fun AtomicRadToggle(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Canvas(modifier.size(52.dp).clickable { onChange(!on) }) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.38f
        val center = Offset(cx, cy)
        val yellow = if (on) Color(0xFFD9AE0B) else Color(0xFF6F6A44)
        val grime = Color(0xFF4A3A05)
        val sign = if (on) Color(0xFF1B1706) else Color(0xFF26231A)

        // Schein
        if (on) {
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x99E8C21A), Color(0x00E8C21A)),
                    center, size.minDimension * 0.5f
                ),
                size.minDimension * 0.5f, center
            )
        }
        // Scheibe + dunkler Rand
        drawCircle(yellow, r, center)
        drawCircle(Color(0xFF2B2406), r, center, style = Stroke(r * 0.09f))
        // Trefoil: drei Flügel, Kernscheibe, Kern
        val wing = Size(r * 1.7f, r * 1.7f)
        val wingTop = Offset(cx - r * 0.85f, cy - r * 0.85f)
        for (a in floatArrayOf(-120f, 0f, 120f)) {
            drawArc(sign, a, 60f, true, wingTop, wing)
        }
        drawCircle(yellow, r * 0.36f, center)
        drawCircle(sign, r * 0.22f, center)
        // Dreck: Flecken, Schlieren, abgeriebene Stellen (immer gleich verteilt)
        val rnd = Random(13)
        repeat(16) {
            val ang = rnd.nextDouble() * Math.PI * 2
            val dist = r * 0.95f * Math.sqrt(rnd.nextDouble()).toFloat()
            val p = Offset(cx + dist * Math.cos(ang).toFloat(), cy + dist * Math.sin(ang).toFloat())
            drawCircle(grime.copy(alpha = 0.18f + rnd.nextFloat() * 0.3f), r * (0.04f + rnd.nextFloat() * 0.13f), p)
        }
        repeat(5) {
            val x = cx + (rnd.nextFloat() * 1.5f - 0.75f) * r
            val y0 = cy - r * 0.9f + rnd.nextFloat() * r * 0.4f
            drawLine(
                grime.copy(alpha = 0.35f), Offset(x, y0), Offset(x + r * 0.03f, y0 + r * (0.3f + rnd.nextFloat() * 0.5f)),
                r * 0.05f, StrokeCap.Round
            )
        }
        drawCircle(grime.copy(alpha = 0.28f), r * 0.97f, center, style = Stroke(r * 0.12f))
    }
}
