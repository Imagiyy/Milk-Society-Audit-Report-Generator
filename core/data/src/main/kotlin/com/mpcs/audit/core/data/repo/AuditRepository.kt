package com.mpcs.audit.core.data.repo

import androidx.annotation.VisibleForTesting
import androidx.room.withTransaction
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.ManualAdjustmentsEntity
import com.mpcs.audit.core.data.db.UnionCalcConfigEntity
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.security.BuildSecurityConfig
import com.mpcs.audit.core.data.security.FailingPinProtector
import com.mpcs.audit.core.data.security.PinHasher
import com.mpcs.audit.core.data.security.PinKeyProtector
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

class DuplicateSocietyCodeException(val code: String) : IllegalArgumentException("Duplicate society code: $code")
class DuplicateAuditYearException(val label: String) : IllegalArgumentException("Duplicate audit year: $label")
class YearLockedException(val label: String) : IllegalStateException("Audit year $label is closed and locked")
class ReopenBlockedByClosedSuccessorException(val yearLabel: String, val successorLabel: String) :
    IllegalStateException("Cannot reopen $yearLabel because carried-forward year $successorLabel is closed.")
class HeadInUseException(val headNameEn: String, val dependants: List<String>) :
    IllegalStateException("Head '$headNameEn' is referenced by: ${dependants.joinToString()}")

data class DeletedSocietySnapshot(
    val society: Society,
    val heads: List<Head>,
)

@Singleton
class AuditRepository @Inject constructor(
    private val db: AuditDatabase,
    private val pinProtector: PinKeyProtector,
    private val securityConfig: BuildSecurityConfig,
) {
    @VisibleForTesting
    constructor(db: AuditDatabase) : this(
        db = db,
        pinProtector = FailingPinProtector,
        securityConfig = BuildSecurityConfig(isDebugBuild = true),
    )

    private val societyDao = db.societyDao()
    private val settingsDao = db.settingsDao()
    private val yearDao = db.auditYearDao()
    private val headDao = db.headDao()
    private val dataDao = db.auditYearDataDao()

    private val _databaseIntegrityOk = MutableStateFlow<Boolean?>(null)
    val databaseIntegrityOk: StateFlow<Boolean?> = _databaseIntegrityOk.asStateFlow()

    private fun resolveEffectiveSettings(raw: AppSettings): AppSettings =
        if (raw.hideInRecentsUserSet) {
            raw
        } else {
            raw.copy(hideInRecents = securityConfig.defaultHideInRecents)
        }

    fun observeSettings(defaultLanguage: AppLanguage): Flow<AppSettings> =
        settingsDao.observe().map { entity ->
            resolveEffectiveSettings(
                entity?.toDomain() ?: AppSettings(
                    appLanguage = defaultLanguage,
                    hideInRecents = securityConfig.defaultHideInRecents,
                ),
            )
        }

    fun observeHasPinConfigured(): Flow<Boolean> =
        settingsDao.observe().map { !it?.pinHash.isNullOrBlank() }

    suspend fun hasPinConfigured(): Boolean = !settingsDao.get()?.pinHash.isNullOrBlank()

    suspend fun setAppPin(pin: String) {
        val pbkdf2 = PinHasher.hashPin(pin)
        // Strict hardware Keystore wrapping; throws KeystoreUnavailableException before any DB write.
        val wrapped = pinProtector.protectRecord(pbkdf2)
        val current = settingsDao.get()
        val domain = resolveEffectiveSettings(current?.toDomain() ?: AppSettings(hideInRecents = securityConfig.defaultHideInRecents))
        settingsDao.upsert(domain.copy(appLockEnabled = true).toEntity(pinHash = wrapped))
    }

    suspend fun verifyAppPin(pin: String): Boolean {
        val stored = settingsDao.get()?.pinHash ?: return false
        return pinProtector.verifyProtectedPin(pin, stored)
    }

    suspend fun clearAppPin() {
        val current = settingsDao.get() ?: return
        val domain = resolveEffectiveSettings(current.toDomain())
        settingsDao.upsert(domain.copy(appLockEnabled = false, biometricEnabled = false).toEntity(pinHash = null))
    }

    suspend fun getOrCreateSettings(defaultLanguage: AppLanguage): AppSettings {
        val existing = settingsDao.get()
        if (existing != null) return resolveEffectiveSettings(existing.toDomain())
        val initial = AppSettings(
            appLanguage = defaultLanguage,
            hideInRecents = securityConfig.defaultHideInRecents,
        )
        settingsDao.upsert(initial.toEntity())
        return initial
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val current = settingsDao.get()
        val domain = resolveEffectiveSettings(current?.toDomain() ?: AppSettings(hideInRecents = securityConfig.defaultHideInRecents))
        var updated = transform(domain)
        if (updated.hideInRecents != domain.hideInRecents) {
            updated = updated.copy(hideInRecentsUserSet = true)
        }
        settingsDao.upsert(updated.toEntity(pinHash = current?.pinHash))
        return updated
    }

    fun observeSocieties(): Flow<List<Society>> =
        societyDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getSociety(societyId: String): Society? = societyDao.getById(societyId)?.toDomain()

    suspend fun createSociety(code: String, nameEn: String, nameTa: String): Society {
        val cleanCode = BilingualText.normalizeNfc(code).trim()
        require(cleanCode.isNotEmpty()) { "Society code cannot be empty" }
        val normalized = cleanCode.uppercase()
        if (societyDao.getByNormalizedCode(normalized) != null) {
            throw DuplicateSocietyCodeException(cleanCode)
        }
        val now = System.currentTimeMillis()
        val society = Society(
            id = UUID.randomUUID().toString(),
            code = cleanCode,
            nameEn = BilingualText.normalizeNfc(nameEn).trim(),
            nameTa = BilingualText.normalizeNfc(nameTa).trim(),
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        db.withTransaction {
            societyDao.insert(society.toEntity())
            val systemHeads = SystemHeadSeeds.createForSociety(society.id).map { it.toEntity() }
            headDao.insertAllIgnore(systemHeads)
        }
        return society
    }

    suspend fun updateSociety(societyId: String, code: String, nameEn: String, nameTa: String): Society {
        val existing = requireNotNull(societyDao.getById(societyId)) { "Society $societyId not found" }
        val cleanCode = BilingualText.normalizeNfc(code).trim()
        require(cleanCode.isNotEmpty()) { "Society code cannot be empty" }
        val normalized = cleanCode.uppercase()
        val conflict = societyDao.getByNormalizedCode(normalized)
        if (conflict != null && conflict.id != societyId) {
            throw DuplicateSocietyCodeException(cleanCode)
        }
        val updated = existing.toDomain().copy(
            code = cleanCode,
            nameEn = BilingualText.normalizeNfc(nameEn).trim(),
            nameTa = BilingualText.normalizeNfc(nameTa).trim(),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        societyDao.update(updated.toEntity())
        return updated
    }

    suspend fun deleteSociety(societyId: String): DeletedSocietySnapshot? {
        val existing = societyDao.getById(societyId)?.toDomain() ?: return null
        val heads = headDao.getForSociety(societyId).map { it.toDomain() }
        societyDao.deleteById(societyId)
        return DeletedSocietySnapshot(existing, heads)
    }

    suspend fun restoreSociety(snapshot: DeletedSocietySnapshot) {
        db.withTransaction {
            societyDao.insert(snapshot.society.toEntity())
            headDao.insertAllIgnore(snapshot.heads.map { it.toEntity() })
        }
    }

    fun observeYearsForSociety(societyId: String): Flow<List<AuditYear>> =
        yearDao.observeForSociety(societyId).map { list -> list.map { it.toDomain() } }

    fun observeYear(yearId: String): Flow<AuditYear?> =
        yearDao.observeById(yearId).map { it?.toDomain() }

    suspend fun createAuditYear(
        societyId: String,
        label: String,
        startDateIso: String,
        endDateIso: String,
        carriedForwardFromYearId: String? = null,
        assumptionsOverride: AccountingAssumptions? = null,
    ): AuditYear {
        val cleanLabel = label.trim()
        require(cleanLabel.isNotEmpty()) { "Year label required" }
        LocalDate.parse(startDateIso.trim())
        LocalDate.parse(endDateIso.trim())
        if (yearDao.getBySocietyAndLabel(societyId, cleanLabel) != null) {
            throw DuplicateAuditYearException(cleanLabel)
        }
        val defaultAssumptions = assumptionsOverride ?: getOrCreateSettings(AppLanguage.EN).defaultAssumptions
        val now = System.currentTimeMillis()
        val year = AuditYear(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            label = cleanLabel,
            startDateIso = startDateIso.trim(),
            endDateIso = endDateIso.trim(),
            status = AuditYearStatus.DRAFT,
            carriedForwardFromYearId = carriedForwardFromYearId,
            sch6BaseOverride = null,
            assumptions = defaultAssumptions,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        db.withTransaction {
            yearDao.insert(year.toEntity())
            dataDao.upsertUnionCalcConfig(UnionCalcConfigEntity(yearId = year.id, pendingDuePaise = 0L))
            dataDao.upsertManualAdjustments(
                ManualAdjustmentsEntity(
                    yearId = year.id,
                    depreciationPaise = 0L,
                    otherProvisionsPaise = 0L,
                    otherLiabilitiesPaise = 0L,
                )
            )
        }
        return year
    }

    /**
     * Updates the snapshotted [AccountingAssumptions] on an [AuditYear].
     * Fails with [YearLockedException] when the year is CLOSED.
     */
    suspend fun updateYearAssumptions(yearId: String, assumptions: AccountingAssumptions): AuditYear {
        val existing = requireNotNull(yearDao.getById(yearId)?.toDomain()) { "Year $yearId not found" }
        if (existing.isLocked) {
            throw YearLockedException(existing.label)
        }
        val updated = existing.copy(
            assumptions = assumptions,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        yearDao.update(updated.toEntity())
        return updated
    }

    suspend fun setYearStatus(yearId: String, status: AuditYearStatus): AuditYear {
        val existing = requireNotNull(yearDao.getById(yearId)?.toDomain()) { "Year $yearId not found" }
        if (existing.status == AuditYearStatus.CLOSED && status == AuditYearStatus.DRAFT) {
            val successor = yearDao.getCarriedForwardTarget(yearId)?.toDomain()
            if (successor != null && successor.isLocked) {
                throw ReopenBlockedByClosedSuccessorException(existing.label, successor.label)
            }
        }
        val updated = existing.copy(
            status = status,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        yearDao.update(updated.toEntity())
        return updated
    }

    suspend fun reopenAuditYear(yearId: String): AuditYear = setYearStatus(yearId, AuditYearStatus.DRAFT)

    suspend fun deleteYear(yearId: String): AuditYear? {
        val existing = yearDao.getById(yearId)?.toDomain() ?: return null
        yearDao.deleteById(yearId)
        return existing
    }

    suspend fun deleteHeadSafely(headId: String) {
        val head = requireNotNull(headDao.getById(headId)) { "Head $headId not found" }
        val deps = buildList {
            if (headDao.countOpeningDeps(headId) > 0) add("Opening Balances")
            if (headDao.countMilkPurchaseDeps(headId) > 0) add("Milk Purchases")
            if (headDao.countMilkSaleDeps(headId) > 0) add("Milk Sales")
            if (headDao.countDayBookDeps(headId) > 0) add("Day Book")
            if (headDao.countBankDeps(headId) > 0) add("Bank")
            if (headDao.countUnionDeps(headId) > 0) add("Union Calculation")
            if (headDao.countScheduleInputDeps(headId) > 0) add("Schedules")
            if (headDao.countSchedule6Deps(headId) > 0) add("Schedule 6")
            if (headDao.countStockDeps(headId) > 0) add("Stock")
            if (headDao.countFdDeps(headId) > 0) add("Fixed Deposits")
        }
        if (deps.isNotEmpty()) {
            throw HeadInUseException(head.nameEn, deps)
        }
        headDao.deleteById(headId)
    }

    suspend fun loadAuditInput(yearId: String): AuditInput = db.withTransaction {
        val year = requireNotNull(yearDao.getById(yearId)?.toDomain()) { "Year $yearId not found" }
        val society = requireNotNull(societyDao.getById(year.societyId)?.toDomain()) { "Society ${year.societyId} not found" }
        val heads = headDao.getForSociety(society.id).map { it.toDomain() }
        AuditInput(
            society = society,
            year = year,
            heads = heads,
            scheduleRowConfigs = dataDao.getScheduleRowConfigs(yearId).map { it.toDomain() },
            openingBalances = dataDao.getOpeningBalances(yearId).map { it.toDomain() },
            priorYearStatements = dataDao.getPriorYearStatements(yearId).map { it.toDomain() },
            milkPurchases = dataDao.getMilkPurchases(yearId).map { it.toDomain() },
            milkSales = dataDao.getMilkSales(yearId).map { it.toDomain() },
            dayBookEntries = dataDao.getDayBookEntries(yearId).map { it.toDomain() },
            bankEntries = dataDao.getBankEntries(yearId).map { it.toDomain() },
            unionPendingDue = Money(dataDao.getUnionCalcConfig(yearId)?.pendingDuePaise ?: 0L),
            unionLines = dataDao.getUnionLines(yearId).map { it.toDomain() },
            scheduleInputs = dataDao.getScheduleInputs(yearId).map { it.toDomain() },
            schedule6Rows = dataDao.getSchedule6Rows(yearId).map { it.toDomain() },
            stockItems = dataDao.getStockItems(yearId).map { it.toDomain() },
            fixedDeposits = dataDao.getFixedDeposits(yearId).map { it.toDomain() },
            manualAdjustments = dataDao.getManualAdjustments(yearId)?.toDomain() ?: ManualAdjustments(yearId),
            confirmations = dataDao.getConfirmations(yearId).map { it.toDomain() },
        )
    }

    fun checkDatabaseIntegrity(): Boolean {
        val ok = runCatching {
            val cursor = db.openHelper.readableDatabase.query("PRAGMA quick_check")
            cursor.use {
                it.moveToFirst() && it.getString(0).equals("ok", ignoreCase = true)
            }
        }.getOrDefault(false)
        _databaseIntegrityOk.value = ok
        return ok
    }
}

