package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.ReportExportRequest
import com.mpcs.audit.core.export.desktop.DesktopPdfReportExporter
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.rules.AuditRulesEngine
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.util.UUID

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
)

@Serializable data class LiteSocietyDto(val id: String, val code: String, val nameEn: String, val nameTa: String)
@Serializable data class LiteYearDto(val id: String, val label: String, val status: String)
@Serializable data class LiteCheckDto(val id: String, val status: String, val message: String)

/**
 * Localhost-only WebView2 backend for Milk Audit Lite.
 * All accounting math runs in Kotlin [AuditEngine]; the WebView2 UI only renders JSON & sends form posts.
 */
class LiteServer(
    private val storage: DesktopSqliteStorage,
    val token: String = UUID.randomUUID().toString(),
    port: Int = 0,
) {
    private val rules = AuditRulesEngine(storage)
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val server: HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0)

    @Volatile var selectedSocietyId: String? = null
    @Volatile var selectedYearId: String? = null

    val port: Int get() = server.address.port
    val appUrl: String get() = "http://127.0.0.1:$port/?token=$token"

    init {
        server.createContext("/") { ex -> handleRoot(ex) }
        server.createContext("/api/state") { ex -> handleApi(ex) { buildStateJson() } }
        server.createContext("/api/select") { ex ->
            handlePost(ex) { params ->
                params["societyId"]?.takeIf { it.isNotBlank() }?.let { selectedSocietyId = it; selectedYearId = null }
                params["yearId"]?.takeIf { it.isNotBlank() }?.let { selectedYearId = it }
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
                val note = params["note"] ?: ""
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val headId = storage.getHeads(socId).firstOrNull()?.id ?: "sys"
                    storage.saveDayBookEntry(
                        yrId,
                        DayBookEntry(UUID.randomUUID().toString(), yrId, part, cat, headId, amount = amt, note = note),
                    )
                }
                buildStateJson()
            }
        }
        server.createContext("/api/opening") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val kind = OpeningKind.valueOf(params["kind"] ?: "CASH_OB")
                val amt = Money.parseOrNull(params["amount"] ?: "0") ?: error("Invalid amount")
                runBlocking {
                    rules.assertYearEditable(yrId)
                    storage.saveOpeningBalance(
                        yrId,
                        OpeningBalance(UUID.randomUUID().toString(), yrId, kind, null, amt),
                    )
                }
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
                val note = params["note"] ?: ""
                runBlocking {
                    rules.assertYearEditable(yrId)
                    val headId = storage.getHeads(socId).firstOrNull()?.id ?: "sys"
                    storage.saveBankEntry(
                        yrId,
                        BankEntry(UUID.randomUUID().toString(), yrId, side, cat, headId, amount = amt, note = note),
                    )
                }
                buildStateJson()
            }
        }
        server.createContext("/api/export") { ex ->
            handlePost(ex) { params ->
                val yrId = selectedYearId ?: error("Select a year first")
                val kind = params["kind"] ?: "pdf"
                val outDir = File(System.getProperty("user.home"), "MPCS_Lite_Exports").apply { mkdirs() }
                val input = runBlocking { storage.getAuditInput(yrId) } ?: error("Year not found")
                val result = AuditEngine.compute(input)
                val req = ReportExportRequest(input = input, result = result, reportLanguage = AppLanguage.BILINGUAL, allowDraftWhenFailingChecks = true, scope = ExportScope.FullBundle)
                val outFile = when (kind) {
                    "xlsx" -> DesktopPdfReportExporter.exportXlsx(req, File(outDir, "${input.society.code}_${input.year.label}.xlsx"))
                    "msar" -> File(outDir, "${input.society.code}_${input.year.label}.msar").also { f ->
                        runBlocking { storage.exportYearMsar(yrId, f, null) }
                    }
                    else -> DesktopPdfReportExporter.exportPdf(req, File(outDir, "${input.society.code}_${input.year.label}.pdf"))
                }
                """{"exported":"${outFile.absolutePath.replace("\\", "\\\\")}"}"""
            }
        }
    }

    fun start() = server.start()
    fun stop() = server.stop(0)

    private fun buildStateJson(): String = runBlocking {
        val socList = firstOrNullOrEmpty(storage)
        val activeSocId = selectedSocietyId?.takeIf { id -> socList.any { it.id == id } } ?: socList.firstOrNull()?.id
        selectedSocietyId = activeSocId

        val years = if (activeSocId != null) storage.getYears(activeSocId) else emptyList()
        val activeYearId = selectedYearId?.takeIf { id -> years.any { it.id == id } } ?: years.firstOrNull()?.id
        selectedYearId = activeYearId

        val input = activeYearId?.let { storage.getAuditInput(it) }
        val result = input?.let { AuditEngine.compute(it) }
        fun f(m: Money?) = IndianNumberFormatter.formatMoney(m ?: Money.ZERO)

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
        )
        json.encodeToString(dto)
    }

    private fun checkToken(ex: HttpExchange): Boolean {
        val headerTok = ex.requestHeaders.getFirst("X-Lite-Token")
        val queryTok = ex.requestURI.rawQuery?.split("&")
            ?.firstOrNull { it.startsWith("token=") }?.removePrefix("token=")
        return headerTok == token || queryTok == token
    }

    private fun handleApi(ex: HttpExchange, block: () -> String) {
        if (!checkToken(ex)) { send(ex, 403, "application/json", """{"error":"Forbidden"}"""); return }
        runCatching { block() }
            .onSuccess { send(ex, 200, "application/json; charset=utf-8", it) }
            .onFailure { send(ex, 400, "application/json; charset=utf-8", """{"error":"${it.message.orEmpty().replace("\"", "'")}"}""") }
    }

    private fun handlePost(ex: HttpExchange, block: (Map<String, String>) -> String) {
        if (!checkToken(ex)) { send(ex, 403, "application/json", """{"error":"Forbidden"}"""); return }
        val body = ex.requestBody.bufferedReader(Charsets.UTF_8).readText()
        val params = body.split("&").filter { it.contains("=") }.associate { pair ->
            val (k, v) = pair.split("=", limit = 2)
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(v, "UTF-8")
        }
        runCatching { block(params) }
            .onSuccess { send(ex, 200, "application/json; charset=utf-8", it) }
            .onFailure { send(ex, 400, "application/json; charset=utf-8", """{"error":"${it.message.orEmpty().replace("\"", "'")}"}""") }
    }

    private fun handleRoot(ex: HttpExchange) {
        if (!checkToken(ex)) { send(ex, 403, "text/plain", "Forbidden"); return }
        send(ex, 200, "text/html; charset=utf-8", liteHtmlPage(token))
    }

    private fun send(ex: HttpExchange, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.set("Content-Type", contentType)
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }
}

private suspend fun kotlinx.coroutines.flow.Flow<List<Society>>.firstList(): List<Society> {
    var out = emptyList<Society>()
    this.collect { out = it; throw StopCollect() }
    return out
}
private class StopCollect : Throwable()

private suspend fun kotlinx.coroutines.flow.Flow<*>.unused() {}

private suspend fun firstOrNullOrEmpty(storage: DesktopSqliteStorage): List<Society> {
    var res = emptyList<Society>()
    try {
        storage.observeSocieties().collect { res = it; throw StopCollect() }
    } catch (_: StopCollect) {
        // expected early-exit after first emission
    }
    return res
}
