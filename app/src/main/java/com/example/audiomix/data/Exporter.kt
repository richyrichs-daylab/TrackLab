package com.example.audiomix.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.naman14.androidlame.LameBuilder
import java.io.File
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class ExportFormat(val label: String, val ext: String) {
    WAV("WAV", "wav"),
    MP3("MP3", "mp3"),
    OPUS("Opus", "opus")
}

object Exporter {

    /** Wird von der Benachrichtigung ("Abbrechen") gesetzt. */
    @Volatile var cancelRequested = false

    /** True, wenn der letzte Export abgebrochen wurde. */
    @Volatile var cancelled = false

    private fun checkCancel() {
        if (cancelRequested) throw java.util.concurrent.CancellationException("abgebrochen")
    }

    /** Speichert das Projekt im Download-Ordner. Gibt den Dateinamen zurück oder null bei Fehlern. */
    fun export(context: Context, project: Project, format: ExportFormat): String? {
        if (project.tracks.all { it.clips.isEmpty() }) return null

        val app = context.applicationContext
        val renderer = MixRenderer(app, project.id, project.tracks, project.bpm)
        var createdUri: Uri? = null
        var notified = false
        var resultName: String? = null
        cancelRequested = false
        cancelled = false
        ExportService.begin(app)
        try {
            val cover = Cover.bytes(app, project.id)
            if (!renderer.prepare()) return null
            renderer.enableParallel()
            AudioImport.progress.set(0)

            val baseName = project.name
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .trim()
                .ifBlank { "Projekt" }
            val fileName = "$baseName.${format.ext}"
            ExportNotifier.start(app, fileName)
            notified = true

            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(
                    MediaStore.MediaColumns.MIME_TYPE,
                    when (format) {
                        ExportFormat.WAV -> "audio/x-wav"
                        ExportFormat.MP3 -> "audio/mpeg"
                        ExportFormat.OPUS -> "audio/ogg"
                    }
                )
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Datei konnte nicht angelegt werden")
            createdUri = uri

            if (format == ExportFormat.WAV) {
                val stream = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Datei konnte nicht geöffnet werden")
                stream.use { writeWav(it, renderer, cover?.let { c -> CoverTags.wavChunk(CoverTags.id3(c)) }) }
            } else if (format == ExportFormat.MP3) {
                val stream = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Datei konnte nicht geöffnet werden")
                stream.use { writeMp3(it, renderer, cover) }
            } else {
                val pfd = resolver.openFileDescriptor(uri, "rw")
                    ?: throw IllegalStateException("Datei konnte nicht geöffnet werden")
                pfd.use { writeOpus(app, it.fileDescriptor, renderer) }
                if (cover != null) addOpusCover(resolver, uri, cover)
            }

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            resultName = fileName
            return fileName
        } catch (e: Exception) {
            if (cancelRequested) cancelled = true
            val uri = createdUri
            if (uri != null) {
                try {
                    app.contentResolver.delete(uri, null, null)
                } catch (e2: Exception) {
                    // ignorieren
                }
            }
            return null
        } finally {
            AudioImport.progress.set(-1)
            renderer.close()
            ExportService.end()
            if (notified) ExportNotifier.finish(app, resultName, cancelled)
        }
    }

    /** Opus: das fertige Ogg-File mit Bild im Kommentar-Block neu schreiben (bei Problemen bleibt die Datei ohne Bild). */
    private fun addOpusCover(resolver: android.content.ContentResolver, uri: Uri, cover: ByteArray) {
        try {
            val original = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return
            val tagged = CoverTags.opus(original, cover) ?: return
            resolver.openOutputStream(uri, "wt")?.use { it.write(tagged) }
        } catch (e: Exception) {
            // ohne Bild weiter
        }
    }

    private fun writeWav(out: OutputStream, renderer: MixRenderer, extraChunk: ByteArray?) {
        val total = renderer.totalFrames
        out.write(wavHeader(total * 4L, (extraChunk?.size ?: 0).toLong()))
        val chunkFrames = 16384
        val shorts = ShortArray(chunkFrames * 2)
        val bytes = ByteArray(chunkFrames * 4)
        var position = 0L
        while (position < total) {
            checkCancel()
            val n = minOf(chunkFrames.toLong(), total - position).toInt()
            renderer.render(position, n, shorts)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(shorts, 0, n * 2)
            out.write(bytes, 0, n * 4)
            position += n
            AudioImport.progress.set((position * 100L / total).toInt().coerceIn(0, 99))
        }
        if (extraChunk != null) out.write(extraChunk)
        out.flush()
    }

    /** MP3 mit 192 kbit/s über den LAME-Encoder (optional mit Vorschaubild am Anfang). */
    private fun writeMp3(out: OutputStream, renderer: MixRenderer, cover: ByteArray?) {
        try {
            if (cover != null) out.write(CoverTags.id3(cover))
            val lame = LameBuilder()
                .setInSampleRate(MixRenderer.RATE)
                .setOutSampleRate(MixRenderer.RATE)
                .setOutChannels(2)
                .setOutBitrate(192)
                .setQuality(5)
                .build()
            try {
                val total = renderer.totalFrames
                val chunkFrames = 8192
                val shorts = ShortArray(chunkFrames * 2)
                val mp3 = ByteArray(chunkFrames * 5 / 4 + 7200)
                var position = 0L
                while (position < total) {
                    checkCancel()
                    val n = minOf(chunkFrames.toLong(), total - position).toInt()
                    renderer.render(position, n, shorts)
                    val count = lame.encodeBufferInterLeaved(shorts, n, mp3)
                    if (count < 0) throw IllegalStateException("MP3-Fehler $count")
                    out.write(mp3, 0, count)
                    position += n
                    AudioImport.progress.set((position * 100L / total).toInt().coerceIn(0, 99))
                }
                val rest = lame.flush(mp3)
                if (rest > 0) out.write(mp3, 0, rest)
                out.flush()
            } finally {
                lame.close()
            }
        } catch (e: LinkageError) {
            // Native Bibliothek lässt sich auf diesem Gerät nicht laden
            throw IllegalStateException("MP3-Encoder nicht verfügbar", e)
        }
    }

    private fun wavHeader(dataBytes: Long, extraBytes: Long = 0L): ByteArray {
        val rate = MixRenderer.RATE
        val b = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray())
        b.putInt((36L + dataBytes + extraBytes).toInt())
        b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray())
        b.putInt(16)
        b.putShort(1.toShort())
        b.putShort(2.toShort())
        b.putInt(rate)
        b.putInt(rate * 4)
        b.putShort(4.toShort())
        b.putShort(16.toShort())
        b.put("data".toByteArray())
        b.putInt(dataBytes.toInt())
        return b.array()
    }

    /** Opus in einer Ogg-Datei (braucht Android 10 oder neuer). */
    private fun writeOpus(context: Context, fd: FileDescriptor, renderer: MixRenderer) {
        val outRate = 48000
        val temp = File.createTempFile("opus", ".pcm", context.cacheDir)
        try {
            // 1) mischen und auf 48 kHz umrechnen
            FileOutputStream(temp).use { fos ->
                val writer = PcmWriter(fos)
                val resampler = StreamResampler(MixRenderer.RATE, outRate)
                val shorts = ShortArray(16384 * 2)
                val total = renderer.totalFrames
                var pos = 0L
                while (pos < total) {
                    checkCancel()
                    val n = minOf(16384L, total - pos).toInt()
                    renderer.render(pos, n, shorts)
                    resampler.process(shorts, n, writer)
                    pos += n
                    AudioImport.progress.set((pos * 60L / total).toInt().coerceIn(0, 60))
                }
                writer.flush()
            }

            // 2) kodieren
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, outRate, 2)
            format.setInteger(MediaFormat.KEY_BIT_RATE, 128000)
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
            var muxer: MediaMuxer? = null
            try {
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                codec.start()
                val mux = MediaMuxer(fd, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
                muxer = mux
                var trackIndex = -1
                var started = false
                val info = MediaCodec.BufferInfo()
                val chunk = ByteArray(16384)
                var fed = 0L
                var inputDone = false
                var outputDone = false
                val totalOut = renderer.totalFrames * outRate / MixRenderer.RATE + 1
                FileInputStream(temp).use { input ->
                    while (!outputDone) {
                        checkCancel()
                        // Alle freien Eingabepuffer sofort füllen
                        while (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(0)
                            if (inIdx < 0) break
                            val buf = codec.getInputBuffer(inIdx) ?: break
                            buf.clear()
                            val want = (minOf(buf.capacity(), chunk.size) / 4) * 4
                            var n = if (want > 0) input.read(chunk, 0, want) else -1
                            if (n > 0) n -= n % 4
                            val pts = fed * 1_000_000L / outRate
                            if (n <= 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                buf.put(chunk, 0, n)
                                codec.queueInputBuffer(inIdx, 0, n, pts, 0)
                                fed += n / 4
                            }
                        }
                        AudioImport.progress.set((60L + fed * 39L / totalOut).toInt().coerceIn(60, 99))

                        // Alles Fertige abholen
                        var wait = 5_000L
                        while (true) {
                            val outIdx = codec.dequeueOutputBuffer(info, wait)
                            wait = 0L
                            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                                trackIndex = mux.addTrack(codec.outputFormat)
                                mux.start()
                                started = true
                            } else if (outIdx >= 0) {
                                val ob = codec.getOutputBuffer(outIdx)
                                if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                                if (ob != null && info.size > 0 && started) {
                                    ob.position(info.offset)
                                    ob.limit(info.offset + info.size)
                                    mux.writeSampleData(trackIndex, ob, info)
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    outputDone = true
                                    break
                                }
                            } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                                break
                            }
                        }
                    }
                }
                if (!started) throw IllegalStateException("Der Opus-Encoder lieferte keine Daten")
                mux.stop()
            } finally {
                try {
                    codec.stop()
                    codec.release()
                } catch (e: Exception) {
                    // ignorieren
                }
                try {
                    muxer?.release()
                } catch (e: Exception) {
                    // ignorieren
                }
            }
        } finally {
            temp.delete()
        }
    }
}
