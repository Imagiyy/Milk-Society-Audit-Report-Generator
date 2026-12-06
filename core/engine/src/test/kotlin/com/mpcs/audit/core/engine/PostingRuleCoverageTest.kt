package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Ensures every single [PostingRule] declared in [PostingRuleTable.allRules] is exercised
 * by at least one unit test. Fails the build if any rule is unused or untested.
 */
class PostingRuleCoverageTest {

    private fun h(key: String) = SystemHeadSeeds.deterministicHeadId(Tpd728GoldenDataset.SOCIETY_ID, key)

    @Test
    fun `every rule in PostingRuleTable is exercised by engine tests`() {
        val base = Tpd728GoldenDataset.buildInput()
        val yearId = base.year.id

        // Cover every MilkSaleType.OTHER counter target + every DayBookCategory + every BankCategory + every UnionLineCategory
        val extraSales = MilkSaleCounterTarget.entries.mapIndexed { idx, target ->
            MilkSale(
                id = "cov-ms-$idx",
                yearId = yearId,
                saleType = MilkSaleType.OTHER,
                headId = h(SystemHeadKeys.MILK_SALE_LOCAL),
                customCounterTarget = target,
                customCounterHeadId = h(SystemHeadKeys.SCH5_MEMBER_ADVANCE),
                litres = Litres(10_00L),
                amount = Money.ofRupees(100),
            )
        }

        val extraDayBook = listOf(
            DayBookEntry("cov-db-1", yearId, DayBookPart.RECEIPT, DayBookCategory.R1_OTHER, h(SystemHeadKeys.SCH3_PAISA_VARAVU), ScheduleId.SCH_3_MISC_INCOME, ScheduleColumn.COL_A_PAID_OR_RECEIVED, Money.ofRupees(50)),
            DayBookEntry("cov-db-1e", yearId, DayBookPart.RECEIPT, DayBookCategory.R1E_BANK_WITHDRAWN, h(SystemHeadKeys.BANK_PRIMARY), amount = Money.ofRupees(50)),
            DayBookEntry("cov-db-2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2_OTHER, h(SystemHeadKeys.SCH2_STATIONERY), ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, Money.ofRupees(50)),
            DayBookEntry("cov-db-2k", yearId, DayBookPart.PAYMENT, DayBookCategory.P2K_BANK_CASH_DEPOSIT, h(SystemHeadKeys.BANK_PRIMARY), amount = Money.ofRupees(50)),
            DayBookEntry("cov-db-2l", yearId, DayBookPart.PAYMENT, DayBookCategory.P2L_FURNITURE_PURCHASED, h(SystemHeadKeys.FURNITURES), amount = Money.ofRupees(50)),
            DayBookEntry("cov-db-2m", yearId, DayBookPart.PAYMENT, DayBookCategory.P2M_SHARE_INVESTMENT_PAID, h(SystemHeadKeys.SHARE_INVESTMENTS), amount = Money.ofRupees(50)),
        )

        val extraBank = listOf(
            BankEntry("cov-bk-1", yearId, BankSide.DEBIT, BankCategory.D_OTHER, h(SystemHeadKeys.SCH2_STATIONERY), ScheduleId.SCH_2_EC_EXPENSES, ScheduleColumn.COL_A_PAID_OR_RECEIVED, Money.ofRupees(50)),
            BankEntry("cov-bk-2", yearId, BankSide.CREDIT, BankCategory.C_OTHER, h(SystemHeadKeys.SCH3_PAISA_VARAVU), ScheduleId.SCH_3_MISC_INCOME, ScheduleColumn.COL_A_PAID_OR_RECEIVED, Money.ofRupees(50)),
        )

        val extraUnion = listOf(
            UnionLine("cov-u-po", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_OTHER, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(50)),
            UnionLine("cov-u-to", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_OTHER, h(SystemHeadKeys.SCH1_CAN_WELDING), Money.ofRupees(50)),
            UnionLine("cov-u-kf", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_KALAIGNAR_FUND, h(SystemHeadKeys.SCH5_KALAIGNAR_FUND), Money.ofRupees(50)),
            UnionLine("cov-u-do", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_DUES_OTHER, h(SystemHeadKeys.SCH5_MEMBER_ADVANCE), Money.ofRupees(50)),
            UnionLine(
                id = "cov-u-so",
                yearId = yearId,
                section = UnionSection.CURRENT_YEAR,
                direction = UnionDirection.DEDUCTION,
                category = UnionLineCategory.DED_SPLIT_OTHER,
                headId = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER),
                amount = Money.ofRupees(100),
                splitNumerator = 3,
                splitDenominator = 5,
                memberHeadId = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER),
                societyHeadId = h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY),
            ),
            UnionLine(
                id = "cov-u-ao",
                yearId = yearId,
                section = UnionSection.CURRENT_YEAR,
                direction = UnionDirection.ADDITION,
                category = UnionLineCategory.ADD_OTHER,
                headId = h(SystemHeadKeys.SCH4_OMISSION),
                amount = Money.ofRupees(50),
                customTargetSchedule = ScheduleId.SCH_4_SUNDRY_CREDITORS,
                customTargetHeadId = h(SystemHeadKeys.SCH4_OMISSION),
                customTargetColumn = ScheduleColumn.COL_4B_RECEIVED,
            ),
        )

        val coverageInput = base.copy(
            milkSales = base.milkSales + extraSales,
            dayBookEntries = base.dayBookEntries + extraDayBook,
            bankEntries = base.bankEntries + extraBank,
            unionLines = base.unionLines + extraUnion,
        )

        val result = AuditEngine.compute(coverageInput)
        val exercisedRuleIds = result.postingLines.map { it.ruleId }.toSet()
        val declaredRuleIds = PostingRuleTable.allRules().map { it.ruleId }.toSet()
        val unexercised = declaredRuleIds - exercisedRuleIds

        assertEquals(emptySet<String>(), unexercised) {
            "Unexercised posting rules found in PostingRuleTable: $unexercised"
        }
    }
}

