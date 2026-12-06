package com.mpcs.audit.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds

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
    version = 6,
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

        private fun seedSystemHeads(db: SupportSQLiteDatabase, keys: Set<String>) {
            val socIds = mutableListOf<String>()
            db.query("SELECT DISTINCT societyId FROM heads WHERE isSystem = 1").use { c ->
                while (c.moveToNext()) socIds += c.getString(0)
            }
            for (socId in socIds) {
                SystemHeadSeeds.createForSociety(socId)
                    .filter { it.systemKey in keys }
                    .forEach { h ->
                        db.execSQL(
                            "INSERT OR IGNORE INTO heads (id, societyId, systemKey, conceptGroupId, nameEn, nameTa, schedule, kind, isSystem, sortOrder, retainedOrPayable, matchKey, aliasesJson, translationMissing) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                            arrayOf<Any?>(
                                h.id, h.societyId, h.systemKey, h.conceptGroupId,
                                h.nameEn, h.nameTa, h.schedule.name, h.kind.name,
                                if (h.isSystem) 1 else 0, h.sortOrder,
                                h.retainedOrPayable?.name, h.matchKey, "[]",
                                if (h.translationMissing) 1 else 0,
                            ),
                        )
                    }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE opening_balances ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                seedSystemHeads(
                    db,
                    setOf(
                        SystemHeadKeys.SCH1_OTHER_EXPENSES,
                        SystemHeadKeys.SCH2_OTHER_EXPENSES,
                        SystemHeadKeys.SCH3_OTHER_INCOMES,
                    ),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                seedSystemHeads(
                    db,
                    setOf(
                        SystemHeadKeys.SCH9_EQUIP_DEPRECIATION,
                        SystemHeadKeys.SCH9_DAMAGED_EQUIP_DEPRECIATION,
                        SystemHeadKeys.SCH9_SHORTAGE_EQUIP,
                        SystemHeadKeys.SCH9_OVERDUE_RECEIVABLES,
                        SystemHeadKeys.SCH9_UNION_SHARE_INVESTMENT,
                        SystemHeadKeys.SCH9_LOW_QUALITY_MILK,
                        SystemHeadKeys.SCH9_MILK_SHORTAGE_ALLOWANCE,
                    ),
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE milk_sales ADD COLUMN bankHeadId TEXT")
                db.execSQL("ALTER TABLE bank_entries ADD COLUMN bankHeadId TEXT")
                seedSystemHeads(
                    db,
                    setOf(
                        SystemHeadKeys.SCH1_UNION_PAYMENT_DIFF,
                        SystemHeadKeys.FURNITURES,
                        SystemHeadKeys.SHARE_INVESTMENTS,
                        SystemHeadKeys.SHARE_INVESTMENT_UNION,
                        SystemHeadKeys.SHARE_INVESTMENT_BANK,
                        SystemHeadKeys.BANK_PRIMARY,
                    ),
                )
            }
        }
    }
}
