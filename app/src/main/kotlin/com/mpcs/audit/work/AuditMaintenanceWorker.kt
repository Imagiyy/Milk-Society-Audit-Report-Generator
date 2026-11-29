package com.mpcs.audit.work

import android.content.Context
import android.os.Trace
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.export.ReportCacheStorage
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AuditMaintenanceEntryPoint {
    fun repository(): AuditRepository
}

/**
 * Periodic WorkManager background task (spec Section 2 & Section 15):
 * - Prunes exported `.pdf` / `.xlsx` cache files older than 24 hours.
 * - Executes SQLite `PRAGMA quick_check` via [AuditRepository.checkDatabaseIntegrity].
 */
class AuditMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        Trace.beginSection("mpcs:AuditMaintenanceWorker.doWork")
        return try {
            val summary = runMaintenance(applicationContext)
            if (summary.dbIntegrityOk) Result.success() else Result.failure()
        } finally {
            Trace.endSection()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "mpcs_audit_periodic_maintenance"

        fun runMaintenance(
            context: Context,
            repository: AuditRepository? = null,
        ): MaintenanceSummary {
            val prunedCount = ReportCacheStorage.deleteExpiredExports(context)
            val resolvedRepo = repository ?: runCatching {
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    AuditMaintenanceEntryPoint::class.java,
                ).repository()
            }.getOrNull()
            val dbIntegrityOk = resolvedRepo?.checkDatabaseIntegrity() ?: true
            return MaintenanceSummary(
                prunedCount = prunedCount,
                dbIntegrityOk = dbIntegrityOk,
            )
        }
    }
}

data class MaintenanceSummary(
    val prunedCount: Int,
    val dbIntegrityOk: Boolean,
)

object AuditMaintenanceScheduler {
    fun buildPeriodicRequest(): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<AuditMaintenanceWorker>(24L, TimeUnit.HOURS).build()

    fun enqueuePeriodic(context: Context): Boolean = runCatching {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            AuditMaintenanceWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            buildPeriodicRequest(),
        )
        true
    }.getOrDefault(false)
}

