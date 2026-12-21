package com.example.audiomix.ui

import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp

/** Punktschrift im Stil der "Startseite"-Überschrift (Atomic). Zeilen 0-6 = Körper, 7-8 = Unterlängen. */
private val GLYPHS: Map<Char, List<String>> = mapOf(
    'E' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"),
    'T' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."),
    'L' to listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"),
    'b' to listOf("#....", "#....", "####.", "#...#", "#...#", "#...#", "####."),
    'F' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#...."),
    'D' to listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
    'B' to listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."),
    'i' to listOf("#", "", "#", "#", "#", "#", "#"),
    'l' to listOf("##", "##", "##", "##", "##", "##", "##"),
    't' to listOf(".#.", ".#.", "###", ".#.", ".#.", ".#.", "..#"),
    'S' to listOf(".####", "#....", "#....", ".###.", "....#", "....#", "####."),
    'n' to listOf("", "", "#.##.", "##..#", "#...#", "#...#", "#...#"),
    's' to listOf("", "", ".####", "#....", ".###.", "....#", "####."),
    'u' to listOf("", "", "#...#", "#...#", "#...#", "#..##", ".##.#"),
    'g' to listOf("", "", ".####", "#...#", "#...#", ".####", "....#", "....#", ".###."),
    'e' to listOf("", "", ".###.", "#...#", "#####", "#....", ".####"),
    'a' to listOf("", "", ".###.", "....#", ".####", "#...#", ".####"),
    'r' to listOf("", "", "#.##.", "##..#", "#....", "#....", "#...."),
    'k' to listOf("#....", "#....", "#...#", "#..#.", "###..", "#..#.", "#...#"),
    'm' to listOf("", "", ".#####.", "#..#..#", "#..#..#", "#..#..#", "#..#..#"),
    'o' to listOf("", "", ".###.", "#...#", "#...#", "#...#", ".###."),
    'd' to listOf("....#", "....#", ".####", "#...#", "#...#", "#...#", ".####"),
    'c' to listOf("", "", ".####", "#....", "#....", "#....", ".####"),
    'p' to listOf("", "", "####.", "#...#", "#...#", "####.", "#....", "#....", "#...."),
    '?' to listOf(".###.", "#...#", "....#", "...#.", "..#..", "", "..#.."),
    ' ' to listOf("", "", "")
)

private fun glyphWidth(g: List<String>): Int = if (g.all { it.isEmpty() }) 3 else g.maxOf { it.length }

/** Anzahl Punkt-Spalten eines Textes (für automatische Größe). */
fun dotColumns(text: String): Int =
    text.sumOf { glyphWidth(GLYPHS[it] ?: GLYPHS[' ']!!) } + (text.length - 1).coerceAtLeast(0)

@Composable
fun DotText(text: String, brush: Brush, pitch: Dp, modifier: Modifier = Modifier) {
    val cols = dotColumns(text)
    // Eigene Ebene: die Punkte werden einmal gezeichnet und beim Scrollen nur verschoben
    Canvas(modifier.then(Modifier.size(pitch * cols, pitch * 9)).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val p = pitch.toPx()
        var x = 0
        for (ch in text) {
            val g = GLYPHS[ch] ?: GLYPHS[' ']!!
            for ((row, line) in g.withIndex()) {
                for ((col, c) in line.withIndex()) {
                    if (c == '#') {
                        drawCircle(brush, p * 0.48f, Offset((x + col + 0.5f) * p, (row + 0.5f) * p))
                    }
                }
            }
            x += glyphWidth(g) + 1
        }
    }
}
