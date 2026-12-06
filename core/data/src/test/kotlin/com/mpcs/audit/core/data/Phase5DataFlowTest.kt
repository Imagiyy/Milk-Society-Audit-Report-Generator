package com.mpcs.audit.core.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.mpcs.audit.core.data.backup.InvalidMsarException
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.backup.MsarCrypto
import com.mpcs.audit.core.data.backup.MsarDecryptionException
import com.mpcs.audit.core.data.backup.MsarManifest
import com.mpcs.audit.core.data.backup.MsarPasswordRequiredException
import com.mpcs.audit.core.data.backup.MsarWireFormat
import com.mpcs.audit.core.data.backup.RestoreConflictMode
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.mapper.dataJson
import com.mpcs.audit.core.data.mapper.toDomain
import com.mpcs.audit.core.data.mapper.toEntity
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.repo.ReopenBlockedByClosedSuccessorException
import com.mpcs.audit.core.data.security.AndroidKeyStorePinProtector
import com.mpcs.audit.core.data.security.AppLockSessionState
import com.mpcs.audit.core.data.security.BuildSecurityConfig
import com.mpcs.audit.core.data.security.KeystoreUnavailableException
import com.mpcs.audit.core.data.security.LockTimeoutEvaluator
import com.mpcs.audit.core.data.security.PinHasher
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.data.usecase.CloseYearBlockedException
import com.mpcs.audit.core.engine.AuditEngine
import com.mpcs.audit.core.engine.CheckIds
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.ManualAdjustments
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.SystemHeadSeeds
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Litres
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase5DataFlowTest {

    private lateinit var context: Context
    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var backupManager: MsarBackupManager
    private lateinit var useCases: AuditWorkspaceUseCases

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "rolling_backups").deleteRecursively()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val protector = JvmTestPinKeyProtector()
        repository = AuditRepository(db, protector, BuildSecurityConfig(isDebugBuild = true))
        backupManager = MsarBackupManager(context, db, repository, protector)
        useCases = AuditWorkspaceUseCases(db, repository, backupManager)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun populateBalancedYear(societyId: String, yearId: String) {
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(societyId, key)

        // Balanced O/B: Cash 20k + Bank 100k + Union 10k + FA 50k + FD 80k = 2,60,000
        // Liab O/B: SC 60k + UP 70k + Reserve 90k + Cred 20k + Prov 10k + OtherLiab 10k = 2,60,000
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.CASH_OB, Money.ofRupees(20_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.BANK_OB, Money.ofRupees(1_00_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.FIXED_ASSETS_OB, Money.ofRupees(50_000))
        useCases.upsertHeadOpeningBalance(null, yearId, OpeningKind.SCH5_DEBTOR_OB, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), Money.ofRupees(10_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(60_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.UNDIVIDED_PROFIT_OB, Money.ofRupees(70_000))
        useCases.upsertHeadOpeningBalance(null, yearId, OpeningKind.SCH7_RESERVE_OB, h(SystemHeadKeys.SCH7_RESERVE_FUND), Money.ofRupees(90_000))
        useCases.upsertHeadOpeningBalance(null, yearId, OpeningKind.SCH4_CREDITOR_OB, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Money.ofRupees(20_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.PROVISIONS_OB, Money.ofRupees(10_000))
        useCases.saveScalarOpeningBalance(yearId, OpeningKind.OTHER_LIABILITIES_OB, Money.ofRupees(10_000))
        useCases.saveFixedDeposit(
            FixedDeposit("fd-1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "DCCB", "FD-100", Money.ofRupees(80_000), Money.ofRupees(15_000), Money.ZERO),
        )

        useCases.saveMilkPurchase(
            MilkPurchase("mp-1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), Litres(5_000_00L), Money.ofRupees(1_80_000)),
        )
        useCases.saveMilkSale(
            MilkSale("ms-local", yearId, MilkSaleType.LOCAL, h(SystemHeadKeys.MILK_SALE_LOCAL), litres = Litres(500_00L), amount = Money.ofRupees(22_000)),
        )
        useCases.saveMilkSale(
            MilkSale("ms-union", yearId, MilkSaleType.UNION_COW, h(SystemHeadKeys.MILK_SALE_UNION_COW), litres = Litres(4_500_00L), amount = Money.ofRupees(2_00_000)),
        )
        // Union: O/B 10,000 + Sales 2,00,000 - Feed 12,000 - (Pending 15,000 - PendingFeed 1,000) = 1,84,000
        useCases.saveUnionPendingDue(yearId, Money.ofRupees(15_000))
        useCases.saveUnionLine(
            UnionLine("ul-feed", yearId, UnionSection.CURRENT_YEAR, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(12_000)),
        )
        useCases.saveUnionLine(
            UnionLine("ul-feed-pend", yearId, UnionSection.PENDING, UnionDirection.DEDUCTION, UnionLineCategory.DED_PURCHASE_CATTLE_FEED, h(SystemHeadKeys.SCH5_CATTLE_FEED), Money.ofRupees(1_000)),
        )
        useCases.saveBankEntry(
            BankEntry("bk-uni", yearId, BankSide.CREDIT, BankCategory.C_UNION_BILL_PAYMENT, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), amount = Money.ofRupees(1_84_000)),
        )
        useCases.saveBankEntry(
            BankEntry("bk-int", yearId, BankSide.CREDIT, BankCategory.C_MISC_INCOME, h(SystemHeadKeys.SCH3_BANK_INTEREST), amount = Money.ofRupees(4_000)),
        )
        // Withdraw ₹1,70,000 cash from Bank for milk disbursements so Cash C/B stays positive
        useCases.saveBankEntry(
            BankEntry("bk-cash-wd", yearId, BankSide.DEBIT, BankCategory.D_CASH_WITHDRAWN, h(SystemHeadKeys.SHARE_CAPITAL), amount = Money.ofRupees(1_70_000)),
        )
        useCases.saveDayBookEntry(
            DayBookEntry("db-sal", yearId, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, h(SystemHeadKeys.SCH2_SALARY), amount = Money.ofRupees(14_000)),
        )
        useCases.saveDayBookEntry(
            DayBookEntry("db-milkpay", yearId, DayBookPart.PAYMENT, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), amount = Money.ofRupees(1_70_000)),
        )
        useCases.saveScheduleDueColB(yearId, ScheduleId.SCH_2_EC_EXPENSES, h(SystemHeadKeys.SCH2_SALARY), Money.ofRupees(1_500))
        useCases.saveSchedule9Values(yearId, h(SystemHeadKeys.SCH9_EQUIP_DEPRECIATION), Money.ZERO, Money.ofRupees(2_500), Money.ofRupees(500))
        useCases.saveSchedule6Row(
            Schedule6Row("s6-res", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT, BasisPoints(2500L).value, Sch6HeadType.RETAINED),
        )
        useCases.saveSchedule6Row(
            Schedule6Row("s6-bonus", yearId, h(SystemHeadKeys.SCH6_MEMBERS_BONUS), Sch6EntryMode.AMOUNT, Money.ofRupees(5_000).paise, Sch6HeadType.PAYABLE),
        )
        useCases.saveStockItem(
            StockItem("st-close", yearId, h(SystemHeadKeys.SCH5_CATTLE_FEED), "Cattle feed", "கால்நடைத் தீவனம்", 100_00L, Money.ofRupees(4_000), Money.ofRupees(4_000), isOverrideValue = true, isOpening = false),
        )
        useCases.saveManualAdjustments(
            ManualAdjustments(yearId, depreciation = Money.ofRupees(3_000), otherProvisions = Money.ofRupees(1_200), otherLiabilities = Money.ZERO),
        )
    }

    @Test
    fun `close year blocks when checks fail, locks and carries forward all balances and statements cleanly passing Check 7, and supports reopen diff preview`() = runBlocking {
        val soc = repository.createSociety("TPD 501", "Carry Forward MPCS", "முன்னெடுப்பு சங்கம்")
        val y1 = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")

        // Unbalanced initially -> close must throw CloseYearBlockedException and leave year DRAFT
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ofRupees(5_000))
        var blocked = false
        try {
            useCases.closeYearAndCarryForward(y1.id)
        } catch (_: CloseYearBlockedException) {
            blocked = true
        }
        assertTrue(blocked)
        assertFalse(repository.observeYear(y1.id).first()!!.isLocked)

        // Complete valid Year N dataset
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ZERO)
        populateBalancedYear(soc.id, y1.id)

        val closeRes = try {
            useCases.closeYearAndCarryForward(y1.id)
        } catch (ex: CloseYearBlockedException) {
            val fails = ex.checkReport.items.filter { it.status == CheckStatus.FAIL }.joinToString { "${it.checkId}:${it.messageEn}" }
            throw AssertionError("Unexpected CloseYearBlockedException: $fails", ex)
        }
        assertEquals(AuditYearStatus.CLOSED, closeRes.closedYear.status)
        assertTrue(closeRes.rollingBackupCreated)
        assertEquals("2025-26", closeRes.targetYear.label)
        assertEquals("2025-04-01", closeRes.targetYear.startDateIso)
        assertEquals("2026-03-31", closeRes.targetYear.endDateIso)
        assertEquals(y1.id, closeRes.targetYear.carriedForwardFromYearId)

        // Inspect closed N closing vs opened N+1 opening + comparatives + Check #7
        val nResult = AuditEngine.compute(repository.loadAuditInput(y1.id))
        val n1Input = repository.loadAuditInput(closeRes.targetYear.id)
        val n1Result = AuditEngine.compute(n1Input)

        val chk7 = n1Result.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }
        assertEquals(chk7.messageEn, CheckStatus.PASS, chk7.status)

        // Once N+1 records Bank receipt of last year's net pending Union bill (15,000 - 1,000 Feed deduction = ₹14,000), Check #5 and Check #6 (BS balance) also pass!
        useCases.saveBankEntry(
            BankEntry(
                id = "bk-n1-last-yr-union",
                yearId = closeRes.targetYear.id,
                side = BankSide.CREDIT,
                category = BankCategory.C_UNION_BILL_PAYMENT,
                headId = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH5_UNION_MILK_SALES),
                amount = Money.ofRupees(14_000),
            ),
        )
        val n1Settled = AuditEngine.compute(repository.loadAuditInput(closeRes.targetYear.id))
        val chk5 = n1Settled.checkReport.items.first { it.checkId == CheckIds.CHK_5_UNION_RECEIPT }
        val chk6 = n1Settled.checkReport.items.first { it.checkId == CheckIds.CHK_6_BS_BALANCE }
        assertEquals(chk5.messageEn, CheckStatus.PASS, chk5.status)
        assertEquals(chk6.messageEn, CheckStatus.PASS, chk6.status)
        assertEquals(Money.ofRupees(2_000), n1Input.openingBalances.first { it.kind == OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB }.amount)
        assertEquals(Money.ofRupees(1_000), n1Input.unionLines.single { it.section == UnionSection.LAST_YEAR }.amount)
        assertEquals(nResult.dayBookCashCb, n1Input.openingBalances.first { it.kind == OpeningKind.CASH_OB }.amount)
        assertEquals(nResult.bankCb, n1Input.openingBalances.first { it.kind == OpeningKind.BANK_OB }.amount)
        assertEquals(Money.ofRupees(95_000), n1Input.fixedDeposits.single().ob)
        assertEquals(Money.ofRupees(4_000), n1Input.stockItems.single { it.isOpening }.value)
        assertEquals(Money.ofRupees(1_500), n1Input.openingBalances.first { it.kind == OpeningKind.SCH2_LAST_YEAR_DUE_C }.amount)
        assertEquals(Money.ofRupees(11_200), n1Input.openingBalances.first { it.kind == OpeningKind.PROVISIONS_OB }.amount)
        assertEquals(Money.ofRupees(10_000), n1Input.openingBalances.first { it.kind == OpeningKind.OTHER_LIABILITIES_OB }.amount)

        // All 8 comparative statement types must be saved in N+1
        val priorTypes = n1Input.priorYearStatements.map { it.statementType }.toSet()
        assertEquals(PriorStatementType.entries.toSet(), priorTypes)
        assertEquals(nResult.grossProfit, n1Result.tradingExpenditure.first { it.lineKey == "tr_gross_profit" }.priorAmount)
        assertEquals(nResult.netProfit, n1Result.plExpenditure.first { it.lineKey == "pl_net_profit" }.priorAmount)

        // Re-running preview when nothing changed shows 0 diffs
        val idempotentPreview = useCases.previewCloseAndCarryForward(y1.id)
        assertTrue(idempotentPreview.requiresDiffConfirm)
        assertTrue(idempotentPreview.diffs.isEmpty())

        // Reopen N, change Salary by +₹1,000 -> preview shows diff on Cash & Undivided Profit -> re-close updates N+1 cleanly!
        repository.setYearStatus(y1.id, AuditYearStatus.DRAFT)
        val hSal = SystemHeadSeeds.deterministicHeadId(soc.id, SystemHeadKeys.SCH2_SALARY)
        useCases.saveDayBookEntry(DayBookEntry("db-sal-extra", y1.id, DayBookPart.PAYMENT, DayBookCategory.P2B_EC_EXPENSE, hSal, amount = Money.ofRupees(1_000)))

        val diffPreview = useCases.previewCloseAndCarryForward(y1.id)
        assertTrue(diffPreview.diffs.any { it.key == "cash" && (it.previousAmount - it.newAmount) == Money.ofRupees(1_000) })
        assertTrue(diffPreview.diffs.any { it.key == "up" && (it.previousAmount - it.newAmount) == Money.ofRupees(1_000) })

        val recloseRes = useCases.closeYearAndCarryForward(y1.id)
        val n1After = AuditEngine.compute(repository.loadAuditInput(recloseRes.targetYear.id))
        assertEquals(CheckStatus.PASS, n1After.checkReport.items.first { it.checkId == CheckIds.CHK_7_OPENING_AGREE }.status)
    }

    @Test
    fun `msar validates schemaVersion, detects conflict for overwrite vs copy, keeps 5 rolling backups, and checks integrity`() = runBlocking {
        assertTrue(repository.checkDatabaseIntegrity())
        assertEquals(true, repository.databaseIntegrityOk.value)

        val soc = repository.createSociety("TPD 502", "Backup Soc", "காப்பு சங்கம்")
        val y1 = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ofRupees(10_000))
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(10_000))

        val msarOut = ByteArrayOutputStream()
        val exportedBundle = backupManager.exportYearToMsar(y1.id, msarOut)
        val validBytes = msarOut.toByteArray()

        // 1. Reject unsupported future schemaVersion = 99
        val badZipOut = ByteArrayOutputStream()
        ZipOutputStream(badZipOut).use { zip ->
            zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY))
            zip.write(dataJson.encodeToString(MsarManifest.serializer(), MsarManifest(99, soc.code, y1.label, "now")).toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_JSON_ENTRY))
            zip.write(dataJson.encodeToString(PortableAuditBundle.serializer(), exportedBundle.copy(schemaVersion = 99)).toByteArray())
            zip.closeEntry()
        }
        var schemaRejected = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(badZipOut.toByteArray()))
        } catch (_: InvalidMsarException) {
            schemaRejected = true
        }
        assertTrue(schemaRejected)

        // 2. Inspect valid archive -> sees conflict with existing year 2024-25
        val preview = backupManager.inspectMsar(ByteArrayInputStream(validBytes))
        assertTrue(preview.hasConflict)
        assertEquals(y1.id, preview.existingYear?.id)

        // Mutate live DB cash to 15,000, then test OVERWRITE_EXISTING restores original 10,000 cleanly in-place
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ofRupees(15_000))
        val overwritten = backupManager.restoreFromPreview(preview, RestoreConflictMode.OVERWRITE_EXISTING)
        assertEquals(y1.id, overwritten.id)
        assertEquals(Money.ofRupees(10_000), repository.loadAuditInput(y1.id).openingBalances.first { it.kind == OpeningKind.CASH_OB }.amount)

        // 3. Rolling backups stay capped at 5 even after 7 snapshots
        repeat(7) {
            backupManager.createRollingSnapshotForYear(y1.id)
        }
        assertEquals(MsarBackupManager.MAX_ROLLING_BACKUPS, backupManager.listRollingBackups().size)
    }

    @Test
    fun `PBKDF2 salted PIN hashing, background lock timeout evaluator, and Room v1 to v2 migration work correctly`() = runBlocking {
        // 1. Distinct salted PBKDF2 hashes per call, constant-time verify
        val h1 = PinHasher.hashPin("4590")
        val h2 = PinHasher.hashPin("4590")
        assertNotEquals(h1, h2)
        assertTrue(h1.startsWith("pbkdf2_sha256\$${PinHasher.ITERATIONS}\$"))
        assertTrue(PinHasher.verifyPin("4590", h1))
        assertFalse(PinHasher.verifyPin("4591", h1))

        repository.setAppPin("2468")
        assertTrue(repository.hasPinConfigured())
        assertTrue(repository.verifyAppPin("2468"))
        assertFalse(repository.verifyAppPin("0000"))

        val session = AppLockSessionState()
        session.evaluateColdStart(appLockEnabled = true, hasPin = true)
        assertTrue(session.isLocked.value)
        session.unlock()
        assertFalse(session.isLocked.value)

        // Background timeout = 30s
        assertFalse(LockTimeoutEvaluator.shouldLockOnResume(true, true, lastBackgroundElapsedMs = 10_000L, nowElapsedMs = 35_000L, timeoutSeconds = 30))
        assertTrue(LockTimeoutEvaluator.shouldLockOnResume(true, true, lastBackgroundElapsedMs = 10_000L, nowElapsedMs = 40_000L, timeoutSeconds = 30))
        assertTrue(LockTimeoutEvaluator.shouldLockOnResume(true, true, lastBackgroundElapsedMs = 10_000L, nowElapsedMs = 10_100L, timeoutSeconds = 0))

        repository.clearAppPin()
        assertFalse(repository.hasPinConfigured())

        // 2. Verify Room Migration(1, 2) + Migration(2, 3) execute cleanly on an existing v1 database
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AuditDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )
        helper.createDatabase("mig-test-db", 1).use { v1 ->
            v1.execSQL(
                "INSERT INTO app_settings (id, appLanguageTag, reportLanguageTag, showTamilNumerals, currencyStyle, negativeStyle, hasCompletedLanguageOnboarding, appLockEnabled, pinHash, biometricEnabled, defaultAssumptionsJson) VALUES (1, 'en', 'ta-u-en', 0, 'SYMBOL', 'BRACKETS', 1, 0, NULL, 0, '{}')",
            )
        }
        val migrated = helper.runMigrationsAndValidate(
            "mig-test-db",
            4,
            true,
            AuditDatabase.MIGRATION_1_2,
            AuditDatabase.MIGRATION_2_3,
            AuditDatabase.MIGRATION_3_4,
        )
        migrated.query("SELECT lockTimeoutSeconds, hideInRecents, hideInRecentsUserSet FROM app_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(30, c.getInt(0))
            assertEquals(0, c.getInt(1))
            assertEquals(0, c.getInt(2))
        }
        migrated.close()
    }

    @Test
    fun `hideInRecents defaults ON in release builds and OFF in debug while Keystore failure refuses PIN without fallback`() = runBlocking {
        // Release default = true, Debug default = false
        val relRepo = AuditRepository(db, AndroidKeyStorePinProtector, BuildSecurityConfig(isDebugBuild = false))
        assertTrue(relRepo.getOrCreateSettings(AppLanguage.EN).hideInRecents)

        val dbgRepo = AuditRepository(db, AndroidKeyStorePinProtector, BuildSecurityConfig(isDebugBuild = true))
        assertFalse(dbgRepo.getOrCreateSettings(AppLanguage.EN).hideInRecents)

        // Explicit user toggle overrides release default persistently
        relRepo.updateSettings { it.copy(hideInRecents = false) }
        assertFalse(relRepo.getOrCreateSettings(AppLanguage.EN).hideInRecents)

        // Production AndroidKeyStorePinProtector on JVM has no AndroidKeyStore -> must refuse to store PIN cleanly
        var keystoreFailed = false
        try {
            relRepo.setAppPin("9876")
        } catch (_: KeystoreUnavailableException) {
            keystoreFailed = true
        }
        assertTrue("Production Keystore protector must fail with no fallback", keystoreFailed)
        assertFalse(relRepo.hasPinConfigured())
        assertFalse(relRepo.getOrCreateSettings(AppLanguage.EN).appLockEnabled)
    }

    @Test
    fun `password-encrypted msar rejects wrong password and tampered bytes and rolling backups encrypt when app lock is ON`() = runBlocking {
        val soc = repository.createSociety("TPD 812", "Crypto Society", "மறைகுறியீட்டுச் சங்கம்")
        val y1 = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money.ofRupees(25_000))
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.SHARE_CAPITAL_OB, Money.ofRupees(25_000))

        // Enable App Lock -> rolling local backups must be Keystore-encrypted
        repository.setAppPin("7788")
        assertTrue(repository.getOrCreateSettings(AppLanguage.EN).appLockEnabled)

        val encryptedBytes = ByteArrayOutputStream().also { out ->
            backupManager.exportYearToMsar(y1.id, out, password = "SecretMilk#2025")
        }.toByteArray()
        assertEquals(MsarWireFormat.PASSWORD_ENCRYPTED, MsarCrypto.detectFormat(encryptedBytes))

        // Rolling backup created on export must be Keystore-encrypted (MSARKS01, not raw JSON)
        val rolling = backupManager.listRollingBackups()
        assertEquals(1, rolling.size)
        val rollingFileBytes = rolling.first().file.readBytes()
        assertEquals(MsarWireFormat.KEYSTORE_ENCRYPTED, MsarCrypto.detectFormat(rollingFileBytes))
        assertTrue(rolling.first().file.name.endsWith(".msar.enc"))
        val rollingPreview = backupManager.inspectRollingBackup(rolling.first().file)
        assertEquals(soc.code, rollingPreview.manifest.societyCode)

        // Missing password prompts cleanly
        var pwdRequired = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(encryptedBytes), password = null)
        } catch (_: MsarPasswordRequiredException) {
            pwdRequired = true
        }
        assertTrue(pwdRequired)

        // Wrong password fails cleanly
        var wrongPwdFailed = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(encryptedBytes), password = "WrongPassword")
        } catch (_: MsarDecryptionException) {
            wrongPwdFailed = true
        }
        assertTrue(wrongPwdFailed)

        // Tampered header byte (inside AAD-protected 41-byte header) fails cleanly
        val tamperedHeader = encryptedBytes.copyOf()
        tamperedHeader[12] = (tamperedHeader[12].toInt() xor 0x01).toByte()
        var headerTamperFailed = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(tamperedHeader), password = "SecretMilk#2025")
        } catch (_: MsarDecryptionException) {
            headerTamperFailed = true
        }
        assertTrue(headerTamperFailed)

        // Tampered ciphertext byte fails cleanly
        val tamperedBody = encryptedBytes.copyOf()
        tamperedBody[tamperedBody.lastIndex - 5] = (tamperedBody[tamperedBody.lastIndex - 5].toInt() xor 0xFF).toByte()
        var bodyTamperFailed = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(tamperedBody), password = "SecretMilk#2025")
        } catch (_: MsarDecryptionException) {
            bodyTamperFailed = true
        }
        assertTrue(bodyTamperFailed)

        // Correct password restores faithfully
        val okPreview = backupManager.inspectMsar(ByteArrayInputStream(encryptedBytes), password = "SecretMilk#2025")
        assertEquals("2024-25", okPreview.manifest.yearLabel)
    }

    @Test
    fun `reopening year N is blocked when successor N+1 is closed and allowed once N+1 is reopened`() = runBlocking {
        val soc = repository.createSociety("TPD 813", "Reopen Guard", "திறப்புத் தடை")
        val y1 = repository.createAuditYear(soc.id, "2024-25", "2024-04-01", "2025-03-31")
        populateBalancedYear(soc.id, y1.id)

        val close1 = useCases.closeYearAndCarryForward(y1.id)
        val y2 = close1.targetYear
        assertEquals(AuditYearStatus.CLOSED, close1.closedYear.status)
        assertEquals(AuditYearStatus.DRAFT, y2.status)

        // Carry net pending Union due (15,000 - 1,000 LY Feed deduction = 14,000) into y2 so Check #5 & Check #6 balance before closing y2
        useCases.saveUnionPendingDue(y2.id, Money.ofRupees(14_000))
        val close2 = useCases.closeYearAndCarryForward(y2.id)
        assertEquals(AuditYearStatus.CLOSED, close2.closedYear.status)

        // Attempt to reopen N while N+1 is CLOSED -> blocked
        var blocked = false
        try {
            repository.reopenAuditYear(y1.id)
        } catch (ex: ReopenBlockedByClosedSuccessorException) {
            blocked = true
            assertEquals("2024-25", ex.yearLabel)
            assertEquals("2025-26", ex.successorLabel)
        }
        assertTrue(blocked)
        assertEquals(AuditYearStatus.CLOSED, repository.observeYear(y1.id).first()?.status)

        // Reopen N+1 first -> now reopening N succeeds cleanly
        repository.reopenAuditYear(y2.id)
        repository.reopenAuditYear(y1.id)
        assertEquals(AuditYearStatus.DRAFT, repository.observeYear(y1.id).first()?.status)
    }

    @Test
    fun `full v1 database across all 20 entities migrates through v1 to v2 to v3 preserving every row and money value`() = runBlocking {
        val dbName = "mig-full-v1to3.db"
        context.deleteDatabase(dbName)

        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AuditDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

        val socId = "soc-mig-1"
        val prevYearId = "yr-mig-2023"
        val yearId = "yr-mig-2024"
        val sysHeads = SystemHeadSeeds.createForSociety(socId)
        fun h(key: String) = SystemHeadSeeds.deterministicHeadId(socId, key)
        val customHeadId = "head-custom-mig-1"

        helper.createDatabase(dbName, 1).use { v1 ->
            // 1. societies
            v1.execSQL(
                "INSERT INTO societies (id, code, normalizedCode, nameEn, nameTa, createdAtEpochMs, updatedAtEpochMs) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(socId, "TPD 901", "TPD 901", "Migration Dairy Society", "இடம்பெயர்வு பால் சங்கம்", 1711929600000L, 1711929600000L),
            )
            // 2. app_settings
            v1.execSQL(
                "INSERT INTO app_settings (id, appLanguageTag, reportLanguageTag, showTamilNumerals, currencyStyle, negativeStyle, hasCompletedLanguageOnboarding, appLockEnabled, pinHash, biometricEnabled, defaultAssumptionsJson) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(1, "ta-u-en", "ta", 1, "RS", "MINUS", 1, 1, "pbkdf2_sha256\$120000\$salt\$hash", 1, "{}"),
            )
            // 3. audit_years (prior closed year + draft carried-forward year with sch6BaseOverridePaise)
            v1.execSQL(
                "INSERT INTO audit_years (id, societyId, label, startDateIso, endDateIso, status, carriedForwardFromYearId, sch6BaseOverridePaise, assumptionsJson, createdAtEpochMs, updatedAtEpochMs) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(prevYearId, socId, "2023-24", "2023-04-01", "2024-03-31", "CLOSED", null, null, "{}", 1711929600000L, 1711929600000L),
            )
            v1.execSQL(
                "INSERT INTO audit_years (id, societyId, label, startDateIso, endDateIso, status, carriedForwardFromYearId, sch6BaseOverridePaise, assumptionsJson, createdAtEpochMs, updatedAtEpochMs) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(yearId, socId, "2024-25", "2024-04-01", "2025-03-31", "DRAFT", prevYearId, 500_000L, "{}", 1711929600000L, 1711929600000L),
            )
            // 4. heads (all seeded system heads + 1 custom head)
            sysHeads.forEach { head ->
                val e = head.toEntity()
                v1.execSQL(
                    "INSERT INTO heads (id, societyId, systemKey, conceptGroupId, nameEn, nameTa, schedule, kind, isSystem, sortOrder, retainedOrPayable, matchKey, aliasesJson, translationMissing) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(
                        e.id, e.societyId, e.systemKey, e.conceptGroupId, e.nameEn, e.nameTa,
                        e.schedule, e.kind, if (e.isSystem) 1 else 0, e.sortOrder, e.retainedOrPayable,
                        e.matchKey, e.aliasesJson, if (e.translationMissing) 1 else 0,
                    ),
                )
            }
            v1.execSQL(
                "INSERT INTO heads (id, societyId, systemKey, conceptGroupId, nameEn, nameTa, schedule, kind, isSystem, sortOrder, retainedOrPayable, matchKey, aliasesJson, translationMissing) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>(
                    customHeadId, socId, null, null, "Cattle Medical Aid", "கால்நடை மருத்துவ உதவி",
                    ScheduleId.SCH_2_EC_EXPENSES.name, HeadKind.EXPENSE.name, 0, 999, null,
                    "cattle medical aid", """["medical"]""", 0,
                ),
            )
            // 5. schedule_row_configs
            v1.execSQL(
                "INSERT INTO schedule_row_configs (yearId, schedule, headId, lfNumber, displayOrder) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any>(yearId, ScheduleId.SCH_2_EC_EXPENSES.name, h(SystemHeadKeys.SCH2_SALARY), "LF-12", 3),
            )
            // 6. head_mapping_aliases
            v1.execSQL(
                "INSERT INTO head_mapping_aliases (id, yearId, sourceMatchKey, mappedHeadId) VALUES (?, ?, ?, ?)",
                arrayOf<Any>("alias-mig-1", yearId, "old vet bonus", customHeadId),
            )
            // 7. opening_balances
            v1.execSQL(
                "INSERT INTO opening_balances (id, yearId, kind, headId, amountPaise) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any?>("ob-cash", yearId, OpeningKind.CASH_OB.name, null, 1_500_000L),
            )
            v1.execSQL(
                "INSERT INTO opening_balances (id, yearId, kind, headId, amountPaise) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any?>("ob-bank", yearId, OpeningKind.BANK_OB.name, null, 8_500_000L),
            )
            v1.execSQL(
                "INSERT INTO opening_balances (id, yearId, kind, headId, amountPaise) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any?>("ob-sc", yearId, OpeningKind.SHARE_CAPITAL_OB.name, null, 10_000_000L),
            )
            v1.execSQL(
                "INSERT INTO opening_balances (id, yearId, kind, headId, amountPaise) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any?>("ob-due", yearId, OpeningKind.SCH2_LAST_YEAR_DUE_C.name, h(SystemHeadKeys.SCH2_SALARY), 250_050L),
            )
            // 8. prior_year_statement_lines
            v1.execSQL(
                "INSERT INTO prior_year_statement_lines (id, yearId, statementType, headId, lineKey, labelEn, labelTa, sortOrder, amountPaise) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("prior-mig-1", yearId, PriorStatementType.RC_RECEIPTS.name, null, "rc_cash_ob", "Opening Cash", "தொடக்க ரொக்கம்", 1, 1_000_000L),
            )
            // 9. milk_purchases
            v1.execSQL(
                "INSERT INTO milk_purchases (id, yearId, headId, targetCreditorHeadId, centiLitres, amountPaise) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("mp-mig-1", yearId, h(SystemHeadKeys.MILK_PURCHASE_COW), h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), 123_456L, 4_938_240L),
            )
            // 10. milk_sales
            v1.execSQL(
                "INSERT INTO milk_sales (id, yearId, saleType, headId, customCounterTarget, customCounterHeadId, centiLitres, amountPaise) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("ms-mig-1", yearId, MilkSaleType.UNION_COW.name, h(SystemHeadKeys.MILK_SALE_UNION_COW), null, null, 100_000L, 4_200_000L),
            )
            // 11. day_book_entries
            v1.execSQL(
                "INSERT INTO day_book_entries (id, yearId, part, category, headId, customTargetSchedule, customTargetColumn, amountPaise, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("db-mig-1", yearId, DayBookPart.PAYMENT.name, DayBookCategory.P2B_EC_EXPENSE.name, h(SystemHeadKeys.SCH2_SALARY), null, null, 360_000L, "Staff wages / ஊதியம்"),
            )
            // 12. bank_entries
            v1.execSQL(
                "INSERT INTO bank_entries (id, yearId, side, category, headId, customTargetSchedule, customTargetColumn, amountPaise, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("bk-mig-1", yearId, BankSide.CREDIT.name, BankCategory.C_UNION_BILL_PAYMENT.name, h(SystemHeadKeys.SCH5_UNION_MILK_SALES), null, null, 4_000_000L, "Union NEFT #104"),
            )
            // 13. union_calc_configs
            v1.execSQL(
                "INSERT INTO union_calc_configs (yearId, pendingDuePaise) VALUES (?, ?)",
                arrayOf<Any>(yearId, 200_000L),
            )
            // 14. union_lines
            v1.execSQL(
                "INSERT INTO union_lines (id, yearId, section, direction, category, headId, amountPaise, splitNumerator, splitDenominator, memberHeadId, societyHeadId, customTargetSchedule, customTargetHeadId, customTargetColumn) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("ul-mig-1", yearId, UnionSection.CURRENT_YEAR.name, UnionDirection.DEDUCTION.name, UnionLineCategory.DED_SPLIT_OTHER.name, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), 110_000L, 10, 11, h(SystemHeadKeys.SCH5_ANNA_FUND_MEMBER), h(SystemHeadKeys.SCH2_ANNA_FUND_SOCIETY), null, null, null),
            )
            // 15. schedule_inputs
            v1.execSQL(
                "INSERT INTO schedule_inputs (id, yearId, schedule, headId, column, amountPaise) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("si-mig-1", yearId, ScheduleId.SCH_4_SUNDRY_CREDITORS.name, h(SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE), ScheduleColumn.COL_4C_PAID.name, 2_500_000L),
            )
            // 16. schedule6_rows
            v1.execSQL(
                "INSERT INTO schedule6_rows (id, yearId, headId, mode, valueScaled, headType) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("s6-mig-1", yearId, h(SystemHeadKeys.SCH6_RESERVE_FUND), Sch6EntryMode.PERCENT.name, 2_500L, Sch6HeadType.RETAINED.name),
            )
            // 17. stock_items
            v1.execSQL(
                "INSERT INTO stock_items (id, yearId, headId, nameEn, nameTa, quantityScaled, ratePaise, valuePaise, isOverrideValue, isOpening) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("st-mig-1", yearId, h(SystemHeadKeys.SCH1_LN2), "Milk Powder", "பால் பவுடர்", 5_000L, 20_000L, 1_000_000L, 0, 1),
            )
            // 18. fixed_deposits
            v1.execSQL(
                "INSERT INTO fixed_deposits (id, yearId, headId, bankName, fdNumber, obPaise, placedPaise, maturedPaise) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("fd-mig-1", yearId, h(SystemHeadKeys.SCH8_FIXED_DEPOSIT), "Madurai DCC Bank", "FD-2024-88", 5_000_000L, 1_000_000L, 500_000L),
            )
            // 19. manual_adjustments
            v1.execSQL(
                "INSERT INTO manual_adjustments (yearId, depreciationPaise, otherProvisionsPaise, otherLiabilitiesPaise) VALUES (?, ?, ?, ?)",
                arrayOf<Any>(yearId, 120_000L, 30_000L, 45_000L),
            )
            // 20. validation_confirmations
            v1.execSQL(
                "INSERT INTO validation_confirmations (id, yearId, checkId, targetKey, snapshotSignature, confirmedAtEpochMs) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("vc-mig-1", yearId, CheckIds.CHK_9_NEGATIVE_PARTY, "party:sch4:abc", "sig-neg-45000", 1711929700000L),
            )
        }

        helper.runMigrationsAndValidate(
            dbName,
            6,
            true,
            AuditDatabase.MIGRATION_1_2,
            AuditDatabase.MIGRATION_2_3,
            AuditDatabase.MIGRATION_3_4,
            AuditDatabase.MIGRATION_4_5,
            AuditDatabase.MIGRATION_5_6,
        ).close()

        val migratedDb = Room.databaseBuilder(context, AuditDatabase::class.java, dbName)
            .addMigrations(
                AuditDatabase.MIGRATION_1_2,
                AuditDatabase.MIGRATION_2_3,
                AuditDatabase.MIGRATION_3_4,
                AuditDatabase.MIGRATION_4_5,
                AuditDatabase.MIGRATION_5_6,
            )
            .allowMainThreadQueries()
            .build()
        try {
            val migratedRepo = AuditRepository(migratedDb, JvmTestPinKeyProtector(), BuildSecurityConfig(isDebugBuild = true))

            // 1. Societies
            val soc = migratedDb.societyDao().observeAll().first().single().toDomain()
            assertEquals("TPD 901", soc.code)
            assertEquals("இடம்பெயர்வு பால் சங்கம்", soc.nameTa)

            // 2. Settings + migrated v2/v3 default columns
            val settingsEntity = requireNotNull(migratedDb.settingsDao().get())
            assertEquals("ta-u-en", settingsEntity.appLanguageTag)
            assertTrue(settingsEntity.showTamilNumerals)
            assertEquals("pbkdf2_sha256\$120000\$salt\$hash", settingsEntity.pinHash)
            assertEquals(30, settingsEntity.lockTimeoutSeconds)
            assertFalse(settingsEntity.hideInRecents)
            assertFalse(settingsEntity.hideInRecentsUserSet)

            // 3. Years (carriedForwardFromYearId + sch6BaseOverridePaise)
            val years = migratedDb.auditYearDao().getForSociety(socId).map { it.toDomain() }
            assertEquals(2, years.size)
            val activeYear = years.first { it.id == yearId }
            assertEquals(prevYearId, activeYear.carriedForwardFromYearId)
            assertEquals(Money(500_000L), activeYear.sch6BaseOverride)

            // 4. Heads (system + custom, including Schedule 9 seeded by MIGRATION_4_5)
            val allHeads = migratedDb.headDao().getForSociety(socId)
            assertEquals(sysHeads.size + 1, allHeads.size)
            assertTrue(allHeads.any { it.systemKey == SystemHeadKeys.SCH9_EQUIP_DEPRECIATION })
            assertEquals("கால்நடை மருத்துவ உதவி", allHeads.first { it.id == customHeadId }.nameTa)

            // 5. Head mapping aliases
            val aliases = migratedDb.auditYearDataDao().getHeadMappingAliases(yearId)
            assertEquals(1, aliases.size)
            assertEquals("old vet bonus", aliases.single().sourceMatchKey)
            assertEquals(customHeadId, aliases.single().mappedHeadId)

            // 6–20. Full AuditInput load + money/quantity precision check
            val input = migratedRepo.loadAuditInput(yearId)
            assertEquals(1, input.scheduleRowConfigs.size)
            assertEquals("LF-12", input.scheduleRowConfigs.single().lfNumber)
            assertEquals(4, input.openingBalances.size)
            assertEquals(Money(1_500_000L), input.openingBalances.first { it.kind == OpeningKind.CASH_OB }.amount)
            assertEquals(Money(250_050L), input.openingBalances.first { it.kind == OpeningKind.SCH2_LAST_YEAR_DUE_C }.amount)
            assertEquals(Money(1_000_000L), input.priorYearStatements.single().amount)
            assertEquals(Litres(123_456L), input.milkPurchases.single().litres)
            assertEquals(Money(4_938_240L), input.milkPurchases.single().amount)
            assertEquals(Litres(100_000L), input.milkSales.single().litres)
            assertEquals(Money(4_200_000L), input.milkSales.single().amount)
            assertEquals(Money(360_000L), input.dayBookEntries.single().amount)
            assertEquals("Staff wages / ஊதியம்", input.dayBookEntries.single().note)
            assertEquals(Money(4_000_000L), input.bankEntries.single().amount)
            assertEquals("Union NEFT #104", input.bankEntries.single().note)
            assertEquals(Money(200_000L), input.unionPendingDue)
            assertEquals(Money(110_000L), input.unionLines.single().amount)
            assertEquals(10, input.unionLines.single().splitNumerator)
            assertEquals(11, input.unionLines.single().splitDenominator)
            assertEquals(Money(2_500_000L), input.scheduleInputs.single().amount)
            assertEquals(BasisPoints(2_500L), input.schedule6Rows.single().percentBpsOrZero())
            assertEquals(Money(1_000_000L), input.stockItems.single().value)
            assertEquals(Money(5_000_000L), input.fixedDeposits.single().ob)
            assertEquals(Money(1_000_000L), input.fixedDeposits.single().placed)
            assertEquals(Money(500_000L), input.fixedDeposits.single().matured)
            assertEquals(Money(120_000L), input.manualAdjustments.depreciation)
            assertEquals(Money(30_000L), input.manualAdjustments.otherProvisions)
            assertEquals(Money(45_000L), input.manualAdjustments.otherLiabilities)
            assertEquals("sig-neg-45000", input.confirmations.single().snapshotSignature)

            // Run AuditEngine on migrated v3 data to ensure end-to-end compatibility
            // Cash C/B = Cash OB (15,000) + FD matured (5,000) - FD placed (10,000) - Salary DayBook (3,600) = 6,400 (640,000 paise)
            val computed = AuditEngine.compute(input)
            assertEquals(Money(8_500_000L + 4_000_000L), computed.bankCb)
            assertEquals(Money(1_500_000L + 500_000L - 1_000_000L - 360_000L), computed.dayBookCashCb)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}

