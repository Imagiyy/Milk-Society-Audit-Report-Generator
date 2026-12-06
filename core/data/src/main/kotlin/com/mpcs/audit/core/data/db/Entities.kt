package com.mpcs.audit.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "societies",
    indices = [
        Index(value = ["normalizedCode"], unique = true),
    ],
)
data class SocietyEntity(
    @PrimaryKey val id: String,
    val code: String,
    val normalizedCode: String,
    val nameEn: String,
    val nameTa: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val appLanguageTag: String,
    val reportLanguageTag: String,
    val showTamilNumerals: Boolean,
    val currencyStyle: String,
    val negativeStyle: String,
    val hasCompletedLanguageOnboarding: Boolean,
    val appLockEnabled: Boolean,
    val pinHash: String?,
    val biometricEnabled: Boolean,
    val lockTimeoutSeconds: Int = 30,
    val hideInRecents: Boolean = false,
    val hideInRecentsUserSet: Boolean = false,
    val defaultAssumptionsJson: String,
)

@Entity(
    tableName = "audit_years",
    foreignKeys = [
        ForeignKey(
            entity = SocietyEntity::class,
            parentColumns = ["id"],
            childColumns = ["societyId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["carriedForwardFromYearId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["societyId", "label"], unique = true),
        Index(value = ["carriedForwardFromYearId"]),
    ],
)
data class AuditYearEntity(
    @PrimaryKey val id: String,
    val societyId: String,
    val label: String,
    val startDateIso: String,
    val endDateIso: String,
    val status: String,
    val carriedForwardFromYearId: String?,
    val sch6BaseOverridePaise: Long?,
    val assumptionsJson: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "heads",
    foreignKeys = [
        ForeignKey(
            entity = SocietyEntity::class,
            parentColumns = ["id"],
            childColumns = ["societyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["societyId", "schedule"]),
        Index(value = ["societyId", "systemKey"], unique = true),
    ],
)
data class HeadEntity(
    @PrimaryKey val id: String,
    val societyId: String,
    val systemKey: String?,
    val conceptGroupId: String?,
    val nameEn: String,
    val nameTa: String,
    val schedule: String,
    val kind: String,
    val isSystem: Boolean,
    val sortOrder: Int,
    val retainedOrPayable: String?,
    val matchKey: String,
    val aliasesJson: String,
    val translationMissing: Boolean,
)

@Entity(
    tableName = "schedule_row_configs",
    primaryKeys = ["yearId", "schedule", "headId"],
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["headId"]),
    ],
)
data class ScheduleRowConfigEntity(
    val yearId: String,
    val schedule: String,
    val headId: String,
    val lfNumber: String,
    val displayOrder: Int,
)

@Entity(
    tableName = "head_mapping_aliases",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["mappedHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "sourceMatchKey"], unique = true),
        Index(value = ["mappedHeadId"]),
    ],
)
data class HeadMappingAliasEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val sourceMatchKey: String,
    val mappedHeadId: String,
)

@Entity(
    tableName = "opening_balances",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "kind"]),
        Index(value = ["headId"]),
    ],
)
data class OpeningBalanceEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val kind: String,
    val headId: String?,
    val amountPaise: Long,
    val note: String = "",
)

@Entity(
    tableName = "prior_year_statement_lines",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "statementType"]),
        Index(value = ["headId"]),
    ],
)
data class PriorYearStatementLineEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val statementType: String,
    val headId: String?,
    val lineKey: String,
    val labelEn: String,
    val labelTa: String,
    val sortOrder: Int,
    val amountPaise: Long,
)

@Entity(
    tableName = "milk_purchases",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetCreditorHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId"]),
        Index(value = ["headId"]),
        Index(value = ["targetCreditorHeadId"]),
    ],
)
data class MilkPurchaseEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val headId: String,
    val targetCreditorHeadId: String,
    val centiLitres: Long,
    val amountPaise: Long,
)

@Entity(
    tableName = "milk_sales",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["customCounterHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId"]),
        Index(value = ["headId"]),
        Index(value = ["customCounterHeadId"]),
    ],
)
data class MilkSaleEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val saleType: String,
    val headId: String,
    val customCounterTarget: String?,
    val customCounterHeadId: String?,
    val centiLitres: Long,
    val amountPaise: Long,
    val bankHeadId: String? = null,
)

@Entity(
    tableName = "day_book_entries",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "part"]),
        Index(value = ["headId"]),
    ],
)
data class DayBookEntryEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val part: String,
    val category: String,
    val headId: String,
    // Null for standard categories (resolved via PostingRuleTable); non-null only for *_OTHER.
    val customTargetSchedule: String?,
    val customTargetColumn: String?,
    val amountPaise: Long,
    val note: String,
)

@Entity(
    tableName = "bank_entries",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "side"]),
        Index(value = ["headId"]),
    ],
)
data class BankEntryEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val side: String,
    val category: String,
    val headId: String,
    // Null for standard categories (resolved via PostingRuleTable); non-null only for *_OTHER or reversal.
    val customTargetSchedule: String?,
    val customTargetColumn: String?,
    val amountPaise: Long,
    val note: String,
    val bankHeadId: String? = null,
)

@Entity(
    tableName = "union_calc_configs",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class UnionCalcConfigEntity(
    @PrimaryKey val yearId: String,
    val pendingDuePaise: Long,
)

@Entity(
    tableName = "union_lines",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["societyHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["customTargetHeadId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "section", "direction"]),
        Index(value = ["headId"]),
        Index(value = ["memberHeadId"]),
        Index(value = ["societyHeadId"]),
        Index(value = ["customTargetHeadId"]),
    ],
)
data class UnionLineEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val section: String,
    val direction: String,
    val category: String,
    val headId: String,
    val amountPaise: Long,
    val splitNumerator: Int?,
    val splitDenominator: Int?,
    val memberHeadId: String?,
    val societyHeadId: String?,
    val customTargetSchedule: String?,
    val customTargetHeadId: String?,
    val customTargetColumn: String?,
)

@Entity(
    tableName = "schedule_inputs",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "schedule", "headId", "column"], unique = true),
        Index(value = ["headId"]),
    ],
)
data class ScheduleInputEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val schedule: String,
    val headId: String,
    val column: String,
    val amountPaise: Long,
)

@Entity(
    tableName = "schedule6_rows",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "headId"], unique = true),
        Index(value = ["headId"]),
    ],
)
data class Schedule6RowEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val headId: String,
    val mode: String, // AMOUNT or PERCENT
    /**
     * When mode == AMOUNT: value in paise (`Long`).
     * When mode == PERCENT: value in basis points (`100 bps = 1.00%`, `10_000 bps = 100.00%`).
     */
    val valueScaled: Long,
    val headType: String, // RETAINED or PAYABLE
)

@Entity(
    tableName = "stock_items",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId", "isOpening"]),
        Index(value = ["headId"]),
    ],
)
data class StockItemEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val headId: String,
    val nameEn: String,
    val nameTa: String,
    val quantityScaled: Long,
    val ratePaise: Long,
    val valuePaise: Long,
    val isOverrideValue: Boolean,
    val isOpening: Boolean,
)

@Entity(
    tableName = "fixed_deposits",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = HeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["headId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["yearId"]),
        Index(value = ["headId"]),
    ],
)
data class FixedDepositEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val headId: String,
    val bankName: String,
    val fdNumber: String,
    val obPaise: Long,
    val placedPaise: Long,
    val maturedPaise: Long,
)

@Entity(
    tableName = "manual_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ManualAdjustmentsEntity(
    @PrimaryKey val yearId: String,
    val depreciationPaise: Long,
    val otherProvisionsPaise: Long,
    val otherLiabilitiesPaise: Long,
)

@Entity(
    tableName = "validation_confirmations",
    foreignKeys = [
        ForeignKey(
            entity = AuditYearEntity::class,
            parentColumns = ["id"],
            childColumns = ["yearId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["yearId", "checkId", "targetKey"], unique = true),
    ],
)
data class ValidationConfirmationEntity(
    @PrimaryKey val id: String,
    val yearId: String,
    val checkId: String,
    val targetKey: String,
    val snapshotSignature: String,
    val confirmedAtEpochMs: Long,
)
