package com.example.audiomix.data

/** Hält die Editoren (samt Rückgängig-Verlauf) im Speicher, bis die App geschlossen wird. */
object EditorCache {
    private val editors = HashMap<String, ProjectEditor>()

    fun get(project: Project, onSave: (Project) -> Unit): ProjectEditor {
        val cached = editors[project.id]
        if (cached != null &&
            cached.project.tracks == project.tracks &&
            cached.project.bpm == project.bpm
        ) {
            cached.onSave = onSave
            cached.adopt(project)
            return cached
        }
        return ProjectEditor(project, onSave).also { editors[project.id] = it }
    }

    fun peek(id: String): ProjectEditor? = editors[id]

    fun remove(id: String) {
        editors.remove(id)
    }

    fun clear() {
        editors.clear()
    }
}
