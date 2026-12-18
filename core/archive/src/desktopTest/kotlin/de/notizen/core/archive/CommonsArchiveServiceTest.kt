package de.notizen.core.archive

import de.notizen.core.model.AppError
import de.notizen.core.model.Outcome
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.lzma.LZMACompressorOutputStream
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class CommonsArchiveServiceTest {

    private val service = CommonsArchiveService()

    @Test
    fun detectsAllSupportedFormats() {
        val cases = mapOf(
            "a.zip" to ArchiveFormat.ZIP,
            "a.7z" to ArchiveFormat.SEVEN_ZIP,
            "a.tar" to ArchiveFormat.TAR,
            "a.tar.gz" to ArchiveFormat.TAR_GZ,
            "a.tgz" to ArchiveFormat.TAR_GZ,
            "a.tar.bz2" to ArchiveFormat.TAR_BZ2,
            "a.tar.xz" to ArchiveFormat.TAR_XZ,
            "a.txz" to ArchiveFormat.TAR_XZ,
            "a.tar.lzma" to ArchiveFormat.TAR_LZMA,
            "a.tar.7z" to ArchiveFormat.TAR_7Z,
            "a.gz" to ArchiveFormat.GZ,
            "a.bz2" to ArchiveFormat.BZ2,
            "a.xz" to ArchiveFormat.XZ,
            "a.lzma" to ArchiveFormat.LZMA,
            "A.ZIP" to ArchiveFormat.ZIP,
        )
        cases.forEach { (name, expected) ->
            assertEquals(expected, service.detectFormat(name), "format for $name")
        }
        assertNull(service.detectFormat("notiz.txt"))
    }

    @Test
    fun detectsMagicBytesWithoutExtension() {
        val cases = listOf(
            "zip" to zipOf("a.txt" to "A".encodeToByteArray()),
            "7z" to sevenZOf("a.txt" to "A".encodeToByteArray()),
            "tar" to tarOf({ it }, listOf("a.txt" to "A".encodeToByteArray())),
            "gz" to gzipOf("A".encodeToByteArray()),
            "bz2" to bz2Of("A".encodeToByteArray()),
            "xz" to xzOf("A".encodeToByteArray()),
            "lzma" to lzmaOf("A".encodeToByteArray()),
        )
        val expected = mapOf(
            "zip" to ArchiveFormat.ZIP,
            "7z" to ArchiveFormat.SEVEN_ZIP,
            "tar" to ArchiveFormat.TAR,
            "gz" to ArchiveFormat.GZ,
            "bz2" to ArchiveFormat.BZ2,
            "xz" to ArchiveFormat.XZ,
            "lzma" to ArchiveFormat.LZMA,
        )
        for ((label, bytes) in cases) {
            assertEquals(
                expected[label],
                service.detectFormat("archive-without-extension", bytes),
                "magic detection for $label",
            )
        }
    }

    @Test
    fun magicDetectionReturnsNullForUnknownData() {
        assertNull(service.detectFormat("unknown", "not an archive".encodeToByteArray()))
        assertNull(service.detectFormat("empty", ByteArray(0)))
    }

    @Test
    fun extensionTakesPrecedenceOverMagicBytes() {
        val sevenZBytes = sevenZOf("a.txt" to "A".encodeToByteArray())
        val gzBytes = gzipOf("A".encodeToByteArray())
        assertEquals(ArchiveFormat.SEVEN_ZIP, service.detectFormat("archive.zip", sevenZBytes))
        assertEquals(ArchiveFormat.TAR_GZ, service.detectFormat("archive.tar.gz", gzBytes))
    }

    @Test
    fun zipRoundTrip() {
        val files = listOf(
            ArchiveInputFile("eins.txt", "Inhalt eins äöü".encodeToByteArray()),
            ArchiveInputFile("ordner/zwei.md", "# Zwei\nZeile".encodeToByteArray()),
        )
        val zip = ok(service.createZip(files))

        assertEquals(ArchiveFormat.ZIP, service.detectFormat("test.zip"))
        val listed = ok(service.list(zip, ArchiveFormat.ZIP, "test.zip"))
        assertEquals(listOf("eins.txt", "ordner/zwei.md"), listed.map { it.path })
        assertTrue(listed.all { !it.isDirectory })
        assertEquals(files[0].bytes.size.toLong(), listed[0].uncompressedSizeBytes)

        val extraction = ok(service.extract(zip, ArchiveFormat.ZIP, "test.zip"))
        assertEquals(0, extraction.skippedEntries)
        assertEquals(2, extraction.files.size)
        assertEquals("eins.txt", extraction.files[0].path)
        assertContentEquals(files[0].bytes, extraction.files[0].bytes)
        assertContentEquals(files[1].bytes, extraction.files[1].bytes)
    }

    @Test
    fun createZipRejectsTraversalPaths() {
        val error = error(service.createZip(listOf(ArchiveInputFile("../boese.txt", ByteArray(1)))))
        assertIs<AppError.InvalidParameter>(error)
    }

    @Test
    fun zipTraversalEntriesAreSkipped() {
        val zip = zipOf(
            "../boese.txt" to "boese".encodeToByteArray(),
            "/absolut.txt" to "absolut".encodeToByteArray(),
            "C:/windows.txt" to "windows".encodeToByteArray(),
            "ok.txt" to "ok".encodeToByteArray(),
        )

        val extraction = ok(service.extract(zip, ArchiveFormat.ZIP))
        assertEquals(listOf("ok.txt"), extraction.files.map { it.path })
        assertEquals(3, extraction.skippedEntries)
        assertEquals("ok", extraction.files.single().bytes.decodeToString())
    }

    @Test
    fun entrySizeLimitRejectsArchiveBomb() {
        val zip = zipOf("gross.txt" to ByteArray(8 * 1024) { 0x41 })
        val limits = ArchiveLimits(maxEntryBytes = 1024, maxTotalBytes = 64 * 1024)

        assertEquals(
            AppError.ArchiveLimitExceeded,
            error(service.extract(zip, ArchiveFormat.ZIP, limits = limits)),
        )
    }

    @Test
    fun entryCountLimitIsEnforced() {
        val zip = zipOf(
            "a.txt" to ByteArray(1),
            "b.txt" to ByteArray(1),
            "c.txt" to ByteArray(1),
        )
        val limits = ArchiveLimits(maxEntries = 2)

        assertEquals(
            AppError.ArchiveLimitExceeded,
            error(service.extract(zip, ArchiveFormat.ZIP, limits = limits)),
        )
    }

    @Test
    fun tarRoundTrip() {
        val tar = tarOf({ it }, listOf(
            "tar.txt" to "TAR Inhalt".encodeToByteArray(),
            "unter/tar.txt" to "verschachtelt".encodeToByteArray(),
        ))
        val listed = ok(service.list(tar, ArchiveFormat.TAR))
        assertEquals(listOf("tar.txt", "unter/tar.txt"), listed.map { it.path })
        val extraction = ok(service.extract(tar, ArchiveFormat.TAR))
        assertEquals("TAR Inhalt", extraction.files[0].bytes.decodeToString())
        assertEquals("verschachtelt", extraction.files[1].bytes.decodeToString())
    }

    @Test
    fun tarGzRoundTrip() {
        val tarGz = tarOf({ GzipCompressorOutputStream(it) }, listOf(
            "notiz.txt" to "TAR Inhalt".encodeToByteArray(),
            "unter/ordner.txt" to "verschachtelt".encodeToByteArray(),
        ))

        val listed = ok(service.list(tarGz, ArchiveFormat.TAR_GZ))
        assertEquals(listOf("notiz.txt", "unter/ordner.txt"), listed.map { it.path })

        val extraction = ok(service.extract(tarGz, ArchiveFormat.TAR_GZ))
        assertEquals("TAR Inhalt", extraction.files[0].bytes.decodeToString())
        assertEquals("verschachtelt", extraction.files[1].bytes.decodeToString())
    }

    @Test
    fun tarXzRoundTrip() {
        val tarXz = tarOf({ XZOutputStream(it, LZMA2Options()) }, listOf(
            "xz.txt" to "XZ Inhalt".encodeToByteArray(),
        ))
        val extraction = ok(service.extract(tarXz, ArchiveFormat.TAR_XZ))
        assertEquals("XZ Inhalt", extraction.files.single().bytes.decodeToString())
    }

    @Test
    fun tarBz2RoundTrip() {
        val tarBz2 = tarOf({ BZip2CompressorOutputStream(it) }, listOf(
            "bz.txt" to "BZ Inhalt".encodeToByteArray(),
        ))
        val extraction = ok(service.extract(tarBz2, ArchiveFormat.TAR_BZ2))
        assertEquals("BZ Inhalt", extraction.files.single().bytes.decodeToString())
    }

    @Test
    fun tarLzmaRoundTrip() {
        val tarLzma = tarOf({ LZMACompressorOutputStream(it) }, listOf(
            "lzma.txt" to "LZMA Inhalt".encodeToByteArray(),
        ))
        val extraction = ok(service.extract(tarLzma, ArchiveFormat.TAR_LZMA))
        assertEquals("LZMA Inhalt", extraction.files.single().bytes.decodeToString())
    }

    @Test
    fun singleStreamXzBz2AndLzmaAreDecompressed() {
        val content = "Einzelstream äöü".encodeToByteArray()
        val cases = listOf(
            Triple(ArchiveFormat.XZ, xzOf(content), "notiz.txt.xz"),
            Triple(ArchiveFormat.BZ2, bz2Of(content), "notiz.txt.bz2"),
            Triple(ArchiveFormat.LZMA, lzmaOf(content), "notiz.txt.lzma"),
        )
        for ((format, bytes, name) in cases) {
            val extraction = ok(service.extract(bytes, format, name))
            assertEquals("notiz.txt", extraction.files.single().path)
            assertContentEquals(content, extraction.files.single().bytes)
        }
    }

    @Test
    fun tarInsideSevenZipIsExtracted() {
        val tar = tarOf({ it }, listOf(
            "innen.txt" to "TAR in 7z".encodeToByteArray(),
            "unter/datei.txt" to "verschachtelt".encodeToByteArray(),
        ))
        val sevenZ = sevenZOf("archiv.tar" to tar)

        val listed = ok(service.list(sevenZ, ArchiveFormat.TAR_7Z))
        assertEquals(listOf("innen.txt", "unter/datei.txt"), listed.map { it.path })

        val extraction = ok(service.extract(sevenZ, ArchiveFormat.TAR_7Z))
        assertEquals("TAR in 7z", extraction.files[0].bytes.decodeToString())
        assertEquals("verschachtelt", extraction.files[1].bytes.decodeToString())
    }

    @Test
    fun sevenZipRoundTrip() {
        val sevenZ = sevenZOf(
            "eins.txt" to "SevenZip Inhalt".encodeToByteArray(),
            "zwei/datei.txt" to "zweite Datei".encodeToByteArray(),
        )

        val listed = ok(service.list(sevenZ, ArchiveFormat.SEVEN_ZIP))
        assertEquals(listOf("eins.txt", "zwei/datei.txt"), listed.map { it.path })

        val extraction = ok(service.extract(sevenZ, ArchiveFormat.SEVEN_ZIP))
        assertEquals(2, extraction.files.size)
        assertEquals("SevenZip Inhalt", extraction.files[0].bytes.decodeToString())
        assertEquals("zweite Datei", extraction.files[1].bytes.decodeToString())
    }

    @Test
    fun singleStreamGzipUsesFileNameWithoutExtension() {
        val gz = gzipOf("GZ Inhalt mit Umlauten äöü".encodeToByteArray())

        val listed = ok(service.list(gz, ArchiveFormat.GZ, "notizen.txt.gz"))
        assertEquals("notizen.txt", listed.single().path)

        val extraction = ok(service.extract(gz, ArchiveFormat.GZ, "notizen.txt.gz"))
        assertEquals("notizen.txt", extraction.files.single().path)
        assertEquals("GZ Inhalt mit Umlauten äöü", extraction.files.single().bytes.decodeToString())
    }

    @Test
    fun corruptArchiveFailsGracefully() {
        val random = ByteArray(512) { (it * 31).toByte() }
        val result = service.extract(random, ArchiveFormat.ZIP)
        assertIs<Outcome.Err>(result)
    }

    @Test
    fun emptyZipIsRejectedAsCorrupt() {
        assertIs<Outcome.Err>(service.extract(ByteArray(0), ArchiveFormat.ZIP))
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipArchiveOutputStream(output).use { zip ->
            for ((name, bytes) in entries) {
                val entry = ZipArchiveEntry(name)
                entry.size = bytes.size.toLong()
                zip.putArchiveEntry(entry)
                zip.write(bytes)
                zip.closeArchiveEntry()
            }
            zip.finish()
        }
        return output.toByteArray()
    }

    private fun tarOf(
        compressor: (OutputStream) -> OutputStream,
        entries: List<Pair<String, ByteArray>>,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val compressed = compressor(output)
        TarArchiveOutputStream(compressed).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            for ((name, bytes) in entries) {
                val entry = TarArchiveEntry(name)
                entry.size = bytes.size.toLong()
                tar.putArchiveEntry(entry)
                tar.write(bytes)
                tar.closeArchiveEntry()
            }
            tar.finish()
        }
        return output.toByteArray()
    }

    private fun sevenZOf(vararg entries: Pair<String, ByteArray>): ByteArray {
        val file = File.createTempFile("notizen-archiv-", ".7z")
        try {
            SevenZOutputFile(file).use { seven ->
                for ((name, bytes) in entries) {
                    val entry = SevenZArchiveEntry()
                    entry.name = name
                    entry.size = bytes.size.toLong()
                    seven.putArchiveEntry(entry)
                    seven.write(bytes)
                    seven.closeArchiveEntry()
                }
                seven.finish()
            }
            return file.readBytes()
        } finally {
            file.delete()
        }
    }

    private fun xzOf(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        XZOutputStream(output, LZMA2Options()).use { it.write(bytes) }
        return output.toByteArray()
    }

    private fun bz2Of(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        BZip2CompressorOutputStream(output).use { it.write(bytes) }
        return output.toByteArray()
    }

    private fun lzmaOf(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        LZMACompressorOutputStream(output).use { it.write(bytes) }
        return output.toByteArray()
    }

    private fun gzipOf(bytes: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GzipCompressorOutputStream(output).use { it.write(bytes) }
        return output.toByteArray()
    }

    private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
        is Outcome.Ok -> outcome.value
        is Outcome.Err -> fail("Erwartet Ok, war ${outcome.error}")
    }

    private fun error(outcome: Outcome<*>): AppError = when (outcome) {
        is Outcome.Err -> outcome.error
        is Outcome.Ok -> fail("Erwartet Fehler, war Ok")
    }
}
