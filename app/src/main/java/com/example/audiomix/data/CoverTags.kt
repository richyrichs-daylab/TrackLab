package com.example.audiomix.data

import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

/** Bettet das Vorschaubild in MP3 (ID3), WAV (id3-Block) und Opus (Ogg-Kommentar) ein. */
object CoverTags {

    private fun be32(o: ByteArrayOutputStream, v: Int) {
        o.write((v ushr 24) and 0xFF); o.write((v ushr 16) and 0xFF); o.write((v ushr 8) and 0xFF); o.write(v and 0xFF)
    }

    private fun le32(o: ByteArrayOutputStream, v: Int) {
        o.write(v and 0xFF); o.write((v ushr 8) and 0xFF); o.write((v ushr 16) and 0xFF); o.write((v ushr 24) and 0xFF)
    }

    /** ID3v2.3-Tag mit dem Bild als Frontcover (für MP3 am Dateianfang, für WAV im id3-Block). */
    fun id3(jpeg: ByteArray): ByteArray {
        val frame = ByteArrayOutputStream()
        frame.write(0) // Zeichensatz ISO-8859-1
        frame.write("image/jpeg".toByteArray(Charsets.ISO_8859_1))
        frame.write(0)
        frame.write(3) // Frontcover
        frame.write(0) // keine Beschreibung
        frame.write(jpeg)
        val frameBody = frame.toByteArray()

        val frames = ByteArrayOutputStream()
        frames.write("APIC".toByteArray(Charsets.ISO_8859_1))
        be32(frames, frameBody.size)
        frames.write(0); frames.write(0)
        frames.write(frameBody)
        val all = frames.toByteArray()

        val tag = ByteArrayOutputStream()
        tag.write("ID3".toByteArray(Charsets.ISO_8859_1))
        tag.write(3); tag.write(0); tag.write(0)
        val n = all.size
        tag.write((n shr 21) and 0x7F); tag.write((n shr 14) and 0x7F); tag.write((n shr 7) and 0x7F); tag.write(n and 0x7F)
        tag.write(all)
        return tag.toByteArray()
    }

    /** WAV: der Tag als eigener Block "id3 " (mit Füllbyte auf gerade Länge). */
    fun wavChunk(tag: ByteArray): ByteArray {
        val o = ByteArrayOutputStream()
        o.write("id3 ".toByteArray(Charsets.ISO_8859_1))
        le32(o, tag.size)
        o.write(tag)
        if (tag.size % 2 == 1) o.write(0)
        return o.toByteArray()
    }

    // ---------- Opus (Ogg) ----------

    private val CRC = IntArray(256).also { t ->
        for (i in 0 until 256) {
            var r = i shl 24
            repeat(8) { r = if ((r and Int.MIN_VALUE) != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
            t[i] = r
        }
    }

    private fun crc(data: ByteArray): Int {
        var c = 0
        for (b in data) c = (c shl 8) xor CRC[((c ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
        return c
    }

    private class Page(val type: Int, val gran: ByteArray, val serial: ByteArray, val lacing: ByteArray, val body: ByteArray)

    private fun ser(p: Page, seq: Int): ByteArray = ser(p.type, p.gran, p.serial, seq, p.lacing, p.body)

    private fun ser(type: Int, gran: ByteArray, serial: ByteArray, seq: Int, lacing: ByteArray, body: ByteArray): ByteArray {
        val b = ByteArray(27 + lacing.size + body.size)
        b[0] = 'O'.code.toByte(); b[1] = 'g'.code.toByte(); b[2] = 'g'.code.toByte(); b[3] = 'S'.code.toByte()
        b[4] = 0
        b[5] = type.toByte()
        System.arraycopy(gran, 0, b, 6, 8)
        System.arraycopy(serial, 0, b, 14, 4)
        b[18] = seq.toByte(); b[19] = (seq ushr 8).toByte(); b[20] = (seq ushr 16).toByte(); b[21] = (seq ushr 24).toByte()
        b[26] = lacing.size.toByte()
        System.arraycopy(lacing, 0, b, 27, lacing.size)
        System.arraycopy(body, 0, b, 27 + lacing.size, body.size)
        val c = crc(b)
        b[22] = c.toByte(); b[23] = (c ushr 8).toByte(); b[24] = (c ushr 16).toByte(); b[25] = (c ushr 24).toByte()
        return b
    }

    private fun readLe32(b: ByteArray, p: Int): Int =
        (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8) or
            ((b[p + 2].toInt() and 0xFF) shl 16) or ((b[p + 3].toInt() and 0xFF) shl 24)

    /**
     * Setzt das Bild als METADATA_BLOCK_PICTURE in den OpusTags-Block einer Ogg-Opus-Datei.
     * Gibt null zurück, wenn die Datei anders aufgebaut ist als erwartet (dann bleibt sie unverändert).
     */
    fun opus(file: ByteArray, jpeg: ByteArray): ByteArray? {
        try {
            val pages = ArrayList<Page>()
            var pos = 0
            while (pos + 27 <= file.size) {
                if (file[pos] != 'O'.code.toByte() || file[pos + 1] != 'g'.code.toByte() ||
                    file[pos + 2] != 'g'.code.toByte() || file[pos + 3] != 'S'.code.toByte()
                ) return null
                val n = file[pos + 26].toInt() and 0xFF
                if (pos + 27 + n > file.size) return null
                val lacing = file.copyOfRange(pos + 27, pos + 27 + n)
                var len = 0
                for (l in lacing) len += l.toInt() and 0xFF
                if (pos + 27 + n + len > file.size) return null
                pages.add(
                    Page(
                        file[pos + 5].toInt() and 0xFF,
                        file.copyOfRange(pos + 6, pos + 14),
                        file.copyOfRange(pos + 14, pos + 18),
                        lacing,
                        file.copyOfRange(pos + 27 + n, pos + 27 + n + len)
                    )
                )
                pos += 27 + n + len
            }
            if (pages.size < 3) return null
            val tagPage = pages[1]
            val lc = tagPage.lacing
            if (lc.count { (it.toInt() and 0xFF) < 255 } != 1 || (lc.last().toInt() and 0xFF) == 255) return null
            val old = tagPage.body
            if (old.size < 16 || String(old, 0, 8, Charsets.ISO_8859_1) != "OpusTags") return null

            // alte Kommentare übernehmen
            var p = 8
            val vlen = readLe32(old, p)
            if (vlen < 0 || p + 4 + vlen + 4 > old.size) return null
            val vendor = old.copyOfRange(p + 4, p + 4 + vlen)
            p += 4 + vlen
            val count = readLe32(old, p)
            p += 4
            val comments = ArrayList<ByteArray>()
            for (i in 0 until count) {
                if (p + 4 > old.size) return null
                val cl = readLe32(old, p)
                p += 4
                if (cl < 0 || p + cl > old.size) return null
                comments.add(old.copyOfRange(p, p + cl))
                p += cl
            }

            // FLAC-Bildblock
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
            val pic = ByteArrayOutputStream()
            be32(pic, 3)
            val mime = "image/jpeg".toByteArray(Charsets.ISO_8859_1)
            be32(pic, mime.size); pic.write(mime)
            be32(pic, 0)
            be32(pic, maxOf(bounds.outWidth, 0)); be32(pic, maxOf(bounds.outHeight, 0))
            be32(pic, 24); be32(pic, 0)
            be32(pic, jpeg.size); pic.write(jpeg)
            val b64 = Base64.encodeToString(pic.toByteArray(), Base64.NO_WRAP)
            comments.add(("METADATA_BLOCK_PICTURE=$b64").toByteArray(Charsets.ISO_8859_1))

            val packet = ByteArrayOutputStream()
            packet.write("OpusTags".toByteArray(Charsets.ISO_8859_1))
            le32(packet, vendor.size); packet.write(vendor)
            le32(packet, comments.size)
            for (c in comments) { le32(packet, c.size); packet.write(c) }
            val data = packet.toByteArray()

            // Paket auf Ogg-Seiten verteilen
            val laces = ArrayList<Int>()
            repeat(data.size / 255) { laces.add(255) }
            laces.add(data.size % 255)

            val out = ByteArrayOutputStream()
            var seq = 0
            out.write(ser(pages[0], seq++))
            var li = 0
            var bodyPos = 0
            var first = true
            while (li < laces.size) {
                val end = minOf(li + 255, laces.size)
                val slice = ByteArray(end - li) { laces[li + it].toByte() }
                var blen = 0
                for (k in li until end) blen += laces[k]
                val last = end == laces.size
                val gran = ByteArray(8) { if (last) 0 else 0xFF.toByte() }
                out.write(ser(if (first) 0 else 1, gran, tagPage.serial, seq++, slice, data.copyOfRange(bodyPos, bodyPos + blen)))
                bodyPos += blen
                li = end
                first = false
            }
            for (i in 2 until pages.size) out.write(ser(pages[i], seq++))
            return out.toByteArray()
        } catch (e: Exception) {
            return null
        }
    }
}
