package com.mpcs.audit

import android.app.Application
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.export.ReportCacheStorage
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AuditApplication : Application() {

    @Inject
    lateinit var repository: AuditRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            // Prune temporary exported PDF/XLSX files older than 24h and verify DB integrity
            ReportCacheStorage.deleteExpiredExports(this@AuditApplication)
            repository.checkDatabaseIntegrity()
        }
    }
}

