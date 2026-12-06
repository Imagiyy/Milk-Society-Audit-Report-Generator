package com.mpcs.audit.core.usecases.rules

import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.port.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Pure-Kotlin business rules that run identically on Android (backed by Room)
 * and Desktop (backed by SQLite-JDBC).
 *
 * No Android imports. No Hilt. Depends only on [AuditStoragePort] and [AuditEngine].
 */
class AuditRulesEngine(private val storage: AuditStoragePort) {

    fun observeLiveAuditState(yearId: String): Flow<LiveAuditState?> =
        storage.observeAuditInput(yearId).map { input ->
            input?.let {
                val result = AuditEngine.compute(it)
                LiveAuditState(input = it, result = result, isRecalculating = false)
            }
        }

    suspend fun closeYear(yearId: String): CloseYearResult {
        val input = storage.getAuditInput(yearId)
            ?: return CloseYearResult.NotFound
        val year = storage.getYear(yearId)
            ?: return CloseYearResult.NotFound
        if (year.status == AuditYearStatus.CLOSED) return CloseYearResult.AlreadyClosed

        val result = AuditEngine.compute(input)
        val blockingFailures = result.checkReport.items.filter {
            it.isBlocking && it.status == CheckStatus.FAIL
        }
        if (blockingFailures.isNotEmpty()) {
            return CloseYearResult.BlockedByChecks(blockingFailures.map { it.checkId })
        }
        storage.updateYear(year.copy(status = AuditYearStatus.CLOSED, updatedAtEpochMs = System.currentTimeMillis()))
        return CloseYearResult.Success
    }

    suspend fun carryForwardYear(
        sourceYearId: String,
        newYear: AuditYear,
    ): CarryForwardResult {
        val source = storage.getYear(sourceYearId)
            ?: return CarryForwardResult.SourceNotFound
        if (source.status != AuditYearStatus.CLOSED)
            return CarryForwardResult.SourceNotClosed

        val input = storage.getAuditInput(sourceYearId)
            ?: return CarryForwardResult.SourceNotFound
        val result = AuditEngine.compute(input)

        storage.insertYear(
            newYear.copy(carriedForwardFromYearId = sourceYearId)
        )

        var order = 1
        result.bsLiabilities.forEach { line ->
            storage.savePriorYearLine(
                newYear.id,
                PriorYearStatementLine(
                    id = UUID.randomUUID().toString(),
                    yearId = newYear.id,
                    statementType = PriorStatementType.BS_LIABILITIES,
                    headId = line.headId,
                    lineKey = line.lineKey,
                    labelEn = line.labelEn,
                    labelTa = line.labelTa,
                    sortOrder = order++,
                    amount = line.currentAmount,
                ),
            )
        }
        result.bsAssets.forEach { line ->
            storage.savePriorYearLine(
                newYear.id,
                PriorYearStatementLine(
                    id = UUID.randomUUID().toString(),
                    yearId = newYear.id,
                    statementType = PriorStatementType.BS_ASSETS,
                    headId = line.headId,
                    lineKey = line.lineKey,
                    labelEn = line.labelEn,
                    labelTa = line.labelTa,
                    sortOrder = order++,
                    amount = line.currentAmount,
                ),
            )
        }
        return CarryForwardResult.Success(newYearId = newYear.id)
    }

    suspend fun reopenYear(yearId: String): ReopenResult {
        val year = storage.getYear(yearId) ?: return ReopenResult.NotFound
        if (year.status != AuditYearStatus.CLOSED) return ReopenResult.NotClosed

        val societyYears = storage.getYears(year.societyId)
        val successor = societyYears.firstOrNull { it.carriedForwardFromYearId == yearId }
        if (successor != null && successor.status == AuditYearStatus.CLOSED) {
            return ReopenResult.BlockedBySuccessor(year.label, successor.label)
        }
        storage.updateYear(year.copy(status = AuditYearStatus.DRAFT, updatedAtEpochMs = System.currentTimeMillis()))
        return ReopenResult.Success
    }

    suspend fun createManualHead(societyId: String, head: Head): CreateHeadResult {
        val existing = storage.getHeads(societyId)
        val clash = existing.any { it.schedule == head.schedule && it.nameEn.equals(head.nameEn, ignoreCase = true) }
        if (clash) return CreateHeadResult.Duplicate
        storage.saveHead(head)
        return CreateHeadResult.Success(head.id)
    }

    suspend fun validateSch6Cap(yearId: String): Sch6CapResult {
        val input = storage.getAuditInput(yearId) ?: return Sch6CapResult.NoData
        val obUndividedProfit = input.openingBalances
            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
            .fold(Money.ZERO) { acc, ob -> acc + ob.amount }
        val cap = if (input.year.assumptions.sch6BaseProfitMode == Sch6BaseProfitMode.LOCKED_TO_UNDIVIDED_PROFIT_OB) {
            obUndividedProfit
        } else {
            input.year.sch6BaseOverride ?: obUndividedProfit
        }
        val result = AuditEngine.compute(input)
        val sch6 = result.schedules[ScheduleId.SCH_6_NET_PROFIT_SHARE] ?: return Sch6CapResult.NoData
        val sumB = sch6.totalB
        return if (sumB > obUndividedProfit) {
            Sch6CapResult.Exceeded(excess = sumB - obUndividedProfit, cap = obUndividedProfit)
        } else {
            Sch6CapResult.Ok(sumB, cap)
        }
    }

    suspend fun assertYearEditable(yearId: String) {
        val year = storage.getYear(yearId)
        if (year?.status == AuditYearStatus.CLOSED)
            throw YearLockedException(year.label)
    }

    suspend fun getNegativePartyStatuses(yearId: String): List<NegativePartyStatus> {
        val input = storage.getAuditInput(yearId) ?: return emptyList()
        val result = AuditEngine.compute(input)
        val statuses = mutableListOf<NegativePartyStatus>()
        listOf(ScheduleId.SCH_4_SUNDRY_CREDITORS, ScheduleId.SCH_5_SUNDRY_DEBTORS).forEach { schId ->
            val sch = result.schedules[schId] ?: return@forEach
            sch.rows.filter { it.closingOrTotal < Money.ZERO }.forEach { row ->
                val sig = "${row.headId}:${row.closingOrTotal.paise}"
                val confirmed = input.confirmations.any { c ->
                    c.targetKey == row.headId && c.snapshotSignature == sig
                }
                val invalidated = !confirmed && input.confirmations.any { it.targetKey == row.headId }
                statuses += NegativePartyStatus(
                    headId = row.headId,
                    schedule = schId,
                    labelEn = row.labelEn,
                    labelTa = row.labelTa,
                    closingBalance = row.closingOrTotal,
                    isConfirmedForCurrentAmount = confirmed,
                    wasInvalidatedByAmountChange = invalidated,
                )
            }
        }
        return statuses
    }

    suspend fun deleteHead(societyId: String, headId: String): DeleteHeadResult {
        val years = storage.getYears(societyId)
        val dependants = mutableListOf<String>()
        for (yr in years) {
            val input = storage.getAuditInput(yr.id) ?: continue
            dependants += findHeadDependants(input, headId)
        }
        if (dependants.isNotEmpty()) {
            val head = storage.getHeads(societyId).firstOrNull { it.id == headId }
            return DeleteHeadResult.Blocked(head?.nameEn ?: headId, dependants.distinct())
        }
        storage.deleteHead(headId)
        return DeleteHeadResult.Deleted
    }

    suspend fun diffPreview(sourceYearId: String, targetYearId: String): DiffPreview {
        val sourceInput = storage.getAuditInput(sourceYearId)
        val targetInput = storage.getAuditInput(targetYearId)
        val sourceResult = sourceInput?.let { AuditEngine.compute(it) }
        val targetResult = targetInput?.let { AuditEngine.compute(it) }
        return DiffPreview(
            sourceYearId = sourceYearId,
            targetYearId = targetYearId,
            sourceBalanceSheet = (sourceResult?.bsLiabilities ?: emptyList()) + (sourceResult?.bsAssets ?: emptyList()),
            targetBalanceSheet = (targetResult?.bsLiabilities ?: emptyList()) + (targetResult?.bsAssets ?: emptyList()),
        )
    }

    private fun findHeadDependants(input: AuditInput, headId: String): List<String> {
        val deps = mutableListOf<String>()
        if (input.openingBalances.any { it.headId == headId }) deps += "Opening Balance"
        if (input.milkPurchases.any { it.headId == headId || it.targetCreditorHeadId == headId }) deps += "Milk Purchase"
        if (input.milkSales.any { it.headId == headId || it.customCounterHeadId == headId || it.bankHeadId == headId }) deps += "Milk Sale"
        if (input.dayBookEntries.any { it.headId == headId }) deps += "Day Book"
        if (input.bankEntries.any { it.headId == headId || it.bankHeadId == headId }) deps += "Bank Entry"
        if (input.scheduleInputs.any { it.headId == headId }) deps += "Schedule Input"
        if (input.schedule6Rows.any { it.headId == headId }) deps += "Schedule 6"
        return deps
    }
}

data class LiveAuditState(
    val input: AuditInput,
    val result: AuditResult,
    val isRecalculating: Boolean,
)

data class NegativePartyStatus(
    val headId: String,
    val schedule: ScheduleId,
    val labelEn: String,
    val labelTa: String,
    val closingBalance: Money,
    val isConfirmedForCurrentAmount: Boolean,
    val wasInvalidatedByAmountChange: Boolean,
)

data class DiffPreview(
    val sourceYearId: String,
    val targetYearId: String,
    val sourceBalanceSheet: List<StatementLineResult>,
    val targetBalanceSheet: List<StatementLineResult>,
)

sealed interface CloseYearResult {
    data object Success : CloseYearResult
    data object NotFound : CloseYearResult
    data object AlreadyClosed : CloseYearResult
    data class BlockedByChecks(val failingCheckIds: List<String>) : CloseYearResult
}

sealed interface CarryForwardResult {
    data class Success(val newYearId: String) : CarryForwardResult
    data object SourceNotFound : CarryForwardResult
    data object SourceNotClosed : CarryForwardResult
}

sealed interface ReopenResult {
    data object Success : ReopenResult
    data object NotFound : ReopenResult
    data object NotClosed : ReopenResult
    data class BlockedBySuccessor(val yearLabel: String, val successorLabel: String) : ReopenResult
}

sealed interface CreateHeadResult {
    data class Success(val headId: String) : CreateHeadResult
    data object Duplicate : CreateHeadResult
}

sealed interface DeleteHeadResult {
    data object Deleted : DeleteHeadResult
    data class Blocked(val headNameEn: String, val dependants: List<String>) : DeleteHeadResult
}

sealed interface Sch6CapResult {
    data object NoData : Sch6CapResult
    data class Ok(val sumB: Money, val cap: Money) : Sch6CapResult
    data class Exceeded(val excess: Money, val cap: Money) : Sch6CapResult
}
