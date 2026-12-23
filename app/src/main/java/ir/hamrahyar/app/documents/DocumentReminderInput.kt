package ir.hamrahyar.app.documents

/** Parses a Persian or Latin digit count without accepting signs or mixed punctuation. */
internal object DocumentReminderInput {
    fun parseDaysBefore(value: String): Int? {
        val normalized = buildString(value.length) {
            value.forEach { character ->
                val digit = character.digitToIntOrNull() ?: return null
                append(digit)
            }
        }
        if (normalized.isEmpty()) return null
        return normalized.toIntOrNull()?.takeIf { it in 0..365 }
    }
}
