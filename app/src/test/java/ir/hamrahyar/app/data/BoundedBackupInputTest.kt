package ir.hamrahyar.app.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedBackupInputTest {
    @Test
    fun copiesInputAtExactLimit() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val output = ByteArrayOutputStream()

        val copied = BoundedBackupInput.copy(
            ByteArrayInputStream(bytes), output, maxBytes = bytes.size.toLong()
        )

        assertEquals(bytes.size.toLong(), copied)
        assertTrue(bytes.contentEquals(output.toByteArray()))
    }

    @Test
    fun rejectsInputLargerThanLimitBeforeWritingOverflowingChunk() {
        val output = ByteArrayOutputStream()
        val failure = runCatching {
            BoundedBackupInput.copy(
                ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5)),
                output,
                maxBytes = 4L
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(0, output.size())
    }

    @Test
    fun acceptsEmptyInputOnlyWhenLimitIsNonNegative() {
        val output = ByteArrayOutputStream()
        assertEquals(0L, BoundedBackupInput.copy(ByteArrayInputStream(byteArrayOf()), output, 0L))
        assertTrue(output.toByteArray().isEmpty())
    }
}
