package com.mpcs.audit.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SocietyDao {
    @Query("SELECT * FROM societies ORDER BY code ASC")
    fun observeAll(): Flow<List<SocietyEntity>>

    @Query("SELECT * FROM societies WHERE id = :id")
    suspend fun getById(id: String): SocietyEntity?

    @Query("SELECT * FROM societies WHERE normalizedCode = :normalizedCode")
    suspend fun getByNormalizedCode(normalizedCode: String): SocietyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SocietyEntity)

    @Update
    suspend fun update(entity: SocietyEntity)

    @Query("DELETE FROM societies WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppSettingsEntity)
}

@Dao
interface AuditYearDao {
    @Query("SELECT * FROM audit_years WHERE societyId = :societyId ORDER BY endDateIso DESC, label DESC")
    fun observeForSociety(societyId: String): Flow<List<AuditYearEntity>>

    @Query("SELECT * FROM audit_years WHERE id = :yearId")
    suspend fun getById(yearId: String): AuditYearEntity?

    @Query("SELECT * FROM audit_years WHERE id = :yearId")
    fun observeById(yearId: String): Flow<AuditYearEntity?>

    @Query("SELECT * FROM audit_years WHERE societyId = :societyId AND label = :label")
    suspend fun getBySocietyAndLabel(societyId: String, label: String): AuditYearEntity?

    @Query("SELECT * FROM audit_years WHERE societyId = :societyId ORDER BY endDateIso DESC, label DESC")
    suspend fun getForSociety(societyId: String): List<AuditYearEntity>

    @Query("SELECT * FROM audit_years WHERE carriedForwardFromYearId = :sourceYearId LIMIT 1")
    suspend fun getCarriedForwardTarget(sourceYearId: String): AuditYearEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AuditYearEntity)

    @Update
    suspend fun update(entity: AuditYearEntity)

    @Query("DELETE FROM audit_years WHERE id = :yearId")
    suspend fun deleteById(yearId: String)
}

@Dao
interface HeadDao {
    @Query("SELECT * FROM heads WHERE societyId = :societyId ORDER BY schedule ASC, sortOrder ASC, nameEn ASC")
    fun observeForSociety(societyId: String): Flow<List<HeadEntity>>

    @Query("SELECT * FROM heads WHERE societyId = :societyId ORDER BY schedule ASC, sortOrder ASC, nameEn ASC")
    suspend fun getForSociety(societyId: String): List<HeadEntity>

    @Query("SELECT * FROM heads WHERE id = :headId")
    suspend fun getById(headId: String): HeadEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<HeadEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: HeadEntity)

    @Update
    suspend fun update(entity: HeadEntity)

    @Query("DELETE FROM heads WHERE id = :headId")
    suspend fun deleteById(headId: String)

    @Query("SELECT COUNT(*) FROM opening_balances WHERE headId = :headId")
    suspend fun countOpeningDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM milk_purchases WHERE headId = :headId OR targetCreditorHeadId = :headId")
    suspend fun countMilkPurchaseDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM milk_sales WHERE headId = :headId OR customCounterHeadId = :headId OR bankHeadId = :headId")
    suspend fun countMilkSaleDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM day_book_entries WHERE headId = :headId")
    suspend fun countDayBookDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM bank_entries WHERE headId = :headId OR bankHeadId = :headId")
    suspend fun countBankDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM union_lines WHERE headId = :headId OR memberHeadId = :headId OR societyHeadId = :headId OR customTargetHeadId = :headId")
    suspend fun countUnionDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM schedule_inputs WHERE headId = :headId")
    suspend fun countScheduleInputDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM schedule6_rows WHERE headId = :headId")
    suspend fun countSchedule6Deps(headId: String): Int

    @Query("SELECT COUNT(*) FROM stock_items WHERE headId = :headId")
    suspend fun countStockDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM fixed_deposits WHERE headId = :headId")
    suspend fun countFdDeps(headId: String): Int
}

@Dao
interface AuditYearDataDao {
    // Observe flows for live recomputation
    @Query("SELECT * FROM schedule_row_configs WHERE yearId = :yearId")
    fun observeScheduleRowConfigs(yearId: String): Flow<List<ScheduleRowConfigEntity>>

    @Query("SELECT * FROM opening_balances WHERE yearId = :yearId")
    fun observeOpeningBalances(yearId: String): Flow<List<OpeningBalanceEntity>>

    @Query("SELECT * FROM prior_year_statement_lines WHERE yearId = :yearId ORDER BY statementType ASC, sortOrder ASC")
    fun observePriorYearStatements(yearId: String): Flow<List<PriorYearStatementLineEntity>>

    @Query("SELECT * FROM milk_purchases WHERE yearId = :yearId")
    fun observeMilkPurchases(yearId: String): Flow<List<MilkPurchaseEntity>>

    @Query("SELECT * FROM milk_sales WHERE yearId = :yearId")
    fun observeMilkSales(yearId: String): Flow<List<MilkSaleEntity>>

    @Query("SELECT * FROM day_book_entries WHERE yearId = :yearId")
    fun observeDayBookEntries(yearId: String): Flow<List<DayBookEntryEntity>>

    @Query("SELECT * FROM bank_entries WHERE yearId = :yearId")
    fun observeBankEntries(yearId: String): Flow<List<BankEntryEntity>>

    @Query("SELECT * FROM union_calc_configs WHERE yearId = :yearId")
    fun observeUnionCalcConfig(yearId: String): Flow<UnionCalcConfigEntity?>

    @Query("SELECT * FROM union_lines WHERE yearId = :yearId")
    fun observeUnionLines(yearId: String): Flow<List<UnionLineEntity>>

    @Query("SELECT * FROM schedule_inputs WHERE yearId = :yearId")
    fun observeScheduleInputs(yearId: String): Flow<List<ScheduleInputEntity>>

    @Query("SELECT * FROM schedule6_rows WHERE yearId = :yearId")
    fun observeSchedule6Rows(yearId: String): Flow<List<Schedule6RowEntity>>

    @Query("SELECT * FROM stock_items WHERE yearId = :yearId")
    fun observeStockItems(yearId: String): Flow<List<StockItemEntity>>

    @Query("SELECT * FROM fixed_deposits WHERE yearId = :yearId")
    fun observeFixedDeposits(yearId: String): Flow<List<FixedDepositEntity>>

    @Query("SELECT * FROM manual_adjustments WHERE yearId = :yearId")
    fun observeManualAdjustments(yearId: String): Flow<ManualAdjustmentsEntity?>

    @Query("SELECT * FROM validation_confirmations WHERE yearId = :yearId")
    fun observeConfirmations(yearId: String): Flow<List<ValidationConfirmationEntity>>

    // Direct queries & mutations
    @Query("SELECT * FROM schedule_row_configs WHERE yearId = :yearId")
    suspend fun getScheduleRowConfigs(yearId: String): List<ScheduleRowConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleRowConfigs(items: List<ScheduleRowConfigEntity>)

    @Query("DELETE FROM schedule_row_configs WHERE yearId = :yearId")
    suspend fun deleteScheduleRowConfigsForYear(yearId: String)

    @Query("SELECT * FROM opening_balances WHERE yearId = :yearId")
    suspend fun getOpeningBalances(yearId: String): List<OpeningBalanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpeningBalances(items: List<OpeningBalanceEntity>)

    @Query("DELETE FROM opening_balances WHERE id = :id")
    suspend fun deleteOpeningBalanceById(id: String)

    @Query("DELETE FROM opening_balances WHERE yearId = :yearId AND kind = :kind AND (headId IS :headId)")
    suspend fun deleteOpeningBalanceByKey(yearId: String, kind: String, headId: String?)

    @Query("SELECT * FROM prior_year_statement_lines WHERE yearId = :yearId ORDER BY statementType ASC, sortOrder ASC")
    suspend fun getPriorYearStatements(yearId: String): List<PriorYearStatementLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPriorYearStatements(items: List<PriorYearStatementLineEntity>)

    @Query("DELETE FROM prior_year_statement_lines WHERE id = :id")
    suspend fun deletePriorStatementById(id: String)

    @Query("SELECT * FROM milk_purchases WHERE yearId = :yearId")
    suspend fun getMilkPurchases(yearId: String): List<MilkPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilkPurchases(items: List<MilkPurchaseEntity>)

    @Query("DELETE FROM milk_purchases WHERE id = :id")
    suspend fun deleteMilkPurchaseById(id: String)

    @Query("SELECT * FROM milk_sales WHERE yearId = :yearId")
    suspend fun getMilkSales(yearId: String): List<MilkSaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilkSales(items: List<MilkSaleEntity>)

    @Query("DELETE FROM milk_sales WHERE id = :id")
    suspend fun deleteMilkSaleById(id: String)

    @Query("SELECT * FROM day_book_entries WHERE yearId = :yearId")
    suspend fun getDayBookEntries(yearId: String): List<DayBookEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayBookEntries(items: List<DayBookEntryEntity>)

    @Query("DELETE FROM day_book_entries WHERE id = :id")
    suspend fun deleteDayBookEntryById(id: String)

    @Query("SELECT * FROM bank_entries WHERE yearId = :yearId")
    suspend fun getBankEntries(yearId: String): List<BankEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntries(items: List<BankEntryEntity>)

    @Query("DELETE FROM bank_entries WHERE id = :id")
    suspend fun deleteBankEntryById(id: String)

    @Query("SELECT * FROM union_calc_configs WHERE yearId = :yearId")
    suspend fun getUnionCalcConfig(yearId: String): UnionCalcConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnionCalcConfig(item: UnionCalcConfigEntity)

    @Query("SELECT * FROM union_lines WHERE yearId = :yearId")
    suspend fun getUnionLines(yearId: String): List<UnionLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnionLines(items: List<UnionLineEntity>)

    @Query("DELETE FROM union_lines WHERE id = :id")
    suspend fun deleteUnionLineById(id: String)

    @Query("SELECT * FROM schedule_inputs WHERE yearId = :yearId")
    suspend fun getScheduleInputs(yearId: String): List<ScheduleInputEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleInputs(items: List<ScheduleInputEntity>)

    @Query("DELETE FROM schedule_inputs WHERE id = :id")
    suspend fun deleteScheduleInputById(id: String)

    @Query("DELETE FROM schedule_inputs WHERE yearId = :yearId AND schedule = :schedule AND headId = :headId AND column = :column")
    suspend fun deleteScheduleInputByKey(yearId: String, schedule: String, headId: String, column: String)

    @Query("SELECT * FROM schedule6_rows WHERE yearId = :yearId")
    suspend fun getSchedule6Rows(yearId: String): List<Schedule6RowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule6Rows(items: List<Schedule6RowEntity>)

    @Query("DELETE FROM schedule6_rows WHERE id = :id")
    suspend fun deleteSchedule6RowById(id: String)

    @Query("SELECT * FROM stock_items WHERE yearId = :yearId")
    suspend fun getStockItems(yearId: String): List<StockItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockItems(items: List<StockItemEntity>)

    @Query("DELETE FROM stock_items WHERE id = :id")
    suspend fun deleteStockItemById(id: String)

    @Query("SELECT * FROM fixed_deposits WHERE yearId = :yearId")
    suspend fun getFixedDeposits(yearId: String): List<FixedDepositEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFixedDeposits(items: List<FixedDepositEntity>)

    @Query("DELETE FROM fixed_deposits WHERE id = :id")
    suspend fun deleteFixedDepositById(id: String)

    @Query("SELECT * FROM manual_adjustments WHERE yearId = :yearId")
    suspend fun getManualAdjustments(yearId: String): ManualAdjustmentsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManualAdjustments(item: ManualAdjustmentsEntity)

    @Query("SELECT * FROM validation_confirmations WHERE yearId = :yearId")
    suspend fun getConfirmations(yearId: String): List<ValidationConfirmationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfirmations(items: List<ValidationConfirmationEntity>)

    @Query("DELETE FROM validation_confirmations WHERE id = :id")
    suspend fun deleteConfirmationById(id: String)

    @Query("DELETE FROM validation_confirmations WHERE yearId = :yearId AND checkId = :checkId AND targetKey = :targetKey")
    suspend fun deleteConfirmationByTarget(yearId: String, checkId: String, targetKey: String)

    @Query("SELECT * FROM head_mapping_aliases WHERE yearId = :yearId")
    suspend fun getHeadMappingAliases(yearId: String): List<HeadMappingAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHeadMappingAliases(items: List<HeadMappingAliasEntity>)
}
