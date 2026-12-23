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

}
