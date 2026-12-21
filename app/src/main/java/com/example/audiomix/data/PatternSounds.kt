package com.example.audiomix.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/** Die Klänge der Tonzeilen von Effekt und Synth. */
object Sounds {
    const val RATE = 44100

    /**
     * Synth: 40 Töne als MIDI-Nummern. Die Stelle in der Liste ist die gespeicherte Tonzeile,
     * deshalb stehen neue Töne immer hinten.
     */
    private val synthMidi = intArrayOf(
        // Zeilen 0 bis 19: A5 bis C3
        81, 79, 77, 76, 74, 72, 71, 69, 67, 65, 64, 62, 60, 59, 57, 55, 53, 52, 50, 48,
        // Zeilen 20 bis 29: darüber (D7 bis H5)
        98, 96, 95, 93, 91, 89, 88, 86, 84, 83,
        // Zeilen 30 bis 39: darunter (H2 bis G1)
        47, 45, 43, 41, 40, 38, 36, 35, 33, 31
    )

    /** Reihenfolge der Tonzeilen auf dem Bildschirm: von hoch nach tief. */
    private val synthOrder: IntArray by lazy {
        synthMidi.indices.sortedByDescending { synthMidi[it] }.toIntArray()
    }

    private val effectSet: Array<ShortArray> by lazy {
        arrayOf(
            DrumSound.hit(RATE),
            DrumSound.hihat(RATE),
            FxSound.hihat2(RATE),
            FxSound.knaller(RATE),
            FxSound.clap(RATE),
            FxSound.snap(RATE),
            FxSound.pen(RATE),
            FxSound.krach(RATE),
            FxSound.zap(RATE),
            // Neue Zeilen immer hinten anhängen, sonst verrutschen gespeicherte Muster
            drum(2),
            drum(3),
            drum(4),
            drum(5),
            sample("whoosh1"),
            sample("whoosh2"),
            sample("klick"),
            sample("plopp"),
            sample("kasse"),
            sample("richtig"),
            sample("falsch"),
            sample("piep"),
            sample("hut"),
            sample("glas"),
            drum(6),
            FxSound.kick808(RATE),
            FxSound.kickPunch(RATE)
        )
    }

    private fun mix(vararg lanes: Pair<Int, IntArray>): Set<Int> =
        lanes.flatMap { (lane, cells) -> cells.map { lane * CELL_BASE + it * (PATTERN_RES / 32) } }.toSet()

    /** Fertiges Muster "Mix 1" (hier in 32 Feldern pro Takt gedacht, 1/8 = 4 Felder). */
    val MIX1: Set<Int> by lazy {
        mix(
            0 to intArrayOf(0, 8, 16, 24),  // Trommel 1: jedes 1/4
            2 to intArrayOf(4),             // Hitsch 2: 2. 1/8
            4 to intArrayOf(12),            // Händeklatschen: 4. 1/8
            10 to intArrayOf(28)            // Trommel 3: 8. 1/8
        )
    }

    /** Fertiges Muster "Mix 2". */
    val MIX2: Set<Int> by lazy {
        mix(
            0 to intArrayOf(0, 8, 16, 24),  // Trommel 1: jedes 1/4
            23 to intArrayOf(12),           // Trommel 6: 4. 1/8
            15 to intArrayOf(20, 28),       // Mausklick: 6. und 8. 1/8
            16 to intArrayOf(30)            // Plopp: 16. 1/16
        )
    }

    /** Reihenfolge der Effekt-Zeilen auf dem Bildschirm: alle Trommeln zuerst. */
    private val effectOrder = intArrayOf(0, 9, 10, 11, 12, 23, 24, 25, 1, 2, 3, 4, 5, 6, 7, 8, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22)

    /** Eigene Liste: nur bei Effekten, [instrument] ist dann die Listen-Nummer. */
    private fun custom(type: TrackType, instrument: Int) = type == TrackType.EFFECT && instrument != 0

    /** Tonzeile, die in der Bildschirm-Reihe [row] angezeigt wird. */
    fun laneAtRow(type: TrackType, row: Int, instrument: Int = 0): Int = when {
        custom(type, instrument) -> CustomSounds.list(instrument)?.sounds?.getOrNull(row)?.slot ?: 0
        type == TrackType.SYNTH -> synthOrder[row]
        else -> effectOrder[row]
    }

    /** Bildschirm-Reihe der Tonzeile [lane], -1 wenn gelöscht. */
    fun rowOfLane(type: TrackType, lane: Int, instrument: Int = 0): Int = when {
        custom(type, instrument) -> CustomSounds.list(instrument)?.sounds?.indexOfFirst { it.slot == lane } ?: -1
        type == TrackType.SYNTH -> synthOrder.indexOf(lane)
        else -> effectOrder.indexOf(lane)
    }

    /** Lädt eine Aufnahme aus resources/sounds (16 Bit, Mono, 44,1 kHz). */
    private fun drum(number: Int): ShortArray = sample("trommel$number")

    private fun sample(name: String): ShortArray {
        val bytes = Sounds::class.java.getResourceAsStream("/sounds/$name.wav")
            ?.use { it.readBytes() }
            // Datei fehlt: alter künstlicher Klang statt Absturz
            ?: return DrumSound.hit(RATE)
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val size = data.getInt(pos + 4)
            if (String(bytes, pos, 4, Charsets.US_ASCII) == "data") {
                val count = minOf(size, bytes.size - pos - 8) / 2
                return ShortArray(count) { data.getShort(pos + 8 + it * 2) }
            }
            pos += 8 + size + (size and 1)
        }
        return DrumSound.hit(RATE)
    }

    private fun hz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private val synthSet: Array<ShortArray> by lazy {
        Array(synthMidi.size) { i -> DrumSound.synth(RATE, hz(synthMidi[i])) }
    }

    private val pianoSet: Array<ShortArray> by lazy {
        Array(synthMidi.size) { i -> DrumSound.piano(RATE, hz(synthMidi[i])) }
    }

    /** Bass: eine Oktave tiefer als der Synth. */
    private val bassSet: Array<ShortArray> by lazy {
        Array(synthMidi.size) { i -> DrumSound.bass(RATE, hz(synthMidi[i] - 12)) }
    }

    val INSTRUMENTS = listOf("Synth", "Piano", "Bass")

    fun set(type: TrackType, instrument: Int = 0): Array<ShortArray> =
        if (type == TrackType.SYNTH) {
            when (instrument) {
                1 -> pianoSet
                2 -> bassSet
                else -> synthSet
            }
        } else if (instrument != 0) {
            CustomSounds.set(instrument)
        } else {
            effectSet
        }

    fun lane(type: TrackType, lane: Int, instrument: Int = 0): ShortArray {
        val s = set(type, instrument)
        if (custom(type, instrument)) return s.getOrNull(lane) ?: ShortArray(0)
        return s[lane.coerceIn(0, s.size - 1)]
    }

    fun laneCount(type: TrackType, instrument: Int = 0): Int = when {
        custom(type, instrument) -> CustomSounds.list(instrument)?.sounds?.size ?: 0
        type == TrackType.SYNTH -> synthMidi.size
        else -> effectOrder.size
    }

    private fun noteName(midi: Int): String {
        val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "H")
        return names[midi % 12] + (midi / 12 - 1)
    }

    fun laneNames(type: TrackType, instrument: Int = 0): List<String> =
        if (type == TrackType.SYNTH) {
            synthMidi.map { noteName(if (instrument == 2) it - 12 else it) }
        } else {
            listOf(
                "Trommel 1", "Hitsch", "Hitsch 2", "Knaller", "Händeklatschen",
                "Fingerschnipsen", "Pen click", "Krach", "zzzzz",
                "Trommel 2", "Trommel 3", "Trommel 4", "Trommel 5",
                "Whoosh", "Whoosh 2", "Mausklick", "Plopp", "Kasse",
                "Richtig", "Falsch", "Piep", "Hut", "Glasbruch",
                "Trommel 6", "Trommel 7", "Trommel 8"
            )
        }
}

/** Spielt einen einzelnen Klang kurz ab (beim Antippen eines Feldes). */
object SoundPreview {
    fun play(sound: ShortArray) {
        Thread {
            var track: AudioTrack? = null
            try {
                val t = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(Sounds.RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(sound.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track = t
                t.write(sound, 0, sound.size)
                t.play()
                Thread.sleep(sound.size * 1000L / Sounds.RATE + 150L)
            } catch (e: Exception) {
                // ignorieren
            } finally {
                try {
                    track?.release()
                } catch (e: Exception) {
                    // ignorieren
                }
            }
        }.start()
    }
}
