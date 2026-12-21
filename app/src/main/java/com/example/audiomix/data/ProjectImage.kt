package com.example.audiomix.data

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import com.example.audiomix.R
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.concurrent.thread
import kotlin.math.ceil

/** Speichert das ganze Projekt (1/1-Ansicht, alle Zeilen) als ein langes PNG in Downloads. */
object ProjectImage {
    private const val BAR = 31f
    private const val ROW = 84f
    private const val LEFT = 72f
    private const val TOP = 88f // Name (48) + Taktzahlen (40)
    @Volatile private var busy = false

    fun export(context: Context, projectId: String) {
        if (busy) return
        busy = true
        val app = context.applicationContext
        val ui = Handler(Looper.getMainLooper())
        fun toast(t: String) = ui.post { Toast.makeText(app, t, Toast.LENGTH_LONG).show() }
        toast("Projektbild wird erstellt …")
        thread {
            try {
                val project = ProjectRepository(app).get(projectId)!!
                val name = project.name.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".png"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = app.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
                try {
                    resolver.openOutputStream(uri)!!.buffered().use { render(app, project, it) }
                    resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                } catch (e: Throwable) {
                    resolver.delete(uri, null, null)
                    throw e
                }
                toast("Gespeichert in Downloads: $name")
            } catch (e: Throwable) {
                toast("Bild konnte nicht gespeichert werden")
            } finally {
                busy = false
            }
        }
    }

    private fun chunk(out: OutputStream, type: String, data: ByteArray, len: Int = data.size) {
        val d = DataOutputStream(out)
        val t = type.toByteArray()
        d.writeInt(len)
        d.write(t)
        d.write(data, 0, len)
        d.writeInt(CRC32().apply { update(t); update(data, 0, len) }.value.toInt())
        d.flush()
    }

    /** PNG wird streifenweise geschrieben, damit auch riesige Bilder in den Speicher passen. */
    private fun render(context: Context, project: Project, out: OutputStream) {
        val bars = maxOf(4, ceil(project.tracks.maxOfOrNull { it.extentEnd } ?: 0.0).toInt())
        val wDp = LEFT + bars * BAR + 16f
        val hDp = TOP + maxOf(1, project.tracks.size) * ROW + 8f
        // So scharf wie möglich: max. 8-fach, 32000 px Breite, 100 Megapixel
        val s = minOf(8f, 32000f / wDp, kotlin.math.sqrt(100_000_000f / (wDp * hDp)))
        val w = (wDp * s).toInt()
        val h = (hDp * s).toInt()

        out.write(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))
        val head = ByteArrayOutputStream()
        DataOutputStream(head).apply { writeInt(w); writeInt(h); write(byteArrayOf(8, 2, 0, 0, 0)) }
        chunk(out, "IHDR", head.toByteArray())

        val idat = object : OutputStream() {
            val buf = ByteArray(65536)
            var n = 0
            override fun write(b: Int) { buf[n++] = b.toByte(); if (n == buf.size) emit() }
            fun emit() { if (n > 0) chunk(out, "IDAT", buf, n); n = 0 }
        }
        val deflater = Deflater(6)
        val zip = DeflaterOutputStream(idat, deflater, 65536)

        val band = Bitmap.createBitmap(w, 128, Bitmap.Config.ARGB_8888)
        val px = IntArray(w)
        val line = ByteArray(1 + w * 3)
        val painter = Painter(context, project, bars, wDp, hDp)
        var y = 0
        while (y < h) {
            val canvas = Canvas(band)
            canvas.translate(0f, -y.toFloat())
            canvas.scale(s, s)
            painter.draw(canvas)
            for (row in 0 until minOf(128, h - y)) {
                band.getPixels(px, 0, w, 0, row, w, 1)
                line[0] = 1 // PNG-Filter "Sub": kleinere Datei
                var pr = 0; var pg = 0; var pb = 0
                for (x in 0 until w) {
                    val r = px[x] shr 16 and 255
                    val g = px[x] shr 8 and 255
                    val b = px[x] and 255
                    line[1 + x * 3] = (r - pr).toByte()
                    line[2 + x * 3] = (g - pg).toByte()
                    line[3 + x * 3] = (b - pb).toByte()
                    pr = r; pg = g; pb = b
                }
                zip.write(line)
            }
            y += 128
        }
        zip.finish()
        deflater.end()
        idat.emit()
        chunk(out, "IEND", ByteArray(0))
        band.recycle()
    }

    private class Painter(
        val context: Context,
        val project: Project,
        val bars: Int,
        val wDp: Float,
        val hDp: Float
    ) {
        private val dark = SettingsStore(context).darkMode
        private val bg = if (dark) 0xFF1E1E1E.toInt() else Color.WHITE
        private val fg = if (dark) Color.WHITE else Color.BLACK
        private val grid = if (dark) 0xFF77777C.toInt() else 0xFF8E8E93.toInt()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val peaks = project.tracks.flatMap { it.clips }.mapNotNull { it.sourceFile }.distinct()
            .associateWith { AudioFiles.loadPeaks(context, project.id, it) }
        private val drum = context.getDrawable(R.drawable.ic_drum)!!
        private val keys = context.getDrawable(R.drawable.ic_keyboard)!!

        private fun x(bar: Double) = (LEFT + bar * BAR).toFloat()

        private fun fill(color: Int, alpha: Float = 1f) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            paint.alpha = (alpha * 255).toInt()
        }

        fun draw(c: Canvas) {
            c.drawColor(bg)
            fill(fg)
            paint.textSize = 24f
            paint.typeface = Typeface.DEFAULT_BOLD
            c.drawText(project.name, 16f, 34f, paint)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 12f
            for (i in 0..bars) {
                fill(grid, 0.55f)
                c.drawRect(x(i.toDouble()), TOP - 16f, x(i.toDouble()) + 1f, hDp - 8f, paint)
                fill(fg)
                if (i < bars) c.drawText((i + 1).toString(), x(i.toDouble()) + 4f, TOP - 20f, paint)
            }
            project.tracks.forEachIndexed { r, t ->
                val y = TOP + r * ROW
                badge(c, t, y + ROW / 2f)
                val tempo = t.tempo(project.bpm)
                t.clips.forEach { clip(c, t, it, y + 6f, tempo) }
            }
        }

        private fun badge(c: Canvas, t: Track, cy: Float) {
            fill(
                when {
                    t.muted -> 0xFF9E9E9E.toInt()
                    t.type == TrackType.AUDIO -> 0xFFFFE600.toInt()
                    t.type == TrackType.EFFECT -> 0xFFE6208F.toInt()
                    else -> 0xFF00FFF0.toInt()
                }
            )
            c.drawCircle(LEFT / 2f, cy, 25f, paint)
            fill(Color.WHITE)
            c.drawCircle(LEFT / 2f, cy, 21f, paint)
            if (t.type == TrackType.AUDIO) {
                fill(Color.BLACK, if (t.muted) 0.4f else 1f)
                paint.textSize = 22f
                c.drawText("📁", LEFT / 2f - 13f, cy + 8f, paint)
                paint.textSize = 12f
            } else {
                val icon = if (t.type == TrackType.EFFECT) drum else keys
                icon.setBounds((LEFT / 2f - 14f).toInt(), (cy - 14f).toInt(), (LEFT / 2f + 14f).toInt(), (cy + 14f).toInt())
                icon.colorFilter = if (t.muted) ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) else null
                icon.draw(c)
            }
        }

        private fun clip(c: Canvas, t: Track, clip: Clip, top: Float, tempo: Double) {
            val gray = t.muted || clip.muted
            val base = when {
                gray -> 0xFFBDBDBD.toInt()
                t.type == TrackType.AUDIO -> 0xFFE8C14B.toInt()
                t.type == TrackType.EFFECT -> 0xFFFF7F9C.toInt()
                else -> 0xFF62A5FF.toInt()
            }
            val detail = when {
                gray -> 0xFF757575.toInt()
                t.type == TrackType.AUDIO -> 0xFF7A5C10.toInt()
                t.type == TrackType.EFFECT -> 0xFF9E1B55.toInt()
                else -> 0xFF1F4FA8.toInt()
            }
            val clipH = ROW - 12f
            val lanes = maxOf(1, Sounds.laneCount(t.type, clip.instrument))
            val tiles = clip.tiles()
            tiles.forEachIndexed { idx, tile ->
                val fade = if (idx == 0) 1f else 0.5f
                val left = x(tile.startBar)
                // Kopien stoßen ohne Lücke an (Mini-Überlappung gegen Haarlinien), Ecken bleiben rund
                val overlap = if (idx < tiles.lastIndex) 0.5f else 0f
                val right = left + maxOf((tile.lengthBar * BAR).toFloat(), 1f) + overlap
                // Deckend gemischt, damit keine Rasterlinie als Trennstrich durchscheint
                fill(androidx.core.graphics.ColorUtils.blendARGB(bg, base, fade))
                c.drawRoundRect(left, top, right, top + clipH, 8f, 8f, paint)
                fill(detail, fade)
                if (t.type != TrackType.AUDIO) {
                    val cellBars = 1.0 / (PATTERN_RES * tile.stretch)
                    val bandH = (clipH - 16f) / lanes
                    val tw = maxOf(0.6f, (cellBars * BAR).toFloat() * 0.7f)
                    for (code in tile.pattern) {
                        val lane = code / CELL_BASE
                        if (clip.instrument == 0 && lane >= lanes) continue
                        val pos = tile.startBar + (code % CELL_BASE) * cellBars
                        if (pos >= tile.endBar - 1e-9) continue
                        val row = Sounds.rowOfLane(t.type, lane, clip.instrument)
                        if (row < 0) continue
                        val ny = top + 8f + row * bandH + bandH * 0.15f
                        c.drawRect(x(pos), ny, x(pos) + tw, ny + bandH * 0.7f, paint)
                    }
                } else {
                    val data = tile.sourceFile?.let { peaks[it] } ?: return@forEachIndexed
                    val speed = tile.speed(tempo)
                    val cy = top + clipH / 2f
                    var px = left
                    while (px < right) {
                        val sec = (tile.offsetBar + (px - left) / BAR) * (240.0 / project.bpm) * speed
                        val i = (sec * AudioImport.PEAKS_PER_SECOND).toInt()
                        if (i >= 0 && i < data.size) {
                            val half = maxOf(1f, (data[i].toInt() and 255) / 255f * clipH / 2f * 0.9f)
                            c.drawRect(px, cy - half, minOf(px + 0.7f, right), cy + half, paint)
                        }
                        px += 1f
                    }
                }
            }
            // Ein-/Ausblenden wie in der App
            val gl = x(clip.startBar)
            val gr = x(clip.endBar)
            val clear = bg and 0x00FFFFFF
            val wash = clear or (0xEB shl 24)
            listOf(clip.fadeIn to true, clip.fadeOut to false).forEach { (len, isIn) ->
                if (len <= 0.0) return@forEach
                val a = if (isIn) gl else gr - (len * BAR).toFloat()
                val b = a + (len * BAR).toFloat()
                fill(Color.BLACK)
                paint.shader = LinearGradient(
                    a, 0f, b, 0f, if (isIn) wash else clear, if (isIn) clear else wash, Shader.TileMode.CLAMP
                )
                c.drawRect(a, top, b, top + clipH, paint)
                paint.shader = null
            }
        }
    }
}
