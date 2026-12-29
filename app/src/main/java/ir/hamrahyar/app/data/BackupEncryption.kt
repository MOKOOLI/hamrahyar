package ir.hamrahyar.app.data

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Versioned, authenticated encryption envelope for backup files.
 *
 * Decryption writes only to a caller-owned staging file. That file must not be used
 * until this method returns successfully, because GCM authentication is verified
 * only when doFinal() completes.
 */
internal object BackupEncryption {
    private val MAGIC = "HYENC001".toByteArray(Charsets.US_ASCII)
    private const val VERSION = 1
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val DEFAULT_ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 150_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val HEADER_BYTES = 8 + 1 + 4 + SALT_BYTES + NONCE_BYTES
    private const val BUFFER_BYTES = 64 * 1024
    private const val MIN_PASSWORD_CHARS = 8

    fun isEncrypted(file: File): Boolean {
        if (!file.isFile || file.length() < MAGIC.size) return false
        val prefix = ByteArray(MAGIC.size)
        FileInputStream(file).use { input ->
            var offset = 0
            while (offset < prefix.size) {
                val count = input.read(prefix, offset, prefix.size - offset)
                if (count < 0) return false
                if (count == 0) continue
                offset += count
            }
        }
        return prefix.contentEquals(MAGIC)
    }

    fun encryptFile(
        source: File,
        destination: File,
        password: CharArray,
        random: SecureRandom = SecureRandom()
    ) {
        require(source.isFile && source.length() > 0L) { "Source backup is missing or empty." }
        require(source.canonicalFile != destination.canonicalFile) { "Source and destination must differ." }
        validatePassword(password)
        require(!destination.exists()) { "Destination already exists." }

        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val header = makeHeader(DEFAULT_ITERATIONS, salt, nonce)
        val cipher = newCipher(Cipher.ENCRYPT_MODE, password, salt, nonce, DEFAULT_ITERATIONS, header)

        require(destination.createNewFile()) { "Could not create encrypted backup." }
        try {
            FileInputStream(source).use { input ->
                FileOutputStream(destination).use { output ->
                    output.write(header)
                    transform(input, output, cipher)
                    output.fd.sync()
                }
            }
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        } finally {
            salt.fill(0)
            nonce.fill(0)
        }
    }

    fun decryptFile(
        source: File,
        destination: File,
        password: CharArray
    ) {
        require(source.isFile && source.length() > HEADER_BYTES + TAG_BITS / 8) {
            "Encrypted backup is truncated."
        }
        require(source.canonicalFile != destination.canonicalFile) { "Source and destination must differ." }
        validatePassword(password)
        require(!destination.exists()) { "Destination already exists." }

        require(destination.createNewFile()) { "Could not create restore staging file." }
        try {
            FileInputStream(source).use { input ->
                val header = ByteArray(HEADER_BYTES)
                readFully(input, header)
                val parsed = parseHeader(header)
                try {
                    val cipher = newCipher(
                        Cipher.DECRYPT_MODE,
                        password,
                        parsed.salt,
                        parsed.nonce,
                        parsed.iterations,
                        header
                    )
                    FileOutputStream(destination).use { output ->
                        transform(input, output, cipher)
                        output.fd.sync()
                    }
                } finally {
                    parsed.salt.fill(0)
                    parsed.nonce.fill(0)
                }
            }
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        }
    }

    private data class Header(val iterations: Int, val salt: ByteArray, val nonce: ByteArray)

    private fun makeHeader(iterations: Int, salt: ByteArray, nonce: ByteArray): ByteArray =
        ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.BIG_ENDIAN)
            .put(MAGIC)
            .put(VERSION.toByte())
            .putInt(iterations)
            .put(salt)
            .put(nonce)
            .array()

    private fun parseHeader(header: ByteArray): Header {
        require(header.size == HEADER_BYTES) { "Encrypted backup header is truncated." }
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(MAGIC.size).also(buffer::get)
        require(magic.contentEquals(MAGIC)) { "This is not an encrypted HamrahYar backup." }
        val version = buffer.get().toInt() and 0xff
        require(version == VERSION) { "Encrypted backup version is not supported." }
        val iterations = buffer.int
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "Encrypted backup key-derivation parameters are invalid."
        }
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val nonce = ByteArray(NONCE_BYTES).also(buffer::get)
        return Header(iterations, salt, nonce)
    }

    private fun newCipher(
        mode: Int,
        password: CharArray,
        salt: ByteArray,
        nonce: ByteArray,
        iterations: Int,
        header: ByteArray
    ): Cipher {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        val encoded = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(encoded, "AES"), GCMParameterSpec(TAG_BITS, nonce))
                updateAAD(header)
            }
        } finally {
            encoded.fill(0)
        }
    }

    private fun transform(input: FileInputStream, output: FileOutputStream, cipher: Cipher) {
        val buffer = ByteArray(BUFFER_BYTES)
        try {
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) continue
                val transformed = cipher.update(buffer, 0, count)
                if (transformed != null && transformed.isNotEmpty()) output.write(transformed)
            }
            val finalBytes = cipher.doFinal()
            if (finalBytes.isNotEmpty()) output.write(finalBytes)
        } finally {
            buffer.fill(0)
        }
    }

    private fun readFully(input: FileInputStream, bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val count = input.read(bytes, offset, bytes.size - offset)
            require(count >= 0) { "Encrypted backup header is truncated." }
            if (count == 0) continue
            offset += count
        }
    }

    private fun validatePassword(password: CharArray) {
        require(password.size >= MIN_PASSWORD_CHARS) {
            "Backup password must contain at least 8 characters."
        }
    }
}
