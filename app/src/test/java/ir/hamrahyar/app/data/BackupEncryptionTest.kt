package ir.hamrahyar.app.data

import java.io.File
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupEncryptionTest {
    @Test
    fun encryptedRoundTripPreservesLargePayload() = withTempDirectory { root ->
        val original = ByteArray(180_000) { (it * 31).toByte() }
        val source = File(root, "plain.hybackup").apply { writeBytes(original) }
        val encrypted = File(root, "encrypted.hybackup")
        val restored = File(root, "restored.hybackup")

        BackupEncryption.encryptFile(source, encrypted, "secure-passphrase".toCharArray())
        assertTrue(BackupEncryption.isEncrypted(encrypted))
        BackupEncryption.decryptFile(encrypted, restored, "secure-passphrase".toCharArray())

        assertArrayEquals(original, restored.readBytes())
    }

    @Test
    fun rejectsWrongPasswordAndRemovesPartialPlaintext() = withTempDirectory { root ->
        val source = File(root, "plain.hybackup").apply { writeText("private backup payload") }
        val encrypted = File(root, "encrypted.hybackup")
        val restored = File(root, "restored.hybackup")
        BackupEncryption.encryptFile(source, encrypted, "correct-password".toCharArray())

        val failure = runCatching {
            BackupEncryption.decryptFile(encrypted, restored, "incorrect-password".toCharArray())
        }

        assertTrue(failure.isFailure)
        assertFalse(restored.exists())
    }

    @Test
    fun rejectsTamperedCiphertextAndRemovesPartialPlaintext() = withTempDirectory { root ->
        val source = File(root, "plain.hybackup").apply { writeText("private backup payload") }
        val encrypted = File(root, "encrypted.hybackup")
        val tampered = File(root, "tampered.hybackup")
        val restored = File(root, "restored.hybackup")
        BackupEncryption.encryptFile(source, encrypted, "correct-password".toCharArray())
        val bytes = encrypted.readBytes()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x40).toByte()
        tampered.writeBytes(bytes)

        val failure = runCatching {
            BackupEncryption.decryptFile(tampered, restored, "correct-password".toCharArray())
        }

        assertTrue(failure.isFailure)
        assertFalse(restored.exists())
    }

    @Test
    fun rejectsTruncatedHeaderAndUnsupportedVersion() = withTempDirectory { root ->
        val truncated = File(root, "truncated.hybackup").apply { writeBytes("HYENC".toByteArray()) }
        val output = File(root, "output.hybackup")
        assertTrue(runCatching {
            BackupEncryption.decryptFile(truncated, output, "correct-password".toCharArray())
        }.isFailure)
        assertFalse(output.exists())

        val source = File(root, "plain.hybackup").apply { writeText("payload") }
        val encrypted = File(root, "encrypted.hybackup")
        BackupEncryption.encryptFile(source, encrypted, "correct-password".toCharArray())
        val bytes = encrypted.readBytes()
        bytes[8] = 99
        val unsupported = File(root, "unsupported.hybackup").apply { writeBytes(bytes) }
        assertTrue(runCatching {
            BackupEncryption.decryptFile(unsupported, output, "correct-password".toCharArray())
        }.isFailure)
        assertFalse(output.exists())
    }

    @Test
    fun identifiesLegacyUnencryptedArchiveWithoutChangingIt() = withTempDirectory { root ->
        val legacy = File(root, "legacy.hybackup").apply {
            writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04) + "legacy archive".toByteArray())
        }
        assertFalse(BackupEncryption.isEncrypted(legacy))
        assertArrayEquals(byteArrayOf(0x50, 0x4b, 0x03, 0x04), legacy.readBytes().take(4).toByteArray())
    }

    @Test
    fun rejectsWeakPasswordAndExistingDestination() = withTempDirectory { root ->
        val source = File(root, "plain.hybackup").apply { writeText("payload") }
        val encrypted = File(root, "encrypted.hybackup")
        assertTrue(runCatching {
            BackupEncryption.encryptFile(source, encrypted, "short".toCharArray())
        }.isFailure)
        assertFalse(encrypted.exists())

        encrypted.writeText("existing")
        assertTrue(runCatching {
            BackupEncryption.encryptFile(source, encrypted, "correct-password".toCharArray())
        }.isFailure)
        assertTrue(encrypted.readText() == "existing")
    }

    private fun withTempDirectory(block: (File) -> Unit) {
        val root = File(System.getProperty("java.io.tmpdir"), "hy-encryption-test-${UUID.randomUUID()}")
        check(root.mkdirs())
        try {
            block(root)
        } finally {
            root.deleteRecursively()
        }
    }
}
