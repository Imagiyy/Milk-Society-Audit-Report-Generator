package com.mpcs.audit.core.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.db.UnionCalcConfigEntity
import com.mpcs.audit.core.data.mapper.dataJson
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.domain.AuditInput
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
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

@Singleton
class MsarBackupManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: AuditDatabase,
    private val repository: AuditRepository,
) {
    private val societyDao = db.societyDao()
    private val yearDao = db.auditYearDao()
    private val headDao = db.headDao()
    private val dataDao = db.auditYearDataDao()

    suspend fun exportYearToMsar(yearId: String, outputStream: OutputStream): PortableAuditBundle {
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
        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY))
            zip.write(dataJson.encodeToString(MsarManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_JSON_ENTRY))
            zip.write(dataJson.encodeToString(PortableAuditBundle.serializer(), bundle).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        saveRollingLocalBackup(yearId, bundle)
        return bundle
    }

    suspend fun importYearFromMsar(inputStream: InputStream): AuditYear {
        var bundleJsonText: String? = null
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == PortableAuditBundle.ARCHIVE_JSON_ENTRY) {
                    bundleJsonText = zip.readBytes().toString(Charsets.UTF_8)
                    break
                }
                entry = zip.nextEntry
            }
        }
        val raw = requireNotNull(bundleJsonText) { "Invalid .msar file: missing ${PortableAuditBundle.ARCHIVE_JSON_ENTRY}" }
        val bundle = dataJson.decodeFromString(PortableAuditBundle.serializer(), raw)
        require(bundle.schemaVersion <= PortableAuditBundle.CURRENT_SCHEMA_VERSION) {
            "Unsupported .msar schema version ${bundle.schemaVersion}"
        }
        return persistImportedBundle(bundle.input)
    }

    private suspend fun persistImportedBundle(source: AuditInput): AuditYear {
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
                headDao.insertAllIgnore(SystemHeadSeeds.createForSociety(soc.id).map { it.toEntity() })
            }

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

            val existingYear = yearDao.getBySocietyAndLabel(targetSociety.id, source.year.label)
            val finalLabel = if (existingYear == null) {
                source.year.label
            } else {
                "${source.year.label} (Imported)"
            }
            val newYearId = UUID.randomUUID().toString()
            val importedYear = source.year.copy(
                id = newYearId,
                societyId = targetSociety.id,
                label = finalLabel,
                carriedForwardFromYearId = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            yearDao.insert(importedYear.toEntity())

            dataDao.upsertScheduleRowConfigs(
                source.scheduleRowConfigs.map { it.copy(yearId = newYearId, headId = remapHead(it.headId)).toEntity() }
            )
            dataDao.upsertOpeningBalances(
                source.openingBalances.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapNullableHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertPriorYearStatements(
                source.priorYearStatements.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapNullableHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertMilkPurchases(
                source.milkPurchases.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = newYearId,
                        headId = remapHead(it.headId),
                        targetCreditorHeadId = remapHead(it.targetCreditorHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertMilkSales(
                source.milkSales.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = newYearId,
                        headId = remapHead(it.headId),
                        customCounterHeadId = remapNullableHead(it.customCounterHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertDayBookEntries(
                source.dayBookEntries.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertBankEntries(
                source.bankEntries.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertUnionCalcConfig(UnionCalcConfigEntity(yearId = newYearId, pendingDuePaise = source.unionPendingDue.paise))
            dataDao.upsertUnionLines(
                source.unionLines.map {
                    it.copy(
                        id = UUID.randomUUID().toString(),
                        yearId = newYearId,
                        headId = remapHead(it.headId),
                        memberHeadId = remapNullableHead(it.memberHeadId),
                        societyHeadId = remapNullableHead(it.societyHeadId),
                        customTargetHeadId = remapNullableHead(it.customTargetHeadId),
                    ).toEntity()
                }
            )
            dataDao.upsertScheduleInputs(
                source.scheduleInputs.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertSchedule6Rows(
                source.schedule6Rows.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertStockItems(
                source.stockItems.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertFixedDeposits(
                source.fixedDeposits.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId, headId = remapHead(it.headId)).toEntity()
                }
            )
            dataDao.upsertManualAdjustments(source.manualAdjustments.copy(yearId = newYearId).toEntity())
            dataDao.upsertConfirmations(
                source.confirmations.map {
                    it.copy(id = UUID.randomUUID().toString(), yearId = newYearId).toEntity()
                }
            )
            importedYear
        }
    }

    /**
     * Retains at most the latest 5 rolling local backups in app-private storage (Section 15).
     */
    fun saveRollingLocalBackup(yearId: String, bundle: PortableAuditBundle) {
        val dir = File(context.filesDir, "rolling_backups").apply { mkdirs() }
        val file = File(dir, "backup_${yearId}_${System.currentTimeMillis()}.json")
        file.writeText(dataJson.encodeToString(PortableAuditBundle.serializer(), bundle), Charsets.UTF_8)
        val existing = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        existing.drop(5).forEach { it.delete() }
    }
}
