package com.mpcs.audit.core.model.types

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Canonical monetary amount stored as integer paise (`1 ₹ = 100 paise`).
 * Never converts through Double or Float.
 */
@Serializable
@JvmInline
value class Money(val paise: Long) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(Math.addExact(paise, other.paise))

    operator fun minus(other: Money): Money = Money(Math.subtractExact(paise, other.paise))

    operator fun unaryMinus(): Money = Money(Math.negateExact(paise))

    val isZero: Boolean get() = paise == 0L
    val isPositive: Boolean get() = paise > 0L
    val isNegative: Boolean get() = paise < 0L

    fun abs(): Money = if (paise < 0L) -this else this

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(paise, 2)

    /**
     * Multiplies this amount by a rational fraction [numerator]/[denominator] using HALF_UP paise rounding.
     */
    fun timesFraction(numerator: Int, denominator: Int): Money {
        require(denominator > 0) { "Denominator must be positive, was $denominator" }
        require(numerator in 0..denominator) { "Numerator $numerator must be in 0..$denominator" }
        val rounded = BigDecimal.valueOf(paise)
            .multiply(BigDecimal.valueOf(numerator.toLong()))
            .divide(BigDecimal.valueOf(denominator.toLong()), 0, RoundingMode.HALF_UP)
        return Money(rounded.longValueExact())
    }

    /**
     * Multiplies this amount by a percentage stored in [BasisPoints] (`10_000 bps = 100.00%`).
     */
    fun timesBasisPoints(bps: BasisPoints): Money {
        val rounded = BigDecimal.valueOf(paise)
            .multiply(BigDecimal.valueOf(bps.value))
            .divide(BigDecimal.valueOf(BasisPoints.HUNDRED_PERCENT_BPS), 0, RoundingMode.HALF_UP)
        return Money(rounded.longValueExact())
    }

    override fun compareTo(other: Money): Int = paise.compareTo(other.paise)

    companion object {
        val ZERO = Money(0L)

        fun ofRupees(amount: BigDecimal): Money {
            val scaled = amount.setScale(2, RoundingMode.HALF_UP)
            return Money(scaled.movePointRight(2).longValueExact())
        }

        fun ofRupees(rupees: Long): Money = Money(Math.multiplyExact(rupees, 100L))

        /**
         * Parses user input accepting:
         * - Western digits (0-9) and Tamil numerals (௦-௯)
         * - Indian grouping commas (`12,34,567.50`)
         * - Comma as decimal separator when no dot is present (`123456,50`)
         * - Parentheses `(1,234.00)` or leading `-` for negatives
         * - Optional `₹` or `Rs.` prefix
         */
        fun parseOrNull(raw: String): Money? {
            val normalized = NumericInputNormalizer.normalizeToDecimalString(raw) ?: return null
            val bd = normalized.toBigDecimalOrNull() ?: return null
            return runCatching { ofRupees(bd) }.getOrNull()
        }
    }
}

/**
 * Canonical milk volume stored in centilitres (`1.00 L = 100 centilitres`, scale 2).
 */
@Serializable
@JvmInline
value class Litres(val centiLitres: Long) : Comparable<Litres> {

    operator fun plus(other: Litres): Litres = Litres(Math.addExact(centiLitres, other.centiLitres))

    operator fun minus(other: Litres): Litres = Litres(Math.subtractExact(centiLitres, other.centiLitres))

    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(centiLitres, 2)

    override fun compareTo(other: Litres): Int = centiLitres.compareTo(other.centiLitres)

    companion object {
        val ZERO = Litres(0L)

        fun of(litres: BigDecimal): Litres {
            val scaled = litres.setScale(2, RoundingMode.HALF_UP)
            return Litres(scaled.movePointRight(2).longValueExact())
        }

        fun parseOrNull(raw: String): Litres? {
            val normalized = NumericInputNormalizer.normalizeToDecimalString(raw) ?: return null
            val bd = normalized.toBigDecimalOrNull() ?: return null
            if (bd < BigDecimal.ZERO) return null
            return runCatching { of(bd) }.getOrNull()
        }
    }
}

/**
 * Schedule 6 percentage stored in **basis points** (`bps`).
 *
 * Storage scale definition:
 * - `100 bps` = `1.00%` (`0.01` ratio)
 * - `10_000 bps` = `100.00%` (`1.00` ratio)
 * - Precision: `0.01%` (`1 bps`)
 *
 * Example: `25.00%` is stored as `2500L`, `12.50%` as `1250L`.
 */
@Serializable
@JvmInline
value class BasisPoints(val value: Long) : Comparable<BasisPoints> {

    operator fun plus(other: BasisPoints): BasisPoints = BasisPoints(Math.addExact(value, other.value))

    fun toPercentBigDecimal(): BigDecimal = BigDecimal.valueOf(value, 2)

    override fun compareTo(other: BasisPoints): Int = value.compareTo(other.value)

    companion object {
        const val HUNDRED_PERCENT_BPS: Long = 10_000L
        val ZERO = BasisPoints(0L)

        fun fromPercent(percent: BigDecimal): BasisPoints {
            val scaled = percent.setScale(2, RoundingMode.HALF_UP)
            return BasisPoints(scaled.movePointRight(2).longValueExact())
        }

        fun parsePercentOrNull(raw: String): BasisPoints? {
            val cleaned = raw.trim().removeSuffix("%").trim()
            val normalized = NumericInputNormalizer.normalizeToDecimalString(cleaned) ?: return null
            val bd = normalized.toBigDecimalOrNull() ?: return null
            if (bd < BigDecimal.ZERO || bd > BigDecimal.valueOf(100L)) return null
            return runCatching { fromPercent(bd) }.getOrNull()
        }
    }
}

/**
 * Pure-Kotlin normalizer for Tamil/Western numerals, Indian grouping commas, and comma decimals.
 */
object NumericInputNormalizer {
    private val indianGroupedWithCommaDecimal = Regex("""^\d{1,2}(,\d{2})*,\d{3}$""")

    fun tamilToWesternDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0BE6'..'\u0BEF' -> sb.append(('0'.code + (ch.code - 0x0BE6)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun westernToTamilDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append((0x0BE6 + (ch - '0')).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeToDecimalString(raw: String): String? {
        var s = tamilToWesternDigits(raw)
            .replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .trim()
        if (s.isEmpty()) return null

        var negative = false
        if (s.startsWith("(") && s.endsWith(")") && s.length >= 2) {
            negative = true
            s = s.substring(1, s.length - 1).trim()
        } else if (s.startsWith("-")) {
            negative = true
            s = s.substring(1).trim()
        } else if (s.startsWith("+")) {
            s = s.substring(1).trim()
        }

        if (s.isEmpty()) return null

        val cleaned = when {
            s.contains('.') -> s.replace(",", "")
            s.count { it == ',' } == 1 && !indianGroupedWithCommaDecimal.matches(s) -> {
                val afterComma = s.substringAfter(',')
                if (afterComma.length in 1..2 && afterComma.all { it.isDigit() }) {
                    s.replace(',', '.')
                } else {
                    s.replace(",", "")
                }
            }
            else -> s.replace(",", "")
        }

        if (!cleaned.matches(Regex("""^\d+(\.\d+)?$"""))) return null
        return if (negative) "-$cleaned" else cleaned
    }
}

