package com.mpcs.audit.core.model.domain

import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget

/**
 * Resolves Opening Balance sub-headings per schedule by unifying all society heads in the
 * target schedule with heads referenced by current-year entries across every category
 * (Milk, Day Book, Bank, Union, Schedules 1–8, and Stock).
 */
object OpeningSubHeadCatalog {

    private fun sysId(input: AuditInput, systemKey: String): String? =
        input.heads.firstOrNull { it.systemKey == systemKey }?.id

    /**
     * Returns all [Head.id]s used in current-year transactions/inputs whose posting target belongs
     * to [schedule].
     */
    fun activeCurrentYearHeadIds(input: AuditInput, schedule: ScheduleId): Set<String> {
        val out = linkedSetOf<String>()
        val headsById = input.heads.associateBy { it.id }

        input.milkPurchases.forEach { mp ->
            if (schedule == ScheduleId.MILK_PURCHASE) out.add(mp.headId)
            if (schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) out.add(mp.targetCreditorHeadId)
        }

        input.milkSales.forEach { ms ->
            if (schedule == ScheduleId.MILK_SALE) out.add(ms.headId)
            when (ms.saleType) {
                MilkSaleType.UNION_COW, MilkSaleType.UNION_BUFFALO -> {
                    if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS) {
                        sysId(input, SystemHeadKeys.SCH5_UNION_MILK_SALES)?.let(out::add)
                    }
                }
                MilkSaleType.STAFF_FREE -> {
                    if (schedule == ScheduleId.SCH_2_EC_EXPENSES) {
                        sysId(input, SystemHeadKeys.SCH2_FREE_MILK_EMPLOYEES)?.let(out::add)
                    }
                }
                MilkSaleType.OTHER -> {
                    when (ms.customCounterTarget) {
                        MilkSaleCounterTarget.DEBTOR_SCH5 -> if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS) ms.customCounterHeadId?.let(out::add)
                        MilkSaleCounterTarget.EXPENSE_SCH2 -> if (schedule == ScheduleId.SCH_2_EC_EXPENSES) ms.customCounterHeadId?.let(out::add)
                        MilkSaleCounterTarget.BANK_CREDIT -> if (schedule == ScheduleId.BANK_ACCOUNT) {
                            (ms.bankHeadId ?: sysId(input, SystemHeadKeys.BANK_PRIMARY))?.let(out::add)
                        }
                        else -> {}
                    }
                }
                MilkSaleType.LOCAL -> {}
            }
        }

        input.dayBookEntries.forEach { db ->
            val targetSched = when (db.category) {
                DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, DayBookCategory.P2G_SHARE_CAPITAL_RETURNED -> ScheduleId.SHARE_CAPITAL
                DayBookCategory.R1B_DIRECT_INCOME_MISC -> ScheduleId.SCH_3_MISC_INCOME
                DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID -> ScheduleId.SCH_5_SUNDRY_DEBTORS
                DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID -> ScheduleId.SCH_4_SUNDRY_CREDITORS
                DayBookCategory.P2A_TRADE_EXPENSE -> ScheduleId.SCH_1_TRADING_EXPENSES
                DayBookCategory.P2B_EC_EXPENSE -> ScheduleId.SCH_2_EC_EXPENSES
                DayBookCategory.P2F_NET_PROFIT_SHARE_PAID -> ScheduleId.SCH_6_NET_PROFIT_SHARE
                DayBookCategory.P2I_FUNDS_UTILISED -> ScheduleId.SCH_7_RESERVES_FUNDS
                DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> ScheduleId.FIXED_ASSETS
                DayBookCategory.R1E_BANK_WITHDRAWN, DayBookCategory.P2K_BANK_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
                DayBookCategory.P2L_FURNITURE_PURCHASED -> ScheduleId.FURNITURES
                DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> ScheduleId.SHARE_INVESTMENTS
                DayBookCategory.R1_OTHER, DayBookCategory.P2_OTHER -> db.customTargetSchedule ?: headsById[db.headId]?.schedule
            }
            if (targetSched == schedule) out.add(db.headId)
        }

        input.bankEntries.forEach { bk ->
            if (schedule == ScheduleId.BANK_ACCOUNT) {
                (bk.bankHeadId ?: sysId(input, SystemHeadKeys.BANK_PRIMARY))?.let(out::add)
            }
            when (bk.category) {
                BankCategory.D_BANK_COMMISSION -> {
                    if (schedule == ScheduleId.SCH_2_EC_EXPENSES) {
                        sysId(input, SystemHeadKeys.SCH2_BANK_COMMISSION)?.let(out::add)
                        out.add(bk.headId)
                    }
                }
                BankCategory.C_MISC_INCOME -> if (schedule == ScheduleId.SCH_3_MISC_INCOME) out.add(bk.headId)
                BankCategory.C_UNION_BILL_PAYMENT -> {
                    if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS) {
                        sysId(input, SystemHeadKeys.SCH5_UNION_MILK_SALES)?.let(out::add)
                    }
                }
                BankCategory.D_OTHER, BankCategory.C_OTHER, BankCategory.C_PAYMENT_RETURNED_ERROR -> {
                    if (bk.customTargetSchedule == schedule) out.add(bk.headId)
                }
                BankCategory.D_CASH_WITHDRAWN, BankCategory.C_CASH_DEPOSIT -> {}
            }
        }

        input.unionLines.forEach { ul ->
            when (ul.category) {
                UnionLineCategory.DED_PURCHASE_CATTLE_FEED,
                UnionLineCategory.DED_PURCHASE_BY_PRODUCTS,
                UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE,
                UnionLineCategory.DED_PURCHASE_SEMEN,
                UnionLineCategory.DED_DUES_TDS_Q,
                UnionLineCategory.DED_DUES_NLM_INSURANCE,
                UnionLineCategory.DED_DUES_KALAIGNAR_FUND,
                -> if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) {
                    out.add(ul.headId)
                }

                UnionLineCategory.DED_PURCHASE_OTHER,
                UnionLineCategory.DED_DUES_OTHER,
                UnionLineCategory.DED_TRADE_OTHER,
                UnionLineCategory.ADD_OTHER,
                -> {
                    val target = ul.customTargetSchedule ?: when (ul.category) {
                        UnionLineCategory.DED_TRADE_OTHER -> ScheduleId.SCH_1_TRADING_EXPENSES
                        UnionLineCategory.ADD_OTHER -> ScheduleId.SCH_3_MISC_INCOME
                        else -> ScheduleId.SCH_5_SUNDRY_DEBTORS
                    }
                    val resolvedId = ul.customTargetHeadId ?: ul.headId
                    if (target == schedule) out.add(resolvedId)
                    if ((ul.category == UnionLineCategory.DED_PURCHASE_OTHER || ul.category == UnionLineCategory.DED_DUES_OTHER) &&
                        schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS
                    ) {
                        out.add(resolvedId)
                    }
                }

                UnionLineCategory.DED_TRADE_FLAG_DAY,
                UnionLineCategory.DED_TRADE_LN2,
                UnionLineCategory.DED_TRADE_MPCS_INCENTIVE,
                -> if (schedule == ScheduleId.SCH_1_TRADING_EXPENSES) out.add(ul.headId)

                UnionLineCategory.DED_SPLIT_ANNA_FUND -> {
                    if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) {
                        sysId(input, SystemHeadKeys.SCH5_ANNA_FUND_MEMBER)?.let(out::add)
                    }
                    if (schedule == ScheduleId.SCH_2_EC_EXPENSES) sysId(input, SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY)?.let(out::add)
                }
                UnionLineCategory.DED_SPLIT_EX_GRATIA -> {
                    if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) {
                        sysId(input, SystemHeadKeys.SCH5_EX_GRATIA_MEMBER)?.let(out::add)
                    }
                    if (schedule == ScheduleId.SCH_2_EC_EXPENSES) sysId(input, SystemHeadKeys.SCH2_EX_GRATIA_SOCIETY)?.let(out::add)
                }
                UnionLineCategory.DED_SPLIT_OTHER -> {
                    if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) {
                        (ul.memberHeadId ?: ul.headId).let(out::add)
                    }
                    if (schedule == ScheduleId.SCH_2_EC_EXPENSES) ul.societyHeadId?.let(out::add)
                }

                UnionLineCategory.ADD_BMC_HONORARIUM -> {
                    if (schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS) {
                        sysId(input, SystemHeadKeys.SCH4_BMC_HONORARIUM)?.let(out::add)
                        out.add(ul.headId)
                    }
                }
            }
        }

        input.scheduleInputs.forEach { si ->
            if (si.schedule == schedule) out.add(si.headId)
        }

        if (schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE) {
            input.schedule6Rows.forEach { out.add(it.headId) }
        }

        if (schedule == ScheduleId.SCH_8_FIXED_DEPOSITS) {
            input.fixedDeposits.forEach { out.add(it.headId) }
        }

        input.stockItems.filter { !it.isOpening }.forEach { st ->
            if (schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || headsById[st.headId]?.schedule == schedule) {
                out.add(st.headId)
            }
        }

        return out
    }

    /**
     * Returns all candidate [Head]s for [schedule], unifying [Head.schedule] matches and
     * current-year category heads targeting [schedule], sorted cleanly with current-year active
     * sub-headings and key schedule anchors first.
     */
    fun headsForSchedule(input: AuditInput, schedule: ScheduleId): List<Head> {
        val activeIds = activeCurrentYearHeadIds(input, schedule)
        val combined = input.heads.filter { it.schedule == schedule || it.id in activeIds }.distinctBy { it.id }
        return combined.sortedWith(
            compareByDescending<Head> {
                it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES ||
                    it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE
            }
                .thenByDescending { schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE && it.retainedOrPayable != Sch6HeadType.RETAINED }
                .thenByDescending { it.id in activeIds }
                .thenBy { it.sortOrder }
                .thenBy { it.nameEn },
        )
    }

    /**
     * Collects unique non-empty Notes from current-year Day Book / Bank entries targeting
     * [schedule] that are not already present as a [Head] name in [schedule].
     */
    fun currentYearNotesForSchedule(input: AuditInput, schedule: ScheduleId): List<String> {
        val existingNames = input.heads
            .filter { it.schedule == schedule }
            .flatMap { listOf(it.nameEn.trim().lowercase(), it.nameTa.trim().lowercase()) }
            .filter { it.isNotEmpty() }
            .toSet()

        val notes = linkedSetOf<String>()
        input.dayBookEntries.forEach { db ->
            val targetSched = when (db.category) {
                DayBookCategory.P2_OTHER, DayBookCategory.R1_OTHER -> db.customTargetSchedule
                DayBookCategory.P2A_TRADE_EXPENSE -> ScheduleId.SCH_1_TRADING_EXPENSES
                DayBookCategory.P2B_EC_EXPENSE -> ScheduleId.SCH_2_EC_EXPENSES
                DayBookCategory.R1B_DIRECT_INCOME_MISC -> ScheduleId.SCH_3_MISC_INCOME
                DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID -> ScheduleId.SCH_4_SUNDRY_CREDITORS
                DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID -> ScheduleId.SCH_5_SUNDRY_DEBTORS
                DayBookCategory.P2F_NET_PROFIT_SHARE_PAID -> ScheduleId.SCH_6_NET_PROFIT_SHARE
                DayBookCategory.P2I_FUNDS_UTILISED -> ScheduleId.SCH_7_RESERVES_FUNDS
                DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> ScheduleId.FIXED_ASSETS
                DayBookCategory.R1E_BANK_WITHDRAWN, DayBookCategory.P2K_BANK_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
                DayBookCategory.P2L_FURNITURE_PURCHASED -> ScheduleId.FURNITURES
                DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> ScheduleId.SHARE_INVESTMENTS
                DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, DayBookCategory.P2G_SHARE_CAPITAL_RETURNED -> ScheduleId.SHARE_CAPITAL
            }
            val clean = db.note.trim()
            if (targetSched == schedule && clean.isNotEmpty() && clean.lowercase() !in existingNames) {
                notes.add(clean)
            }
        }
        input.bankEntries.forEach { bk ->
            val targetSched = when (bk.category) {
                BankCategory.D_BANK_COMMISSION -> ScheduleId.SCH_2_EC_EXPENSES
                BankCategory.C_MISC_INCOME -> ScheduleId.SCH_3_MISC_INCOME
                BankCategory.D_OTHER, BankCategory.C_OTHER, BankCategory.C_PAYMENT_RETURNED_ERROR -> bk.customTargetSchedule
                else -> null
            }
            val clean = bk.note.trim()
            if (targetSched == schedule && clean.isNotEmpty() && clean.lowercase() !in existingNames) {
                notes.add(clean)
            }
        }
        return notes.toList()
    }
}

