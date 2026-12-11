package com.example.domain.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {
    const val MINOR_SCALE = 2
    const val RATE_SCALE = 4
    private const val RATE_FACTOR = 10_000L

    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val integerFormatter = DecimalFormat("#,##0", usSymbols)
    private val decimalFormatter = DecimalFormat("#,##0.00", usSymbols)
    private val rateFormatter = DecimalFormat("#,##0.####", usSymbols)

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.trim()) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫' -> sb.append('.')
                '،' -> {} // strip Arabic thousands separator
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(",", "").replace(" ", "")
    }

    /**
     * Parses a decimal currency string (e.g. "1250.50" or "١٢٥٠") into minor units (Long * 100).
     * Returns null if blank, <= 0, invalid syntax, or more than 2 decimal digits.
     */
    fun parseAmountToMinor(input: String): Long? {
        val normalized = normalizeDigits(input)
        if (normalized.isEmpty()) return null
        return try {
            val bd = BigDecimal(normalized)
            if (bd <= BigDecimal.ZERO) return null
            val stripped = bd.stripTrailingZeros()
            if (stripped.scale() > MINOR_SCALE) return null
            bd.movePointRight(MINOR_SCALE).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses an optional non-negative amount (e.g. bank commission). Blank or "0" returns 0L;
     * negative values, invalid numbers, or >2 decimal places return null.
     */
    fun parseNonNegativeAmountToMinor(input: String): Long? {
        val normalized = normalizeDigits(input)
        if (normalized.isEmpty()) return 0L
        return try {
            val bd = BigDecimal(normalized)
            if (bd < BigDecimal.ZERO) return null
            val stripped = bd.stripTrailingZeros()
            if (stripped.scale() > MINOR_SCALE) return null
            bd.movePointRight(MINOR_SCALE).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats minor units (Long * 100) into an editable string without thousands commas.
     */
    fun formatMinorForInput(minor: Long): String {
        val bd = BigDecimal.valueOf(minor, MINOR_SCALE)
        return if (minor % 100L == 0L) {
            bd.toBigInteger().toString()
        } else {
            bd.setScale(MINOR_SCALE, RoundingMode.UNNECESSARY).toPlainString()
        }
    }

    fun formatMinor(
        minor: Long,
        currencySymbolOrCode: String? = null,
        showPositiveSign: Boolean = false
    ): String {
        val absMinor = kotlin.math.abs(minor)
        val bd = BigDecimal.valueOf(absMinor, MINOR_SCALE)
        val numberStr = if (absMinor % 100L == 0L) {
            integerFormatter.format(bd.toBigInteger())
        } else {
            decimalFormatter.format(bd)
        }
        val sign = when {
            minor < 0L -> "-"
            minor > 0L && showPositiveSign -> "+"
            else -> ""
        }
        return if (currencySymbolOrCode.isNullOrBlank()) {
            "$sign$numberStr"
        } else {
            "$sign$numberStr $currencySymbolOrCode"
        }
    }

    /**
     * Parses an exchange rate string into scaled Long (* 10,000) without Float/Double.
     */
    fun parseExchangeRateScaled(input: String): Long? {
        val normalized = normalizeDigits(input)
        if (normalized.isEmpty()) return null
        return try {
            val bd = BigDecimal(normalized)
            if (bd <= BigDecimal.ZERO) return null
            val stripped = bd.stripTrailingZeros()
            if (stripped.scale() > RATE_SCALE) return null
            bd.movePointRight(RATE_SCALE).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatExchangeRate(rateScaled: Long): String {
        val bd = BigDecimal.valueOf(rateScaled, RATE_SCALE)
        return rateFormatter.format(bd)
    }

    fun convertToBaseMinor(amountMinor: Long, exchangeRateScaled: Long): Long {
        val num = BigDecimal.valueOf(amountMinor).multiply(BigDecimal.valueOf(exchangeRateScaled))
        return num.divide(BigDecimal.valueOf(RATE_FACTOR), 0, RoundingMode.HALF_UP).longValueExact()
    }

    fun currencyDisplayLabel(code: String): String = when (code.uppercase(Locale.US)) {
        "SDG" -> "ج.س"
        "USD" -> "$"
        "AED" -> "د.إ"
        "SAR" -> "ر.س"
        "EGP" -> "ج.م"
        else -> code
    }
}
