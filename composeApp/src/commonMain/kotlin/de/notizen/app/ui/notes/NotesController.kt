package de.notizen.app.ui.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.notizen.app.platform.DocumentAccess
import de.notizen.core.data.NotesRepository
import de.notizen.core.export.ExportDocument
import de.notizen.core.export.ExportFormat
import de.notizen.core.export.NoteExporter
import de.notizen.core.model.AppError
import de.notizen.core.model.Note
import de.notizen.core.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Editor state and serialized autosave around [NotesRepository].
 *
 * All writes go through [saveMutex]. Revision conflicts are rebased onto the
 * latest stored revision so local typing is not discarded.
 */
class NotesController(
    private val repository: NotesRepository,
    private val exporter: NoteExporter,
    private val documents: DocumentAccess,
    private val scope: CoroutineScope,
    private val onNotice: (String) -> Unit,
) {
    var notes by mutableStateOf<List<Note>>(emptyList())
        private set
    var selected by mutableStateOf<Note?>(null)
        private set
    var title by mutableStateOf("")
        private set
    var markdown by mutableStateOf("")
        private set
    var pinned by mutableStateOf(false)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var isPreview by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var pendingDelete by mutableStateOf<Note?>(null)
        private set
    var showExportDialog by mutableStateOf(false)
        private set
    var isExporting by mutableStateOf(false)
        private set

    private val saveMutex = Mutex()
    private var autosaveJob: Job? = null

    init {
        reload()
    }

    val visibleNotes: List<Note>
        get() {
            val query = searchQuery.trim()
            if (query.isEmpty()) return notes
            return notes.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.markdown.contains(query, ignoreCase = true)
            }
        }

    fun reload() {
        scope.launch {
            isLoading = true
            when (val result = repository.list()) {
                is Outcome.Ok -> {
                    notes = sortNotes(result.value)
                    val currentId = selected?.id
                    if (currentId != null) {
                        val fresh = result.value.firstOrNull { it.id == currentId }
                        when {
                            fresh == null -> clearEditor()
                            !isDirty() -> open(fresh)
                            else -> selected = fresh
                        }
                    }
                }
                is Outcome.Err -> onNotice(errorText(result.error))
            }
            isLoading = false
        }
    }

    fun select(note: Note) {
        if (selected?.id == note.id) {
            if (!isDirty()) open(note)
            return
        }
        scope.launch {
            saveCurrentNow()
            open(note)
        }
    }

    fun createNote() {
        scope.launch {
            saveCurrentNow()
            when (val result = repository.create(title = "", markdown = "")) {
                is Outcome.Ok -> {
                    val note = result.value
                    notes = sortNotes(notes + note)
                    open(note)
                }
                is Outcome.Err -> onNotice(errorText(result.error))
            }
        }
    }

    fun closeEditor() {
        scope.launch {
            saveCurrentNow()
            clearEditor()
        }
    }

    fun onTitleChange(value: String) {
        title = value
        scheduleAutosave()
    }

    fun onMarkdownChange(value: String) {
        markdown = value
        scheduleAutosave()
    }

    fun togglePinned() {
        pinned = !pinned
        scheduleAutosave()
    }

    fun togglePreview() {
        isPreview = !isPreview
    }

    fun onSearchChange(value: String) {
        searchQuery = value
    }

    fun requestDelete() {
        selected?.let { pendingDelete = it }
    }

    fun cancelDelete() {
        pendingDelete = null
    }

    fun requestExport() {
        if (selected == null || isExporting) return
        showExportDialog = true
    }

    fun cancelExport() {
        showExportDialog = false
    }

    /**
     * Exports the text currently in the editor, so unsaved changes are
     * included. The file is written through the platform document picker.
     */
    fun export(format: ExportFormat) {
        val note = selected ?: return
        showExportDialog = false
        if (isExporting) return
        isExporting = true
        scope.launch {
            try {
                val document = ExportDocument(
                    title = title.ifBlank { "Notiz" },
                    markdown = markdown,
                )
                when (val result = withContext(Dispatchers.Default) {
                    exporter.export(document, format)
                }) {
                    is Outcome.Ok -> {
                        val fileName = exportFileName(note) + "." + format.extension
                        when (
                            val saved = documents.saveFile(
                                defaultName = fileName,
                                mimeType = format.mimeType,
                                bytes = result.value,
                            )
                        ) {
                            is Outcome.Ok -> onNotice("Exportiert: ${saved.value}")
                            is Outcome.Err -> if (saved.error != AppError.Cancelled) {
                                onNotice(exportErrorText(saved.error))
                            }
                        }
                    }

                    is Outcome.Err -> onNotice(exportErrorText(result.error))
                }
            } finally {
                isExporting = false
            }
        }
    }

    fun confirmDelete() {
        val target = pendingDelete ?: return
        pendingDelete = null
        scope.launch {
            autosaveJob?.cancel()
            saveCurrentNow()
            saveMutex.withLock {
                val current = when (val result = repository.get(target.id)) {
                    is Outcome.Ok -> result.value
                    is Outcome.Err -> {
                        if (result.error is AppError.NoteNotFound) {
                            removeFromList(target.id)
                        } else {
                            onNotice(errorText(result.error))
                        }
                        return@withLock
                    }
                }
                when (val result = repository.delete(current.id, current.revision)) {
                    is Outcome.Ok -> removeFromList(current.id)
                    is Outcome.Err -> {
                        onNotice(errorText(result.error))
                        if (result.error is AppError.Conflict) reload()
                    }
                }
            }
        }
    }

    fun flushAndThen(action: () -> Unit) {
        autosaveJob?.cancel()
        scope.launch {
            saveCurrentNow()
            action()
        }
    }

    private fun open(note: Note) {
        selected = note
        title = note.title
        markdown = note.markdown
        pinned = note.pinned
        isPreview = false
        notes = sortNotes(replaceOrAdd(notes, note))
    }

    private fun clearEditor() {
        autosaveJob?.cancel()
        selected = null
        title = ""
        markdown = ""
        pinned = false
        isPreview = false
    }

    private fun removeFromList(id: String) {
        notes = notes.filterNot { it.id == id }
        if (selected?.id == id) clearEditor()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = scope.launch {
            delay(AUTOSAVE_DELAY_MILLIS)
            autosaveJob = null
            saveCurrentNow()
        }
    }

    private suspend fun saveCurrentNow() {
        saveMutex.withLock {
            val snapshot = selected ?: return
            val currentTitle = title
            val currentMarkdown = markdown
            val currentPinned = pinned
            if (snapshot.title == currentTitle &&
                snapshot.markdown == currentMarkdown &&
                snapshot.pinned == currentPinned
            ) {
                return
            }

            isSaving = true
            try {
                when (val result = repository.update(
                    note = snapshot,
                    title = currentTitle,
                    markdown = currentMarkdown,
                    pinned = currentPinned,
                )) {
                    is Outcome.Ok -> {
                        val updated = result.value
                        notes = sortNotes(replaceOrAdd(notes, updated))
                        if (selected?.id == updated.id) selected = updated
                    }
                    is Outcome.Err -> {
                        onNotice(errorText(result.error))
                        if (result.error is AppError.Conflict) {
                            when (val fresh = repository.get(snapshot.id)) {
                                is Outcome.Ok -> {
                                    notes = sortNotes(replaceOrAdd(notes, fresh.value))
                                    if (selected?.id == fresh.value.id) {
                                        selected = fresh.value
                                    }
                                    if (isDirty()) scheduleAutosave()
                                }
                                is Outcome.Err -> Unit
                            }
                        }
                    }
                }
            } finally {
                isSaving = false
            }
        }
    }

    private fun isDirty(): Boolean {
        val note = selected ?: return false
        return note.title != title || note.markdown != markdown || note.pinned != pinned
    }

    private fun replaceOrAdd(notes: List<Note>, note: Note): List<Note> {
        val index = notes.indexOfFirst { it.id == note.id }
        return if (index >= 0) {
            notes.toMutableList().also { it[index] = note }
        } else {
            notes + note
        }
    }

    private fun sortNotes(notes: List<Note>): List<Note> =
        notes.sortedWith(
            compareByDescending<Note> { it.pinned }
                .thenByDescending { it.updatedAtEpochMillis }
                .thenBy { it.title.lowercase() },
        )

    private fun exportFileName(note: Note): String {
        val source = title.ifBlank { note.title }.ifBlank { "Notiz" }
        val cleaned = buildString(source.length) {
            for (char in source) {
                val replacement = when {
                    char == '/' || char == '\\' || char == ':' || char == '*' ||
                        char == '?' || char == '"' || char == '<' || char == '>' ||
                        char == '|' -> '_'

                    char.code < 0x20 -> '_'
                    else -> char
                }
                append(replacement)
            }
        }.trim().trim('.').take(80)
        return cleaned.ifBlank { "Notiz" }
    }

    private fun exportErrorText(error: AppError): String = when (error) {
        is AppError.Io -> "Export fehlgeschlagen: ${error.message}"
        AppError.PayloadTooLarge -> "Die Notiz ist zu groß für den Export."
        AppError.Cancelled -> "Export abgebrochen."
        is AppError.UnsupportedFormat -> "Dieses Exportformat wird nicht unterstützt."
        else -> "Export fehlgeschlagen."
    }

    private fun errorText(error: AppError): String = when (error) {
        AppError.VaultLocked -> "Der Vault ist gesperrt."
        is AppError.NoteNotFound -> "Die Notiz wurde gelöscht."
        is AppError.Conflict -> "Die Notiz wurde zwischenzeitlich geändert."
        AppError.PayloadTooLarge -> "Die Notiz ist zu groß (maximal 2 MiB)."
        AppError.IntegrityFailure -> "Die Notiz konnte nicht entschlüsselt werden."
        AppError.DatabaseCorrupt -> "Die Notizdaten sind beschädigt."
        is AppError.Io -> "Speicherfehler: ${error.message}"
        else -> "Vorgang fehlgeschlagen."
    }

    private companion object {
        const val AUTOSAVE_DELAY_MILLIS = 600L
    }
}
