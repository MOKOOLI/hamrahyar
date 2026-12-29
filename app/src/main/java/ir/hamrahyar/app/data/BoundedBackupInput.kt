package ir.hamrahyar.app.data

import java.io.InputStream
import java.io.OutputStream

/**
 * Bounds bytes copied from a user-selected backup before parsing or extracting it.
 * The allowance includes the archive's ZIP metadata and compression overhead above
 * the codec's 1 GiB uncompressed payload limit.
 */
internal object BoundedBackupInput {
    const val MAX_BYTES = 1_090_519_040L // 1 GiB + 16 MiB

    fun copy(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long = MAX_BYTES
    ): Long {
        require(maxBytes >= 0L) { "سقف اندازه فایل پشتیبان معتبر نیست." }
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copied = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) {
                // Some InputStreams may legally return zero for a non-empty buffer.
                // Fall back to a single-byte read to guarantee forward progress.
                val single = input.read()
                if (single < 0) break
                require(copied < maxBytes) {
                    "حجم فایل پشتیبان از سقف مجاز بیشتر است."
                }
                output.write(single)
                copied++
                continue
            }
            require(read.toLong() <= maxBytes - copied) {
                "حجم فایل پشتیبان از سقف مجاز بیشتر است."
            }
            output.write(buffer, 0, read)
            copied += read
        }
        return copied
    }
}
