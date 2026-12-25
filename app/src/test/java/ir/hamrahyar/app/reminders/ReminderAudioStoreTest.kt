package ir.hamrahyar.app.reminders

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderAudioStoreTest {
    @Test fun acceptsOnlyGeneratedAudioNames() {
        assertTrue(ReminderAudioStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.mp3"))
        assertTrue(ReminderAudioStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.m4a"))
        assertFalse(ReminderAudioStore.isSafeStoredFileName("../outside.mp3"))
        assertFalse(ReminderAudioStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.exe"))
    }

    @Test fun acceptsOnlyGeneratedTemporaryAudioNames() {
        assertTrue(ReminderAudioStore.isSafeTemporaryStoredFileName(".123e4567-e89b-12d3-a456-426614174000.mp3.tmp"))
        assertFalse(ReminderAudioStore.isSafeTemporaryStoredFileName("../outside.mp3.tmp"))
        assertFalse(ReminderAudioStore.isSafeTemporaryStoredFileName("123e4567-e89b-12d3-a456-426614174000.mp3.tmp"))
    }

    @Test fun exposesTwentyMegabyteImportLimit() {
        assertTrue(ReminderAudioStore.MAX_FILE_SIZE_BYTES == 20L * 1024L * 1024L)
    }

    @Test fun acceptsMatchingAudioSignatures() {
        assertTrue(signature("ID3".toByteArray() + ByteArray(9), "audio/mpeg"))
        assertTrue(signature(ByteArray(4) + "ftyp".toByteArray() + ByteArray(4), "audio/mp4"))
        assertTrue(signature("RIFF".toByteArray() + ByteArray(4) + "WAVE".toByteArray(), "audio/wav"))
        assertTrue(signature("OggS".toByteArray() + ByteArray(8), "audio/ogg"))
        assertTrue(signature("fLaC".toByteArray() + ByteArray(8), "audio/flac"))
        assertTrue(signature(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0, 0), "audio/mpeg"))
        assertTrue(signature(byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, 0), "audio/aac"))
    }

    @Test fun rejectsMismatchedAndTruncatedSignatures() {
        assertFalse(signature("ID".toByteArray(), "audio/mpeg"))
        assertFalse(signature("RIFF0000WAVE".toByteArray(), "audio/mp4"))
        assertFalse(signature("fLaC".toByteArray(), "audio/wav"))
        assertFalse(signature(ByteArray(12), "audio/ogg"))
        assertFalse(signature(byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0x50, 0), "audio/aac"))
        assertFalse(signature(byteArrayOf(0xFF.toByte()), "audio/aac"))
    }

    private fun signature(bytes: ByteArray, mime: String): Boolean {
        val file = File.createTempFile("hamrahyar-audio-", ".bin")
        return try {
            file.writeBytes(bytes)
            ReminderAudioStore.hasExpectedSignature(file, mime)
        } finally {
            file.delete()
        }
    }
}
