package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleResult
import com.mpcs.audit.core.model.domain.ScheduleRowResult
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionReconciliationResult
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Money

internal data class BuiltSchedulesAndUnion(
    val schedules: Map<ScheduleId, ScheduleResult>,
    val unionReconciliation: UnionReconciliationResult,
    val unmappedRetainedSch6HeadIds: List<String>,
)

internal object ScheduleBuilder {

    private val sch6ToSch7SystemKeyMap = mapOf(
        SystemHeadKeys.SCH6_RESERVE_FUND to SystemHeadKeys.SCH7_RESERVE_FUND,
        SystemHeadKeys.SCH6_BUILDING_FUND to SystemHeadKeys.SCH7_BUILDING_FUND,
        SystemHeadKeys.SCH6_CATTLE_DEV_FUND to SystemHeadKeys.SCH7_CATTLE_DEV_FUND,
        SystemHeadKeys.SCH6_GENERAL_WELFARE_FUND to SystemHeadKeys.SCH7_GENERAL_WELFARE_FUND,
    )

    fun buildAll(input: AuditInput, postingLines: List<PostingLine>): BuiltSchedulesAndUnion {
        val headsById = input.heads.associateBy { it.id }
        val systemHeadsByKey = input.heads.filter { it.systemKey != null }.associateBy { it.systemKey!! }
        val rowConfigMap = input.scheduleRowConfigs.associateBy { it.schedule to it.headId }

        fun orderedHeadsFor(schedule: ScheduleId): List<Head> =
            input.heads
                .filter { it.schedule == schedule }
                .sortedWith(
                    compareBy(
                        { rowConfigMap[schedule to it.id]?.displayOrder ?: it.sortOrder },
                        { it.sortOrder },
                        { it.nameEn },
                    ),
                )

        fun openingMap(kind: OpeningKind): Map<String, Money> =
            input.openingBalances
                .filter { it.kind == kind && it.headId != null }
                .groupBy { it.headId!! }
                .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, item -> acc + item.amount } }

        fun linesFor(area: PostingTargetArea, col: ScheduleColumn? = null): Map<String, List<PostingLine>> =
            postingLines
                .filter { it.targetArea == area && (col == null || it.targetColumn == col) && it.headId != null }
                .groupBy { it.headId!! }

        fun List<PostingLine>.sumSigned(): Money =
            fold(Money.ZERO) { acc, line -> acc + line.signedAmount }

        fun buildSchedule1To3(
            schedule: ScheduleId,
            area: PostingTargetArea,
            openingKind: OpeningKind,
        ): ScheduleResult {
            val aLines = linesFor(area, ScheduleColumn.COL_A_PAID_OR_RECEIVED)
            val bInputs = input.scheduleInputs
                .filter { it.schedule == schedule && it.column == ScheduleColumn.COL_B_YEAR_END_DUE }
                .groupBy { it.headId }
                .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, i -> acc + i.amount } }
            val cOpening = openingMap(openingKind)

            val activeRows = mutableListOf<ScheduleRowResult>()
            var sl = 0
            for (head in orderedHeadsFor(schedule)) {
                val headLines = aLines[head.id].orEmpty()
                val colA = headLines.sumSigned()
                val colB = bInputs[head.id] ?: Money.ZERO
                val colC = cOpening[head.id] ?: Money.ZERO
                if (colA.isZero && colB.isZero && colC.isZero) continue
                sl++
                val lf = rowConfigMap[schedule to head.id]?.lfNumber?.ifBlank { null } ?: sl.toString()
                val aPlusB = colA + colB
                activeRows.add(
                    ScheduleRowResult(
                        slNo = sl,
                        lfNumber = lf,
                        headId = head.id,
                        labelEn = head.nameEn,
                        labelTa = head.nameTa,
                        colA = colA,
                        colB = colB,
                        colAPlusB = aPlusB,
                        colC = colC,
                        closingOrTotal = aPlusB - colC,
                        tracePostingLineIds = headLines.map { it.id },
                    ),
                )
            }
            return summarizeSchedule(schedule, activeRows)
        }

        // Schedule 1, 2, 3
        val sch1 = buildSchedule1To3(ScheduleId.SCH_1_TRADING_EXPENSES, PostingTargetArea.SCH_1, OpeningKind.SCH1_LAST_YEAR_DUE_C)
        val sch2 = buildSchedule1To3(ScheduleId.SCH_2_EC_EXPENSES, PostingTargetArea.SCH_2, OpeningKind.SCH2_LAST_YEAR_DUE_C)
        val sch3 = buildSchedule1To3(ScheduleId.SCH_3_MISC_INCOME, PostingTargetArea.SCH_3, OpeningKind.SCH3_LAST_YEAR_DUE_C)

        // Schedule 4 – Sundry Creditors (Closing = A + B - C)
        val sch4Ob = openingMap(OpeningKind.SCH4_CREDITOR_OB)
        val sch4UnionLy = PostingRuleTable.resolveUnionSectionSch4AmountsByHead(input, UnionSection.LAST_YEAR)
        val sch4B = linesFor(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED)
        val sch4C = linesFor(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID)
        val baseSch4Heads = orderedHeadsFor(ScheduleId.SCH_4_SUNDRY_CREDITORS)
        val baseSch4Ids = baseSch4Heads.map { it.id }.toSet()
        val extraUnionSch4HeadIds = sch4UnionLy.keys + sch4B.keys + sch4C.keys
        val extraSch4Heads = input.heads
            .filter { it.id !in baseSch4Ids && it.id in extraUnionSch4HeadIds }
            .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
        val sch4Rows = mutableListOf<ScheduleRowResult>()
        var sl4 = 0
        for (head in (baseSch4Heads + extraSch4Heads)) {
            val bLines = sch4B[head.id].orEmpty()
            val cLines = sch4C[head.id].orEmpty()
            val a = (sch4Ob[head.id] ?: Money.ZERO) + (sch4UnionLy[head.id] ?: Money.ZERO)
            val b = bLines.sumSigned()
            val c = cLines.sumSigned()
            val isFirstSystem = head.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE
            if (!isFirstSystem && a.isZero && b.isZero && c.isZero) continue
            sl4++
            val lf = rowConfigMap[ScheduleId.SCH_4_SUNDRY_CREDITORS to head.id]?.lfNumber?.ifBlank { null } ?: sl4.toString()
            val aPlusB = a + b
            sch4Rows.add(
                ScheduleRowResult(
                    slNo = sl4,
                    lfNumber = lf,
                    headId = head.id,
                    labelEn = head.nameEn,
                    labelTa = head.nameTa,
                    colA = a,
                    colB = b,
                    colAPlusB = aPlusB,
                    colC = c,
                    closingOrTotal = aPlusB - c,
                    tracePostingLineIds = (bLines + cLines).map { it.id },
                ),
            )
        }
        val sch4 = summarizeSchedule(ScheduleId.SCH_4_SUNDRY_CREDITORS, sch4Rows)

        // Union Reconciliation (7.5)
        val unionHeadId = systemHeadsByKey[SystemHeadKeys.SCH5_UNION_MILK_SALES]?.id
        val sch5Ob = openingMap(OpeningKind.SCH5_DEBTOR_OB)
        val sch5B = linesFor(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID)
        val sch5C = linesFor(PostingTargetArea.SCH_5, ScheduleColumn.COL_5C_RECEIVED)

        val unionOb = unionHeadId?.let { sch5Ob[it] } ?: Money.ZERO
        val unionSalesLines = unionHeadId?.let { sch5B[it].orEmpty() }.orEmpty()
        val unionSalesTotal = unionSalesLines.sumSigned()

        fun sumUnionLines(section: UnionSection, dir: UnionDirection): Money =
            input.unionLines
                .filter { it.section == section && it.direction == dir }
                .fold(Money.ZERO) { acc, ul -> acc + ul.amount }

        val dLy = sumUnionLines(UnionSection.LAST_YEAR, UnionDirection.DEDUCTION)
        val aLy = sumUnionLines(UnionSection.LAST_YEAR, UnionDirection.ADDITION)
        val dCy = sumUnionLines(UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION)
        val aCy = sumUnionLines(UnionSection.CURRENT_YEAR, UnionDirection.ADDITION)
        val dPd = sumUnionLines(UnionSection.PENDING, UnionDirection.DEDUCTION)
        val aPd = sumUnionLines(UnionSection.PENDING, UnionDirection.ADDITION)

        val netLastYearA = unionOb - dLy + aLy
        val netCurrentYearB = unionSalesTotal - dCy + aCy
        val netPendingC = input.unionPendingDue - dPd + aPd
        val calculatedUnionReceipt = netLastYearA + netCurrentYearB - netPendingC

        val bankEnteredUnionReceipt = input.bankEntries
            .filter { it.category == BankCategory.C_UNION_BILL_PAYMENT }
            .fold(Money.ZERO) { acc, bk -> acc + bk.amount }

        val netSettledDed = dLy + dCy - dPd
        val netSettledAdd = aLy + aCy - aPd
        val grossUnionDueCleared = calculatedUnionReceipt + netSettledDed - netSettledAdd
        val unionReconciliation = UnionReconciliationResult(
            lastYearOb = unionOb,
            lastYearDeductions = dLy,
            lastYearAdditions = aLy,
            netLastYearReceivableA = netLastYearA,
            currentYearUnionSales = unionSalesTotal,
            currentYearDeductions = dCy,
            currentYearAdditions = aCy,
            netCurrentYearReceivableB = netCurrentYearB,
            pendingDueGross = input.unionPendingDue,
            pendingDeductions = dPd,
            pendingAdditions = aPd,
            netPendingDueC = netPendingC,
            calculatedUnionReceipt = calculatedUnionReceipt,
            bankEnteredUnionReceipt = bankEnteredUnionReceipt,
            receiptDifference = calculatedUnionReceipt - bankEnteredUnionReceipt,
            netSettledDeductions = netSettledDed,
            netSettledAdditions = netSettledAdd,
            grossUnionDueCleared = grossUnionDueCleared,
        )

        // Schedule 5 – Sundry Debtors (Union milk sales first; C = grossUnionDueCleared)
        val sch5Rows = mutableListOf<ScheduleRowResult>()
        var sl5 = 0
        for (head in orderedHeadsFor(ScheduleId.SCH_5_SUNDRY_DEBTORS)) {
            val isUnionHead = head.id == unionHeadId
            val bLines = sch5B[head.id].orEmpty()
            val cLines = sch5C[head.id].orEmpty()
            val a = sch5Ob[head.id] ?: Money.ZERO
            val b = bLines.sumSigned()
            val c = if (isUnionHead) grossUnionDueCleared else cLines.sumSigned()
            if (!isUnionHead && a.isZero && b.isZero && c.isZero) continue
            sl5++
            val lf = rowConfigMap[ScheduleId.SCH_5_SUNDRY_DEBTORS to head.id]?.lfNumber?.ifBlank { null } ?: sl5.toString()
            val aPlusB = a + b
            sch5Rows.add(
                ScheduleRowResult(
                    slNo = sl5,
                    lfNumber = lf,
                    headId = head.id,
                    labelEn = head.nameEn,
                    labelTa = head.nameTa,
                    colA = a,
                    colB = b,
                    colAPlusB = aPlusB,
                    colC = c,
                    closingOrTotal = aPlusB - c,
                    tracePostingLineIds = (bLines + cLines).map { it.id },
                ),
            )
        }
        val sch5 = summarizeSchedule(ScheduleId.SCH_5_SUNDRY_DEBTORS, sch5Rows)

        // Schedule 6 – Net Profit Share (Divided Profit & Retained transfers to Sch 7)
        val undividedProfitOb = input.openingBalances
            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .fold(Money.ZERO) { acc, ob -> acc + ob.amount }

        val sch6BaseProfit = when (input.year.assumptions.sch6BaseProfitMode) {
            Sch6BaseProfitMode.EDITABLE_DEFAULT_OB -> input.year.sch6BaseOverride ?: undividedProfitOb
            Sch6BaseProfitMode.LOCKED_TO_UNDIVIDED_PROFIT_OB -> undividedProfitOb
        }

        val sch6ObMap = openingMap(OpeningKind.SCH6_PAYABLE_OB)
        val sch6C = linesFor(PostingTargetArea.SCH_6, ScheduleColumn.COL_6C_PAID)
        val sch6RowByHead = input.schedule6Rows.associateBy { it.headId }

        // Compute Col B for all Sch 6 rows, handling BasisPoints percentages + optional residual push
        val orderedSch6Heads = orderedHeadsFor(ScheduleId.SCH_6_NET_PROFIT_SHARE)
        val computedSch6ColB = mutableMapOf<String, Money>()
        val percentEntries = mutableListOf<Pair<String, Schedule6Row>>()

        for (head in orderedSch6Heads) {
            val row = sch6RowByHead[head.id] ?: continue
            when (row.mode) {
                Sch6EntryMode.AMOUNT -> computedSch6ColB[head.id] = row.amountOrZero()
                Sch6EntryMode.PERCENT -> {
                    val amt = sch6BaseProfit.timesBasisPoints(row.percentBpsOrZero())
                    computedSch6ColB[head.id] = amt
                    percentEntries.add(head.id to row)
                }
            }
        }
        if (input.year.assumptions.sch6PercentRoundingMode == Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT &&
            percentEntries.isNotEmpty()
        ) {
            val totalBps = percentEntries.sumOf { it.second.percentBpsOrZero().value }
            if (totalBps == BasisPoints.HUNDRED_PERCENT_BPS) {
                val sumPctAmounts = percentEntries.fold(Money.ZERO) { acc, (hid, _) -> acc + (computedSch6ColB[hid] ?: Money.ZERO) }
                val residual = sch6BaseProfit - sumPctAmounts
                val lastHeadId = percentEntries.last().first
                computedSch6ColB[lastHeadId] = (computedSch6ColB[lastHeadId] ?: Money.ZERO) + residual
            }
        }

        val sch7Heads = orderedHeadsFor(ScheduleId.SCH_7_RESERVES_FUNDS)
        val sch7TransfersByHead = mutableMapOf<String, Money>()
        val unmappedRetainedSch6HeadIds = mutableListOf<String>()

        fun resolveSch7TargetHead(sch6Head: Head): String? {
            val sysTargetKey = sch6Head.systemKey?.let { sch6ToSch7SystemKeyMap[it] }
            if (sysTargetKey != null) {
                return systemHeadsByKey[sysTargetKey]?.id
            }
            if (sch6Head.conceptGroupId != null) {
                sch7Heads.firstOrNull { it.conceptGroupId == sch6Head.conceptGroupId }?.let { return it.id }
            }
            return sch7Heads.firstOrNull { it.matchKey == sch6Head.matchKey }?.id
        }

        val sch6Rows = mutableListOf<ScheduleRowResult>()
        var sl6 = 0
        for (head in orderedSch6Heads) {
            val rowInput = sch6RowByHead[head.id]
            val headType = rowInput?.headType ?: head.retainedOrPayable ?: Sch6HeadType.PAYABLE
            val b = computedSch6ColB[head.id] ?: Money.ZERO
            val rawA = sch6ObMap[head.id] ?: Money.ZERO
            val cLines = sch6C[head.id].orEmpty()
            val rawC = cLines.sumSigned()

            if (rowInput == null && rawA.isZero && rawC.isZero) continue

            val a = if (headType == Sch6HeadType.RETAINED) Money.ZERO else rawA
            val c = if (headType == Sch6HeadType.RETAINED) Money.ZERO else rawC
            val closing = if (headType == Sch6HeadType.RETAINED) Money.ZERO else (a + b - c)

            if (headType == Sch6HeadType.RETAINED && b.isPositive) {
                val sch7TargetId = resolveSch7TargetHead(head)
                if (sch7TargetId != null) {
                    sch7TransfersByHead[sch7TargetId] = (sch7TransfersByHead[sch7TargetId] ?: Money.ZERO) + b
                } else {
                    unmappedRetainedSch6HeadIds.add(head.id)
                }
            }

            sl6++
            val lf = rowConfigMap[ScheduleId.SCH_6_NET_PROFIT_SHARE to head.id]?.lfNumber?.ifBlank { null } ?: sl6.toString()
            sch6Rows.add(
                ScheduleRowResult(
                    slNo = sl6,
                    lfNumber = lf,
                    headId = head.id,
                    labelEn = head.nameEn,
                    labelTa = head.nameTa,
                    colA = a,
                    colB = b,
                    colAPlusB = a + b,
                    colC = c,
                    closingOrTotal = closing,
                    sch6HeadType = headType,
                    tracePostingLineIds = cLines.map { it.id },
                ),
            )
        }
        val sch6 = summarizeSchedule(ScheduleId.SCH_6_NET_PROFIT_SHARE, sch6Rows)

        // Schedule 7 – Reserves and Funds
        val sch7Ob = openingMap(OpeningKind.SCH7_RESERVE_OB)
        val sch7C = linesFor(PostingTargetArea.SCH_7, ScheduleColumn.COL_7C_UTILISED)
        val sch7Rows = mutableListOf<ScheduleRowResult>()
        var sl7 = 0
        for (head in sch7Heads) {
            val a = sch7Ob[head.id] ?: Money.ZERO
            val b = sch7TransfersByHead[head.id] ?: Money.ZERO
            val cLines = sch7C[head.id].orEmpty()
            val c = cLines.sumSigned()
            if (a.isZero && b.isZero && c.isZero) continue
            sl7++
            val lf = rowConfigMap[ScheduleId.SCH_7_RESERVES_FUNDS to head.id]?.lfNumber?.ifBlank { null } ?: sl7.toString()
            val aPlusB = a + b
            sch7Rows.add(
                ScheduleRowResult(
                    slNo = sl7,
                    lfNumber = lf,
                    headId = head.id,
                    labelEn = head.nameEn,
                    labelTa = head.nameTa,
                    colA = a,
                    colB = b,
                    colAPlusB = aPlusB,
                    colC = c,
                    closingOrTotal = aPlusB - c,
                    tracePostingLineIds = cLines.map { it.id },
                ),
            )
        }
        val sch7 = summarizeSchedule(ScheduleId.SCH_7_RESERVES_FUNDS, sch7Rows)

        // Schedule 8 – Fixed Deposits (O/B, Placed, Matured -> C/B)
        val sch8PostingByFd = postingLines
            .filter { it.targetArea == PostingTargetArea.SCH_8 }
            .groupBy { it.sourceEntryId }
        val sch8Rows = input.fixedDeposits.mapIndexed { idx, fd ->
            val sl = idx + 1
            val aPlusB = fd.ob + fd.placed
            val label = "${fd.bankName} (${fd.fdNumber})"
            ScheduleRowResult(
                slNo = sl,
                lfNumber = sl.toString(),
                headId = fd.id,
                labelEn = label,
                labelTa = label,
                colA = fd.ob,
                colB = fd.placed,
                colAPlusB = aPlusB,
                colC = fd.matured,
                closingOrTotal = aPlusB - fd.matured,
                tracePostingLineIds = sch8PostingByFd[fd.id].orEmpty().map { it.id },
            )
        }
        val sch8 = summarizeSchedule(ScheduleId.SCH_8_FIXED_DEPOSITS, sch8Rows)

        // Schedule 9 – Non-Statutory Reserves (Closing = A + B - C)
        val sch9Ob = openingMap(OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB)
        val sch9InputsB = input.scheduleInputs
            .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES && it.column == ScheduleColumn.COL_9B_RESERVATION_MADE }
            .groupBy { it.headId }
            .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, i -> acc + i.amount } }
        val sch9InputsC = input.scheduleInputs
            .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES && it.column == ScheduleColumn.COL_9C_RESERVATION_RELEASED }
            .groupBy { it.headId }
            .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, i -> acc + i.amount } }
        val sch9Rows = mutableListOf<ScheduleRowResult>()
        var sl9 = 0
        for (head in orderedHeadsFor(ScheduleId.SCH_9_NON_STATUTORY_RESERVES)) {
            val a = sch9Ob[head.id] ?: Money.ZERO
            val b = sch9InputsB[head.id] ?: Money.ZERO
            val c = sch9InputsC[head.id] ?: Money.ZERO
            if (a.isZero && b.isZero && c.isZero) continue
            sl9++
            val lf = rowConfigMap[ScheduleId.SCH_9_NON_STATUTORY_RESERVES to head.id]?.lfNumber?.ifBlank { null } ?: sl9.toString()
            val aPlusB = a + b
            sch9Rows.add(
                ScheduleRowResult(
                    slNo = sl9,
                    lfNumber = lf,
                    headId = head.id,
                    labelEn = head.nameEn,
                    labelTa = head.nameTa,
                    colA = a,
                    colB = b,
                    colAPlusB = aPlusB,
                    colC = c,
                    closingOrTotal = aPlusB - c,
                ),
            )
        }
        val sch9 = summarizeSchedule(ScheduleId.SCH_9_NON_STATUTORY_RESERVES, sch9Rows)

        return BuiltSchedulesAndUnion(
            schedules = mapOf(
                ScheduleId.SCH_1_TRADING_EXPENSES to sch1,
                ScheduleId.SCH_2_EC_EXPENSES to sch2,
                ScheduleId.SCH_3_MISC_INCOME to sch3,
                ScheduleId.SCH_4_SUNDRY_CREDITORS to sch4,
                ScheduleId.SCH_5_SUNDRY_DEBTORS to sch5,
                ScheduleId.SCH_6_NET_PROFIT_SHARE to sch6,
                ScheduleId.SCH_7_RESERVES_FUNDS to sch7,
                ScheduleId.SCH_8_FIXED_DEPOSITS to sch8,
                ScheduleId.SCH_9_NON_STATUTORY_RESERVES to sch9,
            ),
            unionReconciliation = unionReconciliation,
            unmappedRetainedSch6HeadIds = unmappedRetainedSch6HeadIds,
        )
    }

    private fun summarizeSchedule(schedule: ScheduleId, rows: List<ScheduleRowResult>): ScheduleResult {
        var totalA = Money.ZERO
        var totalB = Money.ZERO
        var totalAPlusB = Money.ZERO
        var totalC = Money.ZERO
        var totalClosing = Money.ZERO
        for (r in rows) {
            totalA += r.colA
            totalB += r.colB
            totalAPlusB += r.colAPlusB
            totalC += r.colC
            totalClosing += r.closingOrTotal
        }
        return ScheduleResult(
            scheduleId = schedule,
            rows = rows,
            totalA = totalA,
            totalB = totalB,
            totalAPlusB = totalAPlusB,
            totalC = totalC,
            totalClosingOrTotal = totalClosing,
        )
    }
}

