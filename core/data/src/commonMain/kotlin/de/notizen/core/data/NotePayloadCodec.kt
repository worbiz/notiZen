package de.notizen.core.data

import de.notizen.core.crypto.CryptoDefaults

/** Plaintext content of one encrypted note revision. */
internal data class NoteContent(
    val title: String,
    val markdown: String,
    val pinned: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

internal class NotePayloadTooLargeException : Exception()

internal class NotePayloadFormatException : Exception()

/**
 * Versioned binary encoding for note plaintexts. Keeping this independent of
 * JSON avoids parser ambiguity and lets the size limits be checked before an
 * allocation is made.
 *
 * Layout: magic[8], version:Int, titleLength:Int, title:UTF-8,
 * markdownLength:Int, markdown:UTF-8, pinned:Byte, createdAt:Long,
 * updatedAt:Long. All integers are big-endian.
 */
internal object NotePayloadCodec {
    private val MAGIC = byteArrayOf(
        0x4E, 0x5A, 0x4E, 0x4F, 0x54, 0x45, 0x00, 0x00, // "NZNOTE\0\0"
    )
    private const val VERSION = 1
    private const val MAX_TITLE_BYTES = 4 * 1024
    private const val FIXED_OVERHEAD = 8 + 4 + 4 + 4 + 1 + 8 + 8

    fun encode(content: NoteContent): ByteArray {
        require(content.createdAtEpochMillis >= 0 && content.updatedAtEpochMillis >= 0) {
            "timestamps must not be negative"
        }
        val titleBytes = content.title.encodeToByteArray()
        val markdownBytes = content.markdown.encodeToByteArray()
        if (titleBytes.size > MAX_TITLE_BYTES) {
            throw NotePayloadTooLargeException()
        }

        val totalSize = FIXED_OVERHEAD.toLong() + titleBytes.size + markdownBytes.size
        if (totalSize > CryptoDefaults.NOTE_MAX_BYTES) {
            throw NotePayloadTooLargeException()
        }

        val out = ByteArray(totalSize.toInt())
        var offset = 0

        MAGIC.copyInto(out, offset)
        offset += MAGIC.size
        offset = writeInt(out, offset, VERSION)
        offset = writeInt(out, offset, titleBytes.size)
        titleBytes.copyInto(out, offset)
        offset += titleBytes.size
        offset = writeInt(out, offset, markdownBytes.size)
        markdownBytes.copyInto(out, offset)
        offset += markdownBytes.size
        out[offset++] = if (content.pinned) 1 else 0
        offset = writeLong(out, offset, content.createdAtEpochMillis)
        offset = writeLong(out, offset, content.updatedAtEpochMillis)
        check(offset == out.size)
        return out
    }

    fun decode(bytes: ByteArray): NoteContent {
        if (bytes.size < FIXED_OVERHEAD || bytes.size > CryptoDefaults.NOTE_MAX_BYTES) {
            throw NotePayloadFormatException()
        }

        var offset = 0
        for (expected in MAGIC) {
            if (bytes[offset++] != expected) throw NotePayloadFormatException()
        }

        val version = readInt(bytes, offset)
        offset += 4
        if (version != VERSION) throw NotePayloadFormatException()

        val titleLength = readInt(bytes, offset)
        offset += 4
        checkLength(bytes.size, offset, titleLength, MAX_TITLE_BYTES)
        val title = bytes.decodeToString(offset, offset + titleLength)
        offset += titleLength

        if (offset + 4 > bytes.size) throw NotePayloadFormatException()
        val markdownLength = readInt(bytes, offset)
        offset += 4
        checkLength(bytes.size, offset, markdownLength, CryptoDefaults.NOTE_MAX_BYTES)
        val markdown = bytes.decodeToString(offset, offset + markdownLength)
        offset += markdownLength

        if (offset >= bytes.size) throw NotePayloadFormatException()
        val pinned = when (bytes[offset++].toInt() and 0xFF) {
            0 -> false
            1 -> true
            else -> throw NotePayloadFormatException()
        }

        if (offset + 8 + 8 != bytes.size) throw NotePayloadFormatException()
        val createdAt = readLong(bytes, offset)
        offset += 8
        val updatedAt = readLong(bytes, offset)
        offset += 8
        if (createdAt < 0 || updatedAt < 0 || offset != bytes.size) {
            throw NotePayloadFormatException()
        }

        return NoteContent(
            title = title,
            markdown = markdown,
            pinned = pinned,
            createdAtEpochMillis = createdAt,
            updatedAtEpochMillis = updatedAt,
        )
    }

    private fun checkLength(total: Int, offset: Int, length: Int, maximum: Int) {
        if (length < 0 || length > maximum || length > total - offset) {
            throw NotePayloadFormatException()
        }
    }

    private fun writeInt(target: ByteArray, offset: Int, value: Int): Int {
        target[offset] = (value ushr 24).toByte()
        target[offset + 1] = (value ushr 16).toByte()
        target[offset + 2] = (value ushr 8).toByte()
        target[offset + 3] = value.toByte()
        return offset + 4
    }

    private fun writeLong(target: ByteArray, offset: Int, value: Long): Int {
        target[offset] = (value ushr 56).toByte()
        target[offset + 1] = (value ushr 48).toByte()
        target[offset + 2] = (value ushr 40).toByte()
        target[offset + 3] = (value ushr 32).toByte()
        target[offset + 4] = (value ushr 24).toByte()
        target[offset + 5] = (value ushr 16).toByte()
        target[offset + 6] = (value ushr 8).toByte()
        target[offset + 7] = value.toByte()
        return offset + 8
    }

    private fun readInt(source: ByteArray, offset: Int): Int =
        ((source[offset].toInt() and 0xFF) shl 24) or
            ((source[offset + 1].toInt() and 0xFF) shl 16) or
            ((source[offset + 2].toInt() and 0xFF) shl 8) or
            (source[offset + 3].toInt() and 0xFF)

    private fun readLong(source: ByteArray, offset: Int): Long {
        var value = 0L
        for (index in 0 until 8) {
            value = (value shl 8) or (source[offset + index].toLong() and 0xFF)
        }
        return value
    }
}
