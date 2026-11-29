package com.mpcs.audit.feature.society

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.data.backup.MsarBackupManager
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SocietyViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AuditDatabase
    private lateinit var repository: AuditRepository
    private lateinit var backupManager: MsarBackupManager

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AuditRepository(db)
        backupManager = MsarBackupManager(context, db, repository)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `society form validation rejects blank and duplicate code`() = runTest(testDispatcher) {
        val vm = SocietyListViewModel(repository, backupManager)
        assertEquals(SocietyFormError.REQUIRED, vm.saveSociety(null, "", "A", "அ"))
        assertEquals(SocietyFormError.REQUIRED, vm.saveSociety(null, "TPD 728", "", ""))
        assertNull(vm.saveSociety(null, "TPD 728", "Sample MPCS", "மாதிரி சங்கம்"))
        assertEquals(SocietyFormError.DUPLICATE_CODE, vm.saveSociety(null, "tpd 728", "Dup", "நகல்"))
        advanceUntilIdle()
    }

    @Test
    fun `year suggestion uses April 1 to March 31 fiscal year`() {
        val vm = YearListViewModel(repository, backupManager)
        val (label, start, end) = vm.defaultYearSuggestion()
        assertTrue(label.matches(Regex("""\d{4}-\d{2}""")))
        assertTrue(start.endsWith("-04-01"))
        assertTrue(end.endsWith("-03-31"))
    }
}

