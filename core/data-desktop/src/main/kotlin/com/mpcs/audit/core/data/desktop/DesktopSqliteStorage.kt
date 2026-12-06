package com.mpcs.audit.core.data.desktop

import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.usecases.port.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Desktop SQLite-JDBC implementation of [AuditStoragePort].
 * Uses Room v3 compatible schema and supports `.msar` import/export via [MsarDesktopCodec].
 */
class DesktopSqliteStorage(
    dbPath: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : AuditStoragePort {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dbLock = ReentrantLock()
    private val closed = AtomicBoolean(false)
    private val auditInputCache = ConcurrentHashMap<String, AuditInput>()
    private val _changeVersion = MutableStateFlow(0L)
    val mutationVersion: Long get() = _changeVersion.value

    private val conn: Connection = run {
        Class.forName("org.sqlite.JDBC")
        if (dbPath != ":memory:") {
            val dbFile = File(dbPath)
            dbFile.parentFile?.let { DesktopFileSecurity.restrictDirectoryToOwner(it) }
        }
        DriverManager.getConnection("jdbc:sqlite:$dbPath").also { c ->
            c.createStatement().use { st ->
                st.execute("PRAGMA foreign_keys = ON")
                st.executeQuery("PRAGMA journal_mode = WAL").close()
                st.execute("PRAGMA synchronous = NORMAL")
                st.execute("PRAGMA temp_store = MEMORY")
                st.execute("PRAGMA cache_size = -16384")
                st.execute("PRAGMA busy_timeout = 5000")
            }
            applyMigrations(c)
            if (dbPath != ":memory:") {
                DesktopFileSecurity.restrictFileToOwner(File(dbPath))
                DesktopFileSecurity.restrictFileToOwner(File("$dbPath-wal"))
                DesktopFileSecurity.restrictFileToOwner(File("$dbPath-shm"))
            }
        }
    }

    private fun notifyChange() {
        auditInputCache.clear()
        _changeVersion.update { it + 1L }
    }

    private suspend fun <T> dbRead(block: () -> T): T = withContext(ioDispatcher) {
        dbLock.withLock {
            check(!closed.get() && !conn.isClosed) { "DesktopSqliteStorage is closed" }
            block()
        }
    }

    private suspend fun <T> dbWrite(block: () -> T): T {
        val result = withContext(ioDispatcher) {
            dbLock.withLock {
                check(!closed.get() && !conn.isClosed) { "DesktopSqliteStorage is closed" }
                auditInputCache.clear()
                block()
            }
        }
        notifyChange()
        return result
    }

    private suspend fun <T> dbTransaction(notify: Boolean = true, block: () -> T): T {
        val result = withContext(ioDispatcher) {
            dbLock.withLock {
                check(!closed.get() && !conn.isClosed) { "DesktopSqliteStorage is closed" }
                auditInputCache.clear()
                val prevAuto = conn.autoCommit
                conn.autoCommit = false
                try {
                    val out = block()
                    conn.commit()
                    out
                } catch (t: Throwable) {
                    runCatching { conn.rollback() }
                    throw t
                } finally {
                    runCatching { conn.autoCommit = prevAuto }
                }
            }
        }
        if (notify) notifyChange()
        return result
    }

    private inline fun <T> observeQuery(crossinline loader: () -> T): Flow<T> =
        _changeVersion
            .map { dbRead { loader() } }
            .distinctUntilChanged()

    private fun applyMigrations(c: Connection) {
        val prevAuto = c.autoCommit
        c.autoCommit = false
        try {
            c.createStatement().use { st ->
            st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS societies (
                id TEXT PRIMARY KEY,
                code TEXT NOT NULL,
                normalizedCode TEXT NOT NULL UNIQUE,
                nameEn TEXT NOT NULL,
                nameTa TEXT NOT NULL,
                createdAtEpochMs INTEGER NOT NULL,
                updatedAtEpochMs INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS app_settings (
                id INTEGER PRIMARY KEY DEFAULT 1,
                appLanguageTag TEXT NOT NULL DEFAULT 'en',
                reportLanguageTag TEXT NOT NULL DEFAULT 'ta-u-en',
                showTamilNumerals INTEGER NOT NULL DEFAULT 0,
                currencyStyle TEXT NOT NULL DEFAULT 'SYMBOL',
                negativeStyle TEXT NOT NULL DEFAULT 'BRACKETS',
                hasCompletedLanguageOnboarding INTEGER NOT NULL DEFAULT 0,
                appLockEnabled INTEGER NOT NULL DEFAULT 0,
                pinHash TEXT,
                biometricEnabled INTEGER NOT NULL DEFAULT 0,
                lockTimeoutSeconds INTEGER NOT NULL DEFAULT 30,
                hideInRecents INTEGER NOT NULL DEFAULT 0,
                hideInRecentsUserSet INTEGER NOT NULL DEFAULT 0,
                defaultAssumptionsJson TEXT NOT NULL DEFAULT '{}'
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS audit_years (
                id TEXT PRIMARY KEY,
                societyId TEXT NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
                label TEXT NOT NULL,
                startDateIso TEXT NOT NULL,
                endDateIso TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'DRAFT',
                carriedForwardFromYearId TEXT REFERENCES audit_years(id) ON DELETE SET NULL,
                sch6BaseOverridePaise INTEGER,
                assumptionsJson TEXT NOT NULL DEFAULT '{}',
                createdAtEpochMs INTEGER NOT NULL,
                updatedAtEpochMs INTEGER NOT NULL,
                UNIQUE(societyId, label)
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS heads (
                id TEXT PRIMARY KEY,
                societyId TEXT NOT NULL REFERENCES societies(id) ON DELETE CASCADE,
                systemKey TEXT,
                conceptGroupId TEXT,
                nameEn TEXT NOT NULL,
                nameTa TEXT NOT NULL,
                schedule TEXT NOT NULL,
                kind TEXT NOT NULL,
                isSystem INTEGER NOT NULL DEFAULT 0,
                sortOrder INTEGER NOT NULL DEFAULT 0,
                retainedOrPayable TEXT,
                matchKey TEXT NOT NULL DEFAULT '',
                aliasesJson TEXT NOT NULL DEFAULT '[]',
                translationMissing INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS schedule_row_configs (
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                schedule TEXT NOT NULL,
                headId TEXT NOT NULL,
                lfNumber TEXT NOT NULL,
                displayOrder INTEGER NOT NULL,
                PRIMARY KEY(yearId, schedule, headId)
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS opening_balances (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                kind TEXT NOT NULL,
                headId TEXT,
                amountPaise INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS prior_year_lines (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                statementType TEXT NOT NULL,
                headId TEXT,
                lineKey TEXT NOT NULL,
                labelEn TEXT NOT NULL,
                labelTa TEXT NOT NULL,
                sortOrder INTEGER NOT NULL,
                amountPaise INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS milk_purchases (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                headId TEXT NOT NULL,
                targetCreditorHeadId TEXT NOT NULL,
                litresMilli INTEGER NOT NULL,
                amountPaise INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS milk_sales (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                saleType TEXT NOT NULL,
                headId TEXT NOT NULL,
                customCounterTarget TEXT,
                customCounterHeadId TEXT,
                litresMilli INTEGER NOT NULL,
                amountPaise INTEGER NOT NULL,
                bankHeadId TEXT
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS day_book_entries (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                part TEXT NOT NULL,
                category TEXT NOT NULL,
                headId TEXT NOT NULL,
                customTargetSchedule TEXT,
                customTargetColumn TEXT,
                amountPaise INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS bank_entries (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                side TEXT NOT NULL,
                category TEXT NOT NULL,
                headId TEXT NOT NULL,
                customTargetSchedule TEXT,
                customTargetColumn TEXT,
                amountPaise INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                bankHeadId TEXT
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS union_calc_config (
                yearId TEXT PRIMARY KEY REFERENCES audit_years(id) ON DELETE CASCADE,
                pendingDuePaise INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS union_lines (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                section TEXT NOT NULL,
                direction TEXT NOT NULL,
                category TEXT NOT NULL,
                headId TEXT NOT NULL,
                amountPaise INTEGER NOT NULL,
                splitNumerator INTEGER,
                splitDenominator INTEGER,
                memberHeadId TEXT,
                societyHeadId TEXT,
                customTargetSchedule TEXT,
                customTargetHeadId TEXT,
                customTargetColumn TEXT
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS schedule_inputs (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                schedule TEXT NOT NULL,
                headId TEXT NOT NULL,
                columnName TEXT NOT NULL,
                amountPaise INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS schedule6_rows (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                headId TEXT NOT NULL,
                mode TEXT NOT NULL,
                valueScaled INTEGER NOT NULL,
                headType TEXT NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS stock_items (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                headId TEXT NOT NULL,
                nameEn TEXT NOT NULL,
                nameTa TEXT NOT NULL,
                quantityScaled INTEGER NOT NULL,
                ratePaise INTEGER NOT NULL,
                valuePaise INTEGER NOT NULL,
                isOverrideValue INTEGER NOT NULL DEFAULT 0,
                isOpening INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS fixed_deposits (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                headId TEXT NOT NULL,
                bankName TEXT NOT NULL,
                fdNumber TEXT NOT NULL,
                obPaise INTEGER NOT NULL,
                placedPaise INTEGER NOT NULL,
                maturedPaise INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS manual_adjustments (
                yearId TEXT PRIMARY KEY REFERENCES audit_years(id) ON DELETE CASCADE,
                depreciationPaise INTEGER NOT NULL DEFAULT 0,
                otherProvisionsPaise INTEGER NOT NULL DEFAULT 0,
                otherLiabilitiesPaise INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())
        st.executeUpdate("""
            CREATE TABLE IF NOT EXISTS validation_confirmations (
                id TEXT PRIMARY KEY,
                yearId TEXT NOT NULL REFERENCES audit_years(id) ON DELETE CASCADE,
                checkId TEXT NOT NULL,
                targetKey TEXT NOT NULL,
                snapshotSignature TEXT NOT NULL,
                confirmedAtEpochMs INTEGER NOT NULL
            )
        """.trimIndent())
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_years_society ON audit_years(societyId, startDateIso)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_heads_society ON heads(societyId, sortOrder)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_rowcfg_year ON schedule_row_configs(yearId, displayOrder)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_ob_year ON opening_balances(yearId, kind)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_priors_year ON prior_year_lines(yearId, sortOrder)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_milkp_year ON milk_purchases(yearId)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_milks_year ON milk_sales(yearId)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_daybook_year ON day_book_entries(yearId, part)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_bank_year ON bank_entries(yearId, side)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_union_year ON union_lines(yearId, section, direction)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_sch_year ON schedule_inputs(yearId, schedule, headId, columnName)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_sch6_year ON schedule6_rows(yearId, headId)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_stock_year ON stock_items(yearId, isOpening)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_fd_year ON fixed_deposits(yearId)")
        st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_conf_year ON validation_confirmations(yearId, checkId, targetKey)")
        // Incremental column upgrades for pre-v1.6.0 desktop databases
        fun ensureColumn(table: String, col: String, ddlType: String) {
            val found = st.executeQuery("PRAGMA table_info($table)").use { rs ->
                var has = false
                while (rs.next()) {
                    if (rs.getString("name") == col) has = true
                }
                has
            }
            if (!found) {
                st.executeUpdate("ALTER TABLE $table ADD COLUMN $col $ddlType")
            }
        }
        ensureColumn("opening_balances", "note", "TEXT NOT NULL DEFAULT ''")
        ensureColumn("milk_sales", "bankHeadId", "TEXT")
        ensureColumn("bank_entries", "bankHeadId", "TEXT")
        // Seed any new system heads (e.g. Schedule 9 Non-Statutory Reserves) into existing societies
        val existingSocIds = mutableListOf<String>()
        st.executeQuery("SELECT DISTINCT societyId FROM heads WHERE isSystem = 1").use { rs ->
            while (rs.next()) existingSocIds += rs.getString(1)
        }
        existingSocIds.forEach { socId ->
            val existingKeys = mutableSetOf<String>()
            c.prepareStatement("SELECT systemKey FROM heads WHERE societyId=? AND systemKey IS NOT NULL").use { ps ->
                ps.setString(1, socId)
                ps.executeQuery().use { rs -> while (rs.next()) existingKeys += rs.getString(1) }
            }
            SystemHeadSeeds.createForSociety(socId)
                .filter { it.systemKey !in existingKeys }
                .forEach { h ->
                    c.prepareStatement(
                        "INSERT OR IGNORE INTO heads(id,societyId,systemKey,conceptGroupId,nameEn,nameTa,schedule,kind,isSystem,sortOrder,retainedOrPayable,matchKey,aliasesJson,translationMissing) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    ).use { ps ->
                        ps.setString(1, h.id)
                        ps.setString(2, h.societyId)
                        ps.setString(3, h.systemKey)
                        ps.setString(4, h.conceptGroupId)
                        ps.setString(5, h.nameEn)
                        ps.setString(6, h.nameTa)
                        ps.setString(7, h.schedule.name)
                        ps.setString(8, h.kind.name)
                        ps.setInt(9, if (h.isSystem) 1 else 0)
                        ps.setInt(10, h.sortOrder)
                        ps.setString(11, h.retainedOrPayable?.name)
                        ps.setString(12, h.matchKey)
                        ps.setString(13, json.encodeToString(h.aliases))
                        ps.setInt(14, if (h.translationMissing) 1 else 0)
                        ps.executeUpdate()
                    }
                }
        }
            }
            c.commit()
        } catch (t: Throwable) {
            runCatching { c.rollback() }
            throw t
        } finally {
            runCatching { c.autoCommit = prevAuto }
        }
    }

    // ── Societies ─────────────────────────────────────────────────────────────

    override fun observeSocieties(): Flow<List<Society>> = observeQuery { querySocieties() }

    override suspend fun getSociety(id: String): Society? = dbRead { getSocietySync(id) }

    private fun getSocietySync(id: String): Society? {
        conn.prepareStatement("SELECT * FROM societies WHERE id=?").use { ps ->
            ps.setString(1, id)
            ps.executeQuery().use { rs ->
                return if (rs.next()) rs.toSociety() else null
            }
        }
    }

    override suspend fun saveSociety(society: Society) {
        dbWrite { saveSocietySync(society) }
    }

    private fun saveSocietySync(society: Society) {
        conn.prepareStatement("""
            INSERT OR REPLACE INTO societies(id,code,normalizedCode,nameEn,nameTa,createdAtEpochMs,updatedAtEpochMs)
            VALUES(?,?,?,?,?,?,?)
        """.trimIndent()).use { ps ->
            ps.setString(1, society.id)
            ps.setString(2, society.code)
            ps.setString(3, society.code.uppercase().trim())
            ps.setString(4, society.nameEn)
            ps.setString(5, society.nameTa)
            ps.setLong(6, society.createdAtEpochMs)
            ps.setLong(7, society.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    override suspend fun insertSociety(society: Society) {
        dbWrite {
            val normalised = society.code.uppercase().trim()
            conn.prepareStatement("SELECT id FROM societies WHERE normalizedCode=? AND id!=?").use { check ->
                check.setString(1, normalised)
                check.setString(2, society.id)
                if (check.executeQuery().next()) throw DuplicateSocietyCodeException(society.code)
            }
            saveSocietySync(society)
        }
    }

    override suspend fun deleteSociety(id: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM societies WHERE id=?").use { ps ->
                ps.setString(1, id)
                ps.executeUpdate()
            }
        }
    }

    private fun querySocieties(): List<Society> {
        conn.createStatement().executeQuery("SELECT * FROM societies ORDER BY nameEn").use { rs ->
            val list = mutableListOf<Society>()
            while (rs.next()) list += rs.toSociety()
            return list
        }
    }

    private fun java.sql.ResultSet.toSociety() = Society(
        id = getString("id"),
        code = getString("code"),
        nameEn = getString("nameEn"),
        nameTa = getString("nameTa"),
        createdAtEpochMs = getLong("createdAtEpochMs"),
        updatedAtEpochMs = getLong("updatedAtEpochMs"),
    )

    // ── Heads ─────────────────────────────────────────────────────────────────

    override fun observeHeads(societyId: String): Flow<List<Head>> = observeQuery { getHeadsDirect(societyId) }

    override suspend fun getHeads(societyId: String): List<Head> = dbRead { getHeadsDirect(societyId) }

    override suspend fun saveHead(head: Head) {
        dbWrite { saveHeadSync(head) }
    }

    private fun saveHeadSync(head: Head) {
        conn.prepareStatement("""
            INSERT OR REPLACE INTO heads(id,societyId,systemKey,conceptGroupId,nameEn,nameTa,schedule,kind,isSystem,sortOrder,retainedOrPayable,matchKey,aliasesJson,translationMissing)
            VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """.trimIndent()).use { ps ->
            ps.setString(1, head.id)
            ps.setString(2, head.societyId)
            ps.setString(3, head.systemKey)
            ps.setString(4, head.conceptGroupId)
            ps.setString(5, head.nameEn)
            ps.setString(6, head.nameTa)
            ps.setString(7, head.schedule.name)
            ps.setString(8, head.kind.name)
            ps.setInt(9, if (head.isSystem) 1 else 0)
            ps.setInt(10, head.sortOrder)
            ps.setString(11, head.retainedOrPayable?.name)
            ps.setString(12, head.matchKey)
            ps.setString(13, json.encodeToString(head.aliases))
            ps.setInt(14, if (head.translationMissing) 1 else 0)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteHead(headId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM heads WHERE id=?").use { it.setString(1, headId); it.executeUpdate() }
        }
    }

    override suspend fun deleteAllHeads(societyId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM heads WHERE societyId=?").use { it.setString(1, societyId); it.executeUpdate() }
        }
    }

    override suspend fun ensureSystemHeads(societyId: String) {
        dbTransaction {
            val existing = getHeadsDirect(societyId).mapNotNull { it.systemKey }.toSet()
            SystemHeadSeeds.createForSociety(societyId).forEach { seedHead ->
                if (seedHead.systemKey !in existing) {
                    saveHeadSync(seedHead)
                }
            }
        }
    }

    private fun getHeadsDirect(societyId: String): List<Head> {
        conn.prepareStatement("SELECT * FROM heads WHERE societyId=? ORDER BY sortOrder").use { ps ->
            ps.setString(1, societyId)
            ps.executeQuery().use { rs ->
                val list = mutableListOf<Head>()
                while (rs.next()) list += rs.toHead()
                return list
            }
        }
    }

    private fun java.sql.ResultSet.toHead(): Head {
        val aliasesStr = getString("aliasesJson").takeIf { !it.isNullOrBlank() } ?: "[]"
        return Head(
            id = getString("id"),
            societyId = getString("societyId"),
            systemKey = getString("systemKey"),
            conceptGroupId = getString("conceptGroupId"),
            nameEn = getString("nameEn"),
            nameTa = getString("nameTa"),
            schedule = ScheduleId.valueOf(getString("schedule")),
            kind = HeadKind.valueOf(getString("kind")),
            isSystem = getInt("isSystem") != 0,
            sortOrder = getInt("sortOrder"),
            retainedOrPayable = getString("retainedOrPayable")?.let { Sch6HeadType.valueOf(it) },
            matchKey = getString("matchKey"),
            aliases = runCatching { json.decodeFromString<List<String>>(aliasesStr) }.getOrDefault(emptyList()),
            translationMissing = getInt("translationMissing") != 0,
        )
    }

    // ── Years ─────────────────────────────────────────────────────────────────

    override fun observeYears(societyId: String): Flow<List<AuditYear>> = observeQuery { getYearsSync(societyId) }

    override suspend fun getYear(yearId: String): AuditYear? = dbRead { getYearSync(yearId) }

    private fun getYearSync(yearId: String): AuditYear? {
        conn.prepareStatement("SELECT * FROM audit_years WHERE id=?").use { ps ->
            ps.setString(1, yearId)
            ps.executeQuery().use { rs -> return if (rs.next()) rs.toYear() else null }
        }
    }

    override suspend fun getYears(societyId: String): List<AuditYear> = dbRead { getYearsSync(societyId) }

    private fun getYearsSync(societyId: String): List<AuditYear> {
        conn.prepareStatement("SELECT * FROM audit_years WHERE societyId=? ORDER BY startDateIso").use { ps ->
            ps.setString(1, societyId)
            ps.executeQuery().use { rs ->
                val list = mutableListOf<AuditYear>()
                while (rs.next()) list += rs.toYear()
                return list
            }
        }
    }

    override suspend fun insertYear(year: AuditYear) {
        dbWrite {
            conn.prepareStatement("SELECT id FROM audit_years WHERE societyId=? AND label=? AND id!=?").use { check ->
                check.setString(1, year.societyId)
                check.setString(2, year.label)
                check.setString(3, year.id)
                if (check.executeQuery().next()) throw DuplicateAuditYearException(year.label)
            }
            upsertYearSync(year)
        }
    }

    override suspend fun updateYear(year: AuditYear) {
        dbWrite { upsertYearSync(year) }
    }

    private fun upsertYearSync(year: AuditYear) {
        conn.prepareStatement("""
            INSERT OR REPLACE INTO audit_years(id,societyId,label,startDateIso,endDateIso,status,
            carriedForwardFromYearId,sch6BaseOverridePaise,assumptionsJson,createdAtEpochMs,updatedAtEpochMs)
            VALUES(?,?,?,?,?,?,?,?,?,?,?)
        """.trimIndent()).use { ps ->
            ps.setString(1, year.id)
            ps.setString(2, year.societyId)
            ps.setString(3, year.label)
            ps.setString(4, year.startDateIso)
            ps.setString(5, year.endDateIso)
            ps.setString(6, year.status.name)
            ps.setString(7, year.carriedForwardFromYearId)
            year.sch6BaseOverride?.paise?.let { ps.setLong(8, it) } ?: ps.setNull(8, java.sql.Types.INTEGER)
            ps.setString(9, json.encodeToString(year.assumptions))
            ps.setLong(10, year.createdAtEpochMs)
            ps.setLong(11, year.updatedAtEpochMs)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteYear(yearId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM audit_years WHERE id=?").use { it.setString(1, yearId); it.executeUpdate() }
        }
    }

    private fun java.sql.ResultSet.toYear(): AuditYear {
        val assumJson = getString("assumptionsJson").takeIf { !it.isNullOrBlank() } ?: "{}"
        val rawOverride = getLong("sch6BaseOverridePaise")
        val overrideMoney = if (wasNull()) null else Money(rawOverride)
        return AuditYear(
            id = getString("id"),
            societyId = getString("societyId"),
            label = getString("label"),
            startDateIso = getString("startDateIso"),
            endDateIso = getString("endDateIso"),
            status = AuditYearStatus.valueOf(getString("status")),
            carriedForwardFromYearId = getString("carriedForwardFromYearId"),
            sch6BaseOverride = overrideMoney,
            assumptions = runCatching { json.decodeFromString<AccountingAssumptions>(assumJson) }
                .getOrDefault(AccountingAssumptions()),
            createdAtEpochMs = getLong("createdAtEpochMs"),
            updatedAtEpochMs = getLong("updatedAtEpochMs"),
        )
    }

    // ── AuditInput ────────────────────────────────────────────────────────────

    override suspend fun getAuditInput(yearId: String): AuditInput? = dbRead { getAuditInputSync(yearId) }

    private fun getAuditInputSync(yearId: String): AuditInput? {
        auditInputCache[yearId]?.let { return it }
        val year = getYearSync(yearId) ?: return null
        val society = getSocietySync(year.societyId) ?: return null
        return buildInput(year, society).also { auditInputCache[yearId] = it }
    }

    override fun observeAuditInput(yearId: String): Flow<AuditInput?> = observeQuery { getAuditInputSync(yearId) }

    private fun buildInput(year: AuditYear, society: Society): AuditInput {
        fun <T> query(sql: String, vararg params: String, mapper: java.sql.ResultSet.() -> T): List<T> {
            conn.prepareStatement(sql).use { ps ->
                params.forEachIndexed { i, v -> ps.setString(i + 1, v) }
                ps.executeQuery().use { rs ->
                    val list = mutableListOf<T>()
                    while (rs.next()) list += rs.mapper()
                    return list
                }
            }
        }
        val heads = getHeadsDirect(society.id)
        val rowConfigs = query("SELECT * FROM schedule_row_configs WHERE yearId=? ORDER BY displayOrder", year.id) {
            ScheduleRowConfig(
                yearId = year.id,
                schedule = ScheduleId.valueOf(getString("schedule")),
                headId = getString("headId"),
                lfNumber = getString("lfNumber"),
                displayOrder = getInt("displayOrder"),
            )
        }
        val obs = query("SELECT * FROM opening_balances WHERE yearId=?", year.id) {
            OpeningBalance(
                id = getString("id"),
                yearId = year.id,
                kind = OpeningKind.valueOf(getString("kind")),
                headId = getString("headId"),
                amount = Money(getLong("amountPaise")),
                note = runCatching { getString("note") }.getOrNull().orEmpty(),
            )
        }
        val priors = query("SELECT * FROM prior_year_lines WHERE yearId=? ORDER BY sortOrder", year.id) {
            PriorYearStatementLine(
                id = getString("id"),
                yearId = year.id,
                statementType = PriorStatementType.valueOf(getString("statementType")),
                headId = getString("headId"),
                lineKey = getString("lineKey"),
                labelEn = getString("labelEn"),
                labelTa = getString("labelTa"),
                sortOrder = getInt("sortOrder"),
                amount = Money(getLong("amountPaise")),
            )
        }
        val milkP = query("SELECT * FROM milk_purchases WHERE yearId=?", year.id) {
            MilkPurchase(
                id = getString("id"),
                yearId = year.id,
                headId = getString("headId"),
                targetCreditorHeadId = getString("targetCreditorHeadId"),
                litres = Litres(getLong("litresMilli")),
                amount = Money(getLong("amountPaise")),
            )
        }
        val milkS = query("SELECT * FROM milk_sales WHERE yearId=?", year.id) {
            MilkSale(
                id = getString("id"),
                yearId = year.id,
                saleType = MilkSaleType.valueOf(getString("saleType")),
                headId = getString("headId"),
                customCounterTarget = getString("customCounterTarget")?.let { MilkSaleCounterTarget.valueOf(it) },
                customCounterHeadId = getString("customCounterHeadId"),
                litres = Litres(getLong("litresMilli")),
                amount = Money(getLong("amountPaise")),
                bankHeadId = getString("bankHeadId"),
            )
        }
        val dayBook = query("SELECT * FROM day_book_entries WHERE yearId=?", year.id) {
            DayBookEntry(
                id = getString("id"),
                yearId = year.id,
                part = DayBookPart.valueOf(getString("part")),
                category = DayBookCategory.valueOf(getString("category")),
                headId = getString("headId"),
                customTargetSchedule = getString("customTargetSchedule")?.let { ScheduleId.valueOf(it) },
                customTargetColumn = getString("customTargetColumn")?.let { ScheduleColumn.valueOf(it) },
                amount = Money(getLong("amountPaise")),
                note = getString("note"),
            )
        }
        val bank = query("SELECT * FROM bank_entries WHERE yearId=?", year.id) {
            BankEntry(
                id = getString("id"),
                yearId = year.id,
                side = BankSide.valueOf(getString("side")),
                category = BankCategory.valueOf(getString("category")),
                headId = getString("headId"),
                customTargetSchedule = getString("customTargetSchedule")?.let { ScheduleId.valueOf(it) },
                customTargetColumn = getString("customTargetColumn")?.let { ScheduleColumn.valueOf(it) },
                amount = Money(getLong("amountPaise")),
                note = getString("note"),
                bankHeadId = getString("bankHeadId"),
            )
        }
        val pendingDue = query("SELECT pendingDuePaise FROM union_calc_config WHERE yearId=?", year.id) {
            Money(getLong("pendingDuePaise"))
        }.firstOrNull() ?: Money.ZERO
        val union = query("SELECT * FROM union_lines WHERE yearId=?", year.id) {
            UnionLine(
                id = getString("id"),
                yearId = year.id,
                section = UnionSection.valueOf(getString("section")),
                direction = UnionDirection.valueOf(getString("direction")),
                category = UnionLineCategory.valueOf(getString("category")),
                headId = getString("headId"),
                amount = Money(getLong("amountPaise")),
                splitNumerator = getInt("splitNumerator").takeIf { !wasNull() },
                splitDenominator = getInt("splitDenominator").takeIf { !wasNull() },
                memberHeadId = getString("memberHeadId"),
                societyHeadId = getString("societyHeadId"),
                customTargetSchedule = getString("customTargetSchedule")?.let { ScheduleId.valueOf(it) },
                customTargetHeadId = getString("customTargetHeadId"),
                customTargetColumn = getString("customTargetColumn")?.let { ScheduleColumn.valueOf(it) },
            )
        }
        val schInputs = query("SELECT * FROM schedule_inputs WHERE yearId=?", year.id) {
            ScheduleInput(
                id = getString("id"),
                yearId = year.id,
                schedule = ScheduleId.valueOf(getString("schedule")),
                headId = getString("headId"),
                column = ScheduleColumn.valueOf(getString("columnName")),
                amount = Money(getLong("amountPaise")),
            )
        }
        val sch6 = query("SELECT * FROM schedule6_rows WHERE yearId=?", year.id) {
            Schedule6Row(
                id = getString("id"),
                yearId = year.id,
                headId = getString("headId"),
                mode = Sch6EntryMode.valueOf(getString("mode")),
                valueScaled = getLong("valueScaled"),
                headType = Sch6HeadType.valueOf(getString("headType")),
            )
        }
        val stock = query("SELECT * FROM stock_items WHERE yearId=?", year.id) {
            StockItem(
                id = getString("id"),
                yearId = year.id,
                headId = getString("headId"),
                nameEn = getString("nameEn"),
                nameTa = getString("nameTa"),
                quantityScaled = getLong("quantityScaled"),
                rate = Money(getLong("ratePaise")),
                value = Money(getLong("valuePaise")),
                isOverrideValue = getInt("isOverrideValue") != 0,
                isOpening = getInt("isOpening") != 0,
            )
        }
        val fds = query("SELECT * FROM fixed_deposits WHERE yearId=?", year.id) {
            FixedDeposit(
                id = getString("id"),
                yearId = year.id,
                headId = getString("headId"),
                bankName = getString("bankName"),
                fdNumber = getString("fdNumber"),
                ob = Money(getLong("obPaise")),
                placed = Money(getLong("placedPaise")),
                matured = Money(getLong("maturedPaise")),
            )
        }
        val manAdj = query("SELECT * FROM manual_adjustments WHERE yearId=?", year.id) {
            ManualAdjustments(
                yearId = year.id,
                depreciation = Money(getLong("depreciationPaise")),
                otherProvisions = Money(getLong("otherProvisionsPaise")),
                otherLiabilities = Money(getLong("otherLiabilitiesPaise")),
            )
        }.firstOrNull() ?: ManualAdjustments(yearId = year.id)
        val confirms = query("SELECT * FROM validation_confirmations WHERE yearId=?", year.id) {
            ValidationConfirmation(
                id = getString("id"),
                yearId = year.id,
                checkId = getString("checkId"),
                targetKey = getString("targetKey"),
                snapshotSignature = getString("snapshotSignature"),
                confirmedAtEpochMs = getLong("confirmedAtEpochMs"),
            )
        }
        return AuditInput(
            society = society,
            year = year,
            heads = heads,
            scheduleRowConfigs = rowConfigs,
            openingBalances = obs,
            priorYearStatements = priors,
            milkPurchases = milkP,
            milkSales = milkS,
            dayBookEntries = dayBook,
            bankEntries = bank,
            unionPendingDue = pendingDue,
            unionLines = union,
            scheduleInputs = schInputs,
            schedule6Rows = sch6,
            stockItems = stock,
            fixedDeposits = fds,
            manualAdjustments = manAdj,
            confirmations = confirms,
        )
    }

    // ── Data saves ────────────────────────────────────────────────────────────

    override suspend fun saveMilkPurchase(yearId: String, purchase: MilkPurchase) {
        dbWrite { saveMilkPurchaseSync(yearId, purchase) }
    }

    override suspend fun deleteMilkPurchase(purchaseId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM milk_purchases WHERE id=?").use { it.setString(1, purchaseId); it.executeUpdate() }
        }
    }

    private fun saveMilkPurchaseSync(yearId: String, purchase: MilkPurchase) {
        conn.prepareStatement("INSERT OR REPLACE INTO milk_purchases VALUES(?,?,?,?,?,?)").use { ps ->
            ps.setString(1, purchase.id)
            ps.setString(2, yearId)
            ps.setString(3, purchase.headId)
            ps.setString(4, purchase.targetCreditorHeadId)
            ps.setLong(5, purchase.litres.centiLitres)
            ps.setLong(6, purchase.amount.paise)
            ps.executeUpdate()
        }
    }

    override suspend fun saveMilkSale(yearId: String, sale: MilkSale) {
        dbWrite { saveMilkSaleSync(yearId, sale) }
    }

    override suspend fun deleteMilkSale(saleId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM milk_sales WHERE id=?").use { it.setString(1, saleId); it.executeUpdate() }
        }
    }

    private fun saveMilkSaleSync(yearId: String, sale: MilkSale) {
        conn.prepareStatement("INSERT OR REPLACE INTO milk_sales VALUES(?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, sale.id)
            ps.setString(2, yearId)
            ps.setString(3, sale.saleType.name)
            ps.setString(4, sale.headId)
            ps.setString(5, sale.customCounterTarget?.name)
            ps.setString(6, sale.customCounterHeadId)
            ps.setLong(7, sale.litres.centiLitres)
            ps.setLong(8, sale.amount.paise)
            ps.setString(9, sale.bankHeadId)
            ps.executeUpdate()
        }
    }

    override suspend fun saveDayBookEntry(yearId: String, entry: DayBookEntry) {
        dbWrite { saveDayBookEntrySync(yearId, entry) }
    }

    private fun saveDayBookEntrySync(yearId: String, entry: DayBookEntry) {
        conn.prepareStatement("INSERT OR REPLACE INTO day_book_entries VALUES(?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, entry.id)
            ps.setString(2, yearId)
            ps.setString(3, entry.part.name)
            ps.setString(4, entry.category.name)
            ps.setString(5, entry.headId)
            ps.setString(6, entry.customTargetSchedule?.name)
            ps.setString(7, entry.customTargetColumn?.name)
            ps.setLong(8, entry.amount.paise)
            ps.setString(9, entry.note)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteDayBookEntry(entryId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM day_book_entries WHERE id=?").use { it.setString(1, entryId); it.executeUpdate() }
        }
    }

    override suspend fun saveBankEntry(yearId: String, entry: BankEntry) {
        dbWrite { saveBankEntrySync(yearId, entry) }
    }

    private fun saveBankEntrySync(yearId: String, entry: BankEntry) {
        conn.prepareStatement("INSERT OR REPLACE INTO bank_entries VALUES(?,?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, entry.id)
            ps.setString(2, yearId)
            ps.setString(3, entry.side.name)
            ps.setString(4, entry.category.name)
            ps.setString(5, entry.headId)
            ps.setString(6, entry.customTargetSchedule?.name)
            ps.setString(7, entry.customTargetColumn?.name)
            ps.setLong(8, entry.amount.paise)
            ps.setString(9, entry.note)
            ps.setString(10, entry.bankHeadId)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteBankEntry(entryId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM bank_entries WHERE id=?").use { it.setString(1, entryId); it.executeUpdate() }
        }
    }

    override suspend fun saveUnionLine(yearId: String, line: UnionLine) {
        dbWrite { saveUnionLineSync(yearId, line) }
    }

    override suspend fun deleteUnionLine(lineId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM union_lines WHERE id=?").use { it.setString(1, lineId); it.executeUpdate() }
        }
    }

    private fun saveUnionLineSync(yearId: String, line: UnionLine) {
        conn.prepareStatement("INSERT OR REPLACE INTO union_lines VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, line.id)
            ps.setString(2, yearId)
            ps.setString(3, line.section.name)
            ps.setString(4, line.direction.name)
            ps.setString(5, line.category.name)
            ps.setString(6, line.headId)
            ps.setLong(7, line.amount.paise)
            line.splitNumerator?.let { ps.setInt(8, it) } ?: ps.setNull(8, java.sql.Types.INTEGER)
            line.splitDenominator?.let { ps.setInt(9, it) } ?: ps.setNull(9, java.sql.Types.INTEGER)
            ps.setString(10, line.memberHeadId)
            ps.setString(11, line.societyHeadId)
            ps.setString(12, line.customTargetSchedule?.name)
            ps.setString(13, line.customTargetHeadId)
            ps.setString(14, line.customTargetColumn?.name)
            ps.executeUpdate()
        }
    }

    override suspend fun saveUnionConfig(yearId: String, config: Map<String, String>) {
        dbWrite { saveUnionConfigSync(yearId, config) }
    }

    private fun saveUnionConfigSync(yearId: String, config: Map<String, String>) {
        val due = config["unionPendingDuePaise"]?.toLongOrNull() ?: 0L
        conn.prepareStatement("INSERT OR REPLACE INTO union_calc_config VALUES(?,?)").use { ps ->
            ps.setString(1, yearId)
            ps.setLong(2, due)
            ps.executeUpdate()
        }
    }

    override suspend fun saveScheduleInput(yearId: String, input: ScheduleInput) {
        dbWrite { saveScheduleInputSync(yearId, input) }
    }

    private fun saveScheduleInputSync(yearId: String, input: ScheduleInput) {
        conn.prepareStatement("INSERT OR REPLACE INTO schedule_inputs VALUES(?,?,?,?,?,?)").use { ps ->
            ps.setString(1, input.id)
            ps.setString(2, yearId)
            ps.setString(3, input.schedule.name)
            ps.setString(4, input.headId)
            ps.setString(5, input.column.name)
            ps.setLong(6, input.amount.paise)
            ps.executeUpdate()
        }
    }

    override suspend fun saveSchedule6Row(yearId: String, row: Schedule6Row) {
        dbWrite { saveSchedule6RowSync(yearId, row) }
    }

    private fun saveSchedule6RowSync(yearId: String, row: Schedule6Row) {
        conn.prepareStatement("INSERT OR REPLACE INTO schedule6_rows VALUES(?,?,?,?,?,?)").use { ps ->
            ps.setString(1, row.id)
            ps.setString(2, yearId)
            ps.setString(3, row.headId)
            ps.setString(4, row.mode.name)
            ps.setLong(5, row.valueScaled)
            ps.setString(6, row.headType.name)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteSchedule6Row(rowId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM schedule6_rows WHERE id=?").use { it.setString(1, rowId); it.executeUpdate() }
        }
    }

    override suspend fun saveStockItem(yearId: String, item: StockItem) {
        dbWrite { saveStockItemSync(yearId, item) }
    }

    private fun saveStockItemSync(yearId: String, item: StockItem) {
        conn.prepareStatement("INSERT OR REPLACE INTO stock_items VALUES(?,?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, item.id)
            ps.setString(2, yearId)
            ps.setString(3, item.headId)
            ps.setString(4, item.nameEn)
            ps.setString(5, item.nameTa)
            ps.setLong(6, item.quantityScaled)
            ps.setLong(7, item.rate.paise)
            ps.setLong(8, item.value.paise)
            ps.setInt(9, if (item.isOverrideValue) 1 else 0)
            ps.setInt(10, if (item.isOpening) 1 else 0)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteStockItem(itemId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM stock_items WHERE id=?").use { it.setString(1, itemId); it.executeUpdate() }
        }
    }

    override suspend fun saveFixedDeposit(yearId: String, fd: FixedDeposit) {
        dbWrite { saveFixedDepositSync(yearId, fd) }
    }

    private fun saveFixedDepositSync(yearId: String, fd: FixedDeposit) {
        conn.prepareStatement("INSERT OR REPLACE INTO fixed_deposits VALUES(?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, fd.id)
            ps.setString(2, yearId)
            ps.setString(3, fd.headId)
            ps.setString(4, fd.bankName)
            ps.setString(5, fd.fdNumber)
            ps.setLong(6, fd.ob.paise)
            ps.setLong(7, fd.placed.paise)
            ps.setLong(8, fd.matured.paise)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteFixedDeposit(fdId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM fixed_deposits WHERE id=?").use { it.setString(1, fdId); it.executeUpdate() }
        }
    }

    override suspend fun saveManualAdjustments(yearId: String, adj: ManualAdjustments) {
        dbWrite { saveManualAdjustmentsSync(yearId, adj) }
    }

    private fun saveManualAdjustmentsSync(yearId: String, adj: ManualAdjustments) {
        conn.prepareStatement("INSERT OR REPLACE INTO manual_adjustments VALUES(?,?,?,?)").use { ps ->
            ps.setString(1, yearId)
            ps.setLong(2, adj.depreciation.paise)
            ps.setLong(3, adj.otherProvisions.paise)
            ps.setLong(4, adj.otherLiabilities.paise)
            ps.executeUpdate()
        }
    }

    override suspend fun saveOpeningBalance(yearId: String, ob: OpeningBalance) {
        dbWrite { saveOpeningBalanceSync(yearId, ob) }
    }

    private fun saveOpeningBalanceSync(yearId: String, ob: OpeningBalance) {
        conn.prepareStatement("INSERT OR REPLACE INTO opening_balances VALUES(?,?,?,?,?,?)").use { ps ->
            ps.setString(1, ob.id)
            ps.setString(2, yearId)
            ps.setString(3, ob.kind.name)
            ps.setString(4, ob.headId)
            ps.setLong(5, ob.amount.paise)
            ps.setString(6, ob.note)
            ps.executeUpdate()
        }
    }

    override suspend fun savePriorYearLine(yearId: String, line: PriorYearStatementLine) {
        dbWrite { savePriorYearLineSync(yearId, line) }
    }

    private fun savePriorYearLineSync(yearId: String, line: PriorYearStatementLine) {
        conn.prepareStatement("INSERT OR REPLACE INTO prior_year_lines VALUES(?,?,?,?,?,?,?,?,?)").use { ps ->
            ps.setString(1, line.id)
            ps.setString(2, yearId)
            ps.setString(3, line.statementType.name)
            ps.setString(4, line.headId)
            ps.setString(5, line.lineKey)
            ps.setString(6, line.labelEn)
            ps.setString(7, line.labelTa)
            ps.setInt(8, line.sortOrder)
            ps.setLong(9, line.amount.paise)
            ps.executeUpdate()
        }
    }

    override suspend fun deleteOpeningBalance(headId: String, yearId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM opening_balances WHERE headId=? AND yearId=?").use { ps ->
                ps.setString(1, headId)
                ps.setString(2, yearId)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun deleteOpeningBalanceById(obId: String) {
        dbWrite {
            conn.prepareStatement("DELETE FROM opening_balances WHERE id=?").use { ps ->
                ps.setString(1, obId)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun saveConfirmation(yearId: String, conf: ValidationConfirmation) {
        dbWrite { saveConfirmationSync(yearId, conf) }
    }

    private fun saveConfirmationSync(yearId: String, conf: ValidationConfirmation) {
        conn.prepareStatement("INSERT OR REPLACE INTO validation_confirmations VALUES(?,?,?,?,?,?)").use { ps ->
            ps.setString(1, conf.id)
            ps.setString(2, yearId)
            ps.setString(3, conf.checkId)
            ps.setString(4, conf.targetKey)
            ps.setString(5, conf.snapshotSignature)
            ps.setLong(6, conf.confirmedAtEpochMs)
            ps.executeUpdate()
        }
    }

    // ── Settings ──────────────────────────────────────────────────────────────

    override fun observeSettings(defaultLanguage: AppLanguage): Flow<AppSettings> = _changeVersion.map {
        getOrCreateSettings(defaultLanguage)
    }.distinctUntilChanged()

    override suspend fun getOrCreateSettings(defaultLanguage: AppLanguage): AppSettings {
        val existing = dbRead { readSettingsOrNullSync() }
        if (existing != null) return existing
        val initial = AppSettings(appLanguage = defaultLanguage)
        saveSettings(initial)
        return initial
    }

    private fun readSettingsOrNullSync(): AppSettings? {
        conn.createStatement().executeQuery("SELECT * FROM app_settings WHERE id=1").use { rs ->
            if (!rs.next()) return null
            val assumStr = rs.getString("defaultAssumptionsJson").takeIf { !it.isNullOrBlank() } ?: "{}"
            return AppSettings(
                appLanguage = AppLanguage.fromTagOrDefault(rs.getString("appLanguageTag")),
                reportLanguage = AppLanguage.fromTagOrDefault(rs.getString("reportLanguageTag")),
                showTamilNumerals = rs.getInt("showTamilNumerals") != 0,
                currencyStyle = runCatching { CurrencyStyle.valueOf(rs.getString("currencyStyle")) }
                    .getOrDefault(CurrencyStyle.SYMBOL),
                negativeStyle = runCatching { NegativeStyle.valueOf(rs.getString("negativeStyle")) }
                    .getOrDefault(NegativeStyle.BRACKETS),
                hasCompletedLanguageOnboarding = rs.getInt("hasCompletedLanguageOnboarding") != 0,
                appLockEnabled = rs.getInt("appLockEnabled") != 0,
                biometricEnabled = rs.getInt("biometricEnabled") != 0,
                lockTimeoutSeconds = rs.getInt("lockTimeoutSeconds"),
                hideInRecents = rs.getInt("hideInRecents") != 0,
                hideInRecentsUserSet = rs.getInt("hideInRecentsUserSet") != 0,
                defaultAssumptions = runCatching { json.decodeFromString<AccountingAssumptions>(assumStr) }
                    .getOrDefault(AccountingAssumptions()),
            )
        }
    }

    override suspend fun saveSettings(settings: AppSettings) {
        dbWrite { saveSettingsSync(settings) }
    }

    private fun saveSettingsSync(settings: AppSettings) {
        val existingPin = conn.createStatement().executeQuery("SELECT pinHash FROM app_settings WHERE id=1").use { rs ->
            if (rs.next()) rs.getString(1) else null
        }
        conn.prepareStatement("""
            INSERT OR REPLACE INTO app_settings(id,appLanguageTag,reportLanguageTag,showTamilNumerals,
            currencyStyle,negativeStyle,hasCompletedLanguageOnboarding,appLockEnabled,pinHash,biometricEnabled,
            lockTimeoutSeconds,hideInRecents,hideInRecentsUserSet,defaultAssumptionsJson)
            VALUES(1,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """.trimIndent()).use { ps ->
            ps.setString(1, settings.appLanguage.tag)
            ps.setString(2, settings.reportLanguage.tag)
            ps.setInt(3, if (settings.showTamilNumerals) 1 else 0)
            ps.setString(4, settings.currencyStyle.name)
            ps.setString(5, settings.negativeStyle.name)
            ps.setInt(6, if (settings.hasCompletedLanguageOnboarding) 1 else 0)
            ps.setInt(7, if (settings.appLockEnabled) 1 else 0)
            ps.setString(8, existingPin)
            ps.setInt(9, if (settings.biometricEnabled) 1 else 0)
            ps.setInt(10, settings.lockTimeoutSeconds)
            ps.setInt(11, if (settings.hideInRecents) 1 else 0)
            ps.setInt(12, if (settings.hideInRecentsUserSet) 1 else 0)
            ps.setString(13, json.encodeToString(settings.defaultAssumptions))
            ps.executeUpdate()
        }
    }

    // ── App Lock ──────────────────────────────────────────────────────────────

    override suspend fun hasPinConfigured(): Boolean = dbRead { hasPinConfiguredSync() }

    private fun hasPinConfiguredSync(): Boolean {
        conn.createStatement().executeQuery("SELECT pinHash FROM app_settings WHERE id=1").use { rs ->
            return rs.next() && !rs.getString(1).isNullOrBlank()
        }
    }

    override fun observeHasPinConfigured(): Flow<Boolean> = observeQuery { hasPinConfiguredSync() }

    override suspend fun setAppPin(pin: String) {
        val hash = withContext(computeDispatcher) { DesktopPinHasher.hashPin(pin) }
        val storedValue = if (WindowsDpapiProtector.isWindows()) {
            val protected = withContext(ioDispatcher) { WindowsDpapiProtector.protect(hash.toByteArray(Charsets.UTF_8)) }
            "dpapi_v1$" + java.util.Base64.getEncoder().encodeToString(protected)
        } else {
            hash
        }
        dbWrite {
            if (!conn.createStatement().executeQuery("SELECT id FROM app_settings WHERE id=1").next()) {
                saveSettingsSync(AppSettings())
            }
            conn.prepareStatement("UPDATE app_settings SET pinHash=?, appLockEnabled=1 WHERE id=1").use { ps ->
                ps.setString(1, storedValue)
                ps.executeUpdate()
            }
        }
    }

    override suspend fun verifyAppPin(pin: String): Boolean {
        val stored = dbRead {
            conn.createStatement().executeQuery("SELECT pinHash FROM app_settings WHERE id=1").use { rs ->
                if (rs.next()) rs.getString(1) else null
            }
        } ?: return false
        val pbkdf2 = if (stored.startsWith("dpapi_v1$")) {
            val raw = java.util.Base64.getDecoder().decode(stored.removePrefix("dpapi_v1$"))
            withContext(ioDispatcher) { WindowsDpapiProtector.unprotect(raw).toString(Charsets.UTF_8) }
        } else {
            stored
        }
        return withContext(computeDispatcher) { DesktopPinHasher.verifyPin(pin, pbkdf2) }
    }

    override suspend fun clearAppPin() {
        dbWrite {
            conn.createStatement().executeUpdate("UPDATE app_settings SET pinHash=NULL, appLockEnabled=0 WHERE id=1")
        }
    }

    // ── Backup (.msar) ────────────────────────────────────────────────────────

    override suspend fun exportMsar(destPath: String, password: String?): Result<Unit> = runCatching {
        val latest = dbRead {
            querySocieties().flatMap { getYearsSync(it.id) }.maxByOrNull { it.updatedAtEpochMs }
                ?: error("No audit year available to export.")
        }
        exportYearMsar(latest.id, File(destPath), password)
    }

    suspend fun exportYearMsar(yearId: String, destFile: File, password: String? = null): PortableAuditBundle {
        val settings = getOrCreateSettings(AppLanguage.EN)
        val input = getAuditInput(yearId) ?: error("Audit year $yearId not found.")
        val bundle = PortableAuditBundle(
            schemaVersion = PortableAuditBundle.CURRENT_SCHEMA_VERSION,
            exportedAtIso = Instant.now().toString(),
            appLanguageTag = settings.appLanguage.tag,
            reportLanguageTag = settings.reportLanguage.tag,
            input = input,
        )
        withContext(ioDispatcher) {
            MsarDesktopCodec.writeToFile(destFile, bundle, password)
        }
        return bundle
    }

    override suspend fun importMsar(srcPath: String, password: String?): Result<Unit> = runCatching {
        val bundle = withContext(ioDispatcher) {
            MsarDesktopCodec.readFromFile(File(srcPath), password)
        }
        importBundle(bundle)
    }

    suspend fun importBundle(bundle: PortableAuditBundle) {
        val input = bundle.input
        dbTransaction {
            auditInputCache.clear()
            saveSocietySync(input.society)
            input.heads.forEach { saveHeadSync(it) }
            upsertYearSync(input.year)
            conn.prepareStatement("INSERT OR REPLACE INTO schedule_row_configs VALUES(?,?,?,?,?)").use { ps ->
                input.scheduleRowConfigs.forEach { cfg ->
                    ps.setString(1, input.year.id)
                    ps.setString(2, cfg.schedule.name)
                    ps.setString(3, cfg.headId)
                    ps.setString(4, cfg.lfNumber)
                    ps.setInt(5, cfg.displayOrder)
                    ps.addBatch()
                }
                ps.executeBatch()
            }
            input.openingBalances.forEach { saveOpeningBalanceSync(input.year.id, it) }
            input.priorYearStatements.forEach { savePriorYearLineSync(input.year.id, it) }
            input.milkPurchases.forEach { saveMilkPurchaseSync(input.year.id, it) }
            input.milkSales.forEach { saveMilkSaleSync(input.year.id, it) }
            input.dayBookEntries.forEach { saveDayBookEntrySync(input.year.id, it) }
            input.bankEntries.forEach { saveBankEntrySync(input.year.id, it) }
            saveUnionConfigSync(input.year.id, mapOf("unionPendingDuePaise" to input.unionPendingDue.paise.toString()))
            input.unionLines.forEach { saveUnionLineSync(input.year.id, it) }
            input.scheduleInputs.forEach { saveScheduleInputSync(input.year.id, it) }
            input.schedule6Rows.forEach { saveSchedule6RowSync(input.year.id, it) }
            input.stockItems.forEach { saveStockItemSync(input.year.id, it) }
            input.fixedDeposits.forEach { saveFixedDepositSync(input.year.id, it) }
            saveManualAdjustmentsSync(input.year.id, input.manualAdjustments)
            input.confirmations.forEach { saveConfirmationSync(input.year.id, it) }
        }
    }

    override suspend fun checkIntegrity(): Boolean = dbRead {
        conn.createStatement().executeQuery("PRAGMA integrity_check").use { rs ->
            rs.next() && rs.getString(1).equals("ok", ignoreCase = true)
        }
    }

    fun close() {
        dbLock.withLock {
            if (closed.compareAndSet(false, true)) {
                auditInputCache.clear()
                runCatching { if (!conn.isClosed) conn.close() }
            }
        }
    }
}
