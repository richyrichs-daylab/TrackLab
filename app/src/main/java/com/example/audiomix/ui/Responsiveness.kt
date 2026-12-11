package com.example.audiomix.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ZENTRALE Reaktionszeit für "schnelles Tippen" (in Millisekunden).
 * Bleibt der Finger so lange liegen, ohne sich zu bewegen, gilt das als Tippen.
 * Wird er früher losgelassen, gilt es sofort beim Loslassen. Wird er vorher bewegt, ist es ein Ziehen.
 */
const val RESPONSE_MS = 39L

/** An/Aus aus den Einstellungen ("schnelles Tippen"). */
val LocalFastTap = staticCompositionLocalOf { true }

private const val RESULT_UP = 0
private const val RESULT_MOVED = 1
private const val RESULT_CANCEL = 2

/** Wie detectTapGestures, nimmt das Tippen aber nach spätestens [RESPONSE_MS] an. */
suspend fun PointerInputScope.detectFastTap(onTap: (Offset) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val slop = viewConfiguration.touchSlop
        val result = withTimeoutOrNull(RESPONSE_MS) {
            var r = RESULT_CANCEL
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    r = RESULT_CANCEL
                    break
                }
                if (change.changedToUp()) {
                    change.consume()
                    r = RESULT_UP
                    break
                }
                if ((change.position - down.position).getDistance() > slop) {
                    r = RESULT_MOVED
                    break
                }
            }
            r
        }
        // null = Zeit abgelaufen, Finger liegt ruhig -> Tippen
        if (result == null || result == RESULT_UP) onTap(down.position)
    }
}

/** Klick, der bei eingeschaltetem "schnellen Tippen" nach [RESPONSE_MS] reagiert. */
fun Modifier.fastClickable(fast: Boolean, onClick: () -> Unit): Modifier =
    if (fast) pointerInput(onClick) { detectFastTap { onClick() } } else clickable(onClick = onClick)
