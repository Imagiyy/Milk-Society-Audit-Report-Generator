package com.mpcs.audit.core.model

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.bilingual.HeadSearchMatcher
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class CoreModelTest {

    @Test
    fun `money parses western, tamil digits, indian commas, comma decimals, and bracket negatives`() {
        assertEquals(Money(12_34_567_50L), Money.parseOrNull("12,34,567.50"))
        assertEquals(Money(1_23_456_50L), Money.parseOrNull("123456,50"))
        assertEquals(Money(1_23_456_00L), Money.parseOrNull("1,23,456"))
        assertEquals(Money(1_05_000_25L), Money.parseOrNull("௧,௦௫,௦௦௦.௨௫"))
        assertEquals(Money(-4_500_75L), Money.parseOrNull("(₹4,500.75)"))
        assertEquals(Money(-4_500_75L), Money.parseOrNull("-Rs. 4,500.75"))
        assertNull(Money.parseOrNull("abc"))
        assertNull(Money.parseOrNull(""))
    }

    @Test
    fun `indian number grouping formats lakhs and crores accurately`() {
        assertEquals("₹0.00", IndianNumberFormatter.formatMoney(Money.ZERO))
        assertEquals("₹999.00", IndianNumberFormatter.formatMoney(Money(999_00L)))
        assertEquals("₹1,000.00", IndianNumberFormatter.formatMoney(Money(1_000_00L)))
        assertEquals("₹12,34,567.00", IndianNumberFormatter.formatMoney(Money(12_34_567_00L)))
        assertEquals("₹1,23,45,678.90", IndianNumberFormatter.formatMoney(Money(1_23_45_678_90L)))
        assertEquals(
            "(Rs. 12,345.67)",
            IndianNumberFormatter.formatMoney(
                Money(-12_345_67L),
                currencyStyle = CurrencyStyle.TEXT,
                negativeStyle = NegativeStyle.BRACKETS,
            ),
        )
        assertEquals(
            "₹௧,௨௩,௪௫௬.௭௮",
            IndianNumberFormatter.formatMoney(Money(1_23_456_78L), showTamilNumerals = true),
        )
    }

    @Test
    fun `basis points scale 10000 equals 100 percent and calculates paise accurately`() {
        val bps = BasisPoints.parsePercentOrNull("25.50%")!!
        assertEquals(2550L, bps.value)
        assertEquals(BigDecimal("25.50"), bps.toPercentBigDecimal())
        // 25.50% of Rs. 1,000.00 = Rs. 255.00
        assertEquals(Money(255_00L), Money(1_000_00L).timesBasisPoints(bps))
        // Half-up paise rounding: 33.33% of Re. 1.00 = Re. 0.33
        assertEquals(Money(33L), Money(1_00L).timesBasisPoints(BasisPoints(3333L)))
    }

    @Test
    fun `litres parses and formats scale 2`() {
        assertEquals(Litres(1_234_50L), Litres.parseOrNull("1,234.50"))
        assertEquals(Litres(500_25L), Litres.parseOrNull("௫௦௦.௨௫"))
        assertNull(Litres.parseOrNull("-10"))
        assertEquals("1,234.50", IndianNumberFormatter.formatLitres(Litres(1_234_50L)))
    }

    @Test
    fun `head search matches english, tamil script, and tanglish transliteration`() {
        assertTrue(HeadSearchMatcher.matchesQuery("kaapu", "Reserve Fund", "காப்புநிதி"))
        assertTrue(HeadSearchMatcher.matchesQuery("reserve", "Reserve Fund", "காப்புநிதி"))
        assertTrue(HeadSearchMatcher.matchesQuery("காப்பு", "Reserve Fund", "காப்புநிதி"))
        assertFalse(HeadSearchMatcher.matchesQuery("cattle", "Reserve Fund", "காப்புநிதி"))
    }

    @Test
    fun `bilingual text normalizes NFC and falls back cleanly`() {
        val decomposed = BilingualText("Test", "பொங்கல் பரிசு")
        assertEquals("பொங்கல் பரிசு", decomposed.primary(AppLanguage.TA))
        assertEquals("Test", decomposed.secondary(AppLanguage.BILINGUAL))
        assertNull(decomposed.secondary(AppLanguage.TA))

        val missingTa = BilingualText("Custom Head", "")
        assertTrue(missingTa.isTranslationMissing)
        assertEquals("Custom Head", missingTa.primary(AppLanguage.TA))
    }

    @Test
    fun `system head seeds provide bilingual names for all schedules and zero default rates`() {
        val heads = SystemHeadSeeds.createForSociety("soc-1")
        assertTrue(heads.isNotEmpty())
        assertTrue(heads.none { it.translationMissing })
        val sch4First = heads.filter { it.schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS }.minBy { it.sortOrder }
        assertEquals("Milk purchase payable", sch4First.nameEn)
        val sch5First = heads.filter { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }.minBy { it.sortOrder }
        assertEquals("Union milk sales", sch5First.nameEn)
        val sch6 = heads.filter { it.schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE }
        assertEquals(9, sch6.size)
        assertTrue(sch6.all { it.retainedOrPayable != null })
    }

    @Test
    fun `all glossary rows start unreviewed awaiting auditor approval`() {
        val terms = com.mpcs.audit.core.model.glossary.GeneratedGlossary.terms
        assertTrue(terms.isNotEmpty())
        assertTrue(terms.all { !it.reviewed })
    }
}

