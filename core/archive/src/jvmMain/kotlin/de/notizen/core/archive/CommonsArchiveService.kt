package de.notizen.core.archive

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import org.apache.commons.compress.PasswordRequiredException
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.zip.UnsupportedZipFeatureException
import org.apache.commons.compress.archivers.zip.Zip64Mode
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.lzma.LZMACompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Bounded, local-only archive support based on Apache Commons Compress.
 *
 * Archives are processed in memory. [ArchiveLimits] bounds entry count and
 * total size, so malicious archives cannot exhaust the process heap. Absolute
 * paths, drive letters, `..` segments and links are rejected.
 */
class CommonsArchiveService : ArchiveService {

    override fun detectFormat(fileName: String, content: ByteArray?): ArchiveFormat? {
        val byName = detectFormatByName(fileName)
        val byMagic = content?.let(::detectFormatByMagic)
        if (byMagic == null) return byName
        if (byName == null) return byMagic

        // Compound tar wrappers keep their extension because the outer magic
        // only identifies the compression container, not the archived payload.
        val outerFormat = when (byName) {
            ArchiveFormat.TAR_GZ -> ArchiveFormat.GZ
            ArchiveFormat.TAR_BZ2 -> ArchiveFormat.BZ2
            ArchiveFormat.TAR_XZ -> ArchiveFormat.XZ
            ArchiveFormat.TAR_LZMA -> ArchiveFormat.LZMA
            ArchiveFormat.TAR_7Z -> ArchiveFormat.SEVEN_ZIP
            else -> null
        }
        if (outerFormat != null && byMagic == outerFormat) return byName

        return byMagic
    }

    private fun detectFormatByName(fileName: String): ArchiveFormat? {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.TAR_GZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") || lower.endsWith(".tbz") ->
                ArchiveFormat.TAR_BZ2

            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveFormat.TAR_XZ
            lower.endsWith(".tar.lzma") || lower.endsWith(".tlz") -> ArchiveFormat.TAR_LZMA
            lower.endsWith(".tar.7z") -> ArchiveFormat.TAR_7Z
            lower.endsWith(".tar") -> ArchiveFormat.TAR
            lower.endsWith(".7z") -> ArchiveFormat.SEVEN_ZIP
            lower.endsWith(".zip") -> ArchiveFormat.ZIP
            lower.endsWith(".gz") -> ArchiveFormat.GZ
            lower.endsWith(".bz2") -> ArchiveFormat.BZ2
            lower.endsWith(".xz") -> ArchiveFormat.XZ
            lower.endsWith(".lzma") -> ArchiveFormat.LZMA
            else -> null
        }
    }

    private fun detectFormatByMagic(content: ByteArray): ArchiveFormat? {
        if (content.size < 4) return null
        return when {
            content.startsWith(0x50, 0x4B, 0x03, 0x04) ||
                content.startsWith(0x50, 0x4B, 0x05, 0x06) ||
                content.startsWith(0x50, 0x4B, 0x07, 0x08) -> ArchiveFormat.ZIP

            content.size >= 6 &&
                content[0] == 0x37.toByte() &&
                content[1] == 0x7A.toByte() &&
                content[2] == 0xBC.toByte() &&
                content[3] == 0xAF.toByte() &&
                content[4] == 0x27.toByte() &&
                content[5] == 0x1C.toByte() -> ArchiveFormat.SEVEN_ZIP

            content[0] == 0x1F.toByte() && content[1] == 0x8B.toByte() -> ArchiveFormat.GZ
            content[0] == 'B'.code.toByte() &&
                content[1] == 'Z'.code.toByte() &&
                content[2] == 'h'.code.toByte() -> ArchiveFormat.BZ2

            content.size >= 6 &&
                content[0] == 0xFD.toByte() &&
                content[1] == 0x37.toByte() &&
                content[2] == 0x7A.toByte() &&
                content[3] == 0x58.toByte() &&
                content[4] == 0x5A.toByte() &&
                content[5] == 0x00.toByte() -> ArchiveFormat.XZ

            content[0] == 0x5D.toByte() && content.size >= 13 -> ArchiveFormat.LZMA
            isTarMagic(content) -> ArchiveFormat.TAR
            else -> null
        }
    }

    private fun isTarMagic(content: ByteArray): Boolean {
        if (content.size < 263) return false
        val magic = content.copyOfRange(257, 263)
        return magic.contentEquals("ustar\u0000".toByteArray(Charsets.US_ASCII)) ||
            magic.contentEquals("ustar ".toByteArray(Charsets.US_ASCII))
    }

    private fun ByteArray.startsWith(vararg bytes: Int): Boolean {
        if (size < bytes.size) return false
        return bytes.indices.all { this[it] == bytes[it].toByte() }
    }

    override fun list(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String?,
        limits: ArchiveLimits,
    ): Outcome<List<ArchiveEntryInfo>> = attempt {
        collect(input, format, fileName, limits, withContent = false)
            .entries
            .map { entry ->
                ArchiveEntryInfo(
                    path = entry.path,
                    isDirectory = entry.isDirectory,
                    uncompressedSizeBytes = entry.size,
                )
            }
    }

    override fun extract(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String?,
        limits: ArchiveLimits,
    ): Outcome<ArchiveExtraction> = attempt {
        val collected = collect(input, format, fileName, limits, withContent = true)
        ArchiveExtraction(
            files = collected.entries
                .filter { !it.isDirectory && it.bytes != null }
                .map { ExtractedArchiveFile(it.path, requireNotNull(it.bytes)) },
            skippedEntries = collected.skipped,
        )
    }

    override fun createZip(files: List<ArchiveInputFile>): Outcome<ByteArray> = attempt {
        if (files.size > ArchiveLimits().maxEntries) {
            throw ArchiveFailure(AppError.ArchiveLimitExceeded)
        }
        val total = files.sumOf { it.bytes.size.toLong() }
        if (total > MAX_ZIP_BYTES) throw ArchiveFailure(AppError.PayloadTooLarge)

        val output = ByteArrayOutputStream()
        ZipArchiveOutputStream(output).use { zip ->
            zip.setUseZip64(Zip64Mode.AsNeeded)
            for (file in files) {
                val name = sanitizePath(file.path)
                    ?: throw ArchiveFailure(AppError.InvalidParameter("archivePath"))
                val entry = ZipArchiveEntry(name)
                entry.size = file.bytes.size.toLong()
                zip.putArchiveEntry(entry)
                zip.write(file.bytes)
                zip.closeArchiveEntry()
            }
            zip.finish()
        }
        output.toByteArray()
    }

    // ---------------------------------------------------------------- internals

    private class RawEntry(
        val path: String,
        val isDirectory: Boolean,
        val size: Long?,
        val bytes: ByteArray?,
    )

    private class Collected(
        val entries: List<RawEntry>,
        val skipped: Int,
    )

    private fun collect(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String?,
        limits: ArchiveLimits,
        withContent: Boolean,
    ): Collected {
        if (input.isEmpty()) throw ArchiveFailure(AppError.InvalidParameter("archive"))
        val budget = ReadBudget(limits)
        return when (format) {
            ArchiveFormat.ZIP -> readZip(input, budget, withContent)

            ArchiveFormat.SEVEN_ZIP -> readSevenZip(input, budget, withContent)

            ArchiveFormat.TAR,
            ArchiveFormat.TAR_GZ,
            ArchiveFormat.TAR_BZ2,
            ArchiveFormat.TAR_XZ,
            ArchiveFormat.TAR_LZMA,
            -> readTar(tarStream(input, format), budget, withContent)

            ArchiveFormat.TAR_7Z -> {
                val outer = readSevenZip(input, ReadBudget(limits), withContent = true)
                val payloads = outer.entries.filter { !it.isDirectory && it.bytes != null }
                if (payloads.size != 1) {
                    throw ArchiveFailure(AppError.UnsupportedFormat("TAR.7Z"))
                }
                readTar(
                    ByteArrayInputStream(requireNotNull(payloads.single().bytes)),
                    budget,
                    withContent,
                )
            }

            ArchiveFormat.GZ,
            ArchiveFormat.BZ2,
            ArchiveFormat.XZ,
            ArchiveFormat.LZMA,
            -> readSingleStream(input, format, fileName, budget, withContent)
        }
    }

    private fun readZip(
        input: ByteArray,
        budget: ReadBudget,
        withContent: Boolean,
    ): Collected {
        val entries = ArrayList<RawEntry>()
        var skipped = 0
        ZipFile(SeekableInMemoryByteChannel(input)).use { zip ->
            val enumeration = zip.entries
            while (enumeration.hasMoreElements()) {
                val entry = enumeration.nextElement()
                val path = sanitizePath(entry.name)
                if (path == null) {
                    skipped++
                    continue
                }
                if (entry.isDirectory) {
                    budget.beginEntry(null)
                    entries += RawEntry(path, isDirectory = true, size = null, bytes = null)
                    continue
                }
                val readable = try {
                    zip.canReadEntryData(entry)
                } catch (e: UnsupportedZipFeatureException) {
                    false
                }
                if (!readable) throw ArchiveFailure(AppError.ArchiveEncryptedUnsupported)

                val size = entry.size.takeIf { it >= 0 }
                budget.beginEntry(size)
                val bytes = if (withContent) {
                    zip.getInputStream(entry).use { stream -> budget.readFully(stream) }
                } else {
                    null
                }
                entries += RawEntry(path, isDirectory = false, size = size, bytes = bytes)
            }
        }
        return Collected(entries, skipped)
    }

    private fun readSevenZip(
        input: ByteArray,
        budget: ReadBudget,
        withContent: Boolean,
    ): Collected {
        val entries = ArrayList<RawEntry>()
        var skipped = 0
        try {
            SevenZFile(SeekableInMemoryByteChannel(input)).use { seven ->
                for (entry in seven.entries) {
                    collectSevenZEntry(seven, entry, budget, withContent, entries, onSkip = { skipped++ })
                }
            }
        } catch (e: PasswordRequiredException) {
            throw ArchiveFailure(AppError.ArchiveEncryptedUnsupported)
        }
        return Collected(entries, skipped)
    }

    private fun collectSevenZEntry(
        seven: SevenZFile,
        entry: SevenZArchiveEntry,
        budget: ReadBudget,
        withContent: Boolean,
        entries: MutableList<RawEntry>,
        onSkip: () -> Unit,
    ) {
        val path = sanitizePath(entry.name)
        if (path == null) {
            onSkip()
            return
        }
        if (entry.isDirectory || !entry.hasStream()) {
            budget.beginEntry(null)
            entries += RawEntry(path, isDirectory = true, size = null, bytes = null)
            return
        }
        val size = entry.size.takeIf { it >= 0 }
        budget.beginEntry(size)
        val bytes = if (withContent) {
            seven.getInputStream(entry).use { stream -> budget.readFully(stream) }
        } else {
            null
        }
        entries += RawEntry(path, isDirectory = false, size = size, bytes = bytes)
    }

    private fun readTar(
        stream: InputStream,
        budget: ReadBudget,
        withContent: Boolean,
    ): Collected {
        val entries = ArrayList<RawEntry>()
        var skipped = 0
        TarArchiveInputStream(stream).use { tar ->
            while (true) {
                val entry: TarArchiveEntry = tar.nextEntry ?: break
                if (entry.isLink || entry.isSymbolicLink) {
                    skipped++
                    continue
                }
                val path = sanitizePath(entry.name)
                if (path == null) {
                    skipped++
                    continue
                }
                if (entry.isDirectory) {
                    budget.beginEntry(null)
                    entries += RawEntry(path, isDirectory = true, size = null, bytes = null)
                    continue
                }
                val size = entry.size.takeIf { it >= 0 }
                budget.beginEntry(size)
                val bytes = if (withContent) budget.readFully(tar) else null
                entries += RawEntry(path, isDirectory = false, size = size, bytes = bytes)
            }
        }
        return Collected(entries, skipped)
    }

    private fun readSingleStream(
        input: ByteArray,
        format: ArchiveFormat,
        fileName: String?,
        budget: ReadBudget,
        withContent: Boolean,
    ): Collected {
        val decompressed = when (format) {
            ArchiveFormat.GZ -> GzipCompressorInputStream(ByteArrayInputStream(input))
            ArchiveFormat.BZ2 -> BZip2CompressorInputStream(ByteArrayInputStream(input))
            ArchiveFormat.XZ -> XZCompressorInputStream(ByteArrayInputStream(input))
            ArchiveFormat.LZMA -> LZMACompressorInputStream(ByteArrayInputStream(input))
            else -> throw ArchiveFailure(AppError.UnsupportedFormat(format.displayName))
        }
        decompressed.use { stream ->
            budget.beginEntry(null)
            val bytes = if (withContent) budget.readFully(stream) else null
            val name = singleStreamName(fileName, format)
            return Collected(
                entries = listOf(RawEntry(name, isDirectory = false, size = null, bytes = bytes)),
                skipped = 0,
            )
        }
    }

    private fun tarStream(input: ByteArray, format: ArchiveFormat): InputStream {
        val raw = ByteArrayInputStream(input)
        return when (format) {
            ArchiveFormat.TAR -> raw
            ArchiveFormat.TAR_GZ -> GzipCompressorInputStream(raw)
            ArchiveFormat.TAR_BZ2 -> BZip2CompressorInputStream(raw)
            ArchiveFormat.TAR_XZ -> XZCompressorInputStream(raw)
            ArchiveFormat.TAR_LZMA -> LZMACompressorInputStream(raw)
            else -> throw ArchiveFailure(AppError.UnsupportedFormat(format.displayName))
        }
    }

    private fun singleStreamName(fileName: String?, format: ArchiveFormat): String {
        val name = fileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() }
            ?: return "entpackt"
        val suffix = "." + format.extension
        return if (name.lowercase().endsWith(suffix)) {
            name.dropLast(suffix.length).ifBlank { "entpackt" }
        } else {
            "$name.entpackt"
        }
    }

    /** Returns a safe relative path or null if the entry must be rejected. */
    private fun sanitizePath(raw: String): String? {
        if (raw.contains('\u0000')) return null
        val normalized = raw.replace('\\', '/').trim()
        if (normalized.isEmpty()) return null
        if (normalized.startsWith("/")) return null
        if (normalized.length >= 2 && normalized[1] == ':' && normalized[0].isLetter()) return null

        val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty()) return null
        if (parts.any { it == ".." }) return null
        return parts.joinToString("/")
    }

    private class ReadBudget(private val limits: ArchiveLimits) {
        private var entryCount = 0
        private var totalBytes = 0L

        fun beginEntry(declaredSize: Long?) {
            entryCount++
            if (entryCount > limits.maxEntries) fail()
            if (declaredSize != null) {
                if (declaredSize > limits.maxEntryBytes) fail()
                if (declaredSize > 0 && totalBytes + declaredSize > limits.maxTotalBytes) fail()
            }
        }

        fun readFully(input: InputStream): ByteArray {
            val remaining = limits.maxTotalBytes - totalBytes
            if (remaining <= 0) fail()
            val entryLimit = minOf(limits.maxEntryBytes, remaining)

            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_BYTES)
            var entryBytes = 0L
            while (true) {
                val read = try {
                    input.read(buffer)
                } catch (e: PasswordRequiredException) {
                    throw ArchiveFailure(AppError.ArchiveEncryptedUnsupported)
                }
                if (read < 0) break
                entryBytes += read
                totalBytes += read
                if (entryBytes > entryLimit) fail()
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }

        private fun fail(): Nothing = throw ArchiveFailure(AppError.ArchiveLimitExceeded)
    }

    private inline fun <T> attempt(block: () -> T): Outcome<T> = try {
        Outcome.Ok(block())
    } catch (e: ArchiveFailure) {
        Outcome.Err(e.error)
    } catch (e: PasswordRequiredException) {
        Outcome.Err(AppError.ArchiveEncryptedUnsupported)
    } catch (e: UnsupportedZipFeatureException) {
        Outcome.Err(AppError.ArchiveEncryptedUnsupported)
    } catch (e: IOException) {
        Outcome.Err(AppError.Io("Archiv konnte nicht gelesen werden: ${e.message ?: "unbekannter Fehler"}"))
    } catch (e: IllegalArgumentException) {
        Outcome.Err(AppError.InvalidParameter("archive"))
    }

    private class ArchiveFailure(val error: AppError) : Exception(error.toString())

    private companion object {
        const val BUFFER_BYTES = 16 * 1024

        /** Upper bound for ZIPs created by notiZen before they are encrypted. */
        const val MAX_ZIP_BYTES = 512L * 1024 * 1024
    }
}
