package ir.hamrahyar.app.documents

/** Parses a Persian or Latin digit count without accepting signs or mixed punctuation. */
internal object DocumentReminderInput {
    fun parseDaysBefore(value: String): Int? {
        val normalized = StringBuilder(value.length)
        for (character in value) {
            val digit = character.digitToIntOrNull() ?: return null
            normalized.append(digit)
        }
        if (normalized.isEmpty()) return null
        return normalized.toString().toIntOrNull()?.takeIf { it in 0..365 }
    }
}
