package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money

/**
 * Formats an [AuditResult] into readable Markdown tables for accountant review.
 */
object AuditMarkdownExporter {

    private fun m(money: Money): String = IndianNumberFormatter.formatMoney(money)

    fun exportReadableTables(input: AuditInput, result: AuditResult, banner: String? = null): String {
        val sb = StringBuilder()
        sb.appendLine("# ${input.society.code} – ${input.society.nameEn} (${input.year.label})")
        if (banner != null) {
            sb.appendLine()
            sb.appendLine("> **STATUS: $banner**")
        }
        sb.appendLine()
        sb.appendLine("## 1. Receipts and Charges (R&C)")
        sb.appendLine()
        sb.appendLine("### Receipts (வரவுகள்)")
        sb.appendLine("| Line | Amount (₹) |")
        sb.appendLine("|---|---:|")
        result.rcReceipts.forEach { sb.appendLine("| ${it.labelEn} / ${it.labelTa} | ${m(it.currentAmount)} |") }
        sb.appendLine("| **Total Receipts** | **${m(result.rcReceiptsTotal)}** |")
        sb.appendLine()
        sb.appendLine("### Charges (செலவுகள்)")
        sb.appendLine("| Line | Amount (₹) |")
        sb.appendLine("|---|---:|")
        result.rcCharges.forEach { sb.appendLine("| ${it.labelEn} / ${it.labelTa} | ${m(it.currentAmount)} |") }
        sb.appendLine("| **Total Charges** | **${m(result.rcChargesTotal)}** |")

        sb.appendLine()
        sb.appendLine("## 2. Trading & Profit and Loss Accounts")
        sb.appendLine()
        sb.appendLine("| Trading Expenditure | Amount (₹) | Trading Income | Amount (₹) |")
        sb.appendLine("|---|---:|---|---:|")
        val maxTr = maxOf(result.tradingExpenditure.size, result.tradingIncome.size)
        for (i in 0 until maxTr) {
            val e = result.tradingExpenditure.getOrNull(i)
            val inc = result.tradingIncome.getOrNull(i)
            sb.appendLine("| ${e?.labelEn ?: ""} | ${e?.let { m(it.currentAmount) } ?: ""} | ${inc?.labelEn ?: ""} | ${inc?.let { m(it.currentAmount) } ?: ""} |")
        }
        sb.appendLine("| **Total** | **${m(result.tradingTotal)}** | **Total** | **${m(result.tradingTotal)}** |")
        sb.appendLine()
        sb.appendLine("| P&L Expenditure | Amount (₹) | P&L Income | Amount (₹) |")
        sb.appendLine("|---|---:|---|---:|")
        val maxPl = maxOf(result.plExpenditure.size, result.plIncome.size)
        for (i in 0 until maxPl) {
            val e = result.plExpenditure.getOrNull(i)
            val inc = result.plIncome.getOrNull(i)
            sb.appendLine("| ${e?.labelEn ?: ""} | ${e?.let { m(it.currentAmount) } ?: ""} | ${inc?.labelEn ?: ""} | ${inc?.let { m(it.currentAmount) } ?: ""} |")
        }
        sb.appendLine("| **Total** | **${m(result.plTotal)}** | **Total** | **${m(result.plTotal)}** |")

        sb.appendLine()
        sb.appendLine("## 3. Balance Sheet as at ${input.year.endDateIso}")
        sb.appendLine()
        sb.appendLine("| Liabilities (பொறுப்புகள்) | Amount (₹) | Assets (சொத்துக்கள்) | Amount (₹) |")
        sb.appendLine("|---|---:|---|---:|")
        val maxBs = maxOf(result.bsLiabilities.size, result.bsAssets.size)
        for (i in 0 until maxBs) {
            val l = result.bsLiabilities.getOrNull(i)
            val a = result.bsAssets.getOrNull(i)
            sb.appendLine("| ${l?.labelEn ?: ""} | ${l?.let { m(it.currentAmount) } ?: ""} | ${a?.labelEn ?: ""} | ${a?.let { m(it.currentAmount) } ?: ""} |")
        }
        sb.appendLine("| **Total Liabilities** | **${m(result.bsLiabilitiesTotal)}** | **Total Assets** | **${m(result.bsAssetsTotal)}** |")

        sb.appendLine()
        sb.appendLine("## 4. Schedules 1 to 9")
        fun appendSchedule(id: ScheduleId, title: String, colAName: String, colBName: String, colCName: String, closeName: String) {
            val sch = result.schedules.getValue(id)
            sb.appendLine()
            sb.appendLine("### $title")
            sb.appendLine("| Sl | LF | Particulars | $colAName | $colBName | (A)+(B) | $colCName | $closeName |")
            sb.appendLine("|---:|---:|---|---:|---:|---:|---:|---:|")
            sch.rows.forEach { r ->
                val displayClose = if (id == ScheduleId.SCH_6_NET_PROFIT_SHARE &&
                    r.sch6HeadType == com.mpcs.audit.core.model.domain.Sch6HeadType.RETAINED
                ) {
                    "${m(r.colB)} (→ Sch 7)"
                } else {
                    m(r.closingOrTotal)
                }
                sb.appendLine("| ${r.slNo} | ${r.lfNumber} | ${r.labelEn} | ${m(r.colA)} | ${m(r.colB)} | ${m(r.colAPlusB)} | ${m(r.colC)} | $displayClose |")
            }
            if (id == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
                val retainedTransferred = sch.rows
                    .filter { it.sch6HeadType == com.mpcs.audit.core.model.domain.Sch6HeadType.RETAINED }
                    .fold(Money.ZERO) { acc, r -> acc + r.colB }
                val reconciledNet = sch.totalAPlusB - sch.totalC
                sb.appendLine("| | | **Payable Heads Closing (→ Balance Sheet)** | | | | | **${m(sch.totalClosingOrTotal)}** |")
                sb.appendLine("| | | **Retained Heads Transferred (→ Schedule 7)** | | | | | **${m(retainedTransferred)}** |")
                sb.appendLine("| | | **Total (A+B-C Reconciled)** | **${m(sch.totalA)}** | **${m(sch.totalB)}** | **${m(sch.totalAPlusB)}** | **${m(sch.totalC)}** | **${m(reconciledNet)}** |")
            } else {
                sb.appendLine("| | | **Total** | **${m(sch.totalA)}** | **${m(sch.totalB)}** | **${m(sch.totalAPlusB)}** | **${m(sch.totalC)}** | **${m(sch.totalClosingOrTotal)}** |")
            }
        }
        appendSchedule(ScheduleId.SCH_1_TRADING_EXPENSES, "Schedule 1 – Trading Expenses", "Year Paid (A)", "Due (B)", "Prev Due (C)", "Year Total")
        appendSchedule(ScheduleId.SCH_2_EC_EXPENSES, "Schedule 2 – E&C Expenses", "Year Paid (A)", "Due (B)", "Prev Due (C)", "Year Total")
        appendSchedule(ScheduleId.SCH_3_MISC_INCOME, "Schedule 3 – Misc Income", "Year Rec (A)", "Due (B)", "Prev Due (C)", "Year Total")
        appendSchedule(ScheduleId.SCH_4_SUNDRY_CREDITORS, "Schedule 4 – Sundry Creditors", "O/B (A)", "Received (B)", "Paid (C)", "Closing Due")
        appendSchedule(ScheduleId.SCH_5_SUNDRY_DEBTORS, "Schedule 5 – Sundry Debtors", "O/B (A)", "Paid (B)", "Received (C)", "Closing Due")
        appendSchedule(ScheduleId.SCH_6_NET_PROFIT_SHARE, "Schedule 6 – Net Profit Share", "O/B (A)", "Divided (B)", "Paid (C)", "Closing Payable")
        appendSchedule(ScheduleId.SCH_7_RESERVES_FUNDS, "Schedule 7 – Reserves & Funds", "O/B (A)", "Transfer (B)", "Utilised (C)", "C/B")
        appendSchedule(ScheduleId.SCH_8_FIXED_DEPOSITS, "Schedule 8 – Fixed Deposits", "O/B", "Placed", "Matured", "C/B")
        appendSchedule(ScheduleId.SCH_9_NON_STATUTORY_RESERVES, "Schedule 9 – Non-Statutory Reserves", "O/B (A)", "Made (B)", "Released (C)", "Balance")

        sb.appendLine()
        sb.appendLine("## 5. Union Calculation Reconciliation")
        val u = result.unionReconciliation
        sb.appendLine("| Item | Amount (₹) |")
        sb.appendLine("|---|---:|")
        sb.appendLine("| Last-year due O/B | ${m(u.lastYearOb)} |")
        sb.appendLine("| (-) Last-year deductions / (+) additions | -${m(u.lastYearDeductions)} / +${m(u.lastYearAdditions)} |")
        sb.appendLine("| **Net Last-Year Receivable (A)** | **${m(u.netLastYearReceivableA)}** |")
        sb.appendLine("| Current-year Union milk sales | ${m(u.currentYearUnionSales)} |")
        sb.appendLine("| (-) Current-year deductions / (+) additions | -${m(u.currentYearDeductions)} / +${m(u.currentYearAdditions)} |")
        sb.appendLine("| **Net Current-Year Receivable (B)** | **${m(u.netCurrentYearReceivableB)}** |")
        sb.appendLine("| Year-end Pending Due (Gross) | ${m(u.pendingDueGross)} |")
        sb.appendLine("| (-) Pending deductions / (+) additions | -${m(u.pendingDeductions)} / +${m(u.pendingAdditions)} |")
        sb.appendLine("| **Net Pending Due (C)** | **${m(u.netPendingDueC)}** |")
        sb.appendLine("| **Calculated Union Receipt (A + B - C)** | **${m(u.calculatedUnionReceipt)}** |")
        sb.appendLine("| Bank Entered Union Receipt | ${m(u.bankEnteredUnionReceipt)} |")
        sb.appendLine("| Difference | ${m(u.receiptDifference)} |")
        if (!result.unionPaymentDifferencePosted.isZero) {
            sb.appendLine("| Auto-Posted Trade Expense ('Union payment difference') | ${m(result.unionPaymentDifferencePosted)} |")
        }
        sb.appendLine("| Gross Union Due Cleared (Sch 5 Union C) | ${m(u.grossUnionDueCleared)} |")

        if (result.bankAccounts.isNotEmpty()) {
            val headsById = input.heads.associateBy { it.id }
            sb.appendLine()
            sb.appendLine("## 6. Bank Accounts Statement Summary")
            sb.appendLine("| Bank Account | Opening Balance (₹) | Bank Credits / Deposits (₹) | Bank Debits / Withdrawals (₹) | Closing Balance (₹) |")
            sb.appendLine("|---|---:|---:|---:|---:|")
            result.bankAccounts.forEach { acct ->
                val bankHead = headsById[acct.bankHeadId]
                val name = bankHead?.nameEn ?: acct.bankHeadId
                sb.appendLine("| $name | ${m(acct.openingBalance)} | ${m(acct.creditsTotal)} | ${m(acct.debitsTotal)} | ${m(acct.closingBalance)} |")
            }
            sb.appendLine("| **Total All Banks** | **${m(result.bankOb)}** | **${m(result.bankCreditsTotal)}** | **${m(result.bankDebitsTotal)}** | **${m(result.bankCb)}** |")
        }

        return sb.toString()
    }
}

