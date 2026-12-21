package com.example.audiomix.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audiomix.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Drehpunkt der Flügel (Schulter) im Bild, als Anteil von Breite und Höhe
private val ShoulderPivot = TransformOrigin(0.564f, 0.410f)

/**
 * Freie Zeile am Ende der Projektliste: Der Papagei fliegt mit Flügelschlag von links nach rechts,
 * wird an beiden Enden kleiner und blasser (weit in der Ferne) und taucht nach einer Pause links wieder auf.
 * [zoneHeight] ist der Flugbereich, [bottomPad] zusätzlicher Platz darunter (außerhalb des Nebels am Listenende).
 */
@Composable
fun FlyingParrot(zoneHeight: Dp, bottomPad: Dp = 0.dp) {
    val animationsOn = LocalAnimationsOn.current
    val transition = rememberInfiniteTransition(label = "parrot")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "parrotPhase"
    )
    val flap by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "parrotFlap"
    )
    val flight = 0.78f // danach Pause (ca. 3 Sekunden)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(zoneHeight + bottomPad)) {
        val birdH = zoneHeight * 0.9f
        val birdW = birdH * 0.824f
        val startX = birdW * 0.5f // Platz links für die hochgeschlagenen Flügel
        val travel = maxWidth - birdW - startX

        val f = if (animationsOn) t / flight else 0.5f
        if (!animationsOn || t < flight) {
            val edge = 0.2f
            val fade = minOf(f / edge, (1f - f) / edge, 1f).coerceIn(0f, 1f)
            val scale = 0.3f + 0.7f * fade
            val angle = if (animationsOn) -22f + 62f * flap else 10f
            // Sanfte Wellenbahn (2 Wellen pro Flug) + Neigung folgt der Bahn
            val ph = (f * 2f * PI * 2.0).toFloat()
            val wave = if (animationsOn) sin(ph) else 0f
            val tilt = if (animationsOn) 8f + 4f * cos(ph) else 0f

            Box(
                modifier = Modifier
                    .offset(
                        x = startX + travel * f,
                        y = (zoneHeight - birdH) / 2 - zoneHeight * 0.07f * wave
                    )
                    .size(width = birdW, height = birdH)
                    .graphicsLayer(alpha = fade, scaleX = scale, scaleY = scale, rotationZ = tilt)
            ) {
                // Flügel auf der abgewandten Seite (hinter dem Körper, etwas dunkler)
                Image(
                    painter = painterResource(R.drawable.parrot_wing),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color(0x55000000), BlendMode.SrcAtop),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(rotationZ = angle + 14f, transformOrigin = ShoulderPivot)
                )
                Image(
                    painter = painterResource(R.drawable.parrot_body),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
                // Flügel auf der zugewandten Seite (vor dem Körper)
                Image(
                    painter = painterResource(R.drawable.parrot_wing),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(rotationZ = angle, transformOrigin = ShoulderPivot)
                )
            }
        }
    }
}
