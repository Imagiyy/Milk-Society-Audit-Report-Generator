package com.mpcs.audit.core.data.backup

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.withTransaction
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.UnionCalcConfigEntity
import com.mpcs.audit.core.data.mapper.dataJson
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.security.FailingPinProtector
import com.mpcs.audit.core.data.security.PinKeyProtector
import com.mpcs.audit.core.model.backup.MsarArchiveSecurity
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class MsarManifest(
    val schemaVersion: Int,
    val societyCode: String,
    val yearLabel: String,
    val exportedAtIso: String,
)

enum class RestoreConflictMode {
    CREATE_NEW_OR_COPY,
    OVERWRITE_EXISTING,
}

data class MsarRestorePreview(
    val manifest: MsarManifest,
    val bundle: PortableAuditBundle,
    val existingSociety: Society?,
    val existingYear: AuditYear?,
) {
    val hasConflict: Boolean get() = existingYear != null
}

data class RollingBackupInfo(
    val file: File,
    val yearId: String,
    val societyCode: String,
    val yearLabel: String,
    val exportedAtIso: String,
    val sizeBytes: Long,
)

class InvalidMsarException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

@Singleton
class MsarBackupManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AuditDatabase,
    private val repository: AuditRepository,
    private val pinProtector: PinKeyProtector,
) {
    @VisibleForTesting
    constructor(
        context: Context,
        db: AuditDatabase,
        repository: AuditRepository,
    ) : this(context, db, repository, FailingPinProtector)

    private val societyDao = db.societyDao()
    private val yearDao = db.auditYearDao()
    private val headDao = db.headDao()
    private val dataDao = db.auditYearDataDao()

    companion object {
        const val MAX_ROLLING_BACKUPS = 5
        private val backupSeq = java.util.concurrent.atomic.AtomicLong(1L)
    }

    suspend fun exportYearToMsar(
        yearId: String,
        outputStream: OutputStream,
        password: String? = null,
    ): PortableAuditBundle {
        val settings = repository.getOrCreateSettings(AppLanguage.EN)
        val input = repository.loadAuditInput(yearId)
        val exportedAt = Instant.now().toString()
        val bundle = PortableAuditBundle(
            schemaVersion = PortableAuditBundle.CURRENT_SCHEMA_VERSION,
            exportedAtIso = exportedAt,
            appLanguageTag = settings.appLanguage.tag,
            reportLanguageTag = settings.reportLanguage.tag,
            input = input,
        )
        val manifest = MsarManifest(
            schemaVersion = bundle.schemaVersion,
            societyCode = input.society.code,
            yearLabel = input.year.label,
            exportedAtIso = exportedAt,
        )
        val zipBytes = ByteArrayOutputStream().also { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY))
                zip.write(dataJson.encodeToString(MsarManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_JSON_ENTRY))
                zip.write(dataJson.encodeToString(PortableAuditBundle.serializer(), bundle).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()

        val payload = if (!password.isNullOrBlank()) {
            MsarCrypto.encryptWithPassword(zipBytes, password)
        } else {
            zipBytes
        }
        outputStream.write(payload)
        outputStream.flush()

        saveRollingLocalBackup(yearId, bundle, encrypt = settings.appLockEnabled)
        return bundle
    }

    /**
     * Parses and validates a `.msar` archive's schema version (handling password-encrypted `MSARENC1`,
     * Keystore-encrypted `MSARKS01`, and plain zip formats) and checks if the same society-year exists locally.
     */
    suspend fun inspectMsar(inputStream: InputStream, password: String? = null): MsarRestorePreview {
        val rawBytes = runCatching {
            MsarArchiveSecurity.readBoundedBytes(inputStream, MsarArchiveSecurity.MAX_ARCHIVE_BYTES, ".msar file")
        }.getOrElse { err ->
            throw InvalidMsarException("Invalid .msar file: ${err.message}", err)
        }
        val zipBytes = when (MsarCrypto.detectFormat(rawBytes)) {
            MsarWireFormat.PASSWORD_ENCRYPTED -> {
                if (password.isNullOrBlank()) {
                    throw MsarPasswordRequiredException()
                }
                MsarCrypto.decryptWithPassword(rawBytes, password)
            }
            MsarWireFormat.KEYSTORE_ENCRYPTED -> MsarCrypto.decryptWithKeystore(rawBytes, pinProtector)
            MsarWireFormat.PLAIN_ZIP -> rawBytes
        }

        var manifestJsonText: String? = null
        var bundleJsonText: String? = null
        runCatching {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                var entries = 0
                var entry = zip.nextEntry
                while (entry != null) {
                    entries++
                    require(entries <= MsarArchiveSecurity.MAX_ZIP_ENTRIES) { "Too many archive entries" }
                    val safeName = MsarArchiveSecurity.validateZipEntryName(entry.name)
                    when (safeName) {
                        PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY ->
                            manifestJsonText = MsarArchiveSecurity.readBoundedBytes(
                                zip,
                                MsarArchiveSecurity.MAX_ENTRY_UNCOMPRESSED_BYTES,
                                safeName,
                            ).toString(Charsets.UTF_8)
                        PortableAuditBundle.ARCHIVE_JSON_ENTRY ->
                            bundleJsonText = MsarArchiveSecurity.readBoundedBytes(
                                zip,
                                MsarArchiveSecurity.MAX_ENTRY_UNCOMPRESSED_BYTES,
                                safeName,
                            ).toString(Charsets.UTF_8)
                    }
                    entry = zip.nextEntry
                }
            }
        }.onFailure { err ->
            throw InvalidMsarException("Corrupt .msar archive: ${err.message}", err)
        }

        val rawManifest = manifestJsonText
            ?: throw InvalidMsarException("Invalid .msar file: missing ${PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY}")
        val rawBundle = bundleJsonText
            ?: throw InvalidMsarException("Invalid .msar file: missing ${PortableAuditBundle.ARCHIVE_JSON_ENTRY}")

        val manifest = runCatching {
            dataJson.decodeFromString(MsarManifest.serializer(), rawManifest)
        }.getOrElse { throw InvalidMsarException("Malformed manifest.json in .msar archive", it) }

        val bundle = runCatching {
            dataJson.decodeFromString(PortableAuditBundle.serializer(), rawBundle)
        }.getOrElse { throw InvalidMsarException("Malformed audit_bundle.json in .msar archive", it) }

        validateSchemaVersion(manifest.schemaVersion, bundle.schemaVersion)

        val normalizedCode = BilingualText.normalizeNfc(bundle.input.society.code).trim().uppercase()
        val existingSoc = societyDao.getByNormalizedCode(normalizedCode)?.toDomain()
        val existingYear = existingSoc?.let { soc ->
            yearDao.getBySocietyAndLabel(soc.id, bundle.input.year.label)?.toDomain()
        }
        return MsarRestorePreview(
            manifest = manifest,
            bundle = bundle,
            existingSociety = existingSoc,
            existingYear = existingYear,
        )
    }

    private fun validateSchemaVersion(manifestVersion: Int, bundleVersion: Int) {
        if (manifestVersion < 1 || manifestVersion > PortableAuditBundle.CURRENT_SCHEMA_VERSION) {
            throw InvalidMsarException("Unsupported .msar manifest schema version $manifestVersion")
        }
        if (bundleVersion < 1 || bundleVersion > PortableAuditBundle.CURRENT_SCHEMA_VERSION) {
            throw InvalidMsarException("Unsupported .msar bundle schema version $bundleVersion")
        }
        if (manifestVersion != bundleVersion) {
            throw InvalidMsarException("Mismatched .msar schema versions (manifest=$manifestVersion, bundle=$bundleVersion)")
        }
    }

    suspend fun importYearFromMsar(
        inputStream: InputStream,
        conflictMode: RestoreConflictMode = RestoreConflictMode.CREATE_NEW_OR_COPY,
        password: String? = null,
    ): AuditYear {
        val preview = inspectMsar(inputStream, password)
        return restoreFromPreview(preview, conflictMode)
    }

    suspend fun restoreFromPreview(
        preview: MsarRestorePreview,
        conflictMode: RestoreConflictMode,
    ): AuditYear = persistImportedBundle(
        source = preview.bundle.input,
        conflictMode = conflictMode,
        targetExistingYearId = preview.existingYear?.id,
    )

    private suspend fun persistImportedBundle(
        source: AuditInput,
        conflictMode: RestoreConflictMode,
        targetExistingYearId: String? = null,
    ): AuditYear {
        val now = System.currentTimeMillis()
        val normalizedCode = BilingualText.normalizeNfc(source.society.code).trim().uppercase()

        return db.withTransaction {
            val existingSociety = societyDao.getByNormalizedCode(normalizedCode)?.toDomain()
            val targetSociety = existingSociety ?: source.society.copy(
                id = UUID.randomUUID().toString(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ).also { soc ->
                societyDao.insert(soc.toEntity())
            }
            headDao.insertAllIgnore(SystemHeadSeeds.createForSociety(targetSociety.id).map { it.toEntity() })

            // Map imported head IDs -> target society head IDs (by systemKey or matchKey)
            val existingHeads = headDao.getForSociety(targetSociety.id).map { it.toDomain() }
            val bySystemKey = existingHeads.filter { it.systemKey != null }.associateBy { it.systemKey!! }
            val byScheduleAndMatch = existingHeads.associateBy { it.schedule to it.matchKey }
            val headIdMap = mutableMapOf<String, String>()

            source.heads.forEach { srcHead ->
                val matched = srcHead.systemKey?.let { bySystemKey[it] }
                    ?: byScheduleAndMatch[srcHead.schedule to srcHead.matchKey]
                if (matched != null) {
                    headIdMap[srcHead.id] = matched.id
                } else {
                    val newId = UUID.randomUUID().toString()
                    headDao.insert(srcHead.copy(id = newId, societyId = targetSociety.id).toEntity())
                    headIdMap[srcHead.id] = newId
                }
            }

            fun remapHead(id: String): String = headIdMap[id] ?: id
            fun remapNullableHead(id: String?): String? = id?.let(::remapHead)

            val existingSameLabel = yearDao.getBySocietyAndLabel(targetSociety.id, source.year.label)
            val resolvedYearId: String
            val restoredYear: AuditYear

            if (conflictMode == RestoreConflictMode.OVERWRITE_EXISTING &&
                (targetExistingYearId != null || existingSameLabel != null)
            ) {
                val overwriteTarget = (targetExistingYearId?.let { yearDao.getById(it) } ?: existingSameLabel)!!.toDomain()
                resolvedYearId = overwriteTarget.id
                clearYearChildren(resolvedYearId)
                restoredYear = source.year.copy(
                    id = resolvedYearId,
                    societyId = targetSociety.id,
                    label = overwriteTarget.label,
                    carriedForwardFromYearId = overwriteTarget.carriedForwardFromYearId,
                    createdAtEpochMs = overwriteTarget.createdAtEpochMs,
                    updatedAtEpochMs = now,
                )
                yearDao.update(restoredYear.toEntity())
            } else {
                var candidateLabel = if (existingSameLabel == null) {
                    source.year.label
                } else {
                    "${source.year.label} (Imported)"
                }
                var copySuffix = 2
                while (yearDao.getBySocietyAndLabel(targetSociety.id, candidateLabel) != null) {
                    candidateLabel = "${source.year.label} (Imported $copySuffix)"
                    copySuffix++
                }
                resolvedYearId = UUID.randomUUID().toString()
                restoredYear = source.year.copy(
                    id = resolvedYearId,
                    societyId = targetSociety.id,
                    label = candidateLabel,
                    carriedForwardFromYearId = null,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                yearDao.insert(restoredYear.toEntity())
            }

            dataDao.upsertScheduleRowConfigs(
                source.scheduleRowConfigs.map { it.copy(yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity() }
            )
            dataDao.upsertOpeningBalances(
                source.openingBalances.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapNullableHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertPriorYearStatements(
                source.priorYearStatements.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapNullableHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertMilkPurchases(
                source.milkPurchases.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = resolvedYearId,
                        headId = remapHead(it.headId),
                        targetCreditorHeadId = remapHead(it.targetCreditorHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertMilkSales(
                source.milkSales.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = resolvedYearId,
                        headId = remapHead(it.headId),
                        customCounterHeadId = remapNullableHead(it.customCounterHeadId),
                        bankHeadId = remapNullableHead(it.bankHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertDayBookEntries(
                source.dayBookEntries.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertBankEntries(
                source.bankEntries.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = resolvedYearId,
                        headId = remapHead(it.headId),
                        bankHeadId = remapNullableHead(it.bankHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertUnionCalcConfig(UnionCalcConfigEntity(yearId = resolvedYearId, pendingDuePaise = source.unionPendingDue.paise))
            dataDao.upsertUnionLines(
                source.unionLines.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = resolvedYearId,
                        headId = remapHead(it.headId),
                        memberHeadId = remapNullableHead(it.memberHeadId),
                        societyHeadId = remapNullableHead(it.societyHeadId),
                        customTargetHeadId = remapNullableHead(it.customTargetHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertScheduleInputs(
                source.scheduleInputs.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertSchedule6Rows(
                source.schedule6Rows.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertStockItems(
                source.stockItems.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertFixedDeposits(
                source.fixedDeposits.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertManualAdjustments(source.manualAdjustments.copy(yearId = resolvedYearId).toEntity())
            dataDao.upsertConfirmations(
                source.confirmations.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = resolvedYearId).toEntity()
                }
            )
            restoredYear
        }
    }

    private suspend fun clearYearChildren(yearId: String) {
        dataDao.deleteScheduleRowConfigsForYear(yearId)
        dataDao.getOpeningBalances(yearId).forEach { dataDao.deleteOpeningBalanceById(it.id) }
        dataDao.getPriorYearStatements(yearId).forEach { dataDao.deletePriorStatementById(it.id) }
        dataDao.getMilkPurchases(yearId).forEach { dataDao.deleteMilkPurchaseById(it.id) }
        dataDao.getMilkSales(yearId).forEach { dataDao.deleteMilkSaleById(it.id) }
        dataDao.getDayBookEntries(yearId).forEach { dataDao.deleteDayBookEntryById(it.id) }
        dataDao.getBankEntries(yearId).forEach { dataDao.deleteBankEntryById(it.id) }
        dataDao.getUnionLines(yearId).forEach { dataDao.deleteUnionLineById(it.id) }
        dataDao.getScheduleInputs(yearId).forEach { dataDao.deleteScheduleInputById(it.id) }
        dataDao.getSchedule6Rows(yearId).forEach { dataDao.deleteSchedule6RowById(it.id) }
        dataDao.getStockItems(yearId).forEach { dataDao.deleteStockItemById(it.id) }
        dataDao.getFixedDeposits(yearId).forEach { dataDao.deleteFixedDepositById(it.id) }
        dataDao.getConfirmations(yearId).forEach { dataDao.deleteConfirmationById(it.id) }
    }

    /**
     * Retains at most the latest 5 rolling local backups in app-private storage (Section 15).
     * When App Lock is enabled (`encrypt = true`), encrypts snapshots with Android Keystore AES-256-GCM (`MSARKS01`).
     */
    fun saveRollingLocalBackup(
        yearId: String,
        bundle: PortableAuditBundle,
        encrypt: Boolean = false,
    ): File {
        val dir = File(context.filesDir, "rolling_backups").apply { mkdirs() }
        val seq = backupSeq.getAndIncrement().toString().padStart(12, '0')
        val ts = System.currentTimeMillis().toString().padStart(15, '0')
        val safeYearId = MsarArchiveSecurity.sanitizeFileComponent(yearId, "year")
        val jsonBytes = dataJson.encodeToString(PortableAuditBundle.serializer(), bundle).toByteArray(Charsets.UTF_8)
        val file = if (encrypt) {
            File(dir, "backup_${ts}_${seq}_${safeYearId}.msar.enc").apply {
                writeBytes(MsarCrypto.encryptWithKeystore(jsonBytes, pinProtector))
            }
        } else {
            File(dir, "backup_${ts}_${seq}_${safeYearId}.json").apply {
                writeBytes(jsonBytes)
            }
        }
        val existing = dir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".json") || it.name.endsWith(".msar.enc")) }
            ?.sortedByDescending { it.name }
            .orEmpty()
        existing.drop(MAX_ROLLING_BACKUPS).forEach { it.delete() }
        return file
    }

    suspend fun createRollingSnapshotForYear(yearId: String): File {
        val settings = repository.getOrCreateSettings(AppLanguage.EN)
        val input = repository.loadAuditInput(yearId)
        val bundle = PortableAuditBundle(
            schemaVersion = PortableAuditBundle.CURRENT_SCHEMA_VERSION,
            exportedAtIso = Instant.now().toString(),
            appLanguageTag = settings.appLanguage.tag,
            reportLanguageTag = settings.reportLanguage.tag,
            input = input,
        )
        return saveRollingLocalBackup(yearId, bundle, encrypt = settings.appLockEnabled)
    }

    fun listRollingBackups(): List<RollingBackupInfo> {
        val dir = File(context.filesDir, "rolling_backups")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".json") || it.name.endsWith(".msar.enc")) }
            ?.sortedByDescending { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    val bundle = decodeRollingBundle(file)
                    RollingBackupInfo(
                        file = file,
                        yearId = bundle.input.year.id,
                        societyCode = bundle.input.society.code,
                        yearLabel = bundle.input.year.label,
                        exportedAtIso = bundle.exportedAtIso,
                        sizeBytes = file.length(),
                    )
                }.getOrNull()
            }
            .orEmpty()
    }

    suspend fun inspectRollingBackup(file: File): MsarRestorePreview {
        val bundle = runCatching {
            decodeRollingBundle(file)
        }.getOrElse { err ->
            if (err is MsarDecryptionException) throw err
            throw InvalidMsarException("Corrupt local rolling backup: ${err.message}", err)
        }
        validateSchemaVersion(bundle.schemaVersion, bundle.schemaVersion)
        val normalizedCode = BilingualText.normalizeNfc(bundle.input.society.code).trim().uppercase()
        val existingSoc = societyDao.getByNormalizedCode(normalizedCode)?.toDomain()
        val existingYear = existingSoc?.let { soc ->
            yearDao.getBySocietyAndLabel(soc.id, bundle.input.year.label)?.toDomain()
        }
        return MsarRestorePreview(
            manifest = MsarManifest(
                schemaVersion = bundle.schemaVersion,
                societyCode = bundle.input.society.code,
                yearLabel = bundle.input.year.label,
                exportedAtIso = bundle.exportedAtIso,
            ),
            bundle = bundle,
            existingSociety = existingSoc,
            existingYear = existingYear,
        )
    }

    private fun decodeRollingBundle(file: File): PortableAuditBundle {
        val rawBytes = file.readBytes()
        val jsonBytes = when (MsarCrypto.detectFormat(rawBytes)) {
            MsarWireFormat.KEYSTORE_ENCRYPTED -> MsarCrypto.decryptWithKeystore(rawBytes, pinProtector)
            MsarWireFormat.PLAIN_ZIP -> rawBytes
            MsarWireFormat.PASSWORD_ENCRYPTED -> throw MsarPasswordRequiredException()
        }
        return dataJson.decodeFromString(PortableAuditBundle.serializer(), jsonBytes.toString(Charsets.UTF_8))
    }
}
