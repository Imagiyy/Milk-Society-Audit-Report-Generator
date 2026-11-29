package com.mpcs.audit.core.engine

import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditResult

/**
 * Pure-Kotlin accounting computation entry point (no Android dependencies).
 *
 * `compute(input)` is deterministic and side-effect free:
 * 1. Expand entries into [com.mpcs.audit.core.model.domain.PostingLine]s via [PostingRuleTable].
 * 2. Aggregate Schedules 1–8 and compute Union 3-section reconciliation.
 * 3. Derive R&C, Trading, P&L, and Balance Sheet from Schedules & PostingLines.
 * 4. Run all 10 blocking validation checks + non-blocking translation warning.
 */
object AuditEngine {
    fun compute(input: AuditInput): AuditResult {
        val postingLines = PostingRuleTable.expand(input)
        val built = ScheduleBuilder.buildAll(input, postingLines)
        return StatementBuilder.buildStatements(input, postingLines, built)
    }
}

