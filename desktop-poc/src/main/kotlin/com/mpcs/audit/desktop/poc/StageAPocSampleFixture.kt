package com.mpcs.audit.desktop.poc

import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.AuditReportDocument
import com.mpcs.audit.core.export.AuditReportDocumentBuilder
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningBalance
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleInput
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money

/**
 * Shared Stage A multi-page bilingual sample document derived strictly from [AuditReportDocumentBuilder].
 * deliberately includes intentional Union imbalance on one sample instance (`draftMode = true`)
 * plus rich Tamil conjuncts (`ஸ்ரீ`, `க்ஷ`, `கொ`), all vowel signs (`கு..கௌ`), Indian currency grouping,
 * and enough bilingual ledger rows to span 2+ pages cleanly.
 */
object StageAPocSampleFixture {

    data class BilingualSampleRow(
        val code: String,
        val labelEn: String,
        val labelTa: String,
        val priorText: String,
        val currentText: String,
        val isTotal: Boolean = false,
    )

    fun loadFontBytes(resourceName: String): ByteArray = checkNotNull(
        Thread.currentThread().contextClassLoader.getResourceAsStream(resourceName)?.readBytes(),
    ) { "Missing bundled font resource: $resourceName" }

    fun buildTwoPageAuditDocument(): Pair<AuditReportDocument, List<BilingualSampleRow>> {
        val socId = "poc-stage-a"
        val yearId = "poc-stage-a-yr"
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)

        val extraHeads = (1..18).map { i ->
            Head(
                id = "poc-ec-$i",
                societyId = socId,
                systemKey = null,
                conceptGroupId = null,
                nameEn = when (i) {
                    1 -> "Sreevilliputhur Society Conjunct Grant"
                    2 -> "Kshema Nidhi Member Welfare Fund"
                    3 -> "Kola / Tamil Vowel Series Test Head (கு கூ கெ கே கை கொ கோ கௌ)"
                    else -> "Administrative Head #$i (Sree / Ksha / Vowel Check)"
                },
                nameTa = when (i) {
                    1 -> "ஸ்ரீவில்லிபுத்தூர் க்ஷேம நிதி – கொள மானியம்"
                    2 -> "க்ஷேம நிதி உறுப்பினர் நல உதவி – பூ, சீ, மூ"
                    3 -> "உயிரெழுத்து வரிசை: கு, கூ, கெ, கே, கை, கொ, கோ, கௌ"
                    else -> "நிருவாகச் செலவு #$i – ஸ்ரீ, க்ஷ, கொ, காப்புநிதி"
                },
                schedule = ScheduleId.SCH_2_EC_EXPENSES,
                kind = HeadKind.EXPENSE,
                isSystem = false,
                sortOrder = 100 + i,
                retainedOrPayable = null,
                matchKey = "poc ec $i",
                aliases = emptyList(),
                translationMissing = false,
            )
        }

        val input = AuditInput(
            society = Society(
                id = socId,
                code = "DEMO 000",
                nameEn = "Demo Sample MPCS (Fake Data Only)",
                nameTa = "ஸ்ரீவில்லிபுத்தூர் மாதிரி பால் சங்கம் (சோதனைத் தரவு மட்டும்)",
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            ),
            year = AuditYear(
                id = yearId,
                societyId = socId,
                label = "2024-25",
                startDateIso = "2024-04-01",
                endDateIso = "2025-03-31",
                status = AuditYearStatus.DRAFT,
                assumptions = AccountingAssumptions(),
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            ),
            heads = SystemHeadSeeds.createForSociety(socId) + extraHeads,
            scheduleRowConfigs = emptyList(),
            openingBalances = listOf(
                OpeningBalance("o1", yearId, OpeningKind.CASH_OB, null, Money.ofRupees(25_000)),
                OpeningBalance("o2", yearId, OpeningKind.BANK_OB, null, Money.ofRupees(2_00_000)),
                OpeningBalance("o3", yearId, OpeningKind.FIXED_ASSETS_OB, null, Money.ofRupees(50_000)),
                OpeningBalance("o4", yearId, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(40_000)),
                OpeningBalance("o5", yearId, OpeningKind.SHARE_CAPITAL_OB, null, Money.ofRupees(1_00_000)),
                OpeningBalance("o6", yearId, OpeningKind.UNDIVIDED_PROFIT_OB, null, Money.ofRupees(1_15_000)),
                OpeningBalance("o7", yearId, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), Money.ofRupees(1_50_000)),
                OpeningBalance("o8", yearId, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(1_00_000)),
            ),
            priorYearStatements = emptyList(),
            milkPurchases = listOf(
                MilkPurchase("mp1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(35_000_00L), Money.ofRupees(12_34_567)),
            ),
            milkSales = listOf(
                MilkSale("ms1", yearId, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), null, null, Litres(4_000_00L), Money.ofRupees(1_80_000)),
                MilkSale("ms2", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, Litres(31_000_00L), Money.ofRupees(14_00_000)),
            ),
            dayBookEntries = listOf(
                DayBookEntry("db1", yearId, DayBookPart.PAYMENT, DayBookCategory.P2A_TRADE_EXPENSE, h(SystemHeadKeys.SCH1_CAN_WELDING), amount = Money.ofRupees(12_000)),
                DayBookEntry("db2", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(84_000)),
                DayBookEntry("db3", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(11_50_000)),
            ) + extraHeads.mapIndexed { idx, head ->
                DayBookEntry(
                    id = "db-extra-$idx",
                    yearId = yearId,
                    part = DayBookPart.PAYMENT,
                    category = DayBookCategory.P2B_EC_EXPENSE,
                    headId = head.id,
                    amount = Money.ofRupees(1_000L + idx * 250L),
                )
            },
            bankEntries = listOf(
                // Intentional ₹500 mismatch vs calculated Union receipt so DRAFT watermark activates cleanly!
                BankEntry("bk1", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money.ofRupees(13_59_500)),
                BankEntry("bk2", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money.ofRupees(14_500)),
                BankEntry("bk3", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(11_20_000)),
            ),
            unionPendingDue = Money.ofRupees(50_000),
            unionLines = listOf(
                UnionLine("u1", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(20_000)),
                UnionLine("u2", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_SPLIT_ANNA_FUND, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), Money.ofRupees(11_000)),
            ),
            scheduleInputs = listOf(
                ScheduleInput("si1", yearId, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), ScheduleColumn.COL_B_YEAR_END_DUE, Money.ofRupees(4_000)),
            ),
            schedule6Rows = listOf(
                Schedule6Row("s6-1", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, BasisPoints(2500L).value, Sch6HeadType.RETAINED),
                Schedule6Row("s6-2", yearId, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(15_000).paise, Sch6HeadType.PAYABLE),
            ),
            stockItems = listOf(
                StockItem("st1", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Closing Stock", "இறுதி சரக்கு இருப்பு", 100L, Money.ofRupees(9_500), Money.ofRupees(9_500), isOverrideValue = true, isOpening = false),
            ),
            fixedDeposits = listOf(
                FixedDeposit("fd1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "Demo Co-op Bank", "FD-POC-1", Money.ofRupees(1_50_000), Money.ZERO, Money.ZERO),
            ),
            manualAdjustments = ManualAdjustments(yearId, depreciation = Money.ofRupees(3_500)),
            confirmations = emptyList(),
        )

        val result = AuditEngine.compute(input)
        val doc = AuditReportDocumentBuilder.build(
            ReportExportRequest(
                input = input,
                result = result,
                reportLanguage = AppLanguage.BILINGUAL,
                allowDraftWhenFailingChecks = true,
                scope = ExportScope.FullBundle,
            ),
        )

        // Build unified 2-page bilingual rows solely from AuditReportDocument strings & formatted numbers
        val rows = buildList {
            fun addBilingualRow(
                code: String,
                combinedLabel: String,
                priorText: String,
                currentText: String,
                isTotal: Boolean = false,
            ) {
                val parts = combinedLabel.split('\n', limit = 2)
                val primary = parts[0].trim()
                val secondary = parts.getOrNull(1)?.trim().orEmpty()
                add(
                    BilingualSampleRow(
                        code = code,
                        labelEn = if (secondary.isNotEmpty()) secondary else primary,
                        labelTa = primary,
                        priorText = priorText,
                        currentText = currentText,
                        isTotal = isTotal,
                    ),
                )
            }

            doc.rcStatement.leftRows.forEach { line ->
                addBilingualRow(
                    code = "R&C-R",
                    combinedLabel = line.label,
                    priorText = doc.fmt(line.priorAmount),
                    currentText = doc.fmt(line.currentAmount),
                )
            }
            addBilingualRow(
                code = "R&C-RT",
                combinedLabel = "${doc.rcStatement.leftTitle} – Total / மொத்தம்",
                priorText = doc.fmt(doc.rcStatement.leftPriorTotal),
                currentText = doc.fmt(doc.rcStatement.leftTotal),
                isTotal = true,
            )
            doc.rcStatement.rightRows.forEach { line ->
                addBilingualRow(
                    code = "R&C-C",
                    combinedLabel = line.label,
                    priorText = doc.fmt(line.priorAmount),
                    currentText = doc.fmt(line.currentAmount),
                )
            }
            doc.schedules.forEach { sec ->
                val schNum = sec.title.takeWhile { !it.isWhitespace() && it != '–' }
                sec.rows.filter { !it.closingOrTotal.isZero || !it.colA.isZero || !it.colB.isZero }.forEach { r ->
                    addBilingualRow(
                        code = schNum.ifBlank { "SCH" },
                        combinedLabel = r.headLabel,
                        priorText = doc.fmt(r.colA),
                        currentText = doc.fmt(r.closingOrTotal),
                    )
                }
            }
        }
        return doc to rows
    }
}
