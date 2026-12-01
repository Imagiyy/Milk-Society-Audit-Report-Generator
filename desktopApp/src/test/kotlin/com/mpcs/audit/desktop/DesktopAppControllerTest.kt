package com.mpcs.audit.desktop

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditYearStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopAppControllerTest {

    private lateinit var dbFile: File
    private lateinit var storage: DesktopSqliteStorage
    private lateinit var controller: DesktopAppController

    @Before
    fun setup() {
        dbFile = File.createTempFile("desktop_vm_", ".db")
        storage = DesktopSqliteStorage(
            dbFile.absolutePath,
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
        )
        controller = DesktopAppController(
            storage,
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            ioDispatcher = Dispatchers.Unconfined,
            computeDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun teardown() {
        controller.shutdown()
        storage.close()
        dbFile.delete()
    }

    @Test
    fun `create society year close and export PDF`() = runBlocking {
        controller.createSociety("DEM01", "Demo Milk Society", "மாதிரி பால் சங்கம்")
        delay(80)
        val socId = controller.state.value.selectedSocietyId
        assertNotNull(socId)

        controller.createYear(socId, "2024-25", "2024-04-01", "2025-03-31")
        delay(80)
        assertNotNull(controller.state.value.selectedYearId)
        assertNotNull(controller.state.value.auditResult)

        controller.closeSelectedYear()
        delay(80)
        assertEquals(AuditYearStatus.CLOSED, controller.state.value.selectedYear?.status)

        val outPdf = File.createTempFile("ctrl_out_", ".pdf")
        try {
            controller.exportReportPdf(outPdf, ExportScope.FullBundle, AppLanguage.BILINGUAL, allowDraft = true)
            delay(800)
            assertTrue(outPdf.exists() && outPdf.length() > 5_000)
        } finally {
            outPdf.delete()
        }
    }

    @Test
    fun `pin lock and language toggle update state`() = runBlocking {
        controller.setAppLanguage(AppLanguage.TA)
        delay(60)
        assertEquals(AppLanguage.TA, controller.state.value.settings.appLanguage)

        controller.setPin("4321")
        delay(60)
        assertTrue(controller.state.value.hasPin)

        controller.lockNow()
        assertTrue(controller.state.value.isLocked)
        assertFalse(controller.unlockWithPin("0000"))
        assertTrue(controller.unlockWithPin("4321"))
        assertFalse(controller.state.value.isLocked)
    }
}

