package de.notizen.desktop

import de.notizen.app.platform.DocumentAccess
import de.notizen.app.platform.DocumentLimits
import de.notizen.app.platform.IncomingFile
import de.notizen.app.platform.OutgoingFile
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.SwingUtilities

/**
 * Desktop file dialogs. AWT's native FileDialog is used for files and Swing's
 * JFileChooser for directories. Every dialog is opened on the EDT.
 */
class DesktopDocumentAccess : DocumentAccess {

    override suspend fun pickFiles(multiple: Boolean): Outcome<List<IncomingFile>> =
        withContext(Dispatchers.IO) {
            try {
                val selected = onEdt {
                    val dialog = FileDialog(null as Frame?, "Dateien auswählen", FileDialog.LOAD)
                    dialog.isMultipleMode = multiple
                    dialog.isVisible = true
                    dialog.files.toList()
                }
                if (selected.isEmpty()) {
                    Outcome.Err(AppError.Cancelled)
                } else {
                    readFiles(selected.map { it.toPath() }, relativeTo = null)
                }
            } catch (e: Exception) {
                ioFailure(e)
            }
        }

    override suspend fun pickFolder(): Outcome<List<IncomingFile>> =
        withContext(Dispatchers.IO) {
            try {
                val root = onEdt {
                    val chooser = JFileChooser().apply {
                        dialogTitle = "Ordner auswählen"
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        isMultiSelectionEnabled = false
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        chooser.selectedFile?.toPath()
                    } else {
                        null
                    }
                } ?: return@withContext Outcome.Err(AppError.Cancelled)

                val paths = ArrayList<Path>()
                Files.walk(root, 64).limit(100_000).use { stream ->
                    stream.forEach { path ->
                        if (Files.isRegularFile(path) && !Files.isSymbolicLink(path)) {
                            paths.add(path)
                        }
                    }
                }
                if (paths.size > DocumentLimits.MAX_FILES) {
                    return@withContext Outcome.Err(AppError.PayloadTooLarge)
                }
                val base = root.parent ?: root
                readFiles(paths, relativeTo = base)
            } catch (e: Exception) {
                ioFailure(e)
            }
        }

    override suspend fun saveFile(
        defaultName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Outcome<String> = withContext(Dispatchers.IO) {
        try {
            val target = onEdt {
                val dialog = FileDialog(null as Frame?, "Speichern", FileDialog.SAVE)
                dialog.file = defaultName
                dialog.isVisible = true
                val name = dialog.file ?: return@onEdt null
                File(dialog.directory ?: "", name)
            } ?: return@withContext Outcome.Err(AppError.Cancelled)

            if (target.exists()) {
                val overwrite = onEdt {
                    JOptionPane.showConfirmDialog(
                        null,
                        "„${target.name}“ existiert bereits. Überschreiben?",
                        "Datei überschreiben",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE,
                    ) == JOptionPane.YES_OPTION
                }
                if (!overwrite) return@withContext Outcome.Err(AppError.Cancelled)
            }

            target.parentFile?.mkdirs()
            Files.write(target.toPath(), bytes)
            Outcome.Ok(target.absolutePath)
        } catch (e: Exception) {
            ioFailure(e)
        }
    }

    override suspend fun saveFiles(
        folderName: String,
        files: List<OutgoingFile>,
    ): Outcome<String> = withContext(Dispatchers.IO) {
        try {
            val parent = onEdt {
                val chooser = JFileChooser().apply {
                    dialogTitle = "Zielordner auswählen"
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                    isMultiSelectionEnabled = false
                }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    chooser.selectedFile?.toPath()
                } else {
                    null
                }
            } ?: return@withContext Outcome.Err(AppError.Cancelled)

            val name = sanitizeName(folderName).ifBlank { "notiZen-Export" }
            val target = uniqueDirectory(parent, name)
            Files.createDirectories(target)

            for (file in files) {
                val relative = sanitizeRelativePath(file.relativePath)
                    ?: return@withContext Outcome.Err(AppError.InvalidParameter("path"))
                val destination = target.resolve(relative).normalize()
                if (!destination.startsWith(target)) {
                    return@withContext Outcome.Err(AppError.InvalidParameter("path"))
                }
                destination.parent?.let(Files::createDirectories)
                Files.write(destination, file.bytes)
            }
            Outcome.Ok(target.toAbsolutePath().toString())
        } catch (e: Exception) {
            ioFailure(e)
        }
    }

    private fun readFiles(
        paths: List<Path>,
        relativeTo: Path?,
    ): Outcome<List<IncomingFile>> {
        if (paths.size > DocumentLimits.MAX_FILES) {
            return Outcome.Err(AppError.PayloadTooLarge)
        }
        val files = ArrayList<IncomingFile>(paths.size)
        var total = 0L
        for (path in paths) {
            if (!Files.isRegularFile(path)) continue
            val size = try {
                Files.size(path)
            } catch (e: Exception) {
                return ioFailure(e)
            }
            if (size > DocumentLimits.MAX_FILE_BYTES) {
                return Outcome.Err(AppError.PayloadTooLarge)
            }
            total += size
            if (total > DocumentLimits.MAX_TOTAL_BYTES) {
                return Outcome.Err(AppError.PayloadTooLarge)
            }
            val bytes = try {
                Files.readAllBytes(path)
            } catch (e: Exception) {
                return ioFailure(e)
            }
            val relative = if (relativeTo == null) {
                path.fileName.toString()
            } else {
                relativeTo.relativize(path).toString().replace(File.separatorChar, '/')
            }
            files += IncomingFile(path.fileName.toString(), relative, bytes)
        }
        return Outcome.Ok(files)
    }

    private fun uniqueDirectory(parent: Path, name: String): Path {
        var candidate = parent.resolve(name)
        var suffix = 2
        while (Files.exists(candidate)) {
            candidate = parent.resolve("$name ($suffix)")
            suffix++
        }
        return candidate
    }

    private fun sanitizeName(name: String): String =
        name.replace('/', '_')
            .replace('\\', '_')
            .replace("\u0000", "")
            .trim()

    private fun sanitizeRelativePath(raw: String): String? {
        if (raw.contains('\u0000')) return null
        val normalized = raw.replace('\\', '/').trim()
        if (normalized.isEmpty() || normalized.startsWith("/")) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        return parts.joinToString(File.separator)
    }

    private fun <T> onEdt(block: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return block()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    private fun <T> ioFailure(e: Exception): Outcome<T> =
        Outcome.Err(
            AppError.Io("Dateizugriff fehlgeschlagen: ${e.message ?: e::class.simpleName}"),
        )
}
