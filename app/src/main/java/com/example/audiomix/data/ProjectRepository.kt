package com.example.audiomix.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ProjectRepository(context: Context) {

    private val root = context.filesDir
    private val dir = File(root, "projects").apply { mkdirs() }

    // ---- Index: winzige Datei mit Name, Datum, Dauer, BPM (ersetzt das Einlesen aller Projekte) ----

    private val indexFile = File(root, "projects_index.json")

    private class Entry(
        val project: Project,
        val fileMod: Long,
        val fileLen: Long
    )

    private fun lightOf(p: Project): Project = p.copy(tracks = emptyList())

    private fun readIndex(): Map<String, Entry> = runCatching {
        if (!indexFile.exists()) return emptyMap()
        val arr = JSONArray(indexFile.readText())
        val map = HashMap<String, Entry>(arr.length() * 2)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            map[id] = Entry(
                Project(
                    id = id,
                    name = o.getString("name"),
                    lastModified = o.getLong("lastModified"),
                    durationMs = o.optLong("durationMs", 0L),
                    bpm = o.optInt("bpm", 100)
                ),
                o.optLong("fileMod", -1L),
                o.optLong("fileLen", -1L)
            )
        }
        map
    }.getOrDefault(emptyMap())

    private fun writeIndex(entries: List<Entry>) {
        runCatching {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.project.id)
                        put("name", e.project.name)
                        put("lastModified", e.project.lastModified)
                        put("durationMs", e.project.durationMs)
                        put("bpm", e.project.bpm)
                        put("fileMod", e.fileMod)
                        put("fileLen", e.fileLen)
                    }
                )
            }
            writeAtomic(indexFile, arr.toString())
        }
    }

    private fun writeAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    /**
     * Liste für die Startseite (ohne Zeilen/Blöcke). Prüft nur Änderungsdatum und Größe jeder Projektdatei
     * und liest nur Projekte neu ein, die vom Index abweichen. So heilt sich der Index in Millisekunden selbst.
     */
    fun loadList(): List<Project> {
        val idx = readIndex()
        val files = dir.listFiles { f -> f.extension == "json" }.orEmpty()
        val out = ArrayList<Entry>(files.size)
        for (f in files) {
            val id = f.nameWithoutExtension
            val e = idx[id]
            if (e != null && e.fileMod == f.lastModified() && e.fileLen == f.length()) {
                out.add(e)
                continue
            }
            val p = runCatching { Project.fromJson(f.readText()) }.getOrNull() ?: continue
            out.add(Entry(lightOf(p), f.lastModified(), f.length()))
        }
        if (out.map { it.project.id }.toSet() != idx.keys) writeIndex(out)
        else if (out.any { e -> idx[e.project.id] !== e }) writeIndex(out)
        return out.map { it.project }.sortedByDescending { it.lastModified }
    }

    /** Schreibt den Index aus der Liste im Speicher (nur Dateidatum und -größe werden dazu abgefragt). */
    fun saveIndex(list: List<Project>) {
        val entries = list.mapNotNull { p ->
            val f = File(dir, "${p.id}.json")
            if (f.exists()) Entry(lightOf(p), f.lastModified(), f.length()) else null
        }
        writeIndex(entries)
    }

    fun get(id: String): Project? {
        val file = File(dir, "$id.json")
        if (!file.exists()) return null
        return runCatching { Project.fromJson(file.readText()) }.getOrNull()
    }

    fun save(project: Project) {
        writeAtomic(File(dir, "${project.id}.json"), project.toJson())
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        File(root, "audio/$id").deleteRecursively()
    }

    /** Legt "Projekt 1", "Projekt 2" ... an; bereits benutzte Nummern werden übersprungen. */
    fun create(): Project {
        val usedNames = loadList().map { it.name }.toSet()
        var number = 1
        while ("Projekt $number" in usedNames) number++
        val project = Project(
            id = UUID.randomUUID().toString(),
            name = "Projekt $number",
            lastModified = System.currentTimeMillis()
        )
        save(project)
        return project
    }

    fun rename(id: String, newName: String): Project? {
        val project = get(id) ?: return null
        val name = newName.trim().ifBlank { project.name }
        val renamed = project.copy(name = name, lastModified = System.currentTimeMillis())
        save(renamed)
        return renamed
    }

    /** Kopiert ein Projekt samt Audiodateien. */
    fun copy(id: String): Project? {
        val src = get(id) ?: return null
        val names = loadList().map { it.name }.toSet()
        var name = "${src.name} Kopie"
        var n = 2
        while (name in names) name = "${src.name} Kopie ${n++}"
        val newId = UUID.randomUUID().toString()
        val copy = src.copy(id = newId, name = name, lastModified = System.currentTimeMillis())
        File(root, "audio/$id").takeIf { it.exists() }?.copyRecursively(File(root, "audio/$newId"), true)
        save(copy)
        return copy
    }
}
