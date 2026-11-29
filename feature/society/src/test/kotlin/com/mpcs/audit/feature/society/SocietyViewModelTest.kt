package com.mpcs.audit.feature.society

import android.content.Context
import android.content.res.Configuration
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.backup.MsarCrypto
import com.mpcs.audit.core.data.backup.MsarPasswordRequiredException
import com.mpcs.audit.core.data.backup.MsarWireFormat
import com.mpcs.audit.core.data.backup.RestoreConflictMode
import com.mpcs.audit.core.ui.R as UiR
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.security.AndroidKeyStorePinProtector
import com.mpcs.audit.core.data.security.BuildSecurityConfig
import com.mpcs.audit.core.data.usecase.AuditWorkspaceUseCases
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SocietyViewModelTest {

    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var backupManager: MsarBackupManager
    private lateinit var useCases: AuditWorkspaceUseCases

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val context: Context = ApplicationProvider.getApplicationContext()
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
        Dispatchers.resetMain()
    }

    private suspend fun awaitCondition(predicate: suspend () -> Boolean) {
        withTimeout(5_000) {
            while (!predicate()) {
                delay(15)
            }
        }
    }

    @Test
    fun `society form validation rejects blank and duplicate code`() = runBlocking {
        val vm = SocietyListViewModel(repository, backupManager)
        assertEquals(SocietyFormError.REQUIRED, vm.saveSociety(null, "", "A", "அ"))
        assertEquals(SocietyFormError.REQUIRED, vm.saveSociety(null, "TPD 728", "", ""))
        assertNull(vm.saveSociety(null, "TPD 728", "Sample MPCS", "மாதிரி சங்கம்"))
        assertEquals(SocietyFormError.DUPLICATE_CODE, vm.saveSociety(null, "tpd 728", "Dup", "நகல்"))
    }

    @Test
    fun `year suggestion uses April 1 to March 31 fiscal year`() {
        val vm = YearListViewModel(repository, backupManager, useCases)
        val (label, start, end) = vm.defaultYearSuggestion()
        assertTrue(label.matches(Regex("""\d{4}-\d{2}""")))
        assertTrue(start.endsWith("-04-01"))
        assertTrue(end.endsWith("-03-31"))
    }

    @Test
    fun `year close blocks failing year then carries forward and previews diff after reopen`() = runBlocking {
        val society = repository.createSociety("TPD 728", "Sample MPCS", "மாதிரி சங்கம்")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        // Unbalanced opening cash -> fails checks
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.CASH_OB, Money(500_00L))

        val vm = YearListViewModel(repository, backupManager, useCases)
        vm.bindSociety(society.id)

        vm.requestCloseYear(year.id)
        val blocked = withTimeout(5_000) { vm.blockedCloseReport.first { it != null } }
        assertNotNull(blocked)
        assertEquals(AuditYearStatus.DRAFT, repository.observeYear(year.id).first()?.status)
        vm.dismissCloseDialogs()

        // Balance opening books so checks pass
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.SHARE_CAPITAL_OB, Money(500_00L))

        vm.requestCloseYear(year.id)
        awaitCondition {
            repository.observeYear(year.id).first()?.status == AuditYearStatus.CLOSED &&
                repository.observeYearsForSociety(society.id).first().size == 2
        }
        assertNull(vm.blockedCloseReport.value)
        assertNull(vm.pendingClosePreview.value)

        val years = repository.observeYearsForSociety(society.id).first()
        assertEquals(listOf("2024-25", "2025-26"), years.map { it.label }.sorted())

        // Reopen 2024-25, adjust cash + equity, re-request close -> triggers diff preview
        vm.setYearStatus(year.id, AuditYearStatus.DRAFT)
        awaitCondition { repository.observeYear(year.id).first()?.status == AuditYearStatus.DRAFT }
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.CASH_OB, Money(800_00L))
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.SHARE_CAPITAL_OB, Money(800_00L))

        vm.requestCloseYear(year.id)
        val preview = withTimeout(5_000) { vm.pendingClosePreview.first { it != null } }!!
        assertTrue(preview.diffs.any { it.newAmount == Money(800_00L) })

        vm.confirmCloseYearFromPreview()
        awaitCondition { repository.observeYear(year.id).first()?.status == AuditYearStatus.CLOSED }
        assertNull(vm.pendingClosePreview.value)
    }

    @Test
    fun `msar inspect prompts conflict overwrite or import copy`() = runBlocking {
        val society = repository.createSociety("TPD 801", "Restore Test", "மீட்டெடுப்பு")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.CASH_OB, Money(100_00L))
        useCases.saveScalarOpeningBalance(year.id, OpeningKind.SHARE_CAPITAL_OB, Money(100_00L))
        val archiveBytes = ByteArrayOutputStream().also { out ->
            backupManager.exportYearToMsar(year.id, out)
        }.toByteArray()

        val vm = SocietyListViewModel(repository, backupManager)
        vm.inspectAndImportMsar { ByteArrayInputStream(archiveBytes) }
        val preview = withTimeout(5_000) { vm.pendingMsarPreview.first { it != null } }!!
        assertTrue(preview.hasConflict)

        vm.confirmMsarRestore(RestoreConflictMode.CREATE_NEW_OR_COPY)
        awaitCondition { repository.observeYearsForSociety(society.id).first().size == 2 }
        assertNull(vm.pendingMsarPreview.value)
        val years = repository.observeYearsForSociety(society.id).first()
        assertEquals(2, years.size)
        assertTrue(years.any { it.label == "2024-25 (Imported)" })
    }

    @Test
    fun `settings manages PIN timeout hideInRecents and keeps closed year assumptions locked`() = runBlocking {
        val society = repository.createSociety("TPD 802", "Settings Test", "அமைப்புகள்")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        val settingsVm = SettingsViewModel(repository, backupManager)
        settingsVm.bindYear(year.id)
        awaitCondition { settingsVm.activeYear.value?.id == year.id }

        assertFalse(settingsVm.hasPinConfigured.value)
        assertEquals(PinSaveResult.Success, settingsVm.savePin(null, "4321"))
        awaitCondition { repository.hasPinConfigured() }
        assertTrue(repository.verifyAppPin("4321"))
        assertEquals(PinSaveResult.WrongCurrentPin, settingsVm.savePin("9999", "5678"))
        assertEquals(PinSaveResult.Success, settingsVm.savePin("4321", "5678"))

        settingsVm.setLockTimeoutSeconds(120)
        awaitCondition { repository.getOrCreateSettings(AppLanguage.EN).lockTimeoutSeconds == 120 }
        settingsVm.toggleHideInRecents(true)
        awaitCondition { repository.getOrCreateSettings(AppLanguage.EN).hideInRecents }

        settingsVm.toggleHideInRecents(false)
        awaitCondition { !repository.getOrCreateSettings(AppLanguage.EN).hideInRecents }

        settingsVm.removePin()
        awaitCondition { !repository.hasPinConfigured() }
        assertFalse(repository.getOrCreateSettings(AppLanguage.EN).appLockEnabled)

        repository.setYearStatus(year.id, AuditYearStatus.CLOSED)
        awaitCondition { repository.observeYear(year.id).first()?.isLocked == true }
        val originalAssumptions = repository.observeYear(year.id).first()!!.assumptions
        settingsVm.updateAssumptions(AccountingAssumptions(netPriorProfitAndLossOnCarryForward = !originalAssumptions.netPriorProfitAndLossOnCarryForward))
        delay(80)
        assertEquals(originalAssumptions, repository.observeYear(year.id).first()!!.assumptions)
    }

    @Test
    fun `settings PIN returns KeystoreUnavailable when hardware Keystore fails`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val failingRepo = AuditRepository(db, AndroidKeyStorePinProtector, BuildSecurityConfig(isDebugBuild = false))
        val failingBackup = MsarBackupManager(context, db, failingRepo, AndroidKeyStorePinProtector)
        val settingsVm = SettingsViewModel(failingRepo, failingBackup)

        val saveRes = settingsVm.savePin(null, "1234")
        assertTrue(saveRes is PinSaveResult.KeystoreUnavailable)
        assertFalse(failingRepo.hasPinConfigured())
    }

    @Test
    fun `year reopen emits ReopenBlockedByClosedSuccessor when N+1 is closed and encrypted import prompts password`() = runBlocking {
        val society = repository.createSociety("TPD 803", "Lock Flow", "பூட்டு ஓட்டம்")
        val y1 = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.CASH_OB, Money(200_00L))
        useCases.saveScalarOpeningBalance(y1.id, OpeningKind.SHARE_CAPITAL_OB, Money(200_00L))

        val r1 = useCases.closeYearAndCarryForward(y1.id)
        useCases.closeYearAndCarryForward(r1.targetYear.id)

        val yearVm = YearListViewModel(repository, backupManager, useCases)
        yearVm.bindSociety(society.id)
        var blockedEvent: SocietyUiEvent.ReopenBlockedByClosedSuccessor? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            blockedEvent = yearVm.events.first { it is SocietyUiEvent.ReopenBlockedByClosedSuccessor } as SocietyUiEvent.ReopenBlockedByClosedSuccessor
        }
        yearVm.reopenYear(y1.id)
        awaitCondition { blockedEvent != null }
        job.cancel()
        assertEquals("2024-25", blockedEvent!!.yearLabel)
        assertEquals("2025-26", blockedEvent!!.successorLabel)

        // Export encrypted .msar -> importing prompts for password -> submitting unlocks preview conflict
        val encrypted = ByteArrayOutputStream().also { out ->
            backupManager.exportYearToMsar(y1.id, out, password = "AuditPass99")
        }.toByteArray()
        val socVm = SocietyListViewModel(repository, backupManager)
        socVm.inspectAndImportMsar { ByteArrayInputStream(encrypted) }
        awaitCondition { socVm.promptBackupPassword.value }
        socVm.submitBackupPassword("AuditPass99")
        val preview = withTimeout(5_000) { socVm.pendingMsarPreview.first { it != null } }!!
        assertFalse(socVm.promptBackupPassword.value)
        assertEquals("2024-25", preview.manifest.yearLabel)
    }

    @Test
    fun `settings recoverability strings have EN-TA parity and SettingsViewModel exports password-protected msar`() = runBlocking {
        val baseContext: Context = ApplicationProvider.getApplicationContext()
        val enContext = baseContext.createConfigurationContext(
            Configuration(baseContext.resources.configuration).apply { setLocale(Locale.ENGLISH) },
        )
        val taContext = baseContext.createConfigurationContext(
            Configuration(baseContext.resources.configuration).apply { setLocale(Locale.forLanguageTag("ta")) },
        )

        val keysToVerify = listOf(
            UiR.string.msar_rolling_device_only_notice,
            UiR.string.msar_export_password_cta,
            UiR.string.msar_export_pick_year_title,
            UiR.string.msar_no_years_to_export,
            UiR.string.backup_success,
        )
        keysToVerify.forEach { resId ->
            val enText = enContext.getString(resId).trim()
            val taText = taContext.getString(resId).trim()
            assertTrue("English resource $resId must be non-blank", enText.isNotEmpty())
            assertTrue("Tamil resource $resId must be non-blank", taText.isNotEmpty())
            assertTrue("English & Tamil resource $resId must differ", enText != taText)
        }
        val noticeEn = enContext.getString(UiR.string.msar_rolling_device_only_notice)
        val noticeTa = taContext.getString(UiR.string.msar_rolling_device_only_notice)
        assertTrue(noticeEn.contains("this phone", ignoreCase = true) || noticeEn.contains("app install", ignoreCase = true))
        assertTrue(noticeEn.contains(".msar"))
        assertTrue(noticeTa.contains(".msar"))

        // SettingsViewModel exposes exportableYears even with no bound year and exports MSARENC1 archive
        val society = repository.createSociety("TPD 905", "Settings Export", "அமைப்புகள் காப்பு")
        val year = repository.createAuditYear(society.id, "2024-25", "2024-04-01", "2025-03-31")
        val settingsVm = SettingsViewModel(repository, backupManager)

        val options = withTimeout(5_000) { settingsVm.exportableYears.first { it.isNotEmpty() } }
        assertEquals(year.id, options.single().yearId)

        val exportedOut = ByteArrayOutputStream()
        settingsVm.exportYearMsar(year.id, password = "SettingsPass#42") { exportedOut }
        awaitCondition { exportedOut.size() > 0 && settingsVm.rollingBackups.value.isNotEmpty() }

        val bytes = exportedOut.toByteArray()
        assertEquals(MsarWireFormat.PASSWORD_ENCRYPTED, MsarCrypto.detectFormat(bytes))

        var needsPassword = false
        try {
            backupManager.inspectMsar(ByteArrayInputStream(bytes), password = null)
        } catch (_: MsarPasswordRequiredException) {
            needsPassword = true
        }
        assertTrue(needsPassword)
        val unlocked = backupManager.inspectMsar(ByteArrayInputStream(bytes), password = "SettingsPass#42")
        assertEquals("TPD 905", unlocked.manifest.societyCode)
    }
}

