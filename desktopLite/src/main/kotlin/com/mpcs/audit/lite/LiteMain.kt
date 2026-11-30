package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import java.awt.Desktop
import java.io.File
import java.net.URI

private fun defaultLiteDbPath(): String {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val baseDir = if (os.contains("win")) {
        val localAppData = System.getenv("LOCALAPPDATA")
        if (!localAppData.isNullOrBlank()) File(localAppData, "MpcsAudit")
        else File(System.getProperty("user.home"), "AppData/Local/MpcsAudit")
    } else {
        File(System.getProperty("user.home"), ".local/share/mpcs-audit")
    }
    baseDir.mkdirs()
    return File(baseDir, "mpcs_audit.db").absolutePath
}

fun main() {
    val storage = DesktopSqliteStorage(defaultLiteDbPath())
    val server = LiteServer(storage)
    server.start()
    val url = server.appUrl

    val os = System.getProperty("os.name").orEmpty().lowercase()
    if (os.contains("win")) {
        val edgeCandidates = listOf(
            "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
            "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
        )
        val edge = edgeCandidates.firstOrNull { File(it).exists() }
        if (edge != null) {
            val proc = ProcessBuilder(edge, "--app=$url", "--window-size=1120,760").start()
            proc.waitFor()
            server.stop()
            storage.close()
            return
        }
    }

    if (Desktop.isDesktopSupported()) {
        Desktop.getDesktop().browse(URI(url))
    } else {
        println("Milk Audit Lite running at: $url")
    }
    Runtime.getRuntime().addShutdownHook(Thread {
        server.stop()
        storage.close()
    })
    Thread.currentThread().join()
}
