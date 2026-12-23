package ir.hamrahyar.app.data

import java.text.Collator
import java.util.Locale

/** Persian-aware local filtering for shopping items; no network or database writes. */
enum class ShoppingSortOrder { DEFAULT, NAME, CATEGORY, PRICE }

object ShoppingFilter {
    fun filter(items: List<ShoppingItemEntity>, query: String): List<ShoppingItemEntity> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return items
        return items.filter { item ->
            normalize(item.name).contains(normalizedQuery) ||
                normalize(item.category).contains(normalizedQuery)
        }
    }

    fun sort(items: List<ShoppingItemEntity>, order: ShoppingSortOrder): List<ShoppingItemEntity> {
        val persianCollator = Collator.getInstance(Locale("fa"))
        val byName = Comparator<ShoppingItemEntity> { left, right ->
            persianCollator.compare(normalize(left.name), normalize(right.name))
        }
        val byCategory = Comparator<ShoppingItemEntity> { left, right ->
            persianCollator.compare(normalize(left.category), normalize(right.category))
        }
        return when (order) {
            ShoppingSortOrder.DEFAULT -> items
            ShoppingSortOrder.NAME -> items.sortedWith(byName)
            ShoppingSortOrder.CATEGORY -> items.sortedWith(byCategory.then(byName))
            ShoppingSortOrder.PRICE -> items.sortedWith(
                compareBy<ShoppingItemEntity> { it.unitPriceToman == null }
                    .thenBy { it.unitPriceToman ?: Long.MAX_VALUE }
                    .then(byName)
            )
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
