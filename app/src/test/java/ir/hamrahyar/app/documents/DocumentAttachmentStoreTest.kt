package ir.hamrahyar.app.documents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAttachmentStoreTest {
    @Test
    fun acceptsOnlyGeneratedBasenamesWithSupportedExtensions() {
        assertTrue(DocumentAttachmentStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.pdf"))
        assertTrue(DocumentAttachmentStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.webp"))
        assertFalse(DocumentAttachmentStore.isSafeStoredFileName("../private.pdf"))
        assertFalse(DocumentAttachmentStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.exe"))
        assertFalse(DocumentAttachmentStore.isSafeStoredFileName("/tmp/123e4567-e89b-12d3-a456-426614174000.pdf"))
    }

    @Test
    fun attachmentSizeLimitIsTwentyMegabytes() {
        assertTrue(DocumentAttachmentStore.MAX_FILE_SIZE_BYTES == 20L * 1024L * 1024L)
    }

    @Test
    fun safeStoredFileNameRequiresCanonicalUuidShape() {
        assertTrue(DocumentAttachmentStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.pdf"))
        assertFalse(DocumentAttachmentStore.isSafeStoredFileName("------------------------------------.pdf"))
        assertFalse(DocumentAttachmentStore.isSafeStoredFileName("123e4567e89b12d3a456426614174000.pdf"))
    }

    @Test
    fun orphanDetectionKeepsOnlyGeneratedFilesNotReferencedByDatabase() {
        val known = setOf("123e4567-e89b-12d3-a456-426614174000.pdf")
        val orphans = DocumentAttachmentStore.findOrphanedStoredNames(
            listOf(
                "123e4567-e89b-12d3-a456-426614174000.pdf",
                "123e4567-e89b-12d3-a456-426614174001.png",
                "../outside.pdf",
                "notes.txt"
            ),
            known
        )
        assertEquals(listOf("123e4567-e89b-12d3-a456-426614174001.png"), orphans)
    }

    @Test
    fun acceptsMatchingPdfJpegPngAndWebpSignatures() {
        assertTrue(signatureResult("%PDF-1.7".toByteArray(Charsets.US_ASCII), "application/pdf"))
        assertTrue(signatureResult(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00), "image/jpeg"))
        assertTrue(signatureResult(
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            "image/png"
        ))
        assertTrue(signatureResult(
            "RIFF".toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 0, 0, 0) +
                "WEBP".toByteArray(Charsets.US_ASCII),
            "image/webp"
        ))
    }

    @Test
    fun rejectsMismatchedAndTruncatedSignatures() {
        assertFalse(signatureResult("%PD".toByteArray(Charsets.US_ASCII), "application/pdf"))
        assertFalse(signatureResult(byteArrayOf(0xFF.toByte(), 0xD8.toByte()), "image/jpeg"))
        assertFalse(signatureResult(byteArrayOf(0x89.toByte(), 0x50, 0x4E), "image/png"))
        assertFalse(signatureResult("RIFF0000WEB".toByteArray(Charsets.US_ASCII), "image/webp"))
        assertFalse(signatureResult("%PDF-1.7".toByteArray(Charsets.US_ASCII), "image/png"))
        assertFalse(signatureResult(byteArrayOf(1, 2, 3, 4), "application/pdf"))
    }

    private fun signatureResult(bytes: ByteArray, mime: String): Boolean {
        val file = java.io.File.createTempFile("hamrahyar-signature-", ".bin")
        return try {
            file.writeBytes(bytes)
            DocumentAttachmentStore.hasExpectedSignature(file, mime)
        } finally {
            file.delete()
        }
    }

}
