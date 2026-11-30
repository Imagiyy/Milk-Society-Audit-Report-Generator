package com.mpcs.audit.core.data.desktop

import com.mpcs.audit.core.usecases.AuditRulesContractTest
import com.mpcs.audit.core.usecases.port.AuditStoragePort
import org.junit.After
import java.io.File

class DesktopStorageContractTest : AuditRulesContractTest() {

    private var storage: DesktopSqliteStorage? = null
    private var tempFile: File? = null

    override fun makeStorage(): AuditStoragePort {
        val file = File.createTempFile("desktop_contract_", ".db")
        tempFile = file
        return DesktopSqliteStorage(file.absolutePath).also { storage = it }
    }

    @After
    fun teardown() {
        storage?.close()
        tempFile?.delete()
    }
}

