package de.notizen.core.data

import de.notizen.core.crypto.CryptoDefaults
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NotePayloadCodecTest {
    @Test
    fun roundTripPreservesAllFields() {
        val content = NoteContent(
            title = "Titel mit Umlauten: äöüß",
            markdown = "# Überschrift\n\n- Punkt\n- Zweiter\n\nEmoji: \uD83D\uDE80",
            pinned = true,
            createdAtEpochMillis = 1_700_000_000_000L,
            updatedAtEpochMillis = 1_700_000_000_500L,
        )

        val decoded = NotePayloadCodec.decode(NotePayloadCodec.encode(content))

        assertEquals(content, decoded)
    }

    @Test
    fun emptyContentRoundTrips() {
        val content = NoteContent(
            title = "",
            markdown = "",
            pinned = false,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
        )

        assertEquals(content, NotePayloadCodec.decode(NotePayloadCodec.encode(content)))
    }

    @Test
    fun everyPrefixOfPayloadIsRejected() {
        val bytes = NotePayloadCodec.encode(
            NoteContent(
                title = "Kurz",
                markdown = "Ein etwas längerer Textkörper.",
                pinned = true,
                createdAtEpochMillis = 12,
                updatedAtEpochMillis = 34,
            ),
        )

        for (size in 0 until bytes.size) {
            assertFailsWith<NotePayloadFormatException>("prefix size $size") {
                NotePayloadCodec.decode(bytes.copyOf(size))
            }
        }
    }

    @Test
    fun trailingBytesAreRejected() {
        val bytes = NotePayloadCodec.encode(
            NoteContent("T", "M", false, 1, 2),
        )

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes + byteArrayOf(0))
        }
    }

    @Test
    fun wrongMagicIsRejected() {
        val bytes = NotePayloadCodec.encode(NoteContent("T", "M", false, 1, 2))
        bytes[0] = 'X'.code.toByte()

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes)
        }
    }

    @Test
    fun unknownVersionIsRejected() {
        val bytes = NotePayloadCodec.encode(NoteContent("T", "M", false, 1, 2))
        bytes[11] = 2

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes)
        }
    }

    @Test
    fun invalidPinnedFlagIsRejected() {
        val content = NoteContent("T", "M", true, 1, 2)
        val bytes = NotePayloadCodec.encode(content)
        val pinnedOffset = 16 + "T".encodeToByteArray().size + 4 + "M".encodeToByteArray().size
        bytes[pinnedOffset] = 2

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes)
        }
    }

    @Test
    fun negativeTimestampIsRejected() {
        val bytes = NotePayloadCodec.encode(NoteContent("T", "M", false, 1, 2))
        val createdAtOffset = 16 + "T".encodeToByteArray().size + 4 + "M".encodeToByteArray().size + 1
        bytes[createdAtOffset] = 0x80.toByte()

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes)
        }
    }

    @Test
    fun negativeTimestampsCannotBeEncoded() {
        assertFailsWith<IllegalArgumentException> {
            NotePayloadCodec.encode(NoteContent("T", "M", false, -1, 2))
        }
    }

    @Test
    fun oversizedMarkdownIsRejected() {
        val tooLarge = "a".repeat(CryptoDefaults.NOTE_MAX_BYTES)

        assertFailsWith<NotePayloadTooLargeException> {
            NotePayloadCodec.encode(NoteContent("T", tooLarge, false, 1, 2))
        }
    }

    @Test
    fun oversizedTitleIsRejected() {
        val tooLarge = "a".repeat(4 * 1024 + 1)

        assertFailsWith<NotePayloadTooLargeException> {
            NotePayloadCodec.encode(NoteContent(tooLarge, "M", false, 1, 2))
        }
    }

    @Test
    fun oversizedBufferIsRejectedBeforeParsing() {
        val bytes = ByteArray(CryptoDefaults.NOTE_MAX_BYTES + 1)

        assertFailsWith<NotePayloadFormatException> {
            NotePayloadCodec.decode(bytes)
        }
    }
}
