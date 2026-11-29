package com.example

import com.example.domain.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun `parseAmountToMinor handles standard and Arabic-Indic digits`() {
        assertEquals(150000L, MoneyFormatter.parseAmountToMinor("1500"))
        assertEquals(150050L, MoneyFormatter.parseAmountToMinor("1,500.50"))
        assertEquals(250075L, MoneyFormatter.parseAmountToMinor("٢٥٠٠٫٧٥"))
        assertEquals(10000L, MoneyFormatter.parseAmountToMinor("١٠٠"))
    }

    @Test
    fun `parseAmountToMinor rejects zero negative and invalid inputs`() {
        assertNull(MoneyFormatter.parseAmountToMinor("0"))
        assertNull(MoneyFormatter.parseAmountToMinor("-50"))
        assertNull(MoneyFormatter.parseAmountToMinor("12.345"))
        assertNull(MoneyFormatter.parseAmountToMinor("abc"))
        assertNull(MoneyFormatter.parseAmountToMinor(""))
    }

    @Test
    fun `formatMinor formats cleanly with currency label`() {
        assertEquals("1,500 ج.س", MoneyFormatter.formatMinor(150000L, "ج.س"))
        assertEquals("1,500.50 $", MoneyFormatter.formatMinor(150050L, "$"))
        assertEquals("+250 ج.س", MoneyFormatter.formatMinor(25000L, "ج.س", showPositiveSign = true))
        assertEquals("-250 ج.س", MoneyFormatter.formatMinor(-25000L, "ج.س"))
    }

    @Test
    fun `exchange rate math uses exact BigDecimal scaling`() {
        val rateScaled = MoneyFormatter.parseExchangeRateScaled("2500.5")!!
        assertEquals(25005000L, rateScaled)
        val converted = MoneyFormatter.convertToBaseMinor(10000L, rateScaled) // 100.00 USD
        assertEquals(25005000L, converted) // 250,050.00 SDG
    }
}
