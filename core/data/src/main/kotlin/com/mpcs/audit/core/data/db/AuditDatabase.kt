package com.mpcs.audit.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SocietyEntity::class,
        AppSettingsEntity::class,
        AuditYearEntity::class,
        HeadEntity::class,
        ScheduleRowConfigEntity::class,
        HeadMappingAliasEntity::class,
        OpeningBalanceEntity::class,
        PriorYearStatementLineEntity::class,
        MilkPurchaseEntity::class,
        MilkSaleEntity::class,
        DayBookEntryEntity::class,
        BankEntryEntity::class,
        UnionCalcConfigEntity::class,
        UnionLineEntity::class,
        ScheduleInputEntity::class,
        Schedule6RowEntity::class,
        StockItemEntity::class,
        FixedDepositEntity::class,
        ManualAdjustmentsEntity::class,
        ValidationConfirmationEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AuditDatabase : RoomDatabase() {
    abstract fun societyDao(): SocietyDao
    abstract fun settingsDao(): SettingsDao
    abstract fun auditYearDao(): AuditYearDao
    abstract fun headDao(): HeadDao
    abstract fun auditYearDataDao(): AuditYearDataDao
}

