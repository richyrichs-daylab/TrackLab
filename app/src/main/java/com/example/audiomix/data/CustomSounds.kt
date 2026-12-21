package com.example.audiomix.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Ein eigener Sound. [slot] ist die gespeicherte Tonzeile und wird nie neu vergeben. */
data class CustomSound(val slot: Int, val name: String, val file: String, val icon: String = "")

data class SoundList(val id: Int, val name: String, val next: Int = 0, val sounds: List<CustomSound> = emptyList())

/** Eigene Sound-Listen (liegen in files/sounds). */
object CustomSounds {
    private const val MAX_SEC = 5.05
    private const val TMP = "_sndtmp"

    var lists by mutableStateOf(listOf<SoundList>())
        private set
    private lateinit var dir: File
    private val cache = ConcurrentHashMap<String, ShortArray>()

    fun init(context: Context) {
        dir = File(context.filesDir, "sounds").apply { mkdirs() }
        lists = read(File(dir, "index.json"))
    }

    fun list(id: Int): SoundList? = lists.firstOrNull { it.id == id }
    fun file(name: String): File = File(dir, name)

    private fun read(file: File): List<SoundList> = runCatching {
        val a = JSONArray(file.readText())
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val s = o.getJSONArray("sounds")
            SoundList(o.getInt("id"), o.getString("name"), o.getInt("next"), List(s.length()) { k ->
                val x = s.getJSONObject(k)
                CustomSound(x.getInt("slot"), x.getString("name"), x.getString("file"), x.optString("icon"))
            })
        }
    }.getOrDefault(emptyList())

    @Synchronized
    private fun save(new: List<SoundList>) {
        lists = new
        val a = JSONArray()
        new.forEach { l ->
            val s = JSONArray()
            l.sounds.forEach {
                s.put(JSONObject().put("slot", it.slot).put("name", it.name).put("file", it.file).put("icon", it.icon))
            }
            a.put(JSONObject().put("id", l.id).put("name", l.name).put("next", l.next).put("sounds", s))
        }
        File(dir, "index.json").writeText(a.toString())
    }

    private fun change(id: Int, f: (SoundList) -> SoundList) = save(lists.map { if (it.id == id) f(it) else it })

    fun addList(name: String) = save(lists + SoundList((System.currentTimeMillis() / 1000).toInt(), name))

    fun deleteList(id: Int) {
        list(id)?.sounds?.forEach { File(dir, it.file).delete(); File(dir, it.icon.ifEmpty { "-" }).delete() }
        save(lists.filter { it.id != id })
    }

    fun deleteSound(id: Int, s: CustomSound) {
        File(dir, s.file).delete()
        if (s.icon.isNotEmpty()) File(dir, s.icon).delete()
        change(id) { l -> l.copy(sounds = l.sounds.filter { it.slot != s.slot }) }
    }

    /** Verschiebt den Sound um eine Stelle. */
    fun move(id: Int, slot: Int, step: Int) = change(id) { l ->
        val m = l.sounds.toMutableList()
        val from = m.indexOfFirst { it.slot == slot }
        val to = from + step
        if (from >= 0 && to in m.indices) m.add(to, m.removeAt(from))
        l.copy(sounds = m)
    }

    /** Kopiert eine Audiodatei in die Liste. Falsch, wenn zu lang oder nicht lesbar. */
    fun addSound(context: Context, id: Int, uri: Uri): Boolean {
        val tmp = AudioFiles.dir(context, TMP)
        try {
            val label = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) c.getString(i) else null
            } ?: "Sound"
            val imported = AudioImport.importAudio(context, uri, TMP) ?: return false
            if (imported.durationSec > MAX_SEC) return false
            val pcm = AudioImport.ensurePcm(context, TMP, imported.fileName) ?: return false
            if (pcm.length() > MAX_SEC * Sounds.RATE * 4) return false
            // Stereo -> Mono
            val data = ByteBuffer.wrap(pcm.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val out = ByteBuffer.allocate(data.limit() / 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until data.limit() / 2) out.putShort(((data.get(i * 2) + data.get(i * 2 + 1)) / 2).toShort())
            val name = "${UUID.randomUUID()}.raw"
            File(dir, name).writeBytes(out.array())
            synchronized(this) {
                change(id) { l ->
                    l.copy(next = l.next + 1, sounds = l.sounds + CustomSound(l.next, label.substringBeforeLast('.'), name))
                }
            }
            return true
        } catch (e: Exception) {
            return false
        } finally {
            tmp.deleteRecursively()
        }
    }

    /** Eigenes Bild als Symbol: ganz, nur verkleinert. */
    fun setIcon(context: Context, id: Int, slot: Int, uri: Uri) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 256)
            o.inJustDecodeBounds = false
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)!!
            val name = "${UUID.randomUUID()}.png"
            File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            change(id) { l ->
                l.copy(sounds = l.sounds.map {
                    if (it.slot != slot) it else {
                        if (it.icon.isNotEmpty()) File(dir, it.icon).delete()
                        it.copy(icon = name)
                    }
                })
            }
        }
    }

    fun pcm(s: CustomSound): ShortArray = cache.getOrPut(s.file) {
        val f = File(dir, s.file)
        if (!f.exists()) return ShortArray(0)
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        ShortArray(b.limit()).also { b.get(it) }
    }

    /** Klänge nach Tonzeile; gelöschte Zeilen sind stumm. */
    fun set(id: Int): Array<ShortArray> {
        val l = list(id) ?: return emptyArray()
        val bySlot = l.sounds.associateBy { it.slot }
        return Array(l.next) { i -> bySlot[i]?.let { pcm(it) } ?: ShortArray(0) }
    }

    fun usedInProjects(context: Context, id: Int, slot: Int): Boolean =
        File(context.filesDir, "projects").listFiles { f -> f.extension == "json" }.orEmpty().any { f ->
            runCatching {
                Project.fromJson(f.readText()).tracks.any { t ->
                    t.type == TrackType.EFFECT && t.clips.any { c ->
                        c.instrument == id && c.pattern.any { it / CELL_BASE == slot }
                    }
                }
            }.getOrDefault(false)
        }

    /** Backup: fehlende Listen aus der eingelesenen Übersicht übernehmen. */
    fun merge(index: File) {
        val known = lists.map { it.id }.toSet()
        save(lists + read(index).filter { it.id !in known })
        index.delete()
    }
}
