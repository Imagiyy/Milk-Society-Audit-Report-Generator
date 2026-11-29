package com.mpcs.audit.core.export

import android.content.Context
import java.io.File

/**
 * Manages app-private cache storage for generated `.pdf` and `.xlsx` reports.
 * Exports are never written to public/shared external storage, and files older than
 * 24 hours are pruned automatically on app startup.
 */
object ReportCacheStorage {

    const val REPORTS_DIR_NAME = "reports"
    const val DEFAULT_RETENTION_MS = 24L * 60L * 60L * 1000L

    fun reportsDir(context: Context): File =
        File(context.cacheDir, REPORTS_DIR_NAME).apply { mkdirs() }

    fun deleteExpiredExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        val dir = File(context.cacheDir, REPORTS_DIR_NAME)
        if (!dir.exists() || !dir.isDirectory) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && (nowMs - file.lastModified()) > maxAgeMs) {
                if (file.delete()) deleted++
            }
        }
        return deleted
    }
}

