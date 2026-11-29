package com.mpcs.audit.core.model.format

import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.model.types.NumericInputNormalizer

enum class CurrencyStyle {
    SYMBOL, // ₹
    TEXT,   // Rs.
}

enum class NegativeStyle {
    BRACKETS, // (1,234.00)
    MINUS,    // -1,234.00
}

/**
 * Pure-Kotlin Indian number grouping formatter (`12,34,567.00`), Tamil numeral renderer,
 * and scale-2 litres/percent formatters.
 */
object IndianNumberFormatter {

    fun formatMoney(
        money: Money,
        currencyStyle: CurrencyStyle? = CurrencyStyle.SYMBOL,
        negativeStyle: NegativeStyle = NegativeStyle.BRACKETS,
        showTamilNumerals: Boolean = false,
    ): String {
        val negative = money.paise < 0L
        val absPaise = kotlin.math.abs(money.paise)
        val rupees = absPaise / 100L
        val paisePart = (absPaise % 100L).toString().padStart(2, '0')
        val groupedRupees = formatIndianInteger(rupees)
        val rawNumber = "$groupedRupees.$paisePart"
        val number = if (showTamilNumerals) NumericInputNormalizer.westernToTamilDigits(rawNumber) else rawNumber
        val prefix = when (currencyStyle) {
            CurrencyStyle.SYMBOL -> "₹"
            CurrencyStyle.TEXT -> "Rs. "
            null -> ""
        }
        return if (negative) {
            when (negativeStyle) {
                NegativeStyle.BRACKETS -> "($prefix$number)"
                NegativeStyle.MINUS -> "-$prefix$number"
            }
        } else {
            "$prefix$number"
        }
    }

    fun formatLitres(
        litres: Litres,
        showTamilNumerals: Boolean = false,
    ): String {
        val whole = litres.centiLitres / 100L
        val frac = (litres.centiLitres % 100L).toString().padStart(2, '0')
        val raw = "${formatIndianInteger(whole)}.$frac"
        return if (showTamilNumerals) NumericInputNormalizer.westernToTamilDigits(raw) else raw
    }

    fun formatPercent(
        bps: BasisPoints,
        showTamilNumerals: Boolean = false,
    ): String {
        val raw = "${bps.toPercentBigDecimal().toPlainString()}%"
        return if (showTamilNumerals) NumericInputNormalizer.westernToTamilDigits(raw) else raw
    }

    fun formatIndianInteger(value: Long): String {
        require(value >= 0L) { "Expected non-negative value, got $value" }
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val remaining = s.dropLast(3)
        val sb = StringBuilder()
        var idx = remaining.length
        while (idx > 0) {
            val start = maxOf(0, idx - 2)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, remaining.substring(start, idx))
            idx = start
        }
        sb.append(',').append(lastThree)
        return sb.toString()
    }
}

