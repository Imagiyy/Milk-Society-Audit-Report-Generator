package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.types.Money

data class AutoPostedRow(
    val id: String,
    val sourceScreenLabelEn: String,
    val sourceScreenLabelTa: String,
    val headNameEn: String,
    val headNameTa: String,
    val amount: Money,
    val tracePostingLineIds: List<String>,
    val bankHeadId: String? = null,
)

object AutoEntryExtractor {

    fun extractAutoDayBookRows(
        input: AuditInput,
        result: AuditResult,
        isReceipt: Boolean,
    ): List<AutoPostedRow> {
        val targetArea = if (isReceipt) PostingTargetArea.DAYBOOK_RECEIPT else PostingTargetArea.DAYBOOK_PAYMENT
        val manualIds = input.dayBookEntries.map { it.id }.toSet()
        val headsById = input.heads.associateBy { it.id }

        return result.postingLines
            .filter { it.targetArea == targetArea && it.sourceEntryId !in manualIds }
            .map { line ->
                val head = line.headId?.let { headsById[it] }
                val (srcEn, srcTa) = when {
                    line.ruleId.startsWith("MILK_SALE") -> "Auto from Milk Sales" to "பால் விற்பனையிலிருந்து தானியங்கி"
                    line.ruleId.startsWith("BANK_") -> "Auto from Bank" to "வங்கியிலிருந்து தானியங்கி"
                    line.ruleId.startsWith("SCH8_") -> "Auto from Schedule 8 (FD)" to "அட்டவணை 8-லிருந்து தானியங்கி"
                    else -> "Auto" to "தானியங்கி"
                }
                val (hEn, hTa) = when (line.ruleId) {
                    "BANK_D_CASH_WITHDRAWN" -> "Cash withdrawn from Bank" to "வங்கியிலிருந்து எடுத்த ரொக்கம்"
                    "BANK_C_CASH_DEPOSIT" -> "Cash deposited in Bank" to "வங்கியில் செலுத்திய ரொக்கம்"
                    "SCH8_FD_MATURED" -> "Fixed Deposit matured" to "நிரந்தர வைப்பு முதிர்வு"
                    "SCH8_FD_PLACED" -> "Fixed Deposit placed" to "நிரந்தர வைப்பு செலுத்தியது"
                    else -> (head?.nameEn ?: line.sourceDescriptionEn) to (head?.nameTa ?: line.sourceDescriptionTa)
                }
                AutoPostedRow(
                    id = line.id,
                    sourceScreenLabelEn = srcEn,
                    sourceScreenLabelTa = srcTa,
                    headNameEn = hEn,
                    headNameTa = hTa,
                    amount = line.signedAmount,
                    tracePostingLineIds = listOf(line.id),
                )
            }
    }

    /**
     * Returns auto-posted Bank Debit/Credit rows originating from Day Book (`R1E_BANK_WITHDRAWN` ->
     * Bank Debit `D_CASH_WITHDRAWN`, `P2K_BANK_CASH_DEPOSIT` -> Bank Credit `C_CASH_DEPOSIT`) or
     * Milk Sales (`MILK_SALE_OTHER_BANK`), filtered for a specific [bankHeadId] when non-null.
     */
    fun extractAutoBankRows(
        input: AuditInput,
        result: AuditResult,
        isDebit: Boolean,
        bankHeadId: String? = null,
    ): List<AutoPostedRow> {
        val targetArea = if (isDebit) PostingTargetArea.BANK_DEBIT_TOTAL else PostingTargetArea.BANK_CREDIT_TOTAL
        val manualIds = input.bankEntries.map { it.id }.toSet()
        val headsById = input.heads.associateBy { it.id }
        val defaultBankId = PostingRuleTable.resolveDefaultBankHeadId(input)

        return result.postingLines
            .filter { line ->
                if (line.targetArea != targetArea || line.sourceEntryId in manualIds) return@filter false
                val resolvedBank = line.bankHeadId?.takeIf { it.isNotBlank() } ?: defaultBankId
                bankHeadId == null || resolvedBank == bankHeadId
            }
            .map { line ->
                val resolvedBank = line.bankHeadId?.takeIf { it.isNotBlank() } ?: defaultBankId
                val bankHead = headsById[resolvedBank]
                val saleHead = line.headId?.let { headsById[it] }
                val (srcEn, srcTa) = when {
                    line.ruleId.startsWith("DB_") -> "Auto from Day Book" to "நாள் புத்தகத்திலிருந்து தானியங்கி"
                    line.ruleId.startsWith("MILK_SALE") -> "Auto from Milk Sales" to "பால் விற்பனையிலிருந்து தானியங்கி"
                    else -> "Auto" to "தானியங்கி"
                }
                val (hEn, hTa) = when (line.ruleId) {
                    "DB_1E_BANK_WITHDRAWN" -> {
                        val bEn = bankHead?.nameEn?.let { " ($it)" }.orEmpty()
                        val bTa = bankHead?.nameTa?.let { " ($it)" }.orEmpty()
                        "Cash withdrawn$bEn" to "ரொக்கம் எடுத்தது$bTa"
                    }
                    "DB_2K_BANK_CASH_DEPOSIT" -> {
                        val bEn = bankHead?.nameEn?.let { " ($it)" }.orEmpty()
                        val bTa = bankHead?.nameTa?.let { " ($it)" }.orEmpty()
                        "Cash deposit$bEn" to "ரொக்கம் செலுத்தியது$bTa"
                    }
                    else -> (saleHead?.nameEn ?: line.sourceDescriptionEn) to (saleHead?.nameTa ?: line.sourceDescriptionTa)
                }
                AutoPostedRow(
                    id = line.id,
                    sourceScreenLabelEn = srcEn,
                    sourceScreenLabelTa = srcTa,
                    headNameEn = hEn,
                    headNameTa = hTa,
                    amount = line.signedAmount,
                    tracePostingLineIds = listOf(line.id),
                    bankHeadId = resolvedBank,
                )
            }
    }
}

