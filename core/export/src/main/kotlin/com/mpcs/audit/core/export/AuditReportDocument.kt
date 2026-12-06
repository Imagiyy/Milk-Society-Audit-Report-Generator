package com.mpcs.audit.core.export

import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleResult
import com.mpcs.audit.core.model.domain.ScheduleRowResult
import com.mpcs.audit.core.model.domain.StatementLineResult
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money

/**
 * Presentation-neutral bilingual report document derived strictly from [AuditInput] and [AuditResult].
 * Both [PdfAuditReportExporter] and [XlsxAuditReportWriter] render from this single model so Tamil,
 * English, and Bilingual layouts never diverge or duplicate accounting totals.
 */
data class AuditReportDocument(
    val mode: ExportMode,
    val language: AppLanguage,
    val societyCode: String,
    val societyName: String,
    val yearLabel: String,
    val periodLabel: String,
    val yearStatusLabel: String,
    val bannerText: String,
    val draftWatermarkText: String,
    val checkRows: List<ReportCheckRow>,
    val unionSummary: ReportUnionSheet,
    val unionPaymentDifferencePosted: Money = Money.ZERO,
    val bankAccounts: List<ReportBankAccountRow> = emptyList(),
    val rcStatement: ReportComparativeStatement,
    val tradingStatement: ReportComparativeStatement,
    val plStatement: ReportComparativeStatement,
    val balanceSheet: ReportComparativeStatement,
    val schedules: List<ReportScheduleSection>,
    val settings: AppSettings,
    val scope: ExportScope = ExportScope.FullBundle,
) {
    fun fmt(money: Money): String = IndianNumberFormatter.formatMoney(
        money = money,
        currencyStyle = settings.currencyStyle,
        negativeStyle = settings.negativeStyle,
        showTamilNumerals = settings.showTamilNumerals,
    )
}

data class ReportBankAccountRow(
    val bankHeadId: String,
    val bankLabel: String,
    val openingBalance: Money,
    val creditsTotal: Money,
    val debitsTotal: Money,
    val closingBalance: Money,
)

data class ReportCheckRow(
    val checkId: String,
    val title: String,
    val status: CheckStatus,
    val isBlocking: Boolean,
    val difference: Money,
    val message: String,
)

data class ReportUnionRow(
    val section: UnionSection,
    val categoryLabel: String,
    val headLabel: String,
    val directionLabel: String,
    val amount: Money,
)

data class ReportUnionSheet(
    val title: String,
    val rows: List<ReportUnionRow>,
    val lastYearOb: Money,
    val lastYearDeductions: Money,
    val lastYearAdditions: Money,
    val netLastYearReceivableA: Money,
    val currentYearUnionSales: Money,
    val currentYearDeductions: Money,
    val currentYearAdditions: Money,
    val netCurrentYearReceivableB: Money,
    val pendingDueGross: Money,
    val pendingDeductions: Money,
    val pendingAdditions: Money,
    val netPendingDueC: Money,
    val calculatedUnionReceipt: Money,
    val bankEnteredUnionReceipt: Money,
    val receiptDifference: Money,
)

data class ReportStatementRow(
    val lineKey: String,
    val label: String,
    val currentAmount: Money,
    val priorAmount: Money,
)

data class ReportComparativeStatement(
    val title: String,
    val leftTitle: String,
    val rightTitle: String,
    val leftRows: List<ReportStatementRow>,
    val rightRows: List<ReportStatementRow>,
    val leftTotal: Money,
    val rightTotal: Money,
    val leftPriorTotal: Money,
    val rightPriorTotal: Money,
    val highlightLabel: String? = null,
    val highlightAmount: Money? = null,
)

data class ReportScheduleRow(
    val slNo: Int,
    val lfNumber: String,
    val headLabel: String,
    val colA: Money,
    val colB: Money,
    val colAPlusB: Money,
    val colC: Money,
    val closingOrTotal: Money,
    val sch6HeadType: Sch6HeadType? = null,
)

data class ReportScheduleSection(
    val scheduleId: ScheduleId,
    val title: String,
    val colATitle: String,
    val colBTitle: String,
    val colAPlusBTitle: String,
    val colCTitle: String,
    val closingTitle: String,
    val rows: List<ReportScheduleRow>,
    val totalA: Money,
    val totalB: Money,
    val totalAPlusB: Money,
    val totalC: Money,
    val totalClosingOrTotal: Money,
    val sch6RetainedTransferred: Money = Money.ZERO,
    val sch6ReconciledNet: Money = Money.ZERO,
)

object AuditReportDocumentBuilder {

    fun build(request: ReportExportRequest): AuditReportDocument {
        val mode = request.resolveModeOrThrow()
        val input = request.input
        val result = request.result
        val lang = request.reportLanguage
        val headsById = input.heads.associateBy { it.id }

        val checkRows = result.checkReport.items.map { item ->
            val checkTitles = checkTitlePair(item.checkId)
            val headSuffix = when {
                !item.targetHeadNameEn.isNullOrBlank() || !item.targetHeadNameTa.isNullOrBlank() ->
                    " (${label(item.targetHeadNameEn.orEmpty(), item.targetHeadNameTa.orEmpty(), lang, singleLine = true)})"
                else -> ""
            }
            ReportCheckRow(
                checkId = item.checkId,
                title = label(checkTitles.first, checkTitles.second, lang, singleLine = true),
                status = item.status,
                isBlocking = item.isBlocking,
                difference = item.difference,
                message = label(item.messageEn, item.messageTa, lang, singleLine = true) + headSuffix,
            )
        }

        val u = result.unionReconciliation
        val unionRows = input.unionLines.map { line ->
            val h = headsById[line.headId]
            val headText = if (h != null) label(h.nameEn, h.nameTa, lang, singleLine = true) else line.headId
            val dirEn = if (line.direction.name == "DEDUCTION") "Deduction (-)" else "Addition (+)"
            val dirTa = if (line.direction.name == "DEDUCTION") "பிடித்தம் (-)" else "கூடுதல் (+)"
            ReportUnionRow(
                section = line.section,
                categoryLabel = line.category.name,
                headLabel = headText,
                directionLabel = label(dirEn, dirTa, lang, singleLine = true),
                amount = line.amount,
            )
        }
        val unionSheet = ReportUnionSheet(
            title = label("Union Calculation Sheet", "ஒன்றிய கணக்கீட்டுத் தாள்", lang, singleLine = true),
            rows = unionRows,
            lastYearOb = u.lastYearOb,
            lastYearDeductions = u.lastYearDeductions,
            lastYearAdditions = u.lastYearAdditions,
            netLastYearReceivableA = u.netLastYearReceivableA,
            currentYearUnionSales = u.currentYearUnionSales,
            currentYearDeductions = u.currentYearDeductions,
            currentYearAdditions = u.currentYearAdditions,
            netCurrentYearReceivableB = u.netCurrentYearReceivableB,
            pendingDueGross = u.pendingDueGross,
            pendingDeductions = u.pendingDeductions,
            pendingAdditions = u.pendingAdditions,
            netPendingDueC = u.netPendingDueC,
            calculatedUnionReceipt = u.calculatedUnionReceipt,
            bankEnteredUnionReceipt = u.bankEnteredUnionReceipt,
            receiptDifference = u.receiptDifference,
        )

        fun mapLines(lines: List<StatementLineResult>) = lines.map { line ->
            ReportStatementRow(
                lineKey = line.lineKey,
                label = label(line.labelEn, line.labelTa, lang),
                currentAmount = line.currentAmount,
                priorAmount = line.priorAmount,
            )
        }

        val rcLeft = mapLines(result.rcReceipts)
        val rcRight = mapLines(result.rcCharges)
        val rcStmt = ReportComparativeStatement(
            title = label("Receipts and Charges", "வரவு செலவு கணக்கு", lang, singleLine = true),
            leftTitle = label("Receipts", "வரவுகள்", lang, singleLine = true),
            rightTitle = label("Charges", "செலவுகள்", lang, singleLine = true),
            leftRows = rcLeft,
            rightRows = rcRight,
            leftTotal = result.rcReceiptsTotal,
            rightTotal = result.rcChargesTotal,
            leftPriorTotal = rcLeft.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            rightPriorTotal = rcRight.fold(Money.ZERO) { a, r -> a + r.priorAmount },
        )

        val trLeft = mapLines(result.tradingExpenditure)
        val trRight = mapLines(result.tradingIncome)
        val trStmt = ReportComparativeStatement(
            title = label("Trading Account", "வியாபாரக் கணக்கு", lang, singleLine = true),
            leftTitle = label("Expenditure", "செலவினம்", lang, singleLine = true),
            rightTitle = label("Income", "வருமானம்", lang, singleLine = true),
            leftRows = trLeft,
            rightRows = trRight,
            leftTotal = result.tradingTotal,
            rightTotal = result.tradingTotal,
            leftPriorTotal = trLeft.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            rightPriorTotal = trRight.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            highlightLabel = if (result.grossLoss.isPositive) {
                label("Gross Loss", "மொத்த நட்டம்", lang, singleLine = true)
            } else {
                label("Gross Profit", "மொத்த இலாபம்", lang, singleLine = true)
            },
            highlightAmount = if (result.grossLoss.isPositive) result.grossLoss else result.grossProfit,
        )

        val plLeft = mapLines(result.plExpenditure)
        val plRight = mapLines(result.plIncome)
        val plStmt = ReportComparativeStatement(
            title = label("Profit and Loss Account", "இலாப நட்டக் கணக்கு", lang, singleLine = true),
            leftTitle = label("Expenditure", "செலவினம்", lang, singleLine = true),
            rightTitle = label("Income", "வருமானம்", lang, singleLine = true),
            leftRows = plLeft,
            rightRows = plRight,
            leftTotal = result.plTotal,
            rightTotal = result.plTotal,
            leftPriorTotal = plLeft.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            rightPriorTotal = plRight.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            highlightLabel = if (result.netLoss.isPositive) {
                label("Net Loss", "நிகர நட்டம்", lang, singleLine = true)
            } else {
                label("Net Profit", "நிகர இலாபம்", lang, singleLine = true)
            },
            highlightAmount = if (result.netLoss.isPositive) result.netLoss else result.netProfit,
        )

        val bsLeft = mapLines(result.bsLiabilities)
        val bsRight = mapLines(result.bsAssets)
        val bsStmt = ReportComparativeStatement(
            title = label("Balance Sheet", "இருப்புநிலைக் குறிப்பு", lang, singleLine = true),
            leftTitle = label("Liabilities", "பொறுப்புகள்", lang, singleLine = true),
            rightTitle = label("Assets", "சொத்துக்கள்", lang, singleLine = true),
            leftRows = bsLeft,
            rightRows = bsRight,
            leftTotal = result.bsLiabilitiesTotal,
            rightTotal = result.bsAssetsTotal,
            leftPriorTotal = bsLeft.fold(Money.ZERO) { a, r -> a + r.priorAmount },
            rightPriorTotal = bsRight.fold(Money.ZERO) { a, r -> a + r.priorAmount },
        )

        val schedulesList = orderedSchedules.map { id ->
            buildScheduleSection(id, result.schedules.getValue(id), lang)
        }

        val bannerText = if (mode == ExportMode.DRAFT) {
            label(
                "DRAFT – NOT FOR SUBMISSION (Validation Checks Failing)",
                "வரைவு – சமர்ப்பிப்பதற்கல்ல (சரிபார்ப்புகள் தோல்வி)",
                lang,
                singleLine = true,
            )
        } else {
            label(
                "FINAL AUDIT REPORT – ALL VALIDATION CHECKS PASSED",
                "இறுதி தணிக்கை அறிக்கை – அனைத்து சரிபார்ப்புகளும் தேர்ச்சி",
                lang,
                singleLine = true,
            )
        }

        val bankAccountRows = result.bankAccounts.map { acct ->
            val h = headsById[acct.bankHeadId]
            val lbl = if (h != null) {
                label(h.nameEn, h.nameTa, lang, singleLine = true)
            } else {
                label("Primary Bank Account", "முதன்மை வங்கி கணக்கு", lang, singleLine = true)
            }
            ReportBankAccountRow(
                bankHeadId = acct.bankHeadId,
                bankLabel = lbl,
                openingBalance = acct.openingBalance,
                creditsTotal = acct.creditsTotal,
                debitsTotal = acct.debitsTotal,
                closingBalance = acct.closingBalance,
            )
        }

        return AuditReportDocument(
            mode = mode,
            language = lang,
            societyCode = input.society.code,
            societyName = label(input.society.nameEn, input.society.nameTa, lang),
            yearLabel = input.year.label,
            periodLabel = "${input.year.startDateIso} – ${input.year.endDateIso}",
            yearStatusLabel = input.year.status.name,
            bannerText = bannerText,
            draftWatermarkText = label("DRAFT – NOT FOR SUBMISSION", "வரைவு – சமர்ப்பிப்பதற்கல்ல", lang, singleLine = true),
            checkRows = checkRows,
            unionSummary = unionSheet,
            unionPaymentDifferencePosted = result.unionPaymentDifferencePosted,
            bankAccounts = bankAccountRows,
            rcStatement = rcStmt,
            tradingStatement = trStmt,
            plStatement = plStmt,
            balanceSheet = bsStmt,
            schedules = schedulesList,
            settings = request.settings,
            scope = request.scope,
        )
    }

    private fun buildScheduleSection(
        id: ScheduleId,
        sch: ScheduleResult,
        lang: AppLanguage,
    ): ReportScheduleSection {
        val (titlePair, colPairs) = scheduleMetadata(id)
        val rows = sch.rows.map { r -> mapScheduleRow(id, r, lang) }
        val retainedTransferred = if (id == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
            sch.rows.filter { it.sch6HeadType == Sch6HeadType.RETAINED }.fold(Money.ZERO) { a, r -> a + r.colB }
        } else {
            Money.ZERO
        }
        val reconciledNet = if (id == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
            sch.totalAPlusB - sch.totalC
        } else {
            sch.totalClosingOrTotal
        }
        return ReportScheduleSection(
            scheduleId = id,
            title = label(titlePair.first, titlePair.second, lang, singleLine = true),
            colATitle = label(colPairs[0].first, colPairs[0].second, lang),
            colBTitle = label(colPairs[1].first, colPairs[1].second, lang),
            colAPlusBTitle = label("(A)+(B)", "(A)+(B)", lang, singleLine = true),
            colCTitle = label(colPairs[2].first, colPairs[2].second, lang),
            closingTitle = label(colPairs[3].first, colPairs[3].second, lang),
            rows = rows,
            totalA = sch.totalA,
            totalB = sch.totalB,
            totalAPlusB = sch.totalAPlusB,
            totalC = sch.totalC,
            totalClosingOrTotal = sch.totalClosingOrTotal,
            sch6RetainedTransferred = retainedTransferred,
            sch6ReconciledNet = reconciledNet,
        )
    }

    private fun mapScheduleRow(id: ScheduleId, r: ScheduleRowResult, lang: AppLanguage): ReportScheduleRow {
        val baseLabel = label(r.labelEn, r.labelTa, lang)
        val headLabel = if (id == ScheduleId.SCH_6_NET_PROFIT_SHARE && r.sch6HeadType != null) {
            val tag = if (r.sch6HeadType == Sch6HeadType.RETAINED) {
                label("[Retained -> Sch 7]", "[தக்கவைப்பு -> அட்டவணை 7]", lang, singleLine = true)
            } else {
                label("[Payable]", "[கொடுபட வேண்டியது]", lang, singleLine = true)
            }
            "$baseLabel\n$tag"
        } else {
            baseLabel
        }
        return ReportScheduleRow(
            slNo = r.slNo,
            lfNumber = r.lfNumber,
            headLabel = headLabel,
            colA = r.colA,
            colB = r.colB,
            colAPlusB = r.colAPlusB,
            colC = r.colC,
            closingOrTotal = r.closingOrTotal,
            sch6HeadType = r.sch6HeadType,
        )
    }

    fun label(en: String, ta: String, lang: AppLanguage, singleLine: Boolean = false): String {
        val cleanEn = en.trim()
        val cleanTa = ta.trim()
        return when (lang) {
            AppLanguage.TA -> cleanTa.ifBlank { cleanEn }
            AppLanguage.EN -> cleanEn.ifBlank { cleanTa }
            AppLanguage.BILINGUAL -> when {
                cleanTa.isBlank() -> cleanEn
                cleanEn.isBlank() -> cleanTa
                cleanTa == cleanEn -> cleanTa
                singleLine -> "$cleanTa / $cleanEn"
                else -> "$cleanTa\n$cleanEn"
            }
        }
    }

    private val orderedSchedules = listOf(
        ScheduleId.SCH_1_TRADING_EXPENSES,
        ScheduleId.SCH_2_EC_EXPENSES,
        ScheduleId.SCH_3_MISC_INCOME,
        ScheduleId.SCH_4_SUNDRY_CREDITORS,
        ScheduleId.SCH_5_SUNDRY_DEBTORS,
        ScheduleId.SCH_6_NET_PROFIT_SHARE,
        ScheduleId.SCH_7_RESERVES_FUNDS,
        ScheduleId.SCH_8_FIXED_DEPOSITS,
        ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
    )

    private fun scheduleMetadata(id: ScheduleId): Pair<Pair<String, String>, List<Pair<String, String>>> = when (id) {
        ScheduleId.SCH_1_TRADING_EXPENSES ->
            ("Schedule 1 – Trading Expenses" to "அட்டவணை 1 – வியாபாரச் செலவுகள்") to listOf(
                "Current-year (A)" to "நடப்பு ஆண்டு (A)",
                "Current-year due (B)" to "நடப்பு ஆண்டு நிலுவை (B)",
                "Last-year due (C)" to "முந்தைய ஆண்டு நிலுவை (C)",
                "Current-year total" to "நடப்பு ஆண்டு மொத்தம்",
            )
        ScheduleId.SCH_2_EC_EXPENSES ->
            ("Schedule 2 – E&C Expenses" to "அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்") to listOf(
                "Current-year (A)" to "நடப்பு ஆண்டு (A)",
                "Current-year due (B)" to "நடப்பு ஆண்டு நிலுவை (B)",
                "Last-year due (C)" to "முந்தைய ஆண்டு நிலுவை (C)",
                "Current-year total" to "நடப்பு ஆண்டு மொத்தம்",
            )
        ScheduleId.SCH_3_MISC_INCOME ->
            ("Schedule 3 – Miscellaneous Income" to "அட்டவணை 3 – பல்வகை வருமானம்") to listOf(
                "Current-year (A)" to "நடப்பு ஆண்டு (A)",
                "Current-year due (B)" to "நடப்பு ஆண்டு நிலுவை (B)",
                "Last-year due (C)" to "முந்தைய ஆண்டு நிலுவை (C)",
                "Current-year total" to "நடப்பு ஆண்டு மொத்தம்",
            )
        ScheduleId.SCH_4_SUNDRY_CREDITORS ->
            ("Schedule 4 – Sundry Creditors" to "அட்டவணை 4 – கொடுபட வேண்டிய இனங்கள்") to listOf(
                "Last-year due (A)" to "முந்தைய ஆண்டு நிலுவை (A)",
                "Current-year received (B)" to "நடப்பு ஆண்டு வரவு (B)",
                "Current-year paid (C)" to "நடப்பு ஆண்டு செலுத்தியது (C)",
                "Current-year due" to "நடப்பு ஆண்டு நிலுவை",
            )
        ScheduleId.SCH_5_SUNDRY_DEBTORS ->
            ("Schedule 5 – Sundry Debtors" to "அட்டவணை 5 – வரவேண்டிய இனங்கள்") to listOf(
                "Last-year due (A)" to "முந்தைய ஆண்டு நிலுவை (A)",
                "Current-year paid (B)" to "நடப்பு ஆண்டு கொடுத்தது (B)",
                "Current-year received (C)" to "நடப்பு ஆண்டு வரவு (C)",
                "Current-year due" to "நடப்பு ஆண்டு நிலுவை",
            )
        ScheduleId.SCH_6_NET_PROFIT_SHARE ->
            ("Schedule 6 – Net Profit Share" to "அட்டவணை 6 – நிகர இலாபப் பகிர்வு") to listOf(
                "Last-year payable O/B (A)" to "முந்தைய ஆண்டு கொடுக்க வேண்டியது (A)",
                "Current-year divided profit (B)" to "நடப்பு ஆண்டு பிரித்த இலாபம் (B)",
                "Paid this year (C)" to "நடப்பு ஆண்டு செலுத்தியது (C)",
                "Closing payable" to "இறுதி கொடுக்க வேண்டியது",
            )
        ScheduleId.SCH_7_RESERVES_FUNDS ->
            ("Schedule 7 – Reserves and Funds" to "அட்டவணை 7 – காப்பு நிதிகள்") to listOf(
                "O/B (A)" to "தொடக்க இருப்பு (A)",
                "Transfer from profit (B)" to "இலாபத்தில் இருந்து மாற்றம் (B)",
                "Utilised (C)" to "பயன்படுத்தியது (C)",
                "C/B" to "இறுதி இருப்பு",
            )
        ScheduleId.SCH_8_FIXED_DEPOSITS ->
            ("Schedule 8 – Fixed Deposits" to "அட்டவணை 8 – நிரந்தர வைப்புத் தொகைகள்") to listOf(
                "O/B" to "தொடக்க இருப்பு",
                "Placed during year" to "நடப்பு ஆண்டு செலுத்தியது",
                "Matured/withdrawn" to "முதிர்வு / திரும்பப் பெற்றது",
                "C/B" to "இறுதி இருப்பு",
            )
        else ->
            ("Schedule 9 – Non-Statutory Reserves" to "அட்டவணை 9 – சட்டப்பூர்வமற்ற காப்பு நிதிகள்") to listOf(
                "O/B (A)" to "தொடக்க இருப்பு (A)",
                "Reservation made (B)" to "நடப்பு ஆண்டு ஒதுக்கீடு (B)",
                "Reservation released (C)" to "விடுவித்த தொகை (C)",
                "Balance" to "இறுதி இருப்பு",
            )
    }

    private fun checkTitlePair(checkId: String): Pair<String, String> = when (checkId) {
        "CHK_1_RC_BALANCE" -> "1. Receipts & Charges Balance" to "1. வரவு செலவு சமநிலை"
        "CHK_2_DAYBOOK_CASH" -> "2. Day Book Cash Closing Balance" to "2. நாள் புத்தகம் ரொக்க இறுதி இருப்பு"
        "CHK_3_DAYBOOK_OB" -> "3. Day Book Opening Balance" to "3. நாள் புத்தகம் தொடக்க இருப்பு"
        "CHK_4_BANK_BALANCE" -> "4. Bank Closing Balance" to "4. வங்கி இறுதி இருப்பு"
        "CHK_5_UNION_RECEIPT" -> "5. Union Receipt vs Bank" to "5. ஒன்றிய வரவு vs வங்கிப் பதிவு"
        "CHK_6_BS_BALANCE" -> "6. Balance Sheet Total Balance" to "6. இருப்புநிலைச் சமநிலை"
        "CHK_7_OPENING_AGREE" -> "7. Opening vs Prior Balance Sheet" to "7. தொடக்கம் vs முந்தைய இருப்புநிலை"
        "CHK_8_SCH6_LIMIT" -> "8. Schedule 6 Distribution Limit" to "8. அட்டவணை 6 வரம்பு"
        "CHK_9_NEGATIVE_PARTY" -> "9. Negative Debtor/Creditor Confirmation" to "9. எதிர்மறை இருப்பு உறுதிப்படுத்தல்"
        "CHK_10_UNMAPPED" -> "10. Unmapped Entries & Missing Names" to "10. இணைக்கப்படாத பதிவுகள்"
        "WARN_MISSING_TRANSLATIONS" -> "Translation Completeness Warning" to "மொழிபெயர்ப்பு நிறைவு எச்சரிக்கை"
        else -> checkId to checkId
    }
}

