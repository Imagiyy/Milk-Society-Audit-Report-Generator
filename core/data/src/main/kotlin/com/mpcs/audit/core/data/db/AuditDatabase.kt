package com.mpcs.audit.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 3,
    exportSchema = true,
)
abstract class AuditDatabase : RoomDatabase() {
    abstract fun societyDao(): SocietyDao
    abstract fun settingsDao(): SettingsDao
    abstract fun auditYearDao(): AuditYearDao
    abstract fun headDao(): HeadDao
    abstract fun auditYearDataDao(): AuditYearDataDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lockTimeoutSeconds INTEGER NOT NULL DEFAULT 30")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN hideInRecents INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN hideInRecentsUserSet INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
