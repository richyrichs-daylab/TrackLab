package com.example.audiomix.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MixPlayer {

    private var track: AudioTrack? = null
    private var scope: CoroutineScope? = null
    private var executor: ExecutorService? = null

    private val timestamp = AudioTimestamp()
    private var lastHeard = 0L
    private var startNanos = 0L

    /** Wird true, sobald alles bis zum Ende abgespielt wurde. */
    @Volatile
    var finished: Boolean = false
        private set

    fun start(renderer: MixRenderer, startFrame: Long) {
        stop()
        finished = false
        lastHeard = 0L
        startNanos = System.nanoTime()

        val rate = MixRenderer.RATE
        val minBuffer = AudioTrack.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = maxOf(minBuffer, rate * 4)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = audioTrack

        val exec = Executors.newSingleThreadExecutor { r ->
            Thread {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                r.run()
            }
        }
        executor = exec
        val newScope = CoroutineScope(SupervisorJob() + exec.asCoroutineDispatcher())
        scope = newScope
        newScope.launch {
            try {
                val total = renderer.totalFrames
                val chunkFrames = 4096
                val buffer = ShortArray(chunkFrames * 2)
                var position = startFrame
                audioTrack.play()

                while (isActive && position < total) {
                    val n = minOf(chunkFrames.toLong(), total - position).toInt()
                    renderer.render(position, n, buffer)
                    val length = n * 2
                    var offset = 0
                    while (offset < length && isActive) {
                        val written = audioTrack.write(
                            buffer, offset, length - offset, AudioTrack.WRITE_NON_BLOCKING
                        )
                        if (written < 0) {
                            finished = true
                            return@launch
                        }
                        offset += written
                        if (written == 0) delay(5)
                    }
                    position += n
                }

                // Stille nachschieben, bis alles hörbar war. Ohne das startet
                // Android bei sehr kurzem Audio (Puffer nie voll) gar nicht.
                val contentFrames = maxOf(0L, total - startFrame)
                buffer.fill(0)
                val deadline = System.nanoTime() +
                    (contentFrames * 1_000_000_000L / rate) + 5_000_000_000L
                while (isActive && playedFrames() < contentFrames && System.nanoTime() < deadline) {
                    val written = audioTrack.write(
                        buffer, 0, buffer.size, AudioTrack.WRITE_NON_BLOCKING
                    )
                    if (written < 0) break
                    if (written == 0) delay(5)
                }
                if (isActive) finished = true
            } catch (e: Exception) {
                if (isActive) finished = true
            }
        }
    }

    /**
     * Wie viele Frames seit dem Start tatsächlich zu hören waren.
     * Der Zeitstempel berücksichtigt die Verzögerung bis zum Lautsprecher bzw. Kopfhörer.
     */
    @Synchronized
    fun playedFrames(): Long {
        val t = track ?: return 0L
        return try {
            val head = t.playbackHeadPosition.toLong()
            val now = System.nanoTime()
            val heard = if (t.getTimestamp(timestamp) && timestamp.framePosition > 0L) {
                timestamp.framePosition +
                    (now - timestamp.nanoTime) * MixRenderer.RATE / 1_000_000_000L
            } else if (now - startNanos > 1_000_000_000L) {
                // Gerät liefert keinen Zeitstempel
                head
            } else {
                0L
            }
            // Nie rückwärts und nie weiter als schon verarbeitet
            lastHeard = maxOf(lastHeard, minOf(heard, head))
            lastHeard
        } catch (e: Exception) {
            lastHeard
        }
    }

    @Synchronized
    fun stop() {
        scope?.cancel()
        scope = null
        executor?.shutdown()
        executor = null
        val t = track
        track = null
        if (t != null) {
            try {
                t.pause()
                t.flush()
            } catch (e: Exception) {
                // ignorieren
            }
            try {
                t.release()
            } catch (e: Exception) {
                // ignorieren
            }
        }
    }
}
