package com.mpcs.audit

import android.app.Application
import android.os.Trace
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.export.ReportCacheStorage
import com.mpcs.audit.work.AuditMaintenanceScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@HiltAndroidApp
class AuditApplication : Application() {

    @Inject
    lateinit var repository: AuditRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val lastStartupChecksElapsedMs = AtomicLong(-1L)

    override fun onCreate() {
        Trace.beginSection("mpcs:AuditApplication.onCreate")
        try {
            super.onCreate()
            AuditMaintenanceScheduler.enqueuePeriodic(this@AuditApplication)
            appScope.launch {
                val startNs = System.nanoTime()
                Trace.beginSection("mpcs:app.startup_checks")
                try {
                    // Prune temporary exported PDF/XLSX files older than 24h and verify DB integrity
                    ReportCacheStorage.deleteExpiredExports(this@AuditApplication)
                    repository.checkDatabaseIntegrity()
                } finally {
                    lastStartupChecksElapsedMs.set((System.nanoTime() - startNs) / 1_000_000L)
                    Trace.endSection()
                }
            }
        } finally {
            Trace.endSection()
        }
    }
}

