package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.domain.ValidationConfirmation
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Focused engine invariant unit tests requested for Schedule 6 cap,
 * Union x-of-y split rounding (members + society == total), and
 * Schedule 5 negative-debtor confirmation signature invalidation.
 */
class FocusedRulesTest {

    private fun h(sysKey: String): String =
        SystemHeadSeeds.deterministicHeadId(Tpd728GoldenDataset.SOCIETY_ID, sysKey)

    @Test
    fun `schedule 6 cap allows exact equality with Undivided Profit OB and fails on 1 paisa excess`() {
        val base = Tpd728GoldenDataset.buildInput()
        val undividedProfitOb = base.openingBalances
            .first { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .amount
        val currentTotalB = AuditEngine.compute(base).schedules
            .getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE)
            .totalB
        val headId = h(SystemHeadKeys.SCH6_MEMBERS_BONUS)
        val remainingRoom = undividedProfitOb - currentTotalB
        val existingRow = base.schedule6Rows.first { it.headId == headId }

        val exactCapInput = base.copy(
            schedule6Rows = base.schedule6Rows.map { row ->
                if (row.id == existingRow.id) {
                    row.copy(mode = Sch6EntryMode.AMOUNT, valueScaled = (Money(row.valueScaled) + remainingRoom).paise)
                } else {
                    row
                }
            },
        )
        val exactResult = AuditEngine.compute(exactCapInput)
        assertEquals(undividedProfitOb, exactResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB)
        assertEquals(CheckStatus.PASS, exactResult.checkReport.items.first { it.checkId == CheckIds.CHK_8_SCH6_LIMIT }.status)
        assertTrue(exactResult.checkReport.canExportFinalReport)

        val onePaisaOverInput = exactCapInput.copy(
            schedule6Rows = exactCapInput.schedule6Rows.map { row ->
                if (row.id == existingRow.id) row.copy(valueScaled = row.valueScaled + 1L) else row
            },
        )
        val overResult = AuditEngine.compute(onePaisaOverInput)
        assertEquals(undividedProfitOb + Money(1L), overResult.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB)
        assertEquals(CheckStatus.FAIL, overResult.checkReport.items.first { it.checkId == CheckIds.CHK_8_SCH6_LIMIT }.status)
        assertFalse(overResult.checkReport.canExportFinalReport)
    }

    @Test
    fun `union x-of-y split rounding preserves members plus society equals total across odd paise and ratios`() {
        val base = Tpd728GoldenDataset.buildInput()
        val memberHead = h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER)
        val societyHead = h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)

        val baseMemB = AuditEngine.compute(base).schedules
            .getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
            .first { it.headId == memberHead }.colB
        val baseSocA = AuditEngine.compute(base).schedules
            .getValue(ScheduleId.SCH_2_EC_EXPENSES).rows
            .firstOrNull { it.headId == societyHead }?.colA ?: Money.ZERO
        val baseUnionBank = base.bankEntries.first { it.id == "bk-c-uni" }.amount

        val cases = listOf(
            Money(1L) to (1 to 3),
            Money(3L) to (1 to 2),
            Money(7L) to (2 to 7),
            Money(99L) to (5 to 11),
            Money(10_000_03L) to (3 to 7),
            Money(1_23_456_79L) to (7 to 13),
            Money(5_000_01L) to (0 to 9),
            Money(5_000_01L) to (9 to 9),
        )

        cases.forEachIndexed { idx, (amount, ratio) ->
            val (x, y) = ratio
            val input = base.copy(
                unionLines = base.unionLines + UnionLine(
                    id = "split-odd-$idx",
                    yearId = base.year.id,
                    section = UnionSection.CURRENT_YEAR,
                    direction = UnionDirection.DEDUCTION,
                    category = UnionLineCategory.DED_SPLIT_OTHER,
                    headId = memberHead,
                    amount = amount,
                    splitNumerator = x,
                    splitDenominator = y,
                    memberHeadId = memberHead,
                    societyHeadId = societyHead,
                ),
                bankEntries = base.bankEntries.map {
                    if (it.id == "bk-c-uni") it.copy(amount = baseUnionBank - amount) else it
                },
            )
            val result = AuditEngine.compute(input)
            val newMemB = result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
                .first { it.headId == memberHead }.colB
            val newSocA = result.schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES).rows
                .firstOrNull { it.headId == societyHead }?.colA ?: Money.ZERO
            val memberShare = newMemB - baseMemB
            val societyShare = newSocA - baseSocA

            assertEquals(amount.timesFraction(x, y), memberShare)
            assertEquals(
                amount,
                memberShare + societyShare,
                "Split rounding failed for amount=${amount.paise} ratio=$x/$y",
            )
            assertEquals(result.rcReceiptsTotal, result.rcChargesTotal)
            assertEquals(result.bsLiabilitiesTotal, result.bsAssetsTotal)
            assertEquals(Money.ZERO, result.unionReconciliation.receiptDifference)
        }
    }

    @Test
    fun `negative Sch 5 debtor confirmation is invalidated when debtor closing balance changes`() {
        val base = Tpd728GoldenDataset.buildInput()
        val debtorHead = h(SystemHeadKeys.SCH5_MEMBER_ADVANCE)

        val negInput1 = base.copy(
            dayBookEntries = base.dayBookEntries + DayBookEntry(
                id = "db-neg-debtor-1",
                yearId = base.year.id,
                part = DayBookPart.RECEIPT,
                category = DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED,
                headId = debtorHead,
                amount = Money.ofRupees(20_000),
            ),
        )
        val res1 = AuditEngine.compute(negInput1)
        val negClosing1 = res1.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
            .first { it.headId == debtorHead }.closingOrTotal
        assertEquals(Money(-8_000_00L), negClosing1)
        assertEquals(CheckStatus.FAIL, res1.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)

        val confirmedAt8k = negInput1.copy(
            confirmations = listOf(
                ValidationConfirmation(
                    id = "conf-debtor",
                    yearId = base.year.id,
                    checkId = CheckIds.CHK_9_NEGATIVE_PARTY,
                    targetKey = debtorHead,
                    snapshotSignature = negClosing1.paise.toString(),
                    confirmedAtEpochMs = 1_000L,
                ),
            ),
        )
        val resConfirmed = AuditEngine.compute(confirmedAt8k)
        assertEquals(CheckStatus.PASS, resConfirmed.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)
        assertTrue(resConfirmed.checkReport.canExportFinalReport)

        // Increase over-recovery by ₹1,000 -> closing becomes -9,000 -> old signature -8,000 must invalidate Check #9
        val changedAmountInput = confirmedAt8k.copy(
            dayBookEntries = confirmedAt8k.dayBookEntries + DayBookEntry(
                id = "db-neg-debtor-2",
                yearId = base.year.id,
                part = DayBookPart.RECEIPT,
                category = DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED,
                headId = debtorHead,
                amount = Money.ofRupees(1_000),
            ),
        )
        val resInvalidated = AuditEngine.compute(changedAmountInput)
        val negClosing2 = resInvalidated.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
            .first { it.headId == debtorHead }.closingOrTotal
        assertEquals(Money(-9_000_00L), negClosing2)
        assertEquals(CheckStatus.FAIL, resInvalidated.checkReport.items.first { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }.status)
        assertFalse(resInvalidated.checkReport.canExportFinalReport)
    }
}
