package com.example.audiomix.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audiomix.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * Freie Zeile am Ende der Projektliste: Der Papagei fliegt von links nach rechts,
 * wird an beiden Enden kleiner und blasser (weit in der Ferne) und taucht nach einer Pause links wieder auf.
 */
@Composable
fun FlyingParrot(rowHeight: Dp) {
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
    val flight = 0.78f // danach Pause (ca. 3 Sekunden)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(rowHeight)) {
        val birdH = rowHeight * 0.9f
        val birdW = birdH * 0.82f
        val travel = maxWidth - birdW

        val f = if (animationsOn) t / flight else 0.5f
        if (!animationsOn || t < flight) {
            val edge = 0.2f
            val fade = minOf(f / edge, (1f - f) / edge, 1f).coerceIn(0f, 1f)
            val scale = 0.3f + 0.7f * fade
            val phase = (f * 2f * PI * 3f).toFloat()
            Image(
                painter = painterResource(R.drawable.parrot_fly),
                contentDescription = null,
                modifier = Modifier
                    .offset(x = travel * f, y = (rowHeight - birdH) / 2 + rowHeight * 0.06f * sin(phase))
                    .size(width = birdW, height = birdH)
                    .graphicsLayer(
                        alpha = fade,
                        scaleX = scale,
                        scaleY = scale,
                        rotationZ = 3f * sin(phase)
                    )
            )
        }
    }
}
