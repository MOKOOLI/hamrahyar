package ir.hamrahyar.app.data

import kotlinx.coroutines.flow.Flow

/** Persian-aware local filtering and deterministic sorting; independent of host ICU/locale versions. */
enum class ShoppingSortOrder { DEFAULT, NAME, CATEGORY, PRICE }

object ShoppingFilter {
    private const val PERSIAN_ALPHABET = "اآبپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی"

    fun filter(items: List<ShoppingItemEntity>, query: String): List<ShoppingItemEntity> {
        val normalizedQuery = normalize(query)
        if (normalizedQuery.isEmpty()) return items
        return items.filter { item ->
            normalize(item.name).contains(normalizedQuery) ||
                normalize(item.category).contains(normalizedQuery)
        }
    }

    fun sort(items: List<ShoppingItemEntity>, order: ShoppingSortOrder): List<ShoppingItemEntity> {
        val byName = Comparator<ShoppingItemEntity> { left, right ->
            comparePersian(normalize(left.name), normalize(right.name))
        }
        val byCategory = Comparator<ShoppingItemEntity> { left, right ->
            comparePersian(normalize(left.category), normalize(right.category))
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

    private fun comparePersian(left: String, right: String): Int {
        val sharedLength = minOf(left.length, right.length)
        for (index in 0 until sharedLength) {
            val leftChar = left[index]
            val rightChar = right[index]
            if (leftChar == rightChar) continue
            val leftRank = PERSIAN_ALPHABET.indexOf(leftChar)
            val rightRank = PERSIAN_ALPHABET.indexOf(rightChar)
            val comparison = when {
                leftRank >= 0 && rightRank >= 0 -> leftRank.compareTo(rightRank)
                leftRank >= 0 -> -1
                rightRank >= 0 -> 1
                else -> leftChar.compareTo(rightChar)
            }
            if (comparison != 0) return comparison
        }
        return left.length.compareTo(right.length)
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace('ك', 'ک')
        .replace('ي', 'ی')
        .replace('ى', 'ی')
        .replace("ـ", "")
        .filterNot { it.isWhitespace() || it == '\u200c' }
}
