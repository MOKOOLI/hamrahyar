package ir.hamrahyar.app.data

import java.util.Locale

/** Persian-aware local filtering for shopping items; no network or database writes. */
object ShoppingFilter {
    fun filter(items: List<ShoppingItemEntity>, query: String): List<ShoppingItemEntity> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return items
        return items.filter { item ->
            normalize(item.name).contains(normalizedQuery) ||
                normalize(item.category).contains(normalizedQuery)
        }
    }

    private fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .replace('ك', 'ک')
        .replace('ي', 'ی')
        .replace('ى', 'ی')
        .replace("ـ", "")
        .replace("\u200c", "")
        .trim()
}
