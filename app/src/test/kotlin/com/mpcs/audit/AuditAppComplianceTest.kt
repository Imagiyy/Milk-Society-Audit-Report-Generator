package com.mpcs.audit

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.mpcs.audit.core.export.ReportCacheStorage
import com.mpcs.audit.work.AuditMaintenanceScheduler
import com.mpcs.audit.work.AuditMaintenanceWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuditAppComplianceTest {

    @Test
    fun `manifest declares zero network permissions and disables Android cloud backup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requestedPermissions = pkgInfo.requestedPermissions?.toList().orEmpty()

        assertFalse(
            "Offline-only app must never request android.permission.INTERNET",
            requestedPermissions.contains(Manifest.permission.INTERNET),
        )
        assertTrue(
            "App must declare USE_BIOMETRIC for optional biometric unlock",
            requestedPermissions.contains(Manifest.permission.USE_BIOMETRIC),
        )
        assertFalse(
            "android:allowBackup must remain false for financial audit data privacy",
            (context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0,
        )
        assertTrue(
            "Application must declare a custom launcher icon instead of Android default",
            context.applicationInfo.icon != 0,
        )
        val launcherDrawable = context.resources.getDrawable(context.applicationInfo.icon, context.theme)
        assertTrue("Custom launcher icon drawable must load cleanly", launcherDrawable != null)
        val launchBgId = context.resources.getIdentifier("launch_window_background", "drawable", context.packageName)
        assertTrue("Branded launch window background drawable must exist", launchBgId != 0)
        assertTrue(
            "Branded launch window background must load cleanly",
            context.resources.getDrawable(launchBgId, context.theme) != null,
        )
    }

    @Test
    fun `work manager schedules unique periodic maintenance and prunes expired report exports`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runCatching {
            WorkManager.initialize(context, Configuration.Builder().build())
        }

        val scheduled = AuditMaintenanceScheduler.enqueuePeriodic(context)
        assertTrue(scheduled)

        val workInfos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(AuditMaintenanceWorker.UNIQUE_WORK_NAME)
            .get()
        assertEquals(1, workInfos.size)
        assertTrue(workInfos.first().state == WorkInfo.State.ENQUEUED || workInfos.first().state == WorkInfo.State.RUNNING)

        val reportsDir = ReportCacheStorage.reportsDir(context)
        val expiredPdf = File(reportsDir, "expired_statement.pdf").apply {
            writeText("stale")
            setLastModified(System.currentTimeMillis() - ReportCacheStorage.DEFAULT_RETENTION_MS - 60_000L)
        }
        val freshXlsx = File(reportsDir, "fresh_statement.xlsx").apply {
            writeText("fresh")
            setLastModified(System.currentTimeMillis())
        }

        val summary = AuditMaintenanceWorker.runMaintenance(context, repository = null)
        assertEquals(1, summary.prunedCount)
        assertTrue(summary.dbIntegrityOk)
        assertFalse(expiredPdf.exists())
        assertTrue(freshXlsx.exists())
        freshXlsx.delete()
    }
}
