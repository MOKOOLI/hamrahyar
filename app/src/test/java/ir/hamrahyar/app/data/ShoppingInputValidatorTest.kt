package ir.hamrahyar.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShoppingInputValidatorTest {
    @Test
    fun parsesPersianAndArabicDigitsAndGroupingSeparators() {
        assertEquals(12L, ShoppingInputValidator.parsePositiveQuantity("۱۲"))
        assertEquals(1234L, ShoppingInputValidator.parsePositiveQuantity("١٬٢٣٤"))
        assertEquals(125000L, ShoppingInputValidator.parseOptionalPrice("۱۲۵٬۰۰۰"))
    }

    @Test
    fun rejectsZeroNegativeDecimalAndOverflowValues() {
        assertNull(ShoppingInputValidator.parsePositiveQuantity("۰"))
        assertNull(ShoppingInputValidator.parsePositiveQuantity("-۲"))
        assertNull(ShoppingInputValidator.parsePositiveQuantity("۱٫۵"))
        assertNull(ShoppingInputValidator.parseOptionalPrice("999999999999999999999999"))
        assertNull(ShoppingInputValidator.parseOptionalPrice("-10"))
    }

    @Test
    fun blankOptionalPriceRemainsUnspecified() {
        assertNull(ShoppingInputValidator.parseOptionalPrice("   "))
    }
}
