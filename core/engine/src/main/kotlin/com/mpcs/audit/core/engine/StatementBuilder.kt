package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.BankAccountSummary
import com.mpcs.audit.core.model.domain.CheckReport
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StatementLineResult
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.glossary.GeneratedGlossary
import com.mpcs.audit.core.model.types.Money

internal object StatementBuilder {

    private fun gEn(key: String): String = GeneratedGlossary.byKey[key]?.textEn ?: key
    private fun gTa(key: String): String = GeneratedGlossary.byKey[key]?.textTa ?: key

    fun buildStatements(
        input: AuditInput,
        postingLines: List<PostingLine>,
        built: BuiltSchedulesAndUnion,
    ): AuditResult {
        val headsById = input.heads.associateBy { it.id }
        val schedules = built.schedules
        val sch1 = schedules.getValue(ScheduleId.SCH_1_TRADING_EXPENSES)
        val sch2 = schedules.getValue(ScheduleId.SCH_2_EC_EXPENSES)
        val sch3 = schedules.getValue(ScheduleId.SCH_3_MISC_INCOME)
        val sch4 = schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS)
        val sch5 = schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS)
        val sch6 = schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE)
        val sch7 = schedules.getValue(ScheduleId.SCH_7_RESERVES_FUNDS)
        val sch8 = schedules.getValue(ScheduleId.SCH_8_FIXED_DEPOSITS)
        val sch9 = schedules.getValue(ScheduleId.SCH_9_NON_STATUTORY_RESERVES)

        fun openingTotal(kind: OpeningKind): Money =
            input.openingBalances
                .filter { it.kind == kind }
                .fold(Money.ZERO) { acc, item -> acc + item.amount }

        fun priorMap(type: PriorStatementType): Map<String, Money> =
            input.priorYearStatements
                .filter { it.statementType == type }
                .associate { it.lineKey to it.amount }

        val priorRcRec = priorMap(PriorStatementType.RC_RECEIPTS)
        val priorRcChg = priorMap(PriorStatementType.RC_CHARGES)
        val priorTrExp = priorMap(PriorStatementType.TRADING_EXPENDITURE)
        val priorTrInc = priorMap(PriorStatementType.TRADING_INCOME)
        val priorPlExp = priorMap(PriorStatementType.PL_EXPENDITURE)
        val priorPlInc = priorMap(PriorStatementType.PL_INCOME)
        val priorBsLiab = priorMap(PriorStatementType.BS_LIABILITIES)
        val priorBsAsset = priorMap(PriorStatementType.BS_ASSETS)

        fun lines(area: PostingTargetArea, col: ScheduleColumn? = null): List<PostingLine> =
            postingLines.filter { it.targetArea == area && (col == null || it.targetColumn == col) }

        fun List<PostingLine>.sumSigned(): Money =
            fold(Money.ZERO) { acc, l -> acc + l.signedAmount }

        // Day Book & Bank Cash Balances (7.4 & 7.6)
        val cashOb = openingTotal(OpeningKind.CASH_OB)
        val dbReceiptLines = lines(PostingTargetArea.DAYBOOK_RECEIPT)
        val dbPaymentLines = lines(PostingTargetArea.DAYBOOK_PAYMENT)
        val dbReceiptsTotal = dbReceiptLines.sumSigned()
        val dbPaymentsTotal = dbPaymentLines.sumSigned()
        val cashCb = cashOb + dbReceiptsTotal - dbPaymentsTotal

        val defaultBankHeadId = PostingRuleTable.resolveDefaultBankHeadId(input)
        val bankOb = openingTotal(OpeningKind.BANK_OB)
        val bankDebitLines = lines(PostingTargetArea.BANK_DEBIT_TOTAL)
        val bankCreditLines = lines(PostingTargetArea.BANK_CREDIT_TOTAL)
        val bankDebitsTotal = bankDebitLines.sumSigned()
        val bankCreditsTotal = bankCreditLines.sumSigned()
        val bankCb = bankOb + bankCreditsTotal - bankDebitsTotal

        val bankObByHead = input.openingBalances
            .filter { it.kind == OpeningKind.BANK_OB }
            .groupBy { it.headId?.takeIf { h -> h.isNotBlank() } ?: defaultBankHeadId }
            .mapValues { (_, list) -> list.fold(Money.ZERO) { acc, item -> acc + item.amount } }
        val bankDebitByHead = bankDebitLines.groupBy { it.bankHeadId?.takeIf { h -> h.isNotBlank() } ?: defaultBankHeadId }
        val bankCreditByHead = bankCreditLines.groupBy { it.bankHeadId?.takeIf { h -> h.isNotBlank() } ?: defaultBankHeadId }
        val orderedBankIds = buildList {
            input.heads
                .filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }
                .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
                .forEach { add(it.id) }
            (bankObByHead.keys + bankDebitByHead.keys + bankCreditByHead.keys).forEach { id ->
                if (id !in this) add(id)
            }
        }
        val activeBankAccounts = orderedBankIds.mapNotNull { hid ->
            val ob = bankObByHead[hid] ?: Money.ZERO
            val dLines = bankDebitByHead[hid].orEmpty()
            val cLines = bankCreditByHead[hid].orEmpty()
            if (ob.isZero && dLines.isEmpty() && cLines.isEmpty()) return@mapNotNull null
            val dTotal = dLines.sumSigned()
            val cTotal = cLines.sumSigned()
            BankAccountSummary(
                bankHeadId = hid,
                openingBalance = ob,
                debitsTotal = dTotal,
                creditsTotal = cTotal,
                closingBalance = ob + cTotal - dTotal,
                debitEntryIds = dLines.map { it.id },
                creditEntryIds = cLines.map { it.id },
            )
        }

        // Share Capital, Fixed Assets, Furnitures & Share Investments
        val scRecLines = lines(PostingTargetArea.BS_SHARE_CAPITAL, ScheduleColumn.DIRECT_RECEIPT)
        val scRetLines = lines(PostingTargetArea.BS_SHARE_CAPITAL, ScheduleColumn.DIRECT_PAYMENT)
        val shareCapitalRec = scRecLines.sumSigned()
        val shareCapitalRet = scRetLines.sumSigned()
        val shareCapitalOb = openingTotal(OpeningKind.SHARE_CAPITAL_OB)
        val shareCapitalCb = shareCapitalOb + shareCapitalRec - shareCapitalRet

        val faSoldLines = lines(PostingTargetArea.BS_FIXED_ASSETS, ScheduleColumn.DIRECT_RECEIPT)
        val faPurchLines = lines(PostingTargetArea.BS_FIXED_ASSETS, ScheduleColumn.DIRECT_PAYMENT)
        val faSold = faSoldLines.sumSigned()
        val faPurchased = faPurchLines.sumSigned()
        val faOb = openingTotal(OpeningKind.FIXED_ASSETS_OB)
        val faCb = faOb + faPurchased - faSold - input.manualAdjustments.depreciation

        val furnSoldLines = lines(PostingTargetArea.BS_FURNITURES, ScheduleColumn.DIRECT_RECEIPT)
        val furnPurchLines = lines(PostingTargetArea.BS_FURNITURES, ScheduleColumn.DIRECT_PAYMENT)
        val furnSold = furnSoldLines.sumSigned()
        val furnPurchased = furnPurchLines.sumSigned()
        val furnOb = openingTotal(OpeningKind.FURNITURES_OB)
        val furnCb = furnOb + furnPurchased - furnSold

        val shareInvRetLines = lines(PostingTargetArea.BS_SHARE_INVESTMENTS, ScheduleColumn.DIRECT_RECEIPT)
        val shareInvPaidLines = lines(PostingTargetArea.BS_SHARE_INVESTMENTS, ScheduleColumn.DIRECT_PAYMENT)
        val shareInvReturned = shareInvRetLines.sumSigned()
        val shareInvPaid = shareInvPaidLines.sumSigned()
        val shareInvOb = openingTotal(OpeningKind.SHARE_INVESTMENT_OB)
        val shareInvCb = shareInvOb + shareInvPaid - shareInvReturned

        // Sales & Purchases (head-wise from posting lines)
        fun aggregateByHead(area: PostingTargetArea, prefix: String, prior: Map<String, Money>): List<StatementLineResult> {
            val grouped = lines(area).groupBy { it.headId ?: "" }
            return grouped.entries.mapNotNull { (hid, grp) ->
                val amt = grp.sumSigned()
                if (amt.isZero) return@mapNotNull null
                val head = headsById[hid]
                val key = "$prefix$hid"
                StatementLineResult(
                    lineKey = key,
                    labelEn = head?.nameEn ?: hid,
                    labelTa = head?.nameTa ?: hid,
                    currentAmount = amt,
                    priorAmount = prior[key] ?: Money.ZERO,
                    headId = hid.ifBlank { null },
                    tracePostingLineIds = grp.map { it.id },
                )
            }
        }

        val priorRcRecLines = input.priorYearStatements.filter { it.statementType == PriorStatementType.RC_RECEIPTS }
        val priorRcChgLines = input.priorYearStatements.filter { it.statementType == PriorStatementType.RC_CHARGES }
        val rcSalesHeadLines = aggregateByHead(PostingTargetArea.RC_RECEIPTS_SALES, "rc_sale_", priorRcRec)
        val rcPurchaseHeadLines = aggregateByHead(PostingTargetArea.RC_CHARGES_PURCHASES, "rc_purch_", priorRcChg)

        // 1. Receipts & Charges (Section 9)
        val rcReceipts = buildList {
            val priorShareCapRec = priorRcRec["rc_rec_share_capital"] ?: Money.ZERO
            if (!shareCapitalRec.isZero || !priorShareCapRec.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_share_capital", gEn("head_share_capital"), gTa("head_share_capital"),
                        shareCapitalRec, priorShareCapRec,
                        tracePostingLineIds = scRecLines.map { it.id },
                    ),
                )
            }
            val priorMiscIncomeRc = (priorRcRec[StatementLineKeys.RC_REC_MISC_INCOME] ?: Money.ZERO) +
                priorRcRec.entries
                    .filter { it.key.startsWith("rc_rec_sch3_") && it.key != StatementLineKeys.RC_REC_MISC_INCOME }
                    .fold(Money.ZERO) { acc, (_, v) -> acc + v }
            if (!sch3.totalA.isZero || !priorMiscIncomeRc.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.RC_REC_MISC_INCOME,
                        gEn("sec_misc_income"),
                        gTa("sec_misc_income"),
                        sch3.totalA,
                        priorMiscIncomeRc,
                        tracePostingLineIds = lines(PostingTargetArea.SCH_3, ScheduleColumn.COL_A_PAID_OR_RECEIVED).map { it.id },
                    ),
                )
            }
            addAll(rcSalesHeadLines)
            add(
                StatementLineResult(
                    "rc_rec_adj_creditors",
                    "${gEn("sec_adjustment_entries")} – ${gEn("sec_sundry_creditors")}",
                    "${gTa("sec_adjustment_entries")} – ${gTa("sec_sundry_creditors")}",
                    sch4.totalB,
                    priorRcRec["rc_rec_adj_creditors"] ?: Money.ZERO,
                    tracePostingLineIds = lines(PostingTargetArea.SCH_4, ScheduleColumn.COL_4B_RECEIVED).map { it.id },
                ),
            )
            add(
                StatementLineResult(
                    "rc_rec_adj_debtors",
                    "${gEn("sec_adjustment_entries")} – ${gEn("sec_sundry_debtors")}",
                    "${gTa("sec_adjustment_entries")} – ${gTa("sec_sundry_debtors")}",
                    sch5.totalC,
                    priorRcRec["rc_rec_adj_debtors"] ?: Money.ZERO,
                    tracePostingLineIds = lines(PostingTargetArea.SCH_5, ScheduleColumn.COL_5C_RECEIVED).map { it.id },
                ),
            )
            if (activeBankAccounts.size <= 1) {
                val single = activeBankAccounts.firstOrNull()
                val singleHead = single?.bankHeadId?.let { headsById[it] }
                val suffixEn = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameEn}" else ""
                val suffixTa = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameTa}" else ""
                val priorBankRec = (priorRcRec["rc_rec_from_bank"] ?: Money.ZERO) +
                    (single?.let { priorRcRec["rc_rec_from_bank_${it.bankHeadId}"] } ?: Money.ZERO)
                add(
                    StatementLineResult(
                        "rc_rec_from_bank",
                        "${gEn("sec_amount_received_from_bank")}$suffixEn",
                        "${gTa("sec_amount_received_from_bank")}$suffixTa",
                        bankDebitsTotal,
                        priorBankRec,
                        headId = singleHead?.id,
                        tracePostingLineIds = bankDebitLines.map { it.id },
                    ),
                )
            } else {
                activeBankAccounts.forEach { acct ->
                    val bHead = headsById[acct.bankHeadId]
                    val nameEn = bHead?.nameEn ?: acct.bankHeadId
                    val nameTa = bHead?.nameTa ?: acct.bankHeadId
                    val key = "rc_rec_from_bank_${acct.bankHeadId}"
                    val prior = priorRcRec[key] ?: Money.ZERO
                    if (!acct.debitsTotal.isZero || !prior.isZero) {
                        add(
                            StatementLineResult(
                                key,
                                "${gEn("sec_amount_received_from_bank")} – $nameEn",
                                "${gTa("sec_amount_received_from_bank")} – $nameTa",
                                acct.debitsTotal,
                                prior,
                                headId = acct.bankHeadId,
                                tracePostingLineIds = acct.debitEntryIds,
                            ),
                        )
                    }
                }
            }
            val priorFaSold = priorRcRec["rc_rec_fixed_assets"] ?: Money.ZERO
            if (!faSold.isZero || !priorFaSold.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_fixed_assets",
                        "${gEn("line_fixed_assets_net")} (Realized)",
                        "${gTa("line_fixed_assets_net")} (திரும்பியது)",
                        faSold,
                        priorFaSold,
                        tracePostingLineIds = faSoldLines.map { it.id },
                    ),
                )
            }
            val priorFurnSold = priorRcRec["rc_rec_furnitures"] ?: Money.ZERO
            if (!furnSold.isZero || !priorFurnSold.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_furnitures",
                        "${gEn("head_furnitures")} (Realized)",
                        "${gTa("head_furnitures")} (திரும்பியது)",
                        furnSold,
                        priorFurnSold,
                        tracePostingLineIds = furnSoldLines.map { it.id },
                    ),
                )
            }
            val priorShareInvRet = priorRcRec["rc_rec_share_investments"] ?: Money.ZERO
            if (!shareInvReturned.isZero || !priorShareInvRet.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_share_investments",
                        gEn("line_share_investments_returned"),
                        gTa("line_share_investments_returned"),
                        shareInvReturned,
                        priorShareInvRet,
                        tracePostingLineIds = shareInvRetLines.map { it.id },
                    ),
                )
            }
            val priorFdRec = priorRcRec["rc_rec_fd_received"] ?: Money.ZERO
            if (!sch8.totalC.isZero || !priorFdRec.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_fd_received",
                        gEn("line_fixed_deposit_received"),
                        gTa("line_fixed_deposit_received"),
                        sch8.totalC,
                        priorFdRec,
                        tracePostingLineIds = sch8.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorDivShareRec = priorRcRec["rc_rec_divided_share"] ?: Money.ZERO
            if (!sch6.totalB.isZero || !priorDivShareRec.isZero) {
                add(
                    StatementLineResult(
                        "rc_rec_divided_share",
                        gEn("line_divided_share"),
                        gTa("line_divided_share"),
                        sch6.totalB,
                        priorDivShareRec,
                    ),
                )
            }
            add(
                StatementLineResult(
                    "rc_rec_cash_ob",
                    "${gEn("lbl_opening_balance")} – ${gEn("line_cash_in_hand")}",
                    "${gTa("lbl_opening_balance")} – ${gTa("line_cash_in_hand")}",
                    cashOb,
                    priorRcRec["rc_rec_cash_ob"] ?: Money.ZERO,
                ),
            )
            val emittedKeys = map { it.lineKey }.toSet()
            priorRcRecLines.forEach { p ->
                val isRolledUp = p.lineKey.startsWith("rc_rec_sch3_") || p.lineKey.startsWith("rc_rec_from_bank_")
                if (!isRolledUp && p.lineKey !in emittedKeys && !p.amount.isZero) {
                    add(StatementLineResult(p.lineKey, p.labelEn, p.labelTa, Money.ZERO, p.amount, headId = p.headId))
                }
            }
        }

        val rcCharges = buildList {
            val priorScRet = priorRcChg["rc_chg_share_capital_ret"] ?: Money.ZERO
            if (!shareCapitalRet.isZero || !priorScRet.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_share_capital_ret",
                        "${gEn("head_share_capital")} (Returned)",
                        "${gTa("head_share_capital")} (திருப்பியது)",
                        shareCapitalRet,
                        priorScRet,
                        tracePostingLineIds = scRetLines.map { it.id },
                    ),
                )
            }
            addAll(rcPurchaseHeadLines)
            val priorTradeExpRc = (priorRcChg[StatementLineKeys.RC_CHG_TRADE_EXPENSES] ?: Money.ZERO) +
                priorRcChg.entries
                    .filter { it.key.startsWith("rc_chg_sch1_") && it.key != StatementLineKeys.RC_CHG_TRADE_EXPENSES }
                    .fold(Money.ZERO) { acc, (_, v) -> acc + v }
            if (!sch1.totalA.isZero || !priorTradeExpRc.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.RC_CHG_TRADE_EXPENSES,
                        gEn("sec_trade_expenses"),
                        gTa("sec_trade_expenses"),
                        sch1.totalA,
                        priorTradeExpRc,
                        tracePostingLineIds = lines(PostingTargetArea.SCH_1, ScheduleColumn.COL_A_PAID_OR_RECEIVED).map { it.id },
                    ),
                )
            }
            val priorEcExpRc = (priorRcChg[StatementLineKeys.RC_CHG_EC_EXPENSES] ?: Money.ZERO) +
                priorRcChg.entries
                    .filter { it.key.startsWith("rc_chg_sch2_") && it.key != StatementLineKeys.RC_CHG_EC_EXPENSES }
                    .fold(Money.ZERO) { acc, (_, v) -> acc + v }
            if (!sch2.totalA.isZero || !priorEcExpRc.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.RC_CHG_EC_EXPENSES,
                        gEn("sec_ec_expenses"),
                        gTa("sec_ec_expenses"),
                        sch2.totalA,
                        priorEcExpRc,
                        tracePostingLineIds = lines(PostingTargetArea.SCH_2, ScheduleColumn.COL_A_PAID_OR_RECEIVED).map { it.id },
                    ),
                )
            }
            add(
                StatementLineResult(
                    "rc_chg_adj_creditors",
                    "${gEn("sec_adjustment_entries")} – ${gEn("sec_sundry_creditors")}",
                    "${gTa("sec_adjustment_entries")} – ${gTa("sec_sundry_creditors")}",
                    sch4.totalC,
                    priorRcChg["rc_chg_adj_creditors"] ?: Money.ZERO,
                    tracePostingLineIds = lines(PostingTargetArea.SCH_4, ScheduleColumn.COL_4C_PAID).map { it.id },
                ),
            )
            add(
                StatementLineResult(
                    "rc_chg_adj_debtors",
                    "${gEn("sec_adjustment_entries")} – ${gEn("sec_sundry_debtors")}",
                    "${gTa("sec_adjustment_entries")} – ${gTa("sec_sundry_debtors")}",
                    sch5.totalB,
                    priorRcChg["rc_chg_adj_debtors"] ?: Money.ZERO,
                    tracePostingLineIds = lines(PostingTargetArea.SCH_5, ScheduleColumn.COL_5B_PAID).map { it.id },
                ),
            )
            if (activeBankAccounts.size <= 1) {
                val single = activeBankAccounts.firstOrNull()
                val singleHead = single?.bankHeadId?.let { headsById[it] }
                val suffixEn = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameEn}" else ""
                val suffixTa = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameTa}" else ""
                val priorBankChg = (priorRcChg["rc_chg_to_bank"] ?: Money.ZERO) +
                    (single?.let { priorRcChg["rc_chg_to_bank_${it.bankHeadId}"] } ?: Money.ZERO)
                add(
                    StatementLineResult(
                        "rc_chg_to_bank",
                        "${gEn("sec_amount_deposited_in_bank")}$suffixEn",
                        "${gTa("sec_amount_deposited_in_bank")}$suffixTa",
                        bankCreditsTotal,
                        priorBankChg,
                        headId = singleHead?.id,
                        tracePostingLineIds = bankCreditLines.map { it.id },
                    ),
                )
            } else {
                activeBankAccounts.forEach { acct ->
                    val bHead = headsById[acct.bankHeadId]
                    val nameEn = bHead?.nameEn ?: acct.bankHeadId
                    val nameTa = bHead?.nameTa ?: acct.bankHeadId
                    val key = "rc_chg_to_bank_${acct.bankHeadId}"
                    val prior = priorRcChg[key] ?: Money.ZERO
                    if (!acct.creditsTotal.isZero || !prior.isZero) {
                        add(
                            StatementLineResult(
                                key,
                                "${gEn("sec_amount_deposited_in_bank")} – $nameEn",
                                "${gTa("sec_amount_deposited_in_bank")} – $nameTa",
                                acct.creditsTotal,
                                prior,
                                headId = acct.bankHeadId,
                                tracePostingLineIds = acct.creditEntryIds,
                            ),
                        )
                    }
                }
            }
            val priorFdPaid = priorRcChg["rc_chg_fd_paid"] ?: Money.ZERO
            if (!sch8.totalB.isZero || !priorFdPaid.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_fd_paid",
                        gEn("line_fixed_deposit_paid"),
                        gTa("line_fixed_deposit_paid"),
                        sch8.totalB,
                        priorFdPaid,
                        tracePostingLineIds = sch8.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorDivShareChg = priorRcChg["rc_chg_divided_share"] ?: Money.ZERO
            if (!sch6.totalB.isZero || !priorDivShareChg.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_divided_share",
                        gEn("line_divided_share"),
                        gTa("line_divided_share"),
                        sch6.totalB,
                        priorDivShareChg,
                    ),
                )
            }
            val priorDivProfitPaid = priorRcChg["rc_chg_divided_profit_paid"] ?: Money.ZERO
            if (!sch6.totalC.isZero || !priorDivProfitPaid.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_divided_profit_paid",
                        gEn("line_divided_profit_paid"),
                        gTa("line_divided_profit_paid"),
                        sch6.totalC,
                        priorDivProfitPaid,
                        tracePostingLineIds = sch6.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorFundsUtil = priorRcChg["rc_chg_funds_utilised"] ?: Money.ZERO
            if (!sch7.totalC.isZero || !priorFundsUtil.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_funds_utilised",
                        gEn("line_funds_utilised"),
                        gTa("line_funds_utilised"),
                        sch7.totalC,
                        priorFundsUtil,
                        tracePostingLineIds = sch7.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorShareInvPaid = priorRcChg["rc_chg_share_investments"] ?: Money.ZERO
            if (!shareInvPaid.isZero || !priorShareInvPaid.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_share_investments",
                        gEn("line_share_investments_paid"),
                        gTa("line_share_investments_paid"),
                        shareInvPaid,
                        priorShareInvPaid,
                        tracePostingLineIds = shareInvPaidLines.map { it.id },
                    ),
                )
            }
            val priorFaPurch = priorRcChg["rc_chg_fixed_assets"] ?: Money.ZERO
            if (!faPurchased.isZero || !priorFaPurch.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_fixed_assets",
                        gEn("line_fixed_assets_purchased"),
                        gTa("line_fixed_assets_purchased"),
                        faPurchased,
                        priorFaPurch,
                        tracePostingLineIds = faPurchLines.map { it.id },
                    ),
                )
            }
            val priorFurnPurch = priorRcChg["rc_chg_furnitures"] ?: Money.ZERO
            if (!furnPurchased.isZero || !priorFurnPurch.isZero) {
                add(
                    StatementLineResult(
                        "rc_chg_furnitures",
                        gEn("line_furnitures_purchased"),
                        gTa("line_furnitures_purchased"),
                        furnPurchased,
                        priorFurnPurch,
                        tracePostingLineIds = furnPurchLines.map { it.id },
                    ),
                )
            }
            add(
                StatementLineResult(
                    "rc_chg_cash_cb",
                    "${gEn("lbl_closing_balance")} – ${gEn("line_cash_in_hand")}",
                    "${gTa("lbl_closing_balance")} – ${gTa("line_cash_in_hand")}",
                    cashCb,
                    priorRcChg["rc_chg_cash_cb"] ?: Money.ZERO,
                ),
            )
            val emittedKeys = map { it.lineKey }.toSet()
            priorRcChgLines.forEach { p ->
                val isRolledUp = p.lineKey.startsWith("rc_chg_sch1_") || p.lineKey.startsWith("rc_chg_sch2_") || p.lineKey.startsWith("rc_chg_to_bank_")
                if (!isRolledUp && p.lineKey !in emittedKeys && !p.amount.isZero) {
                    add(StatementLineResult(p.lineKey, p.labelEn, p.labelTa, Money.ZERO, p.amount, headId = p.headId))
                }
            }
        }

        val rcReceiptsTotal = rcReceipts.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }
        val rcChargesTotal = rcCharges.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }

        // Prior-year R&C sums + Schedule 1–3 Dues from Opening Balance -> Trading A/C & P&L A/C
        val priorRcSalesTotal = rcReceipts.filter { it.lineKey.startsWith("rc_sale_") }.fold(Money.ZERO) { a, l -> a + l.priorAmount }
        val priorRcPurchasesTotal = rcCharges.filter { it.lineKey.startsWith("rc_purch_") }.fold(Money.ZERO) { a, l -> a + l.priorAmount }
        val priorRcTradeExp = rcCharges.firstOrNull { it.lineKey == StatementLineKeys.RC_CHG_TRADE_EXPENSES }?.priorAmount ?: Money.ZERO
        val priorRcEcExp = rcCharges.firstOrNull { it.lineKey == StatementLineKeys.RC_CHG_EC_EXPENSES }?.priorAmount ?: Money.ZERO
        val priorRcMiscInc = rcReceipts.firstOrNull { it.lineKey == StatementLineKeys.RC_REC_MISC_INCOME }?.priorAmount ?: Money.ZERO

        // 2. Trading Account (Section 10)
        val openingStockTotal = input.stockItems.filter { it.isOpening }.fold(Money.ZERO) { acc, s -> acc + s.value }
        val closingStockTotal = input.stockItems.filter { !it.isOpening }.fold(Money.ZERO) { acc, s -> acc + s.value }
        val purchasesTotal = rcPurchaseHeadLines.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }
        val salesTotal = rcSalesHeadLines.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }
        val tradeExpensesTotal = sch1.totalClosingOrTotal

        val tradingExpBeforeProfit = openingStockTotal + purchasesTotal + tradeExpensesTotal
        val tradingIncBeforeLoss = salesTotal + closingStockTotal
        val grossProfit = if (tradingIncBeforeLoss >= tradingExpBeforeProfit) tradingIncBeforeLoss - tradingExpBeforeProfit else Money.ZERO
        val grossLoss = if (tradingExpBeforeProfit > tradingIncBeforeLoss) tradingExpBeforeProfit - tradingIncBeforeLoss else Money.ZERO

        val priorTrOpenStk = priorTrExp["tr_opening_stock"] ?: Money.ZERO
        val priorTrPurchases = priorTrExp["tr_purchases"] ?: priorRcPurchasesTotal
        val priorTrTradeExp = priorTrExp["tr_trade_expenses"] ?: (priorRcTradeExp + sch1.totalC)
        val priorTrSales = priorTrInc["tr_sales"] ?: priorRcSalesTotal
        val priorTrCloseStk = priorTrInc["tr_closing_stock"] ?: Money.ZERO
        val hasPriorTradingInput = !priorTrOpenStk.isZero || !priorTrPurchases.isZero || !priorTrTradeExp.isZero || !priorTrSales.isZero || !priorTrCloseStk.isZero
        val priorTrExpBefore = priorTrOpenStk + priorTrPurchases + priorTrTradeExp
        val priorTrIncBefore = priorTrSales + priorTrCloseStk
        val hasExplicitPriorTradingProfit = priorTrExp.containsKey("tr_gross_profit") || priorTrInc.containsKey("tr_gross_loss")
        val derivedPriorGp = if (!hasExplicitPriorTradingProfit && hasPriorTradingInput && priorTrIncBefore >= priorTrExpBefore) priorTrIncBefore - priorTrExpBefore else Money.ZERO
        val derivedPriorGl = if (!hasExplicitPriorTradingProfit && hasPriorTradingInput && priorTrExpBefore > priorTrIncBefore) priorTrExpBefore - priorTrIncBefore else Money.ZERO
        val priorGpVal = priorTrExp["tr_gross_profit"] ?: derivedPriorGp
        val priorGlVal = priorTrInc["tr_gross_loss"] ?: derivedPriorGl

        val tradingExp = buildList {
            add(StatementLineResult("tr_opening_stock", gEn("line_opening_stock"), gTa("line_opening_stock"), openingStockTotal, priorTrOpenStk))
            add(StatementLineResult("tr_purchases", gEn("sec_purchases"), gTa("sec_purchases"), purchasesTotal, priorTrPurchases, tracePostingLineIds = rcPurchaseHeadLines.flatMap { it.tracePostingLineIds }))
            add(StatementLineResult("tr_trade_expenses", gEn("sec_trade_expenses"), gTa("sec_trade_expenses"), tradeExpensesTotal, priorTrTradeExp, tracePostingLineIds = sch1.rows.flatMap { it.tracePostingLineIds }))
            if (grossProfit.isPositive || priorGpVal.isPositive) {
                add(StatementLineResult("tr_gross_profit", gEn("line_gross_profit_cd"), gTa("line_gross_profit_cd"), grossProfit, priorGpVal))
            }
        }
        val tradingInc = buildList {
            add(StatementLineResult("tr_sales", gEn("sec_sales"), gTa("sec_sales"), salesTotal, priorTrSales, tracePostingLineIds = rcSalesHeadLines.flatMap { it.tracePostingLineIds }))
            add(StatementLineResult("tr_closing_stock", gEn("line_closing_stock"), gTa("line_closing_stock"), closingStockTotal, priorTrCloseStk))
            if (grossLoss.isPositive || priorGlVal.isPositive) {
                add(StatementLineResult("tr_gross_loss", gEn("line_gross_loss_cd"), gTa("line_gross_loss_cd"), grossLoss, priorGlVal))
            }
        }
        val tradingTotal = tradingExp.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }

        // 3. Profit & Loss Account (Section 11)
        val ecExpensesTotal = sch2.totalClosingOrTotal
        val miscIncomeTotal = sch3.totalClosingOrTotal
        val depreciation = input.manualAdjustments.depreciation
        val otherProvisions = input.manualAdjustments.otherProvisions
        val nonStatResMade = sch9.totalB
        val nonStatResReleased = sch9.totalC

        val plExpBeforeProfit = ecExpensesTotal + depreciation + otherProvisions + nonStatResMade + grossLoss
        val plIncBeforeLoss = grossProfit + miscIncomeTotal + nonStatResReleased
        val netProfit = if (plIncBeforeLoss >= plExpBeforeProfit) plIncBeforeLoss - plExpBeforeProfit else Money.ZERO
        val netLoss = if (plExpBeforeProfit > plIncBeforeLoss) plExpBeforeProfit - plIncBeforeLoss else Money.ZERO

        val priorPlGlBd = priorPlExp["pl_gross_loss_bd"] ?: priorGlVal
        val priorPlGpBd = priorPlInc["pl_gross_profit_bd"] ?: priorGpVal
        val priorPlEcExp = priorPlExp["pl_ec_expenses"] ?: (priorRcEcExp + sch2.totalC)
        val priorPlMiscInc = priorPlInc["pl_misc_income"] ?: (priorRcMiscInc + sch3.totalC)
        val priorDep = priorPlExp["pl_depreciation"] ?: Money.ZERO
        val priorOthProv = priorPlExp["pl_other_provisions"] ?: Money.ZERO
        val priorNsrMade = priorPlExp["pl_non_stat_res_made"] ?: Money.ZERO
        val priorNsrRel = priorPlInc["pl_non_stat_res_released"] ?: Money.ZERO
        val hasPriorPlInput = !priorPlGlBd.isZero || !priorPlGpBd.isZero || !priorPlEcExp.isZero || !priorPlMiscInc.isZero || !priorDep.isZero || !priorOthProv.isZero || !priorNsrMade.isZero || !priorNsrRel.isZero
        val priorPlExpBefore = priorPlGlBd + priorPlEcExp + priorDep + priorOthProv + priorNsrMade
        val priorPlIncBefore = priorPlGpBd + priorPlMiscInc + priorNsrRel
        val hasExplicitPriorNetProfit = priorPlExp.containsKey("pl_net_profit") || priorPlInc.containsKey("pl_net_loss")
        val derivedPriorNp = if (!hasExplicitPriorNetProfit && hasPriorPlInput && priorPlIncBefore >= priorPlExpBefore) priorPlIncBefore - priorPlExpBefore else Money.ZERO
        val derivedPriorNl = if (!hasExplicitPriorNetProfit && hasPriorPlInput && priorPlExpBefore > priorPlIncBefore) priorPlExpBefore - priorPlIncBefore else Money.ZERO
        val priorNpVal = priorPlExp["pl_net_profit"] ?: derivedPriorNp
        val priorNlVal = priorPlInc["pl_net_loss"] ?: derivedPriorNl

        val plExp = buildList {
            if (grossLoss.isPositive || priorPlGlBd.isPositive) {
                add(StatementLineResult("pl_gross_loss_bd", gEn("line_gross_loss_bd"), gTa("line_gross_loss_bd"), grossLoss, priorPlGlBd))
            }
            add(StatementLineResult("pl_ec_expenses", gEn("sec_ec_expenses"), gTa("sec_ec_expenses"), ecExpensesTotal, priorPlEcExp, tracePostingLineIds = sch2.rows.flatMap { it.tracePostingLineIds }))
            if (!depreciation.isZero || !priorDep.isZero) {
                add(StatementLineResult("pl_depreciation", gEn("line_depreciation_fixed_assets"), gTa("line_depreciation_fixed_assets"), depreciation, priorDep))
            }
            if (!otherProvisions.isZero || !priorOthProv.isZero) {
                add(StatementLineResult("pl_other_provisions", gEn("line_other_provisions"), gTa("line_other_provisions"), otherProvisions, priorOthProv))
            }
            if (!nonStatResMade.isZero || !priorNsrMade.isZero) {
                add(StatementLineResult("pl_non_stat_res_made", gEn("line_non_stat_res_made"), gTa("line_non_stat_res_made"), nonStatResMade, priorNsrMade))
            }
            if (netProfit.isPositive || priorNpVal.isPositive) {
                add(StatementLineResult("pl_net_profit", gEn("line_net_profit_cd"), gTa("line_net_profit_cd"), netProfit, priorNpVal))
            }
        }
        val plInc = buildList {
            if (grossProfit.isPositive || priorPlGpBd.isPositive) {
                add(StatementLineResult("pl_gross_profit_bd", gEn("line_gross_profit_bd"), gTa("line_gross_profit_bd"), grossProfit, priorPlGpBd))
            }
            add(StatementLineResult("pl_misc_income", gEn("sec_misc_income"), gTa("sec_misc_income"), miscIncomeTotal, priorPlMiscInc, tracePostingLineIds = sch3.rows.flatMap { it.tracePostingLineIds }))
            if (!nonStatResReleased.isZero || !priorNsrRel.isZero) {
                add(StatementLineResult("pl_non_stat_res_released", gEn("line_non_stat_res_released"), gTa("line_non_stat_res_released"), nonStatResReleased, priorNsrRel))
            }
            if (netLoss.isPositive || priorNlVal.isPositive) {
                add(StatementLineResult("pl_net_loss", gEn("line_net_loss_cd"), gTa("line_net_loss_cd"), netLoss, priorNlVal))
            }
        }
        val plTotal = plExp.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }

        // 4. Balance Sheet (Section 12 — keeps earlier Undivided Profit, Net Profit, Accum Loss, Net Loss separate)
        val provisionsTotal = openingTotal(OpeningKind.PROVISIONS_OB) + otherProvisions
        val otherLiabilitiesTotal = openingTotal(OpeningKind.OTHER_LIABILITIES_OB) + input.manualAdjustments.otherLiabilities
        val undividedProfitEarlier = openingTotal(OpeningKind.UNDIVIDED_PROFIT_OB) - sch6.totalB
        val outstandingExpenses = sch1.totalB + sch2.totalB
        val incomeReceivable = sch3.totalB
        val accumulatedLossOb = openingTotal(OpeningKind.ACCUMULATED_LOSS_OB)

        val bsLiabilities = buildList {
            add(StatementLineResult(StatementLineKeys.BS_LIAB_SHARE_CAPITAL, gEn("head_share_capital"), gTa("head_share_capital"), shareCapitalCb, priorBsLiab[StatementLineKeys.BS_LIAB_SHARE_CAPITAL] ?: Money.ZERO))
            sch7.rows.forEach { row ->
                val key = StatementLineKeys.BS_LIAB_RESERVE_PREFIX + row.headId
                add(StatementLineResult(key, row.labelEn, row.labelTa, row.closingOrTotal, priorBsLiab[key] ?: Money.ZERO, headId = row.headId))
            }
            sch6.rows.filter { it.sch6HeadType == com.mpcs.audit.core.model.domain.Sch6HeadType.PAYABLE && !it.closingOrTotal.isZero }.forEach { row ->
                val key = StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX + row.headId
                add(StatementLineResult(key, row.labelEn, row.labelTa, row.closingOrTotal, priorBsLiab[key] ?: Money.ZERO, headId = row.headId))
            }
            val priorCreditorsTotal = priorBsLiab.entries
                .filter { it.key.startsWith(StatementLineKeys.BS_LIAB_CREDITOR_PREFIX) }
                .fold(Money.ZERO) { acc, (_, v) -> acc + v }
            if (!sch4.totalClosingOrTotal.isZero || !priorCreditorsTotal.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.BS_LIAB_SUNDRY_CREDITORS,
                        gEn("sec_sundry_creditors"),
                        gTa("sec_sundry_creditors"),
                        sch4.totalClosingOrTotal,
                        priorCreditorsTotal,
                        tracePostingLineIds = sch4.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorOutExp = priorBsLiab[StatementLineKeys.BS_LIAB_OUTSTANDING_EXPENSES] ?: Money.ZERO
            if (!outstandingExpenses.isZero || !priorOutExp.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_LIAB_OUTSTANDING_EXPENSES, gEn("line_outstanding_expenses"), gTa("line_outstanding_expenses"), outstandingExpenses, priorOutExp))
            }
            val priorProv = priorBsLiab[StatementLineKeys.BS_LIAB_PROVISIONS] ?: Money.ZERO
            if (!provisionsTotal.isZero || !priorProv.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_LIAB_PROVISIONS, gEn("line_provisions"), gTa("line_provisions"), provisionsTotal, priorProv))
            }
            val priorNonStatRes = priorBsLiab[StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES] ?: Money.ZERO
            if (!sch9.totalClosingOrTotal.isZero || !priorNonStatRes.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES,
                        gEn("line_non_statutory_reserves"),
                        gTa("line_non_statutory_reserves"),
                        sch9.totalClosingOrTotal,
                        priorNonStatRes,
                    ),
                )
            }
            val priorUpE = priorBsLiab[StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER] ?: Money.ZERO
            if (!undividedProfitEarlier.isZero || !priorUpE.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER, gEn("line_undivided_profit_earlier"), gTa("line_undivided_profit_earlier"), undividedProfitEarlier, priorUpE))
            }
            val priorBsNp = priorBsLiab[StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR] ?: Money.ZERO
            if (netProfit.isPositive || priorBsNp.isPositive) {
                add(StatementLineResult(StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR, gEn("line_net_profit_year"), gTa("line_net_profit_year"), netProfit, priorBsNp))
            }
            val priorOthLiab = priorBsLiab[StatementLineKeys.BS_LIAB_OTHER_LIABILITIES] ?: Money.ZERO
            if (!otherLiabilitiesTotal.isZero || !priorOthLiab.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_LIAB_OTHER_LIABILITIES, gEn("line_other_liabilities"), gTa("line_other_liabilities"), otherLiabilitiesTotal, priorOthLiab))
            }
        }

        val bsAssets = buildList {
            add(StatementLineResult(StatementLineKeys.BS_ASSET_CASH_IN_HAND, gEn("line_cash_in_hand"), gTa("line_cash_in_hand"), cashCb, priorBsAsset[StatementLineKeys.BS_ASSET_CASH_IN_HAND] ?: Money.ZERO))
            if (activeBankAccounts.size <= 1) {
                val single = activeBankAccounts.firstOrNull()
                val singleHead = single?.bankHeadId?.let { headsById[it] }
                val suffixEn = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameEn}" else ""
                val suffixTa = if (singleHead != null && singleHead.systemKey != SystemHeadKeys.BANK_PRIMARY) " – ${singleHead.nameTa}" else ""
                val priorBankTotal = (priorBsAsset[StatementLineKeys.BS_ASSET_CASH_AT_BANK] ?: Money.ZERO) +
                    priorBsAsset.entries
                        .filter { it.key.startsWith(StatementLineKeys.BS_ASSET_BANK_PREFIX) }
                        .fold(Money.ZERO) { acc, (_, v) -> acc + v }
                add(
                    StatementLineResult(
                        StatementLineKeys.BS_ASSET_CASH_AT_BANK,
                        "${gEn("line_cash_at_bank")}$suffixEn",
                        "${gTa("line_cash_at_bank")}$suffixTa",
                        bankCb,
                        priorBankTotal,
                        headId = singleHead?.id,
                        tracePostingLineIds = bankDebitLines.map { it.id } + bankCreditLines.map { it.id },
                    ),
                )
            } else {
                activeBankAccounts.forEach { acct ->
                    val bHead = headsById[acct.bankHeadId]
                    val nameEn = bHead?.nameEn ?: acct.bankHeadId
                    val nameTa = bHead?.nameTa ?: acct.bankHeadId
                    val key = StatementLineKeys.BS_ASSET_BANK_PREFIX + acct.bankHeadId
                    add(
                        StatementLineResult(
                            key,
                            "${gEn("line_cash_at_bank")} – $nameEn",
                            "${gTa("line_cash_at_bank")} – $nameTa",
                            acct.closingBalance,
                            priorBsAsset[key] ?: Money.ZERO,
                            headId = acct.bankHeadId,
                            tracePostingLineIds = acct.debitEntryIds + acct.creditEntryIds,
                        ),
                    )
                }
            }
            add(StatementLineResult(StatementLineKeys.BS_ASSET_FIXED_DEPOSITS, gEn("sch_8_title"), gTa("sch_8_title"), sch8.totalClosingOrTotal, priorBsAsset[StatementLineKeys.BS_ASSET_FIXED_DEPOSITS] ?: Money.ZERO))
            val priorShareInv = priorBsAsset[StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS] ?: Money.ZERO
            if (!shareInvCb.isZero || !priorShareInv.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS,
                        gEn("line_share_investments"),
                        gTa("line_share_investments"),
                        shareInvCb,
                        priorShareInv,
                        tracePostingLineIds = shareInvPaidLines.map { it.id } + shareInvRetLines.map { it.id },
                    ),
                )
            }
            val priorDebtorsTotal = priorBsAsset.entries
                .filter { it.key.startsWith(StatementLineKeys.BS_ASSET_DEBTOR_PREFIX) }
                .fold(Money.ZERO) { acc, (_, v) -> acc + v }
            if (!sch5.totalClosingOrTotal.isZero || !priorDebtorsTotal.isZero) {
                add(
                    StatementLineResult(
                        StatementLineKeys.BS_ASSET_SUNDRY_DEBTORS,
                        gEn("sec_sundry_debtors"),
                        gTa("sec_sundry_debtors"),
                        sch5.totalClosingOrTotal,
                        priorDebtorsTotal,
                        tracePostingLineIds = sch5.rows.flatMap { it.tracePostingLineIds },
                    ),
                )
            }
            val priorIncRec = priorBsAsset[StatementLineKeys.BS_ASSET_INCOME_RECEIVABLE] ?: Money.ZERO
            if (!incomeReceivable.isZero || !priorIncRec.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_INCOME_RECEIVABLE, gEn("line_income_receivable"), gTa("line_income_receivable"), incomeReceivable, priorIncRec))
            }
            val priorCloseStk = priorBsAsset[StatementLineKeys.BS_ASSET_CLOSING_STOCK] ?: Money.ZERO
            if (!closingStockTotal.isZero || !priorCloseStk.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_CLOSING_STOCK, gEn("line_closing_stock"), gTa("line_closing_stock"), closingStockTotal, priorCloseStk))
            }
            val priorFaNet = priorBsAsset[StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET] ?: Money.ZERO
            if (!faCb.isZero || !priorFaNet.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET, gEn("line_fixed_assets_net"), gTa("line_fixed_assets_net"), faCb, priorFaNet))
            }
            val priorFurnNet = priorBsAsset[StatementLineKeys.BS_ASSET_FURNITURES_NET] ?: Money.ZERO
            if (!furnCb.isZero || !priorFurnNet.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_FURNITURES_NET, gEn("line_furnitures_net"), gTa("line_furnitures_net"), furnCb, priorFurnNet))
            }
            val priorAccLoss = priorBsAsset[StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS] ?: Money.ZERO
            if (!accumulatedLossOb.isZero || !priorAccLoss.isZero) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS, "Accumulated Loss", "திரண்ட நட்டம்", accumulatedLossOb, priorAccLoss))
            }
            val priorNetLoss = priorBsAsset[StatementLineKeys.BS_ASSET_NET_LOSS_YEAR] ?: Money.ZERO
            if (netLoss.isPositive || priorNetLoss.isPositive) {
                add(StatementLineResult(StatementLineKeys.BS_ASSET_NET_LOSS_YEAR, gEn("line_net_loss_accumulated"), gTa("line_net_loss_accumulated"), netLoss, priorNetLoss))
            }
        }

        val bsLiabilitiesTotal = bsLiabilities.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }
        val bsAssetsTotal = bsAssets.fold(Money.ZERO) { acc, l -> acc + l.currentAmount }

        val preliminary = AuditResult(
            postingLines = postingLines,
            schedules = schedules,
            rcReceipts = rcReceipts,
            rcCharges = rcCharges,
            rcReceiptsTotal = rcReceiptsTotal,
            rcChargesTotal = rcChargesTotal,
            tradingExpenditure = tradingExp,
            tradingIncome = tradingInc,
            tradingTotal = tradingTotal,
            grossProfit = grossProfit,
            grossLoss = grossLoss,
            plExpenditure = plExp,
            plIncome = plInc,
            plTotal = plTotal,
            netProfit = netProfit,
            netLoss = netLoss,
            bsLiabilities = bsLiabilities,
            bsAssets = bsAssets,
            bsLiabilitiesTotal = bsLiabilitiesTotal,
            bsAssetsTotal = bsAssetsTotal,
            dayBookCashOb = cashOb,
            dayBookReceiptsTotal = dbReceiptsTotal,
            dayBookPaymentsTotal = dbPaymentsTotal,
            dayBookCashCb = cashCb,
            bankOb = bankOb,
            bankDebitsTotal = bankDebitsTotal,
            bankCreditsTotal = bankCreditsTotal,
            bankCb = bankCb,
            bankAccounts = activeBankAccounts,
            unionReconciliation = built.unionReconciliation,
            unionPaymentDifferencePosted = postingLines.filter { it.ruleId == "UNION_PAYMENT_DIFF" }.fold(Money.ZERO) { a, l -> a + l.signedAmount },
            checkReport = CheckReport(emptyList()),
        )

        val checkReport = CheckEngine.evaluate(input, preliminary, built.unmappedRetainedSch6HeadIds)
        return preliminary.copy(checkReport = checkReport)
    }
}

