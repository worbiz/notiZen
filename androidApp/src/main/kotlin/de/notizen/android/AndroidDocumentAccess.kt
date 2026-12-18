package de.notizen.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import de.notizen.app.platform.DocumentAccess
import de.notizen.app.platform.DocumentLimits
import de.notizen.app.platform.IncomingFile
import de.notizen.app.platform.OutgoingFile
import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.coroutines.resume

/**
 * Storage Access Framework implementation. No storage permission is required;
 * the user grants access per file or folder through the system picker.
 *
 * Launchers must be registered before the activity starts, therefore this
 * class is created in [ComponentActivity.onCreate] before `setContent`.
 */
class AndroidDocumentAccess(
    private val activity: ComponentActivity,
) : DocumentAccess {

    private val resolver: ContentResolver get() = activity.contentResolver

    private var singleContinuation: kotlinx.coroutines.CancellableContinuation<Uri?>? = null
    private var multipleContinuation: kotlinx.coroutines.CancellableContinuation<List<Uri>>? = null
    private var treeContinuation: kotlinx.coroutines.CancellableContinuation<Uri?>? = null
    private var createContinuation: kotlinx.coroutines.CancellableContinuation<Uri?>? = null

    private val openSingle: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val continuation = singleContinuation
            singleContinuation = null
            continuation?.resume(uri)
        }

    private val openMultiple: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            val continuation = multipleContinuation
            multipleContinuation = null
            continuation?.resume(uris)
        }

    private val openTree: ActivityResultLauncher<Uri?> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            val continuation = treeContinuation
            treeContinuation = null
            continuation?.resume(uri)
        }

    private val createDocument: ActivityResultLauncher<Intent> =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = if (result.resultCode == android.app.Activity.RESULT_OK) {
                result.data?.data
            } else {
                null
            }
            val continuation = createContinuation
            createContinuation = null
            continuation?.resume(uri)
        }

    override suspend fun pickFiles(multiple: Boolean): Outcome<List<IncomingFile>> {
        val uris = try {
            withContext(Dispatchers.Main) {
                if (multiple) awaitMultiple() else listOfNotNull(awaitSingle())
            }
        } catch (e: Exception) {
            return ioFailure(e)
        }
        if (uris.isEmpty()) return Outcome.Err(AppError.Cancelled)

        return withContext(Dispatchers.IO) {
            try {
                if (uris.size > DocumentLimits.MAX_FILES) {
                    return@withContext Outcome.Err(AppError.PayloadTooLarge)
                }
                val files = ArrayList<IncomingFile>(uris.size)
                var total = 0L
                for (uri in uris) {
                    val name = displayName(uri)
                    val file = readIncoming(uri, displayName = name, relativePath = name)
                    total += file.bytes.size
                    if (total > DocumentLimits.MAX_TOTAL_BYTES) {
                        return@withContext Outcome.Err(AppError.PayloadTooLarge)
                    }
                    files += file
                }
                Outcome.Ok(files)
            } catch (_: LimitExceeded) {
                Outcome.Err(AppError.PayloadTooLarge)
            } catch (e: Exception) {
                ioFailure(e)
            }
        }
    }

    override suspend fun pickFolder(): Outcome<List<IncomingFile>> {
        val tree = try {
            withContext(Dispatchers.Main) { awaitTree() }
        } catch (e: Exception) {
            return ioFailure(e)
        } ?: return Outcome.Err(AppError.Cancelled)

        return withContext(Dispatchers.IO) {
            try {
                val root = DocumentFile.fromTreeUri(activity, tree)
                    ?: return@withContext Outcome.Err(AppError.Io("Ordner ist nicht lesbar"))
                val rootName = sanitizeName(root.name ?: "Ordner").ifBlank { "Ordner" }
                val files = ArrayList<IncomingFile>()
                var total = 0L
                var visitedNodes = 0

                fun walk(directory: DocumentFile, prefix: String, depth: Int) {
                    if (depth > MAX_DEPTH) throw LimitExceeded()
                    for (child in directory.listFiles()) {
                        visitedNodes++
                        if (visitedNodes > DocumentLimits.MAX_FILES * 16) throw LimitExceeded()
                        val name = sanitizeName(child.name ?: continue)
                        if (name.isEmpty() || name == "." || name == "..") continue
                        if (child.isDirectory) {
                            walk(child, "$prefix$name/", depth + 1)
                        } else if (child.isFile) {
                            if (files.size >= DocumentLimits.MAX_FILES) throw LimitExceeded()
                            val relativePath = "$prefix$name"
                            val file = readIncoming(child.uri, displayName = name, relativePath = relativePath)
                            total += file.bytes.size
                            if (total > DocumentLimits.MAX_TOTAL_BYTES) throw LimitExceeded()
                            files += file
                        }
                    }
                }

                walk(root, "$rootName/", depth = 0)
                Outcome.Ok(files)
            } catch (_: LimitExceeded) {
                Outcome.Err(AppError.PayloadTooLarge)
            } catch (e: Exception) {
                ioFailure(e)
            }
        }
    }

    override suspend fun saveFile(
        defaultName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Outcome<String> {
        val uri = try {
            withContext(Dispatchers.Main) { awaitCreate(defaultName, mimeType) }
        } catch (e: Exception) {
            return ioFailure(e)
        } ?: return Outcome.Err(AppError.Cancelled)

        return withContext(Dispatchers.IO) {
            try {
                resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                    ?: throw IOException("Zieldatei ist nicht beschreibbar")
                Outcome.Ok(displayName(uri))
            } catch (e: Exception) {
                ioFailure(e)
            }
        }
    }

    override suspend fun saveFiles(
        folderName: String,
        files: List<OutgoingFile>,
    ): Outcome<String> {
        val tree = try {
            withContext(Dispatchers.Main) { awaitTree() }
        } catch (e: Exception) {
            return ioFailure(e)
        } ?: return Outcome.Err(AppError.Cancelled)

        return withContext(Dispatchers.IO) {
            try {
                val parent = DocumentFile.fromTreeUri(activity, tree)
                    ?: return@withContext Outcome.Err(AppError.Io("Zielordner ist nicht lesbar"))
                val base = sanitizeName(folderName).ifBlank { "notiZen-Export" }
                val target = parent.createDirectory(uniqueName(parent, base))
                    ?: throw IOException("Ordner konnte nicht erstellt werden")

                for (file in files) {
                    val parts = sanitizeRelativePath(file.relativePath)
                        ?: return@withContext Outcome.Err(AppError.InvalidParameter("path"))
                    if (parts.size > MAX_DEPTH) {
                        return@withContext Outcome.Err(AppError.InvalidParameter("path"))
                    }
                    var directory = target
                    for (part in parts.dropLast(1)) {
                        directory = directory.findFile(part)?.takeIf { it.isDirectory }
                            ?: directory.createDirectory(part)
                            ?: throw IOException("Unterordner konnte nicht erstellt werden")
                    }
                    val leaf = directory.createFile("application/octet-stream", parts.last())
                        ?: throw IOException("Datei konnte nicht erstellt werden")
                    resolver.openOutputStream(leaf.uri, "wt")?.use { it.write(file.bytes) }
                        ?: throw IOException("Datei ist nicht beschreibbar")
                }
                Outcome.Ok(target.name ?: base)
            } catch (e: Exception) {
                ioFailure(e)
            }
        }
    }

    /** Cancels pending pickers when the activity is destroyed. */
    fun cancelPending() {
        singleContinuation?.cancel()
        singleContinuation = null
        multipleContinuation?.cancel()
        multipleContinuation = null
        treeContinuation?.cancel()
        treeContinuation = null
        createContinuation?.cancel()
        createContinuation = null
    }

    // ------------------------------------------------------------- internals

    private suspend fun awaitSingle(): Uri? = suspendCancellableCoroutine { continuation ->
        singleContinuation = continuation
        continuation.invokeOnCancellation {
            if (singleContinuation === continuation) singleContinuation = null
        }
        openSingle.launch(arrayOf("*/*"))
    }

    private suspend fun awaitMultiple(): List<Uri> = suspendCancellableCoroutine { continuation ->
        multipleContinuation = continuation
        continuation.invokeOnCancellation {
            if (multipleContinuation === continuation) multipleContinuation = null
        }
        openMultiple.launch(arrayOf("*/*"))
    }

    private suspend fun awaitTree(): Uri? = suspendCancellableCoroutine { continuation ->
        treeContinuation = continuation
        continuation.invokeOnCancellation {
            if (treeContinuation === continuation) treeContinuation = null
        }
        openTree.launch(null)
    }

    private suspend fun awaitCreate(defaultName: String, mimeType: String): Uri? =
        suspendCancellableCoroutine { continuation ->
            createContinuation = continuation
            continuation.invokeOnCancellation {
                if (createContinuation === continuation) createContinuation = null
            }
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mimeType.ifBlank { "application/octet-stream" }
                putExtra(Intent.EXTRA_TITLE, defaultName)
            }
            createDocument.launch(intent)
        }

    private fun readIncoming(uri: Uri, displayName: String, relativePath: String): IncomingFile {
        val name = sanitizeName(displayName).ifBlank { "datei" }
        val safeRelativePath = sanitizeRelativePath(relativePath)?.joinToString("/")
            ?: name
        val declaredSize = querySize(uri)
        if (declaredSize != null && declaredSize > DocumentLimits.MAX_FILE_BYTES) {
            throw LimitExceeded()
        }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > DocumentLimits.MAX_FILE_BYTES) throw LimitExceeded()
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw IOException("Datei ist nicht lesbar")
        return IncomingFile(name = name, relativePath = safeRelativePath, bytes = bytes)
    }

    private fun displayName(uri: Uri): String {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "datei"
    }

    private fun querySize(uri: Uri): Long? = try {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun uniqueName(parent: DocumentFile, base: String): String {
        if (parent.findFile(base) == null) return base
        var suffix = 2
        while (parent.findFile("$base ($suffix)") != null && suffix < 10_000) {
            suffix++
        }
        return "$base ($suffix)"
    }

    private fun sanitizeName(raw: String): String = raw
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace("\u0000", "")
        .trim()

    private fun sanitizeRelativePath(raw: String): List<String>? {
        if (raw.contains('\u0000')) return null
        val normalized = raw.replace('\\', '/').trim()
        if (normalized.isEmpty() || normalized.startsWith("/")) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty() || parts.any { it == ".." }) return null
        return parts
    }

    private fun <T> ioFailure(e: Exception): Outcome<T> =
        Outcome.Err(
            AppError.Io("Dateizugriff fehlgeschlagen: ${e.message ?: e::class.simpleName}"),
        )

    private class LimitExceeded : Exception()

    private companion object {
        const val BUFFER_BYTES = 16 * 1024
        const val MAX_DEPTH = 64
    }
}
