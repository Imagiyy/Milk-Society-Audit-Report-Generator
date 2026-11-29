package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.Money
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.system.measureNanoTime

/**
 * Large-dataset performance benchmark verifying NFR (< 300ms typical; stress-tested at 2,000+ rows on JVM).
 */
class PerformanceBenchmarkTest {

    @Test
    fun `recompute of 2000-row dataset completes well within performance budget on JVM`() {
        val base = Tpd728GoldenDataset.buildInput()
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(base.society.id, key)

        val extraDayBook = (1..1_500).map { i ->
            if (i % 2 == 0) {
                DayBookEntry("db-perf-p-$i", base.year.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money(1_00L))
            } else {
                DayBookEntry("db-perf-r-$i", base.year.id, DayBookPart.RECEIPT, DayBookCategory.R1B_DIRECT_INCOME_MISC, h(SystemHeadKeys.SCH3_ADMISSION_FEES), amount = Money(1_20L))
            }
        }
        val extraBank = (1..300).map { i ->
            if (i % 2 == 0) {
                BankEntry("bk-perf-c-$i", base.year.id, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money(50L))
            } else {
                BankEntry("bk-perf-d-$i", base.year.id, BankSide.DEBIT, BankCategory.D_BANK_COMMISSION, h(SystemHeadKeys.SCH2_BANK_COMMISSION), amount = Money(25L))
            }
        }
        val extraUnion = (1..200).map { i ->
            UnionLine("ul-perf-$i", base.year.id, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_TRADE_LN2, h(SystemHeadKeys.SCH1_LN2), Money(10L))
        }

        val largeInput = base.copy(
            dayBookEntries = base.dayBookEntries + extraDayBook,
            bankEntries = base.bankEntries + extraBank,
            unionLines = base.unionLines + extraUnion,
        )
        val totalRows = largeInput.openingBalances.size +
            largeInput.milkPurchases.size +
            largeInput.milkSales.size +
            largeInput.dayBookEntries.size +
            largeInput.bankEntries.size +
            largeInput.unionLines.size +
            largeInput.scheduleInputs.size +
            largeInput.schedule6Rows.size +
            largeInput.stockItems.size +
            largeInput.fixedDeposits.size
        assertTrue(totalRows >= 2_000, "Expected >=2000 input rows, got $totalRows")

        // Warmup JIT
        repeat(3) { AuditEngine.compute(largeInput) }

        val samplesMs = (1..10).map {
            val nanos = measureNanoTime {
                val res = AuditEngine.compute(largeInput)
                assertTrue(res.postingLines.isNotEmpty())
            }
            nanos / 1_000_000.0
        }.sorted()

        val medianMs = samplesMs[samplesMs.size / 2]
        val p95Ms = samplesMs[9]
        println("JVM 2000-row AuditEngine Benchmark: rows=$totalRows, minMs=${"%.2f".format(samplesMs.first())}, medianMs=${"%.2f".format(medianMs)}, p95Ms=${"%.2f".format(p95Ms)}")
        assertTrue(medianMs < 300.0, "Expected median recompute < 300ms on $totalRows rows, got $medianMs ms")
    }
}
