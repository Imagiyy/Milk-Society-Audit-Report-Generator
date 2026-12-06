package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.CheckReport
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.ValidationCheckItem
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money

object CheckIds {
    const val CHK_1_RC_BALANCE = "CHK_1_RC_BALANCE"
    const val CHK_2_TRADING_PL_BALANCE = "CHK_2_TRADING_PL_BALANCE"
    const val CHK_3_CASH_CB = "CHK_3_CASH_CB"
    const val CHK_4_BANK_CB = "CHK_4_BANK_CB"
    const val CHK_5_UNION_RECEIPT = "CHK_5_UNION_RECEIPT"
    const val CHK_6_BS_BALANCE = "CHK_6_BS_BALANCE"
    const val CHK_7_OPENING_AGREE = "CHK_7_OPENING_AGREE"
    const val CHK_8_SCH6_LIMIT = "CHK_8_SCH6_LIMIT"
    const val CHK_9_NEGATIVE_PARTY = "CHK_9_NEGATIVE_PARTY"
    const val CHK_10_UNMAPPED = "CHK_10_UNMAPPED"
    const val CHK_WARN_TRANSLATIONS = "CHK_WARN_TRANSLATIONS"
}

internal object CheckEngine {

    fun evaluate(
        input: AuditInput,
        result: AuditResult,
        unmappedRetainedSch6HeadIds: List<String>,
    ): CheckReport {
        val items = mutableListOf<ValidationCheckItem>()
        fun fmt(m: Money) = IndianNumberFormatter.formatMoney(m)

        // 1. R&C Receipts total = Charges total
        val rcDiff = result.rcReceiptsTotal - result.rcChargesTotal
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_1_RC_BALANCE,
                titleKey = "chk_rc_balance_title",
                status = if (rcDiff.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = rcDiff,
                targetScreen = SourceScreen.STATEMENTS,
                messageEn = if (rcDiff.isZero) {
                    "Receipts total equals Charges total (${fmt(result.rcReceiptsTotal)})."
                } else {
                    "Receipts total differs from Charges total by ${fmt(rcDiff.abs())}. Fix: Statements / Union / Day Book."
                },
                messageTa = if (rcDiff.isZero) {
                    "வரவு மொத்தமும் செலவு மொத்தமும் சமமாக உள்ளன (${fmt(result.rcReceiptsTotal)})."
                } else {
                    "வரவு மொத்தம் செலவு மொத்தத்திலிருந்து ${fmt(rcDiff.abs())} வேறுபடுகிறது. சரிசெய்க: அறிக்கைகள் / ஒன்றியம் / நாள் புத்தகம்."
                },
            ),
        )

        // 2. Trading & P&L balanced
        val trInc = result.tradingIncome.fold(Money.ZERO) { a, l -> a + l.currentAmount }
        val trExp = result.tradingExpenditure.fold(Money.ZERO) { a, l -> a + l.currentAmount }
        val plInc = result.plIncome.fold(Money.ZERO) { a, l -> a + l.currentAmount }
        val plExp = result.plExpenditure.fold(Money.ZERO) { a, l -> a + l.currentAmount }
        val tplDiff = (trInc - trExp).abs() + (plInc - plExp).abs()
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_2_TRADING_PL_BALANCE,
                titleKey = "chk_trading_pl_title",
                status = if (tplDiff.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = tplDiff,
                targetScreen = SourceScreen.STATEMENTS,
                messageEn = if (tplDiff.isZero) "Trading and P&L accounts are balanced." else "Trading/P&L out of balance by ${fmt(tplDiff)}.",
                messageTa = if (tplDiff.isZero) "வியாபார மற்றும் இலாப நட்டக் கணக்குகள் சமநிலையில் உள்ளன." else "வியாபார/இலாப நட்டக் கணக்கு ${fmt(tplDiff)} வேறுபடுகிறது.",
            ),
        )

        // 3. Day Book Cash C/B = R&C closing Cash = Balance Sheet Cash in hand
        val rcCashCb = result.rcCharges.firstOrNull { it.lineKey == "rc_chg_cash_cb" }?.currentAmount ?: Money.ZERO
        val bsCash = result.bsAssets.firstOrNull { it.lineKey == StatementLineKeys.BS_ASSET_CASH_IN_HAND }?.currentAmount ?: Money.ZERO
        val cashDiff = (result.dayBookCashCb - rcCashCb).abs() + (result.dayBookCashCb - bsCash).abs()
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_3_CASH_CB,
                titleKey = "chk_cash_cb_title",
                status = if (cashDiff.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = cashDiff,
                targetScreen = SourceScreen.DAYBOOK,
                messageEn = if (cashDiff.isZero) {
                    "Day Book Cash C/B agrees across R&C and Balance Sheet (${fmt(result.dayBookCashCb)})."
                } else {
                    "Cash closing balance mismatch of ${fmt(cashDiff)}. Fix: Day Book."
                },
                messageTa = if (cashDiff.isZero) {
                    "கைரொக்க இறுதி இருப்பு நாள் புத்தகம், வரவு-செலவு மற்றும் இருப்புநிலையில் ஒத்திசைகிறது (${fmt(result.dayBookCashCb)})."
                } else {
                    "கைரொக்க இறுதி இருப்பில் ${fmt(cashDiff)} வேறுபாடு. சரிசெய்க: நாள் புத்தகம்."
                },
            ),
        )

        // 4. Bank C/B = O/B + credits - debits = Balance Sheet Cash at bank (across all active banks)
        val expectedBankCb = result.bankOb + result.bankCreditsTotal - result.bankDebitsTotal
        val bsBank = result.bsAssets
            .filter { it.lineKey == StatementLineKeys.BS_ASSET_CASH_AT_BANK || it.lineKey.startsWith(StatementLineKeys.BS_ASSET_BANK_PREFIX) }
            .fold(Money.ZERO) { acc, line -> acc + line.currentAmount }
        val perBankMismatch = result.bankAccounts.fold(Money.ZERO) { acc, acct ->
            val expectedAcctCb = acct.openingBalance + acct.creditsTotal - acct.debitsTotal
            acc + (acct.closingBalance - expectedAcctCb).abs()
        }
        val bankDiff = (result.bankCb - expectedBankCb).abs() + (result.bankCb - bsBank).abs() + perBankMismatch
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_4_BANK_CB,
                titleKey = "chk_bank_cb_title",
                status = if (bankDiff.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = bankDiff,
                targetScreen = SourceScreen.BANK,
                messageEn = if (bankDiff.isZero) {
                    "Bank C/B agrees with Balance Sheet (${fmt(result.bankCb)})."
                } else {
                    "Bank closing balance mismatch of ${fmt(bankDiff)}. Fix: Bank."
                },
                messageTa = if (bankDiff.isZero) {
                    "வங்கி இறுதி இருப்பு இருப்புநிலையுடன் ஒத்திசைகிறது (${fmt(result.bankCb)})."
                } else {
                    "வங்கி இறுதி இருப்பில் ${fmt(bankDiff)} வேறுபாடு. சரிசெய்க: வங்கி."
                },
            ),
        )

        // 5. Calculated Union receipt (A + B - C) = Bank entry "Union bill payment received"
        // Negligible differences within Rs 5 are auto-posted to Trade Expenses ("Union payment difference")
        val unionDiff = result.unionReconciliation.receiptDifference
        val unionDiffNegligible = !unionDiff.isZero &&
            unionDiff.abs() <= PostingRuleTable.UNION_NEGLIGIBLE_DIFF_LIMIT &&
            result.unionPaymentDifferencePosted == unionDiff
        val unionPass = unionDiff.isZero || unionDiffNegligible
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_5_UNION_RECEIPT,
                titleKey = "chk_union_diff_title",
                status = if (unionPass) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = unionDiff,
                targetScreen = SourceScreen.UNION,
                messageEn = when {
                    unionDiff.isZero -> "Union receipt matches Bank entry (${fmt(result.unionReconciliation.calculatedUnionReceipt)})."
                    unionDiffNegligible -> "Union difference of ${fmt(unionDiff.abs())} is within ₹5 and accepted in Trade Expenses ('Union payment difference')."
                    else -> "Calculated Union receipt differs from Bank entry by ${fmt(unionDiff.abs())}. Fix: Union Calculation › Bank."
                },
                messageTa = when {
                    unionDiff.isZero -> "ஒன்றிய பில் வரவு வங்கிப் பதிவுடன் ஒத்திசைகிறது (${fmt(result.unionReconciliation.calculatedUnionReceipt)})."
                    unionDiffNegligible -> "ஒன்றிய வரவுக்கும் வங்கிப் பதிவிற்கும் உள்ள ${fmt(unionDiff.abs())} வேறுபாடு ₹5-க்குள் உள்ளதால் வியாபாரச் செலவில் ('ஒன்றிய பில் வேறுபாடு') ஏற்கப்பட்டது."
                    else -> "கணக்கிட்ட ஒன்றிய வரவு வங்கிப் பதிவிலிருந்து ${fmt(unionDiff.abs())} வேறுபடுகிறது. சரிசெய்க: ஒன்றிய கணக்கீடு › வங்கி."
                },
            ),
        )

        // 6. Balance Sheet Liabilities = Assets
        val bsDiff = result.bsLiabilitiesTotal - result.bsAssetsTotal
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_6_BS_BALANCE,
                titleKey = "chk_bs_balance_title",
                status = if (bsDiff.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = bsDiff,
                targetScreen = SourceScreen.STATEMENTS,
                messageEn = if (bsDiff.isZero) {
                    "Balance Sheet agrees (${fmt(result.bsAssetsTotal)})."
                } else {
                    "Balance Sheet Liabilities differ from Assets by ${fmt(bsDiff.abs())}. Fix: Opening / Stock & Manual."
                },
                messageTa = if (bsDiff.isZero) {
                    "இருப்புநிலைக் குறிப்பு சமநிலையில் உள்ளது (${fmt(result.bsAssetsTotal)})."
                } else {
                    "பொறுப்புகள் சொத்துக்களிலிருந்து ${fmt(bsDiff.abs())} வேறுபடுகின்றன. சரிசெய்க: தொடக்கம் / சரக்கு."
                },
            ),
        )

        // 7. Opening data agrees with last year's closing Balance Sheet
        items.add(evaluateCheck7OpeningAgreement(input))

        // 8. ΣB of Sch 6 <= Undivided Profit O/B
        val undividedOb = input.openingBalances
            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .fold(Money.ZERO) { a, i -> a + i.amount }
        val sch6BTotal = result.schedules.getValue(ScheduleId.SCH_6_NET_PROFIT_SHARE).totalB
        val sch6Excess = if (sch6BTotal > undividedOb) sch6BTotal - undividedOb else Money.ZERO
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_8_SCH6_LIMIT,
                titleKey = "chk_sch6_limit_title",
                status = if (sch6Excess.isZero) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = sch6Excess,
                targetScreen = SourceScreen.SCHEDULES,
                messageEn = if (sch6Excess.isZero) {
                    "Schedule 6 divided profit (${fmt(sch6BTotal)}) is within Undivided Profit O/B (${fmt(undividedOb)})."
                } else {
                    "Schedule 6 divided profit exceeds Undivided Profit O/B by ${fmt(sch6Excess)}. Fix: Schedules › Schedule 6."
                },
                messageTa = if (sch6Excess.isZero) {
                    "அட்டவணை 6 பிரித்த இலாபம் (${fmt(sch6BTotal)}) தொடக்க பிரிக்கப்படாத இலாப வரம்பிற்குள் (${fmt(undividedOb)}) உள்ளது."
                } else {
                    "அட்டவணை 6 பிரித்த இலாபம் தொடக்க பிரிக்கப்படாத இலாபத்தை ${fmt(sch6Excess)} மீறுகிறது. சரிசெய்க: அட்டவணை 6."
                },
            ),
        )

        // 9. Negative closing debtors/creditors need explicit user confirmation
        val confirmedMap = input.confirmations
            .filter { it.checkId == CheckIds.CHK_9_NEGATIVE_PARTY }
            .associateBy { it.targetKey }
        val unconfirmedNegatives = (
            result.schedules.getValue(ScheduleId.SCH_4_SUNDRY_CREDITORS).rows +
                result.schedules.getValue(ScheduleId.SCH_5_SUNDRY_DEBTORS).rows
            ).filter { row ->
            row.closingOrTotal.isNegative &&
                confirmedMap[row.headId]?.snapshotSignature != row.closingOrTotal.paise.toString()
        }
        val firstNeg = unconfirmedNegatives.firstOrNull()
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_9_NEGATIVE_PARTY,
                titleKey = "chk_negative_party_title",
                status = if (unconfirmedNegatives.isEmpty()) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                difference = firstNeg?.closingOrTotal?.abs() ?: Money.ZERO,
                targetScreen = SourceScreen.SCHEDULES,
                targetHeadId = firstNeg?.headId,
                targetHeadNameEn = firstNeg?.labelEn,
                targetHeadNameTa = firstNeg?.labelTa,
                requiresConfirmation = firstNeg != null,
                messageEn = if (firstNeg == null) {
                    "No unconfirmed negative debtor/creditor balances."
                } else {
                    "${unconfirmedNegatives.size} negative debtor/creditor balance(s) (e.g. ${firstNeg.labelEn}: ${fmt(firstNeg.closingOrTotal)}) require confirmation."
                },
                messageTa = if (firstNeg == null) {
                    "உறுதிப்படுத்தப்படாத எதிர்மறை வரவேண்டிய / கொடுபட வேண்டிய இருப்புகள் இல்லை."
                } else {
                    "${unconfirmedNegatives.size} எதிர்மறை இருப்புகள் (எ.கா. ${firstNeg.labelTa}: ${fmt(firstNeg.closingOrTotal)}) உறுதிப்படுத்தல் தேவை."
                },
            ),
        )

        // 10. No unmapped head or entry remains
        val headsById = input.heads.associateBy { it.id }
        val unmappedProblems = buildList {
            input.milkPurchases.forEach { mp ->
                if (mp.headId !in headsById || mp.targetCreditorHeadId !in headsById) add("MilkPurchase:${mp.id}")
            }
            input.milkSales.forEach { ms ->
                if (ms.headId !in headsById) add("MilkSale:${ms.id}")
                if (ms.bankHeadId != null) {
                    val bHead = headsById[ms.bankHeadId]
                    if (bHead == null || (bHead.kind != HeadKind.BANK_ACCOUNT && bHead.schedule != ScheduleId.BANK_ACCOUNT)) {
                        add("MilkSaleBank:${ms.id}")
                    }
                }
            }
            input.dayBookEntries.forEach { db ->
                val head = headsById[db.headId]
                if (head == null) add("DayBook:${db.id}")
                if ((db.category == DayBookCategory.R1E_BANK_WITHDRAWN || db.category == DayBookCategory.P2K_BANK_CASH_DEPOSIT) &&
                    head != null && head.kind != HeadKind.BANK_ACCOUNT && head.schedule != ScheduleId.BANK_ACCOUNT
                ) {
                    add("DayBookBank:${db.id}")
                }
                val isOther = db.category == DayBookCategory.R1_OTHER || db.category == DayBookCategory.P2_OTHER
                if (isOther && (db.customTargetSchedule == null || db.customTargetColumn == null)) {
                    add("DayBookOtherUnmapped:${db.id}")
                }
            }
            input.bankEntries.forEach { bk ->
                if (bk.headId !in headsById) add("Bank:${bk.id}")
                if (bk.bankHeadId != null) {
                    val bHead = headsById[bk.bankHeadId]
                    if (bHead == null || (bHead.kind != HeadKind.BANK_ACCOUNT && bHead.schedule != ScheduleId.BANK_ACCOUNT)) {
                        add("BankAccount:${bk.id}")
                    }
                }
                val needsExplicit = bk.category == BankCategory.D_OTHER ||
                    bk.category == BankCategory.C_OTHER ||
                    bk.category == BankCategory.C_PAYMENT_RETURNED_ERROR
                if (needsExplicit && (bk.customTargetSchedule == null || bk.customTargetColumn == null)) {
                    add("BankUnmapped:${bk.id}")
                }
            }
            input.unionLines.forEach { ul ->
                if (ul.headId !in headsById) add("Union:${ul.id}")
                if (ul.category == UnionLineCategory.DED_SPLIT_OTHER) {
                    val den = ul.splitDenominator ?: 0
                    val num = ul.splitNumerator ?: -1
                    if (den <= 0 || num !in 0..den || ul.memberHeadId !in headsById || ul.societyHeadId !in headsById) {
                        add("UnionSplit:${ul.id}")
                    }
                }
                val isOther = ul.category == UnionLineCategory.ADD_OTHER ||
                    ul.category == UnionLineCategory.DED_DUES_OTHER ||
                    ul.category == UnionLineCategory.DED_TRADE_OTHER ||
                    ul.category == UnionLineCategory.DED_PURCHASE_OTHER
                if (isOther && (ul.customTargetSchedule == null || ul.customTargetColumn == null)) {
                    add("UnionOtherUnmapped:${ul.id}")
                }
            }
            unmappedRetainedSch6HeadIds.forEach { hid -> add("Sch6RetainedNoSch7:$hid") }
        }
        items.add(
            ValidationCheckItem(
                checkId = CheckIds.CHK_10_UNMAPPED,
                titleKey = "chk_unmapped_entry_title",
                status = if (unmappedProblems.isEmpty()) CheckStatus.PASS else CheckStatus.FAIL,
                isBlocking = true,
                targetScreen = SourceScreen.DAYBOOK,
                messageEn = if (unmappedProblems.isEmpty()) {
                    "All entries and heads are mapped."
                } else {
                    "${unmappedProblems.size} unmapped entry/head reference(s): ${unmappedProblems.take(3).joinToString()}"
                },
                messageTa = if (unmappedProblems.isEmpty()) {
                    "அனைத்து பதிவுகளும் தலைப்புகளும் சரியாக இணைக்கப்பட்டுள்ளன."
                } else {
                    "${unmappedProblems.size} வகைப்படுத்தப்படாத பதிவுகள் உள்ளன."
                },
            ),
        )

        // Non-blocking warning: missing Tamil/English translations on dynamic heads or society
        val missingTransHeads = input.heads.filter { it.translationMissing || it.nameEn.isBlank() || it.nameTa.isBlank() }
        val socMissing = input.society.nameEn.isBlank() || input.society.nameTa.isBlank()
        if (missingTransHeads.isNotEmpty() || socMissing) {
            items.add(
                ValidationCheckItem(
                    checkId = CheckIds.CHK_WARN_TRANSLATIONS,
                    titleKey = "chk_missing_translation_warn",
                    status = CheckStatus.WARNING,
                    isBlocking = false,
                    targetScreen = SourceScreen.OPENING,
                    targetHeadId = missingTransHeads.firstOrNull()?.id,
                    messageEn = "${missingTransHeads.size + if (socMissing) 1 else 0} item(s) missing Tamil or English translation.",
                    messageTa = "${missingTransHeads.size + if (socMissing) 1 else 0} தலைப்புகளுக்கு தமிழ் அல்லது ஆங்கில மொழிபெயர்ப்பு இல்லை.",
                ),
            )
        }

        return CheckReport(items)
    }

    private fun evaluateCheck7OpeningAgreement(input: AuditInput): ValidationCheckItem {
        fun fmt(m: Money) = IndianNumberFormatter.formatMoney(m)
        fun openSum(kind: OpeningKind): Money =
            input.openingBalances.filter { it.kind == kind }.fold(Money.ZERO) { a, i -> a + i.amount }

        val cashOb = openSum(OpeningKind.CASH_OB)
        val bankOb = openSum(OpeningKind.BANK_OB)
        val fdOb = input.fixedDeposits.fold(Money.ZERO) { a, fd -> a + fd.ob }
        val debtorsOb = openSum(OpeningKind.SCH5_DEBTOR_OB)
        val incomeRecOb = openSum(OpeningKind.SCH3_LAST_YEAR_DUE_C)
        val stockOb = input.stockItems.filter { it.isOpening }.fold(Money.ZERO) { a, s -> a + s.value }
        val faOb = openSum(OpeningKind.FIXED_ASSETS_OB)
        val furnOb = openSum(OpeningKind.FURNITURES_OB)
        val shareInvOb = openSum(OpeningKind.SHARE_INVESTMENT_OB)
        val accLossOb = openSum(OpeningKind.ACCUMULATED_LOSS_OB)

        val scOb = openSum(OpeningKind.SHARE_CAPITAL_OB)
        val resOb = openSum(OpeningKind.SCH7_RESERVE_OB)
        val sch6PayOb = openSum(OpeningKind.SCH6_PAYABLE_OB)
        val unionLyCreditors = PostingRuleTable.resolveUnionSectionSch4AmountsByHead(
            input,
            com.mpcs.audit.core.model.domain.UnionSection.LAST_YEAR,
        ).values.fold(Money.ZERO) { a, m -> a + m }
        val creditorsOb = openSum(OpeningKind.SCH4_CREDITOR_OB) + unionLyCreditors
        val outExpOb = openSum(OpeningKind.SCH1_LAST_YEAR_DUE_C) + openSum(OpeningKind.SCH2_LAST_YEAR_DUE_C)
        val provOb = openSum(OpeningKind.PROVISIONS_OB)
        val nonStatResOb = openSum(OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB)
        val otherLiabOb = openSum(OpeningKind.OTHER_LIABILITIES_OB)
        val undividedProfitOb = openSum(OpeningKind.UNDIVIDED_PROFIT_OB)

        val openingAssets = cashOb + bankOb + fdOb + shareInvOb + debtorsOb + incomeRecOb + stockOb + faOb + furnOb + accLossOb
        val openingLiabilities = scOb + resOb + sch6PayOb + creditorsOb + outExpOb + provOb + nonStatResOb + otherLiabOb + undividedProfitOb
        val internalDiff = openingLiabilities - openingAssets

        if (!internalDiff.isZero) {
            return ValidationCheckItem(
                checkId = CheckIds.CHK_7_OPENING_AGREE,
                titleKey = "chk_opening_agree_title",
                status = CheckStatus.FAIL,
                isBlocking = true,
                difference = internalDiff,
                targetScreen = SourceScreen.OPENING,
                messageEn = "Opening Liabilities differ from Opening Assets by ${fmt(internalDiff.abs())}. Fix: Opening Data.",
                messageTa = "தொடக்கப் பொறுப்புகள் தொடக்கச் சொத்துக்களிலிருந்து ${fmt(internalDiff.abs())} வேறுபடுகின்றன. சரிசெய்க: தொடக்கத் தரவு.",
            )
        }

        val priorLiabLines = input.priorYearStatements.filter { it.statementType == PriorStatementType.BS_LIABILITIES }
        val priorAssetLines = input.priorYearStatements.filter { it.statementType == PriorStatementType.BS_ASSETS }
        if (priorLiabLines.isEmpty() && priorAssetLines.isEmpty()) {
            return ValidationCheckItem(
                checkId = CheckIds.CHK_7_OPENING_AGREE,
                titleKey = "chk_opening_agree_title",
                status = CheckStatus.PASS,
                isBlocking = true,
                targetScreen = SourceScreen.OPENING,
                messageEn = "Opening Assets equal Opening Liabilities (${fmt(openingAssets)}).",
                messageTa = "தொடக்கச் சொத்துக்களும் பொறுப்புகளும் சமமாக உள்ளன (${fmt(openingAssets)}).",
            )
        }

        fun sumPrior(lines: List<com.mpcs.audit.core.model.domain.PriorYearStatementLine>, exactKey: String? = null, prefix: String? = null): Money =
            lines.filter {
                (exactKey != null && it.lineKey == exactKey) ||
                    (prefix != null && it.lineKey.startsWith(prefix))
            }.fold(Money.ZERO) { a, l -> a + l.amount }

        val priorSc = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_SHARE_CAPITAL)
        val priorRes = sumPrior(priorLiabLines, prefix = StatementLineKeys.BS_LIAB_RESERVE_PREFIX)
        val priorSch6Pay = sumPrior(priorLiabLines, prefix = StatementLineKeys.BS_LIAB_NET_PROFIT_SHARE_PREFIX)
        val priorCred = sumPrior(priorLiabLines, prefix = StatementLineKeys.BS_LIAB_CREDITOR_PREFIX)
        val priorOutExp = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_OUTSTANDING_EXPENSES)
        val priorProv = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_PROVISIONS)
        val priorNonStatRes = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES)
        val priorOtherLiab = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_OTHER_LIABILITIES)
        val priorUpEarlier = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_UNDIVIDED_PROFIT_EARLIER)
        val priorNetProfit = sumPrior(priorLiabLines, exactKey = StatementLineKeys.BS_LIAB_NET_PROFIT_YEAR)

        val priorCash = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_CASH_IN_HAND)
        val priorBank = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_CASH_AT_BANK) +
            sumPrior(priorAssetLines, prefix = StatementLineKeys.BS_ASSET_BANK_PREFIX)
        val priorFd = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_FIXED_DEPOSITS)
        val priorShareInv = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_SHARE_INVESTMENTS)
        val priorDebt = sumPrior(priorAssetLines, prefix = StatementLineKeys.BS_ASSET_DEBTOR_PREFIX)
        val priorIncRec = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_INCOME_RECEIVABLE)
        val priorStock = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_CLOSING_STOCK)
        val priorFa = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_FIXED_ASSETS_NET)
        val priorFurn = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_FURNITURES_NET)
        val priorAccLoss = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_ACCUMULATED_LOSS)
        val priorNetLoss = sumPrior(priorAssetLines, exactKey = StatementLineKeys.BS_ASSET_NET_LOSS_YEAR)

        val categoryDiffs = listOf(
            "Cash" to (cashOb - priorCash),
            "Bank" to (bankOb - priorBank),
            "Fixed Deposits" to (fdOb - priorFd),
            "Share Invested in Institutions" to (shareInvOb - priorShareInv),
            "Sundry Debtors" to (debtorsOb - priorDebt),
            "Income Receivable" to (incomeRecOb - priorIncRec),
            "Opening Stock" to (stockOb - priorStock),
            "Fixed Assets" to (faOb - priorFa),
            "Furnitures" to (furnOb - priorFurn),
            "Share Capital" to (scOb - priorSc),
            "Reserves & Funds" to (resOb - priorRes),
            "Net Profit Share Payable" to (sch6PayOb - priorSch6Pay),
            "Sundry Creditors" to (creditorsOb - priorCred),
            "Outstanding Expenses" to (outExpOb - priorOutExp),
            "Provisions" to (provOb - priorProv),
            "Non-Statutory Reserves" to (nonStatResOb - priorNonStatRes),
            "Other Liabilities" to (otherLiabOb - priorOtherLiab),
        ).toMutableList()

        // Equity / Accumulated Loss comparison honors netPriorProfitAndLossOnCarryForward (Requirement #5)
        if (input.year.assumptions.netPriorProfitAndLossOnCarryForward) {
            val openingNetEquity = undividedProfitOb - accLossOb
            val priorNetEquity = (priorUpEarlier + priorNetProfit) - (priorAccLoss + priorNetLoss)
            categoryDiffs.add("Net Equity (Undivided Profit / Loss)" to (openingNetEquity - priorNetEquity))
        } else {
            val priorProfitTotal = priorUpEarlier + priorNetProfit
            val priorLossTotal = priorAccLoss + priorNetLoss
            categoryDiffs.add("Undivided Profit O/B" to (undividedProfitOb - priorProfitTotal))
            categoryDiffs.add("Accumulated Loss O/B" to (accLossOb - priorLossTotal))
        }

        val mismatches = categoryDiffs.filter { !it.second.isZero }
        val maxAbsDiff = mismatches.maxOfOrNull { it.second.abs() } ?: Money.ZERO
        return ValidationCheckItem(
            checkId = CheckIds.CHK_7_OPENING_AGREE,
            titleKey = "chk_opening_agree_title",
            status = if (mismatches.isEmpty()) CheckStatus.PASS else CheckStatus.FAIL,
            isBlocking = true,
            difference = maxAbsDiff,
            targetScreen = SourceScreen.OPENING,
            messageEn = if (mismatches.isEmpty()) {
                "Opening balances agree with last year's closing Balance Sheet."
            } else {
                "Opening mismatch vs prior BS in: ${mismatches.joinToString { "${it.first} (${fmt(it.second)})" }}."
            },
            messageTa = if (mismatches.isEmpty()) {
                "தொடக்க இருப்புகள் கடந்த ஆண்டு இறுதி இருப்புநிலையுடன் ஒத்திசைகின்றன."
            } else {
                "கடந்த ஆண்டு இருப்புநிலையுடன் தொடக்க இருப்பு வேறுபடுகிறது: ${mismatches.joinToString { it.first }}."
            },
        )
    }
}

