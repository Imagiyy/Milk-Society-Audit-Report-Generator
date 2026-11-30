package com.mpcs.audit.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.repo.RoomAuditStorage
import com.mpcs.audit.core.usecases.AuditRulesContractTest
import com.mpcs.audit.core.usecases.port.AuditStoragePort
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomStorageContractTest : AuditRulesContractTest() {

    private var db: AuditDatabase? = null

    override fun makeStorage(): AuditStoragePort {
        val context: Context = ApplicationProvider.getApplicationContext()
        val database = Room.inMemoryDatabaseBuilder(context, AuditDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = database
        val repo = AuditRepository(database)
        return RoomAuditStorage(database, repo)
    }

    @After
    fun teardown() {
        db?.close()
    }
}

