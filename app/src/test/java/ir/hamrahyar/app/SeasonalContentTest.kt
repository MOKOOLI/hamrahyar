package ir.hamrahyar.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SeasonalContentTest {
    @Test
    fun persianMonthsMapToTheFourSeasons() {
        assertEquals(PersianSeason.SPRING, seasonForPersianMonth(1))
        assertEquals(PersianSeason.SPRING, seasonForPersianMonth(3))
        assertEquals(PersianSeason.SUMMER, seasonForPersianMonth(4))
        assertEquals(PersianSeason.SUMMER, seasonForPersianMonth(6))
        assertEquals(PersianSeason.AUTUMN, seasonForPersianMonth(7))
        assertEquals(PersianSeason.AUTUMN, seasonForPersianMonth(9))
        assertEquals(PersianSeason.WINTER, seasonForPersianMonth(10))
        assertEquals(PersianSeason.WINTER, seasonForPersianMonth(12))
    }

    @Test
    fun quoteSelectionAvoidsImmediateRepeatWhenPossible() {
        assertEquals(4, nextInspirationalQuoteIndex(lastIndex = 3, quoteCount = 8, randomIndex = 3))
        assertEquals(0, nextInspirationalQuoteIndex(lastIndex = 7, quoteCount = 8, randomIndex = 7))
        assertEquals(2, nextInspirationalQuoteIndex(lastIndex = 1, quoteCount = 8, randomIndex = 2))
    }

    @Test
    fun quoteSelectionSupportsSingleQuoteCollections() {
        assertEquals(0, nextInspirationalQuoteIndex(lastIndex = 0, quoteCount = 1, randomIndex = 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPersianMonthIsRejected() {
        seasonForPersianMonth(13)
    }
}
