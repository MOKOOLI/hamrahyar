package ir.hamrahyar.app.data

object ShoppingInputValidator {
    fun parsePositiveQuantity(input: String): Long? =
        parseDigits(input)?.takeIf { it > 0L }

    fun parseOptionalPrice(input: String): Long? {
        if (input.isBlank()) return null
        return parseDigits(input)
    }

    fun normalizeDigits(input: String): String = input.map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("")

    private fun parseDigits(input: String): Long? {
        val normalized = normalizeDigits(input).filterNot { it == '٬' || it == ',' || it == ' ' }
        if (normalized.isEmpty() || normalized.any { it !in '0'..'9' }) return null
        return normalized.toLongOrNull()
    }
}
