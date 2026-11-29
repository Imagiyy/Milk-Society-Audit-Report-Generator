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

    // Dependency checks before deleting a head
    @Query("SELECT COUNT(*) FROM opening_balances WHERE headId = :headId")
    suspend fun countOpeningDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM milk_purchases WHERE headId = :headId OR targetCreditorHeadId = :headId")
    suspend fun countMilkPurchaseDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM milk_sales WHERE headId = :headId OR customCounterHeadId = :headId")
    suspend fun countMilkSaleDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM day_book_entries WHERE headId = :headId")
    suspend fun countDayBookDeps(headId: String): Int

    @Query("SELECT COUNT(*) FROM bank_entries WHERE headId = :headId")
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
    @Query("SELECT * FROM schedule_row_configs WHERE yearId = :yearId")
    suspend fun getScheduleRowConfigs(yearId: String): List<ScheduleRowConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleRowConfigs(items: List<ScheduleRowConfigEntity>)

    @Query("SELECT * FROM opening_balances WHERE yearId = :yearId")
    suspend fun getOpeningBalances(yearId: String): List<OpeningBalanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpeningBalances(items: List<OpeningBalanceEntity>)

    @Query("SELECT * FROM prior_year_statement_lines WHERE yearId = :yearId ORDER BY statementType ASC, sortOrder ASC")
    suspend fun getPriorYearStatements(yearId: String): List<PriorYearStatementLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPriorYearStatements(items: List<PriorYearStatementLineEntity>)

    @Query("SELECT * FROM milk_purchases WHERE yearId = :yearId")
    suspend fun getMilkPurchases(yearId: String): List<MilkPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilkPurchases(items: List<MilkPurchaseEntity>)

    @Query("SELECT * FROM milk_sales WHERE yearId = :yearId")
    suspend fun getMilkSales(yearId: String): List<MilkSaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilkSales(items: List<MilkSaleEntity>)

    @Query("SELECT * FROM day_book_entries WHERE yearId = :yearId")
    suspend fun getDayBookEntries(yearId: String): List<DayBookEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayBookEntries(items: List<DayBookEntryEntity>)

    @Query("SELECT * FROM bank_entries WHERE yearId = :yearId")
    suspend fun getBankEntries(yearId: String): List<BankEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntries(items: List<BankEntryEntity>)

    @Query("SELECT * FROM union_calc_configs WHERE yearId = :yearId")
    suspend fun getUnionCalcConfig(yearId: String): UnionCalcConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnionCalcConfig(item: UnionCalcConfigEntity)

    @Query("SELECT * FROM union_lines WHERE yearId = :yearId")
    suspend fun getUnionLines(yearId: String): List<UnionLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnionLines(items: List<UnionLineEntity>)

    @Query("SELECT * FROM schedule_inputs WHERE yearId = :yearId")
    suspend fun getScheduleInputs(yearId: String): List<ScheduleInputEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleInputs(items: List<ScheduleInputEntity>)

    @Query("SELECT * FROM schedule6_rows WHERE yearId = :yearId")
    suspend fun getSchedule6Rows(yearId: String): List<Schedule6RowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule6Rows(items: List<Schedule6RowEntity>)

    @Query("SELECT * FROM stock_items WHERE yearId = :yearId")
    suspend fun getStockItems(yearId: String): List<StockItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockItems(items: List<StockItemEntity>)

    @Query("SELECT * FROM fixed_deposits WHERE yearId = :yearId")
    suspend fun getFixedDeposits(yearId: String): List<FixedDepositEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFixedDeposits(items: List<FixedDepositEntity>)

    @Query("SELECT * FROM manual_adjustments WHERE yearId = :yearId")
    suspend fun getManualAdjustments(yearId: String): ManualAdjustmentsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManualAdjustments(item: ManualAdjustmentsEntity)

    @Query("SELECT * FROM validation_confirmations WHERE yearId = :yearId")
    suspend fun getConfirmations(yearId: String): List<ValidationConfirmationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfirmations(items: List<ValidationConfirmationEntity>)

    @Query("SELECT * FROM head_mapping_aliases WHERE yearId = :yearId")
    suspend fun getHeadMappingAliases(yearId: String): List<HeadMappingAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHeadMappingAliases(items: List<HeadMappingAliasEntity>)
}

