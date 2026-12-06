package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopFileSecurity
import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.engine.AutoEntryExtractor
import com.mpcs.audit.core.engine.PostingRuleTable
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.export.desktop.DesktopPdfReportExporter
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.backup.MsarArchiveSecurity
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.rules.AuditRulesEngine
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.Executors

@Serializable
data class LiteStateDto(
    val societies: List<LiteSocietyDto>,
    val selectedSocietyId: String?,
    val years: List<LiteYearDto>,
    val selectedYearId: String?,
    val rcReceiptsTotal: String,
    val rcChargesTotal: String,
    val grossProfit: String,
    val netProfit: String,
    val bsAssetsTotal: String,
    val bsLiabilitiesTotal: String,
    val checks: List<LiteCheckDto>,
    val dayBookCount: Int,
    val bankCount: Int,
    val bankEntries: List<LiteBankEntryDto> = emptyList(),
    val autoBankRows: List<LiteAutoBankDto> = emptyList(),
    val bankAccounts: List<LiteBankAccountDto> = emptyList(),
    val bankOb: String = "0.00",
    val bankCredits: String = "0.00",
    val bankDebits: String = "0.00",
    val bankCb: String = "0.00",
    val milkPurchases: List<LiteMilkPurchaseDto> = emptyList(),
    val milkSales: List<LiteMilkSaleDto> = emptyList(),
    val milkPurchaseHeads: List<LiteHeadOptionDto> = emptyList(),
    val milkSaleHeads: List<LiteHeadOptionDto> = emptyList(),
    val allHeads: List<LiteHeadOptionDto> = emptyList(),
    val dayBookEntries: List<LiteDayBookDto> = emptyList(),
    val openingBalances: List<LiteOpeningDto> = emptyList(),
    val unionPendingDue: String = "0.00",
    val rawUnionPendingDue: String = "0",
    val unionLines: List<LiteUnionLineDto> = emptyList(),
    val unionSummary: LiteUnionSummaryDto? = null,
    val fixedDeposits: List<LiteFdDto> = emptyList(),
    val stockItems: List<LiteStockDto> = emptyList(),
    val currentYearNotesBySchedule: Map<String, List<String>> = emptyMap(),
    val sch9Rows: List<LiteSch9RowDto> = emptyList(),
    val priorNonStatRes: String = "0.00",
    val rawPriorNonStatRes: String = "",
    val statementRows: List<LiteStatementRowDto> = emptyList(),
)

@Serializable data class LiteSocietyDto(val id: String, val code: String, val nameEn: String, val nameTa: String)
@Serializable data class LiteYearDto(val id: String, val label: String, val status: String)
@Serializable data class LiteCheckDto(val id: String, val status: String, val message: String)
@Serializable data class LiteHeadOptionDto(
    val id: String,
    val label: String,
    val schedule: String,
    val systemKey: String? = null,
    val activeSchedules: List<String> = emptyList(),
)
@Serializable data class LiteMilkPurchaseDto(val id: String, val headId: String, val creditorHeadId: String, val label: String, val litres: String, val rawLitres: String, val amount: String, val rawAmount: String)
@Serializable data class LiteMilkSaleDto(
    val id: String,
    val saleType: String,
    val headId: String,
    val label: String,
    val litres: String,
    val rawLitres: String,
    val amount: String,
    val rawAmount: String,
    val customCounterTarget: String? = null,
    val customCounterHeadId: String? = null,
    val bankHeadId: String? = null,
)
@Serializable data class LiteDayBookDto(val id: String, val part: String, val category: String, val headId: String, val label: String, val amount: String, val rawAmount: String, val note: String, val customTargetSchedule: String? = null, val customTargetColumn: String? = null)
@Serializable data class LiteOpeningDto(val id: String, val kind: String, val headId: String? = null, val label: String, val amount: String, val rawAmount: String, val note: String = "")
@Serializable data class LiteUnionLineDto(val id: String, val section: String, val direction: String, val category: String, val headId: String, val label: String, val amount: String, val rawAmount: String)
@Serializable data class LiteUnionSummaryDto(
    val lastA: String,
    val curB: String,
    val pendC: String,
    val calcReceipt: String,
    val bankReceipt: String,
    val diff: String,
    val diffAbs: String = "0.00",
    val within5Accepted: Boolean = false,
)
@Serializable data class LiteBankAccountDto(val bankHeadId: String, val name: String, val ob: String, val credits: String, val debits: String, val cb: String)
@Serializable data class LiteBankEntryDto(
    val id: String,
    val side: String,
    val category: String,
    val bankHeadId: String,
    val bankName: String,
    val headId: String,
    val label: String,
    val amount: String,
    val rawAmount: String,
    val note: String,
)
@Serializable data class LiteAutoBankDto(val id: String, val isDebit: Boolean, val bankHeadId: String, val sourceLabel: String, val label: String, val amount: String)
@Serializable data class LiteStatementRowDto(val statementType: String, val lineKey: String, val label: String, val current: String, val prior: String, val rawPrior: String)
@Serializable data class LiteFdDto(val id: String, val headId: String, val label: String, val bankName: String, val fdNumber: String, val ob: String, val rawOb: String)
@Serializable data class LiteStockDto(val id: String, val headId: String, val isOpening: Boolean, val label: String, val qty: String, val rawQty: String, val rate: String, val rawRate: String, val value: String)
@Serializable data class LiteSch9RowDto(val headId: String, val label: String, val obA: String, val rawObA: String, val madeB: String, val rawMadeB: String, val releasedC: String, val rawReleasedC: String, val balance: String)

private data class CachedStateKey(
    val societyId: String?,
    val yearId: String?,
    val mutationVersion: Long,
)

/**
 * Hardened localhost-only WebView2 backend for Milk Audit Lite.
 *
 * Security & performance guarantees:
 * - Binds strictly to IPv4 loopback (`127.0.0.1`) with strict `Host`/`Origin` validation to block DNS rebinding & CSRF.
 * - Constant-time bearer check requiring `X-Lite-Token` header on `/api/...` (`?token=` accepted only on initial `/` bootstrap).
 * - Method enforcement (`POST` required for mutations), 256 KiB POST body limit, and canonical export path confinement.
 * - Daemon thread pool (`4` workers) + memoized `(societyId, yearId, mutationVersion)` state JSON cache.
 */
class LiteServer(
    private val storage: DesktopSqliteStorage,
    val token: String = UUID.randomUUID().toString(),
    port: Int = 0,
) {
    private val rules = AuditRulesEngine(storage)
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val tokenBytes = token.toByteArray(Charsets.UTF_8)
    private val executor = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "mpcs-lite-http").apply { isDaemon = true }
    }
    private val server: HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0).apply {
        executor = this@LiteServer.executor
    }

    @Volatile var selectedSocietyId: String? = null
    @Volatile var selectedYearId: String? = null
    @Volatile private var stateCache: Pair<CachedStateKey, String>? = null

    val port: Int get() = server.address.port
    val appUrl: String get() = "http://127.0.0.1:$port/?token=$token"

    init {
        server.createContext("/") { ex -> handleRoot(ex) }
        server.createContext("/api/state") { ex -> handleApiGet(ex) { buildStateJson() } }
        server.createContext("/api/select") { ex ->
            handlePost(ex) { params ->
                params["societyId"]?.takeIf { it.isNotBlank() }?.let { selectedSocietyId = it; selectedYearId = null }
                params["yearId"]?.takeIf { it.isNotBlank() }?.let { selectedYearId = it }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/society") { ex ->
            handlePost(ex) { params ->
                val code = params["code"]?.trim().orEmpty().uppercase()
                val nameEn = params["nameEn"]?.trim().orEmpty()
                val nameTa = params["nameTa"]?.trim().orEmpty().ifBlank { nameEn }
                require(code.isNotBlank() && nameEn.isNotBlank()) { "Code and English name required" }
                val now = System.currentTimeMillis()
                val soc = Society(UUID.randomUUID().toString(), code, nameEn, nameTa, now, now)
                runBlocking {
                    storage.insertSociety(soc)
                    storage.ensureSystemHeads(soc.id)
                }
                selectedSocietyId = soc.id
                selectedYearId = null
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/year") { ex ->
            handlePost(ex) { params ->
                val socId = selectedSocietyId ?: error("Select a society first")
                val label = params["label"]?.trim().orEmpty().ifBlank { "2024-25" }
                val startY = label.split("-").firstOrNull()?.toIntOrNull() ?: 2024
                val now = System.currentTimeMillis()
                val yr = AuditYear(
                    id = UUID.randomUUID().toString(),
                    societyId = socId,
                    label = label,
                    startDateIso = "$startY-04-01",
                    endDateIso = "${startY + 1}-03-31",
                    status = AuditYearStatus.DRAFT,
                    assumptions = AccountingAssumptions(),
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                runBlocking { storage.insertYear(yr) }
                selectedYearId = yr.id
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/milk/purchase") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val litres = Litres.parseOrNull(params["litres"] ?: "") ?: error("Invalid litres")
                val amt = Money.parseOrNull(params["amount"] ?: "") ?: error("Invalid amount")
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val heads = storage.getHeads(socId)
                    val headId = params["headId"]?.takeIf { it.isNotBlank() }
                        ?: heads.firstOrNull { it.schedule == ScheduleId.MILK_PURCHASE }?.id
                        ?: error("Purchase head not found")
                    val creditorId = params["creditorHeadId"]?.takeIf { it.isNotBlank() }
                        ?: heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }?.id
                        ?: heads.firstOrNull { it.schedule == ScheduleId.SCH_4_SUNDRY_CREDITORS }?.id
                        ?: headId
                    storage.saveMilkPurchase(yrId, MilkPurchase(editId, yrId, headId, creditorId, litres, amt))
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/milk/purchase/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Purchase id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteMilkPurchase(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/milk/sale") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val saleType = MilkSaleType.valueOf(params["saleType"] ?: "LOCAL")
                val litres = Litres.parseOrNull(params["litres"] ?: "") ?: error("Invalid litres")
                val amt = Money.parseOrNull(params["amount"] ?: "") ?: error("Invalid amount")
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val heads = storage.getHeads(socId)
                    val defaultSysKey = when (saleType) {
                        MilkSaleType.LOCAL -> SystemHeadKeys.MILK_SALE_LOCAL
                        MilkSaleType.UNION_COW -> SystemHeadKeys.MILK_SALE_UNION_COW
                        MilkSaleType.UNION_BUFFALO -> SystemHeadKeys.MILK_SALE_UNION_BUFFALO
                        MilkSaleType.STAFF_FREE -> SystemHeadKeys.MILK_SALE_STAFF_FREE
                        MilkSaleType.OTHER -> null
                    }
                    val headId = params["headId"]?.takeIf { it.isNotBlank() }
                        ?: defaultSysKey?.let { key -> heads.firstOrNull { it.systemKey == key }?.id }
                        ?: heads.firstOrNull { it.schedule == ScheduleId.MILK_SALE }?.id
                        ?: error("Sale head not found")
                    val counterTarget = if (saleType == MilkSaleType.OTHER) {
                        params["counterTarget"]?.takeIf { it.isNotBlank() }?.let { MilkSaleCounterTarget.valueOf(it) }
                            ?: MilkSaleCounterTarget.CASH_DAYBOOK
                    } else null
                    val counterHeadId = if (saleType == MilkSaleType.OTHER) {
                        params["counterHeadId"]?.takeIf { it.isNotBlank() }
                    } else null
                    val bankHeadId = if (saleType == MilkSaleType.OTHER && counterTarget == MilkSaleCounterTarget.BANK_CREDIT) {
                        params["bankHeadId"]?.takeIf { it.isNotBlank() }
                            ?: heads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                            ?: heads.firstOrNull { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }?.id
                    } else null
                    storage.saveMilkSale(
                        yrId,
                        MilkSale(
                            id = editId,
                            yearId = yrId,
                            saleType = saleType,
                            headId = headId,
                            customCounterTarget = counterTarget,
                            customCounterHeadId = counterHeadId,
                            litres = litres,
                            amount = amt,
                            bankHeadId = bankHeadId,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/milk/sale/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Sale id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteMilkSale(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/daybook") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val part = DayBookPart.valueOf(params["part"] ?: "RECEIPT")
                val cat = DayBookCategory.valueOf(params["category"] ?: "R1B_DIRECT_INCOME_MISC")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                val note = params["note"]?.take(200).orEmpty()
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                val otherHeading = params["otherHeading"].orEmpty()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.ensureSystemHeads(socId)
                    val heads = storage.getHeads(socId)
                    var targetSched: ScheduleId? = params["customTargetSchedule"]?.takeIf { it.isNotBlank() }?.let { ScheduleId.valueOf(it) }
                    var targetCol: ScheduleColumn? = params["customTargetColumn"]?.takeIf { it.isNotBlank() }?.let { ScheduleColumn.valueOf(it) }
                    val defaultSysKey = when (otherHeading) {
                        "SCH1_OTHER" -> {
                            targetSched = ScheduleId.SCH_1_TRADING_EXPENSES
                            targetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                            SystemHeadKeys.SCH1_OTHER_EXPENSES
                        }
                        "SCH2_OTHER" -> {
                            targetSched = ScheduleId.SCH_2_EC_EXPENSES
                            targetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                            SystemHeadKeys.SCH2_OTHER_EXPENSES
                        }
                        "SCH3_OTHER" -> {
                            targetSched = ScheduleId.SCH_3_MISC_INCOME
                            targetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                            SystemHeadKeys.SCH3_OTHER_INCOMES
                        }
                        else -> null
                    }
                    if ((cat == DayBookCategory.P2_OTHER || cat == DayBookCategory.R1_OTHER) && targetSched == null) {
                        targetSched = if (cat == DayBookCategory.P2_OTHER) ScheduleId.SCH_1_TRADING_EXPENSES else ScheduleId.SCH_3_MISC_INCOME
                        targetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                    }
                    val catDefaultSched = when (cat) {
                        DayBookCategory.R1E_BANK_WITHDRAWN, DayBookCategory.P2K_BANK_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
                        DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> ScheduleId.FIXED_ASSETS
                        DayBookCategory.P2L_FURNITURE_PURCHASED -> ScheduleId.FURNITURES
                        DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> ScheduleId.SHARE_INVESTMENTS
                        else -> null
                    }
                    val headId = params["headId"]?.takeIf { it.isNotBlank() }
                        ?: defaultSysKey?.let { key -> heads.firstOrNull { it.systemKey == key }?.id }
                        ?: targetSched?.let { s -> heads.firstOrNull { it.schedule == s }?.id }
                        ?: catDefaultSched?.let { s ->
                            heads.firstOrNull { it.schedule == s && it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                                ?: heads.firstOrNull { it.schedule == s }?.id
                        }
                        ?: heads.firstOrNull()?.id
                        ?: "sys"
                    storage.saveDayBookEntry(
                        yrId,
                        DayBookEntry(editId, yrId, part, cat, headId, targetSched, targetCol, amt, note),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/daybook/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Entry id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteDayBookEntry(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/opening") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val kind = OpeningKind.valueOf(params["kind"] ?: "CASH_OB")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                val note = params["note"]?.take(200).orEmpty().trim()
                val isOtherSub = params["subHead"] == "__OTHER__"
                val editId = params["id"]?.takeIf { it.isNotBlank() }
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val sched = when (kind) {
                        OpeningKind.SCH1_LAST_YEAR_DUE_C -> ScheduleId.SCH_1_TRADING_EXPENSES
                        OpeningKind.SCH2_LAST_YEAR_DUE_C -> ScheduleId.SCH_2_EC_EXPENSES
                        OpeningKind.SCH3_LAST_YEAR_DUE_C -> ScheduleId.SCH_3_MISC_INCOME
                        OpeningKind.SCH4_CREDITOR_OB -> ScheduleId.SCH_4_SUNDRY_CREDITORS
                        OpeningKind.SCH5_DEBTOR_OB -> ScheduleId.SCH_5_SUNDRY_DEBTORS
                        OpeningKind.SCH6_PAYABLE_OB -> ScheduleId.SCH_6_NET_PROFIT_SHARE
                        OpeningKind.SCH7_RESERVE_OB -> ScheduleId.SCH_7_RESERVES_FUNDS
                        OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB -> ScheduleId.SCH_9_NON_STATUTORY_RESERVES
                        OpeningKind.BANK_OB -> ScheduleId.BANK_ACCOUNT
                        OpeningKind.FURNITURES_OB -> ScheduleId.FURNITURES
                        OpeningKind.FIXED_ASSETS_OB -> ScheduleId.FIXED_ASSETS
                        OpeningKind.SHARE_INVESTMENT_OB -> ScheduleId.SHARE_INVESTMENTS
                        else -> null
                    }
                    val strictRequiresHead = kind in setOf(
                        OpeningKind.SCH1_LAST_YEAR_DUE_C,
                        OpeningKind.SCH2_LAST_YEAR_DUE_C,
                        OpeningKind.SCH3_LAST_YEAR_DUE_C,
                        OpeningKind.SCH4_CREDITOR_OB,
                        OpeningKind.SCH5_DEBTOR_OB,
                        OpeningKind.SCH6_PAYABLE_OB,
                        OpeningKind.SCH7_RESERVE_OB,
                        OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
                    )
                    val resolvedHeadId = when {
                        sched == null -> null
                        isOtherSub -> resolveOrCreateLiteOtherHead(socId, sched, note).id
                        else -> {
                            val explicitHead = params["headId"]?.takeIf { it.isNotBlank() }
                            when {
                                explicitHead != null -> explicitHead
                                kind == OpeningKind.BANK_OB -> {
                                    storage.getHeads(socId).firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                                        ?: storage.getHeads(socId).firstOrNull { it.schedule == ScheduleId.BANK_ACCOUNT }?.id
                                }
                                strictRequiresHead -> storage.getHeads(socId).firstOrNull { it.schedule == sched }?.id
                                    ?: error("Sub-heading required for ${kind.name}")
                                else -> null
                            }
                        }
                    }
                    val existingMatchId = if (editId == null) {
                        storage.getAuditInput(yrId)?.openingBalances
                            ?.firstOrNull { it.kind == kind && it.headId == resolvedHeadId }
                            ?.id
                    } else null
                    val id = editId ?: existingMatchId ?: UUID.randomUUID().toString()
                    storage.saveOpeningBalance(
                        yrId,
                        OpeningBalance(id, yrId, kind, resolvedHeadId, amt, note),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/opening/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Opening id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteOpeningBalanceById(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/union/pending") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.saveUnionConfig(yrId, mapOf("unionPendingDuePaise" to amt.paise.toString()))
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/union") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val section = UnionSection.valueOf(params["section"] ?: "CURRENT_YEAR")
                val direction = UnionDirection.valueOf(params["direction"] ?: "DEDUCTION")
                val category = UnionLineCategory.valueOf(params["category"] ?: "DED_PURCHASE_CATTLE_FEED")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val headId = params["headId"]?.takeIf { it.isNotBlank() }
                        ?: storage.getHeads(socId).firstOrNull()?.id
                        ?: error("Head required")
                    storage.saveUnionLine(
                        yrId,
                        UnionLine(
                            id = editId,
                            yearId = yrId,
                            section = section,
                            direction = direction,
                            category = category,
                            headId = headId,
                            amount = amt,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/union/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Union line id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteUnionLine(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/fd") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val bank = params["bankName"]?.trim().orEmpty().ifBlank { error("Bank name required") }
                val fdNo = params["fdNumber"]?.trim().orEmpty().ifBlank { error("FD number required") }
                val obAmt = Money.parseOrNull(params["ob"] ?: "0") ?: error("Invalid O/B amount")
                val otherNote = params["otherNote"]?.trim().orEmpty()
                val rawHead = params["headId"]?.trim().orEmpty()
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val resolvedHeadId = when {
                        rawHead == "__OTHER__" -> resolveOrCreateLiteOtherHead(socId, ScheduleId.SCH_8_FIXED_DEPOSITS, otherNote).id
                        rawHead.isNotBlank() -> rawHead
                        else -> storage.getHeads(socId).firstOrNull { it.systemKey == SystemHeadKeys.SCH8_FIXED_DEPOSIT }?.id
                            ?: storage.getHeads(socId).firstOrNull { it.schedule == ScheduleId.SCH_8_FIXED_DEPOSITS }?.id
                            ?: error("Schedule 8 FD head not found")
                    }
                    val existingFd = storage.getAuditInput(yrId)?.fixedDeposits?.firstOrNull { it.id == editId }
                    storage.saveFixedDeposit(
                        yrId,
                        FixedDeposit(
                            id = editId,
                            yearId = yrId,
                            headId = resolvedHeadId,
                            bankName = bank,
                            fdNumber = fdNo,
                            ob = obAmt,
                            placed = existingFd?.placed ?: Money.ZERO,
                            matured = existingFd?.matured ?: Money.ZERO,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/fd/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("FD id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteFixedDeposit(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/stock") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val headId = params["headId"]?.takeIf { it.isNotBlank() } ?: error("Stock head required")
                val qty = Money.parseOrNull(params["qty"] ?: "1") ?: error("Invalid qty")
                val rate = Money.parseOrNull(params["rate"] ?: "0") ?: error("Invalid rate")
                val value = Money((qty.paise * rate.paise) / 100L)
                val isOpening = (params["isOpening"] ?: "true").toBoolean()
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val h = storage.getHeads(socId).firstOrNull { it.id == headId } ?: error("Stock head not found")
                    storage.saveStockItem(
                        yrId,
                        StockItem(
                            id = editId,
                            yearId = yrId,
                            headId = headId,
                            nameEn = h.nameEn,
                            nameTa = h.nameTa,
                            quantityScaled = qty.paise,
                            rate = rate,
                            value = value,
                            isOpening = isOpening,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/stock/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Stock id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteStockItem(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/schedule9") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val rawHead = params["headId"].orEmpty()
                val customName = params["otherName"]?.trim().orEmpty()
                val obA = Money.parseOrNull(params["obA"]?.ifBlank { "0" } ?: "0") ?: error("Invalid O/B A amount")
                val madeB = Money.parseOrNull(params["madeB"]?.ifBlank { "0" } ?: "0") ?: error("Invalid Reservation made B amount")
                val relC = Money.parseOrNull(params["releasedC"]?.ifBlank { "0" } ?: "0") ?: error("Invalid Reservation released C amount")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.ensureSystemHeads(socId)
                    val headId = if (rawHead == "__OTHER__") {
                        resolveOrCreateLiteOtherHead(socId, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, customName).id
                    } else {
                        rawHead.takeIf { it.isNotBlank() }
                            ?: storage.getHeads(socId).firstOrNull { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }?.id
                            ?: error("Schedule 9 head not found")
                    }
                    val input = storage.getAuditInput(yrId)
                    val existingOb = input?.openingBalances?.firstOrNull {
                        it.kind == OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB && it.headId == headId
                    }
                    if (obA.isZero && existingOb != null) {
                        storage.deleteOpeningBalanceById(existingOb.id)
                    } else if (!obA.isZero) {
                        storage.saveOpeningBalance(
                            yrId,
                            OpeningBalance(
                                id = existingOb?.id ?: UUID.randomUUID().toString(),
                                yearId = yrId,
                                kind = OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
                                headId = headId,
                                amount = obA,
                            ),
                        )
                    }
                    val existingB = input?.scheduleInputs?.firstOrNull {
                        it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES &&
                            it.headId == headId &&
                            it.column == ScheduleColumn.COL_9B_RESERVATION_MADE
                    }
                    storage.saveScheduleInput(
                        yrId,
                        ScheduleInput(
                            id = existingB?.id ?: UUID.randomUUID().toString(),
                            yearId = yrId,
                            schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                            headId = headId,
                            column = ScheduleColumn.COL_9B_RESERVATION_MADE,
                            amount = madeB,
                        ),
                    )
                    val existingC = input?.scheduleInputs?.firstOrNull {
                        it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES &&
                            it.headId == headId &&
                            it.column == ScheduleColumn.COL_9C_RESERVATION_RELEASED
                    }
                    storage.saveScheduleInput(
                        yrId,
                        ScheduleInput(
                            id = existingC?.id ?: UUID.randomUUID().toString(),
                            yearId = yrId,
                            schedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                            headId = headId,
                            column = ScheduleColumn.COL_9C_RESERVATION_RELEASED,
                            amount = relC,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/prior/nsr") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val amt = Money.parseOrNull(params["amount"]?.ifBlank { "0" } ?: "0") ?: error("Invalid amount")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val existing = storage.getAuditInput(yrId)?.priorYearStatements?.firstOrNull {
                        it.statementType == PriorStatementType.BS_LIABILITIES &&
                            it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
                    }
                    storage.savePriorYearLine(
                        yrId,
                        PriorYearStatementLine(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            yearId = yrId,
                            statementType = PriorStatementType.BS_LIABILITIES,
                            lineKey = StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES,
                            labelEn = "Non-Statutory Reserves",
                            labelTa = "சட்டப்பூர்வமற்ற காப்பு நிதிகள்",
                            sortOrder = existing?.sortOrder ?: 90,
                            amount = amt,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/prior/line") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val type = PriorStatementType.valueOf(params["statementType"] ?: "RC_RECEIPTS")
                val lineKey = params["lineKey"]?.takeIf { it.isNotBlank() } ?: "custom_${System.currentTimeMillis()}"
                val labelEn = params["labelEn"]?.trim()?.ifBlank { lineKey } ?: lineKey
                val labelTa = params["labelTa"]?.trim()?.ifBlank { labelEn } ?: labelEn
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid prior amount")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val existing = storage.getAuditInput(yrId)?.priorYearStatements?.firstOrNull {
                        it.statementType == type && it.lineKey == lineKey
                    }
                    storage.savePriorYearLine(
                        yrId,
                        PriorYearStatementLine(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            yearId = yrId,
                            statementType = type,
                            headId = existing?.headId,
                            lineKey = lineKey,
                            labelEn = labelEn,
                            labelTa = labelTa,
                            sortOrder = existing?.sortOrder ?: 50,
                            amount = amt,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/bank/account") { ex ->
            handlePost(ex) { params ->
                val socId = selectedSocietyId ?: error("Select a society first")
                val nameEn = params["nameEn"]?.trim()?.takeIf { it.isNotBlank() } ?: error("Bank name required")
                val nameTa = params["nameTa"]?.trim()?.takeIf { it.isNotBlank() } ?: nameEn
                runBlocking {
                    storage.ensureSystemHeads(socId)
                    rules.createManualHead(
                        socId,
                        Head(
                            id = UUID.randomUUID().toString(),
                            societyId = socId,
                            nameEn = nameEn,
                            nameTa = nameTa,
                            schedule = ScheduleId.BANK_ACCOUNT,
                            kind = HeadKind.BANK_ACCOUNT,
                            isSystem = false,
                            sortOrder = 950,
                            matchKey = nameEn.lowercase(),
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/bank") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val socId = selectedSocietyId ?: error("Select a society first")
                val side = BankSide.valueOf(params["side"] ?: "CREDIT")
                val cat = BankCategory.valueOf(params["category"] ?: "C_UNION_BILL_PAYMENT")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                val note = params["note"]?.take(200).orEmpty()
                val editId = params["id"]?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                val customSched = params["customTargetSchedule"]?.takeIf { it.isNotBlank() }?.let { ScheduleId.valueOf(it) }
                val customCol = params["customTargetColumn"]?.takeIf { it.isNotBlank() }?.let { ScheduleColumn.valueOf(it) }
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.ensureSystemHeads(socId)
                    val heads = storage.getHeads(socId)
                    val bankHeadId = params["bankHeadId"]?.takeIf { it.isNotBlank() }
                        ?: heads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                        ?: heads.firstOrNull { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }?.id
                    val defaultHead = when {
                        customSched != null -> heads.firstOrNull { it.schedule == customSched }?.id
                        cat == BankCategory.D_BANK_COMMISSION -> heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH2_BANK_COMMISSION }?.id
                            ?: heads.firstOrNull { it.schedule == ScheduleId.SCH_2_EC_EXPENSES }?.id
                        cat == BankCategory.C_UNION_BILL_PAYMENT -> heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }?.id
                            ?: heads.firstOrNull { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }?.id
                        cat == BankCategory.C_MISC_INCOME -> heads.firstOrNull { it.schedule == ScheduleId.SCH_3_MISC_INCOME }?.id
                        cat == BankCategory.D_CASH_WITHDRAWN || cat == BankCategory.C_CASH_DEPOSIT -> bankHeadId
                        else -> null
                    }
                    val headId = params["headId"]?.takeIf { it.isNotBlank() } ?: defaultHead ?: heads.firstOrNull()?.id ?: "sys"
                    storage.saveBankEntry(
                        yrId,
                        BankEntry(
                            id = editId,
                            yearId = yrId,
                            side = side,
                            category = cat,
                            headId = headId,
                            customTargetSchedule = customSched,
                            customTargetColumn = customCol,
                            amount = amt,
                            note = note,
                            bankHeadId = bankHeadId,
                        ),
                    )
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/bank/delete") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val id = params["id"]?.takeIf { it.isNotBlank() } ?: error("Bank entry id required")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.deleteBankEntry(id)
                }
                stateCache = null
                buildStateJson()
            }
        }
        server.createContext("/api/export") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val kind = params["kind"] ?: "pdf"
                val outDir = File(System.getProperty("user.home"), "MPCS_Lite_Exports")
                DesktopFileSecurity.restrictDirectoryToOwner(outDir)
                val input = runBlocking { storage.getAuditInput(yrId) } ?: error("Year not found")
                val safeCode = MsarArchiveSecurity.sanitizeFileComponent(input.society.code, "MPCS")
                val safeYear = MsarArchiveSecurity.sanitizeFileComponent(input.year.label, "audit")
                val result = AuditEngine.compute(input)
                val req = ReportExportRequest(
                    input = input,
                    result = result,
                    reportLanguage = AppLanguage.BILINGUAL,
                    allowDraftWhenFailingChecks = true,
                    scope = ExportScope.FullBundle,
                )
                val ext = when (kind) {
                    "xlsx" -> "xlsx"
                    "msar" -> "msar"
                    else -> "pdf"
                }
                val candidate = File(outDir, "${safeCode}_${safeYear}.$ext")
                require(candidate.canonicalFile.toPath().startsWith(outDir.canonicalFile.toPath())) {
                    "Invalid export path rejected"
                }
                val outFile = when (ext) {
                    "xlsx" -> DesktopPdfReportExporter.exportXlsx(req, candidate)
                    "msar" -> candidate.also { f -> runBlocking { storage.exportYearMsar(yrId, f, null) } }
                    else -> DesktopPdfReportExporter.exportPdf(req, candidate)
                }
                DesktopFileSecurity.restrictFileToOwner(outFile)
                json.encodeToString(mapOf("exported" to outFile.absolutePath))
            }
        }
    }

    fun start() = server.start()
    fun stop() {
        server.stop(0)
        executor.shutdownNow()
    }

    private fun buildStateJson(): String = runBlocking {
        val currentVersion = storage.mutationVersion
        val cached = stateCache
        if (cached != null &&
            cached.first.societyId == selectedSocietyId &&
            cached.first.yearId == selectedYearId &&
            cached.first.mutationVersion == currentVersion
        ) {
            return@runBlocking cached.second
        }

        val socList = firstOrNullOrEmpty(storage)
        val activeSocId = selectedSocietyId?.takeIf { id -> socList.any { it.id == id } } ?: socList.firstOrNull()?.id
        selectedSocietyId = activeSocId
        if (activeSocId != null) {
            storage.ensureSystemHeads(activeSocId)
        }

        val years = if (activeSocId != null) storage.getYears(activeSocId) else emptyList()
        val activeYearId = selectedYearId?.takeIf { id -> years.any { it.id == id } } ?: years.firstOrNull()?.id
        selectedYearId = activeYearId

        val input = activeYearId?.let { storage.getAuditInput(it) }
        val result = input?.let { AuditEngine.compute(it) }
        fun f(m: Money?) = IndianNumberFormatter.formatMoney(m ?: Money.ZERO)

        val headsById = input?.heads?.associateBy { it.id }.orEmpty()
        val dto = LiteStateDto(
            societies = socList.map { LiteSocietyDto(it.id, it.code, it.nameEn, it.nameTa) },
            selectedSocietyId = activeSocId,
            years = years.map { LiteYearDto(it.id, it.label, it.status.name) },
            selectedYearId = activeYearId,
            rcReceiptsTotal = f(result?.rcReceiptsTotal),
            rcChargesTotal = f(result?.rcChargesTotal),
            grossProfit = f(result?.grossProfit),
            netProfit = f(result?.netProfit),
            bsAssetsTotal = f(result?.bsAssetsTotal),
            bsLiabilitiesTotal = f(result?.bsLiabilitiesTotal),
            checks = result?.checkReport?.items?.map { LiteCheckDto(it.checkId, it.status.name, it.messageEn) } ?: emptyList(),
            dayBookCount = input?.dayBookEntries?.size ?: 0,
            bankCount = input?.bankEntries?.size ?: 0,
            bankEntries = run {
                val defBankId = input?.let { PostingRuleTable.resolveDefaultBankHeadId(it) }.orEmpty()
                input?.bankEntries?.map { be ->
                    val bId = be.bankHeadId ?: defBankId
                    val bName = headsById[bId]?.nameEn ?: "Primary Bank"
                    val hLbl = headsById[be.headId]?.nameEn ?: be.headId
                    val tgt = be.customTargetSchedule?.let { " → ${it.name}" }.orEmpty()
                    LiteBankEntryDto(
                        id = be.id,
                        side = be.side.name,
                        category = be.category.name,
                        bankHeadId = bId,
                        bankName = bName,
                        headId = be.headId,
                        label = "${be.side.name} · [$bName] · ${be.category.name} · $hLbl$tgt",
                        amount = f(be.amount),
                        rawAmount = be.amount.toBigDecimal().toPlainString(),
                        note = be.note,
                    )
                }.orEmpty()
            },
            autoBankRows = if (input != null && result != null) {
                val cr = AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = false).map { r ->
                    LiteAutoBankDto(r.id, isDebit = false, bankHeadId = r.bankHeadId.orEmpty(), sourceLabel = r.sourceScreenLabelEn, label = r.headNameEn, amount = f(r.amount))
                }
                val dr = AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = true).map { r ->
                    LiteAutoBankDto(r.id, isDebit = true, bankHeadId = r.bankHeadId.orEmpty(), sourceLabel = r.sourceScreenLabelEn, label = r.headNameEn, amount = f(r.amount))
                }
                cr + dr
            } else emptyList(),
            bankAccounts = result?.bankAccounts?.map { acct ->
                val bName = headsById[acct.bankHeadId]?.nameEn ?: acct.bankHeadId
                LiteBankAccountDto(
                    bankHeadId = acct.bankHeadId,
                    name = bName,
                    ob = f(acct.openingBalance),
                    credits = f(acct.creditsTotal),
                    debits = f(acct.debitsTotal),
                    cb = f(acct.closingBalance),
                )
            }.orEmpty(),
            bankOb = f(result?.bankOb),
            bankCredits = f(result?.bankCreditsTotal),
            bankDebits = f(result?.bankDebitsTotal),
            bankCb = f(result?.bankCb),
            milkPurchases = input?.milkPurchases?.map { mp ->
                val lbl = headsById[mp.headId]?.nameEn ?: mp.headId
                LiteMilkPurchaseDto(
                    id = mp.id,
                    headId = mp.headId,
                    creditorHeadId = mp.targetCreditorHeadId,
                    label = lbl,
                    litres = IndianNumberFormatter.formatLitres(mp.litres),
                    rawLitres = mp.litres.toBigDecimal().toPlainString(),
                    amount = f(mp.amount),
                    rawAmount = mp.amount.toBigDecimal().toPlainString(),
                )
            } ?: emptyList(),
            milkSales = input?.milkSales?.map { ms ->
                val lbl = headsById[ms.headId]?.nameEn ?: ms.headId
                LiteMilkSaleDto(
                    id = ms.id,
                    saleType = ms.saleType.name,
                    headId = ms.headId,
                    label = "${ms.saleType.name} · $lbl",
                    litres = IndianNumberFormatter.formatLitres(ms.litres),
                    rawLitres = ms.litres.toBigDecimal().toPlainString(),
                    amount = f(ms.amount),
                    rawAmount = ms.amount.toBigDecimal().toPlainString(),
                    customCounterTarget = ms.customCounterTarget?.name,
                    customCounterHeadId = ms.customCounterHeadId,
                    bankHeadId = ms.bankHeadId,
                )
            } ?: emptyList(),
            milkPurchaseHeads = input?.heads?.filter { it.schedule == ScheduleId.MILK_PURCHASE }?.map {
                LiteHeadOptionDto(it.id, "${it.nameEn} / ${it.nameTa}", it.schedule.name, it.systemKey)
            } ?: emptyList(),
            milkSaleHeads = input?.heads?.filter { it.schedule == ScheduleId.MILK_SALE }?.map {
                LiteHeadOptionDto(it.id, "${it.nameEn} / ${it.nameTa}", it.schedule.name, it.systemKey)
            } ?: emptyList(),
            allHeads = run {
                val activeBySched = if (input == null) emptyMap() else {
                    ScheduleId.entries.associateWith { s -> OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, s) }
                }
                input?.heads?.map { h ->
                    val lbl = when (h.systemKey) {
                        SystemHeadKeys.SCH5_UNION_MILK_SALES -> "Net receivable A – Union Account (${h.nameEn})"
                        SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE -> "Net payable A – Milk Purchase (${h.nameEn})"
                        else -> "${h.nameEn} / ${h.nameTa}"
                    }
                    val activeFor = activeBySched.entries.filter { (_, ids) -> h.id in ids }.map { it.key.name }
                    LiteHeadOptionDto(h.id, lbl, h.schedule.name, h.systemKey, activeFor)
                } ?: emptyList()
            },
            dayBookEntries = input?.dayBookEntries?.map { d ->
                val hLbl = headsById[d.headId]?.nameEn ?: d.headId
                val tgt = d.customTargetSchedule?.let { " → ${it.name}" }.orEmpty()
                LiteDayBookDto(
                    id = d.id,
                    part = d.part.name,
                    category = d.category.name,
                    headId = d.headId,
                    label = "${d.part.name} · ${d.category.name} · $hLbl$tgt",
                    amount = f(d.amount),
                    rawAmount = d.amount.toBigDecimal().toPlainString(),
                    note = d.note,
                    customTargetSchedule = d.customTargetSchedule?.name,
                    customTargetColumn = d.customTargetColumn?.name,
                )
            } ?: emptyList(),
            openingBalances = input?.openingBalances?.map { ob ->
                val h = ob.headId?.let { headsById[it] }
                val sub = when (h?.systemKey) {
                    SystemHeadKeys.SCH5_UNION_MILK_SALES -> "Net receivable A – Union Account"
                    SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE -> "Net payable A – Milk Purchase"
                    else -> h?.nameEn ?: "Standard"
                }
                val nTag = if (ob.note.isNotBlank()) " [${ob.note}]" else ""
                LiteOpeningDto(
                    id = ob.id,
                    kind = ob.kind.name,
                    headId = ob.headId,
                    label = "${ob.kind.name} › $sub$nTag",
                    amount = f(ob.amount),
                    rawAmount = ob.amount.toBigDecimal().toPlainString(),
                    note = ob.note,
                )
            } ?: emptyList(),
            unionPendingDue = f(input?.unionPendingDue),
            rawUnionPendingDue = (input?.unionPendingDue ?: Money.ZERO).toBigDecimal().toPlainString(),
            unionLines = input?.unionLines?.map { ul ->
                val h = headsById[ul.headId]
                val hLbl = h?.nameEn ?: ul.headId
                LiteUnionLineDto(
                    id = ul.id,
                    section = ul.section.name,
                    direction = ul.direction.name,
                    category = ul.category.name,
                    headId = ul.headId,
                    label = "${ul.section.name} · ${ul.direction.name} · ${ul.category.name} · $hLbl",
                    amount = f(ul.amount),
                    rawAmount = ul.amount.toBigDecimal().toPlainString(),
                )
            } ?: emptyList(),
            unionSummary = result?.unionReconciliation?.let { u ->
                val within5 = !u.receiptDifference.isZero &&
                    u.receiptDifference.abs() <= Money.ofRupees(5) &&
                    result.unionPaymentDifferencePosted == u.receiptDifference
                LiteUnionSummaryDto(
                    lastA = f(u.netLastYearReceivableA),
                    curB = f(u.netCurrentYearReceivableB),
                    pendC = f(u.netPendingDueC),
                    calcReceipt = f(u.calculatedUnionReceipt),
                    bankReceipt = f(u.bankEnteredUnionReceipt),
                    diff = f(u.receiptDifference),
                    diffAbs = f(u.receiptDifference.abs()),
                    within5Accepted = within5,
                )
            },
            fixedDeposits = input?.fixedDeposits?.map { fd ->
                val h = headsById[fd.headId]
                val hLbl = h?.nameEn?.let { " [$it]" }.orEmpty()
                LiteFdDto(
                    id = fd.id,
                    headId = fd.headId,
                    label = "${fd.bankName} · #${fd.fdNumber}$hLbl",
                    bankName = fd.bankName,
                    fdNumber = fd.fdNumber,
                    ob = f(fd.ob),
                    rawOb = fd.ob.toBigDecimal().toPlainString(),
                )
            } ?: emptyList(),
            stockItems = input?.stockItems?.map { st ->
                LiteStockDto(
                    id = st.id,
                    headId = st.headId,
                    isOpening = st.isOpening,
                    label = st.nameEn,
                    qty = Money(st.quantityScaled).toBigDecimal().toPlainString(),
                    rawQty = Money(st.quantityScaled).toBigDecimal().toPlainString(),
                    rate = f(st.rate),
                    rawRate = st.rate.toBigDecimal().toPlainString(),
                    value = f(st.value),
                )
            } ?: emptyList(),
            currentYearNotesBySchedule = if (input == null) emptyMap() else {
                ScheduleId.entries.associate { s ->
                    s.name to OpeningSubHeadCatalog.currentYearNotesForSchedule(input, s)
                }.filterValues { it.isNotEmpty() }
            },
            sch9Rows = run {
                val sch9Res = result?.schedules?.get(ScheduleId.SCH_9_NON_STATUTORY_RESERVES)
                val rowsByHead = sch9Res?.rows?.associateBy { it.headId }.orEmpty()
                input?.heads
                    ?.filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }
                    ?.sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
                    ?.map { h ->
                        val r = rowsByHead[h.id]
                        LiteSch9RowDto(
                            headId = h.id,
                            label = "${h.nameTa} / ${h.nameEn}",
                            obA = f(r?.colA),
                            rawObA = (r?.colA ?: Money.ZERO).toBigDecimal().toPlainString(),
                            madeB = f(r?.colB),
                            rawMadeB = (r?.colB ?: Money.ZERO).toBigDecimal().toPlainString(),
                            releasedC = f(r?.colC),
                            rawReleasedC = (r?.colC ?: Money.ZERO).toBigDecimal().toPlainString(),
                            balance = f(r?.closingOrTotal),
                        )
                    }.orEmpty()
            },
            priorNonStatRes = f(
                input?.priorYearStatements?.firstOrNull {
                    it.statementType == PriorStatementType.BS_LIABILITIES &&
                        it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
                }?.amount,
            ),
            rawPriorNonStatRes = (
                input?.priorYearStatements?.firstOrNull {
                    it.statementType == PriorStatementType.BS_LIABILITIES &&
                        it.lineKey == StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
                }?.amount ?: Money.ZERO
                ).toBigDecimal().toPlainString(),
            statementRows = if (result == null) emptyList() else buildList {
                fun addAll(t: PriorStatementType, list: List<StatementLineResult>) {
                    list.forEach { l ->
                        add(LiteStatementRowDto(t.name, l.lineKey, l.labelEn, f(l.currentAmount), f(l.priorAmount), l.priorAmount.toBigDecimal().toPlainString()))
                    }
                }
                addAll(PriorStatementType.RC_RECEIPTS, result.rcReceipts)
                addAll(PriorStatementType.RC_CHARGES, result.rcCharges)
                addAll(PriorStatementType.TRADING_EXPENDITURE, result.tradingExpenditure)
                addAll(PriorStatementType.TRADING_INCOME, result.tradingIncome)
                addAll(PriorStatementType.PL_EXPENDITURE, result.plExpenditure)
                addAll(PriorStatementType.PL_INCOME, result.plIncome)
                addAll(PriorStatementType.BS_LIABILITIES, result.bsLiabilities)
                addAll(PriorStatementType.BS_ASSETS, result.bsAssets)
            },
        )
        val encoded = json.encodeToString(dto)
        stateCache = CachedStateKey(activeSocId, activeYearId, storage.mutationVersion) to encoded
        encoded
    }

    private suspend fun resolveOrCreateLiteOtherHead(societyId: String, schedule: ScheduleId, note: String): Head {
        val clean = note.trim()
        val en = clean.ifBlank { "Other" }
        val ta = clean.ifBlank { "பிற" }
        val existing = storage.getHeads(societyId).firstOrNull {
            it.schedule == schedule && (it.nameEn.equals(en, ignoreCase = true) || it.nameTa.equals(ta, ignoreCase = true))
        }
        if (existing != null) return existing
        val kind = when (schedule) {
            ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES -> HeadKind.EXPENSE
            ScheduleId.SCH_3_MISC_INCOME -> HeadKind.INCOME
            ScheduleId.SCH_4_SUNDRY_CREDITORS -> HeadKind.CREDITOR
            ScheduleId.SCH_5_SUNDRY_DEBTORS -> HeadKind.DEBTOR
            ScheduleId.SCH_6_NET_PROFIT_SHARE -> HeadKind.PROFIT_SHARE
            ScheduleId.SCH_7_RESERVES_FUNDS -> HeadKind.RESERVE_FUND
            ScheduleId.SCH_8_FIXED_DEPOSITS -> HeadKind.FIXED_DEPOSIT
            ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> HeadKind.NON_STATUTORY_RESERVE
            ScheduleId.MILK_PURCHASE -> HeadKind.MILK_PURCHASE
            ScheduleId.MILK_SALE -> HeadKind.MILK_SALE
            ScheduleId.SHARE_CAPITAL, ScheduleId.FIXED_ASSETS, ScheduleId.FURNITURES, ScheduleId.SHARE_INVESTMENTS -> HeadKind.CAPITAL_OR_ASSET
            ScheduleId.BANK_ACCOUNT -> HeadKind.BANK_ACCOUNT
            ScheduleId.STOCK_ITEM -> HeadKind.STOCK
        }
        val created = Head(
            id = UUID.randomUUID().toString(),
            societyId = societyId,
            nameEn = en,
            nameTa = ta,
            schedule = schedule,
            kind = kind,
            isSystem = false,
            sortOrder = 950,
            retainedOrPayable = if (schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE) Sch6HeadType.PAYABLE else null,
            matchKey = en.lowercase(),
        )
        rules.createManualHead(societyId, created)
        return storage.getHeads(societyId).first { it.schedule == schedule && it.nameEn.equals(en, ignoreCase = true) }
    }

    private fun isAllowedHostAndOrigin(ex: HttpExchange): Boolean {
        val hostHeader = ex.requestHeaders.getFirst("Host")?.lowercase()
        val validHosts = setOf("127.0.0.1:$port", "localhost:$port", "[::1]:$port")
        if (hostHeader != null && hostHeader !in validHosts) return false

        val originHeader = ex.requestHeaders.getFirst("Origin") ?: return true
        val parsed = runCatching { URI(originHeader) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase() ?: return false
        val originPort = if (parsed.port == -1) 80 else parsed.port
        return host in setOf("127.0.0.1", "localhost", "::1", "[::1]") && originPort == port
    }

    private fun constantTimeEquals(candidate: String?): Boolean {
        if (candidate.isNullOrEmpty()) return false
        return MessageDigest.isEqual(candidate.toByteArray(Charsets.UTF_8), tokenBytes)
    }

    private fun checkApiAuth(ex: HttpExchange): Boolean =
        isAllowedHostAndOrigin(ex) && constantTimeEquals(ex.requestHeaders.getFirst("X-Lite-Token"))

    private fun checkRootAuth(ex: HttpExchange): Boolean {
        if (!isAllowedHostAndOrigin(ex)) return false
        val headerTok = ex.requestHeaders.getFirst("X-Lite-Token")
        val queryTok = ex.requestURI.rawQuery?.split("&")
            ?.firstOrNull { it.startsWith("token=") }?.removePrefix("token=")
        return constantTimeEquals(headerTok) || constantTimeEquals(queryTok)
    }

    private fun handleApiGet(ex: HttpExchange, block: () -> String) {
        if (!ex.requestMethod.equals("GET", ignoreCase = true) && !ex.requestMethod.equals("POST", ignoreCase = true)) {
            send(ex, 405, "application/json", """{"error":"Method not allowed"}""")
            return
        }
        if (!checkApiAuth(ex)) { send(ex, 403, "application/json", """{"error":"Forbidden"}"""); return }
        runCatching { block() }
            .onSuccess { send(ex, 200, "application/json; charset=utf-8", it) }
            .onFailure { sendErrorJson(ex, 400, it.message ?: "Request failed") }
    }

    private fun handlePost(ex: HttpExchange, block: (Map<String, String>) -> String) {
        if (!ex.requestMethod.equals("POST", ignoreCase = true)) {
            send(ex, 405, "application/json", """{"error":"POST method required"}""")
            return
        }
        if (!checkApiAuth(ex)) { send(ex, 403, "application/json", """{"error":"Forbidden"}"""); return }

        val rawBodyBytes = readBoundedRequestBody(ex, MAX_POST_BODY_BYTES) ?: run {
            sendErrorJson(ex, 413, "Request payload too large")
            return
        }
        val body = rawBodyBytes.toString(Charsets.UTF_8)
        val params = body.split("&").filter { it.contains("=") }.associate { pair ->
            val (k, v) = pair.split("=", limit = 2)
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
        }
        runCatching { block(params) }
            .onSuccess { send(ex, 200, "application/json; charset=utf-8", it) }
            .onFailure { sendErrorJson(ex, 400, it.message ?: "Request failed") }
    }

    private fun readBoundedRequestBody(ex: HttpExchange, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        ex.requestBody.use { stream ->
            while (true) {
                val n = stream.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray()
    }

    private fun handleRoot(ex: HttpExchange) {
        if (ex.requestURI.path != "/") {
            send(ex, 404, "text/plain", "Not found")
            return
        }
        if (!checkRootAuth(ex)) { send(ex, 403, "text/plain", "Forbidden"); return }
        send(ex, 200, "text/html; charset=utf-8", liteHtmlPage(token))
    }

    private fun sendErrorJson(ex: HttpExchange, code: Int, message: String) {
        send(ex, code, "application/json; charset=utf-8", json.encodeToString(mapOf("error" to message)))
    }

    private fun send(ex: HttpExchange, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.apply {
            set("Content-Type", contentType)
            set("X-Content-Type-Options", "nosniff")
            set("X-Frame-Options", "DENY")
            set("Referrer-Policy", "no-referrer")
            set("Cache-Control", "no-store")
            set(
                "Content-Security-Policy",
                "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'",
            )
        }
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    companion object {
        private const val MAX_POST_BODY_BYTES = 256 * 1024
    }
}

private class StopCollect : Throwable()

private suspend fun firstOrNullOrEmpty(storage: DesktopSqliteStorage): List<Society> {
    var res = emptyList<Society>()
    try {
        storage.observeSocieties().collect { res = it; throw StopCollect() }
    } catch (_: StopCollect) {
        // expected early-exit after first emission
    }
    return res
}
