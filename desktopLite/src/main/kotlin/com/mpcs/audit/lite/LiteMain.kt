package com.mpcs.audit.lite

import com.mpcs.audit.core.data.desktop.DesktopFileSecurity
import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import java.awt.BorderLayout
import java.awt.Desktop
import java.awt.Dimension
import java.awt.FlowLayout
import java.io.File
import java.net.URI
import javax.swing.*

private fun defaultAppDir(): File {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val baseDir = if (os.contains("win")) {
        val localAppData = System.getenv("LOCALAPPDATA")
        if (!localAppData.isNullOrBlank()) File(localAppData, "MpcsAudit")
        else File(System.getProperty("user.home"), "AppData/Local/MpcsAudit")
    } else {
        File(System.getProperty("user.home"), ".local/share/mpcs-audit")
    }
    DesktopFileSecurity.restrictDirectoryToOwner(baseDir)
    return baseDir
}

fun main() {
    val appDir = defaultAppDir()
    try {
        val dbPath = File(appDir, "mpcs_audit.db").absolutePath
        val storage = DesktopSqliteStorage(dbPath)
        val server = LiteServer(storage)
        server.start()
        val url = server.appUrl

        var launchedEdgeProcess: Process? = null
        val os = System.getProperty("os.name").orEmpty().lowercase()
        if (os.contains("win")) {
            val edgeCandidates = listOf(
                "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
                "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
            )
            val edge = edgeCandidates.firstOrNull { File(it).exists() }
            if (edge != null) {
                val edgeProfile = File(appDir, "edge_lite_profile").apply { mkdirs() }
                val startMs = System.currentTimeMillis()
                val proc = ProcessBuilder(
                    edge,
                    "--app=$url",
                    "--user-data-dir=${edgeProfile.absolutePath}",
                    "--no-first-run",
                    "--no-default-browser-check",
                    "--window-size=1120,760",
                ).start()
                launchedEdgeProcess = proc
                // Wait in case Edge stays attached to this dedicated profile process
                val code = proc.waitFor()
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed > 3_000L && code == 0) {
                    server.stop()
                    storage.close()
                    return
                }
            }
        }

        // Fallback (Windows 7 without Edge, Linux, or if Edge handed off to an existing process):
        // Open in default browser and show a small control window so the local server stays alive!
        if (launchedEdgeProcess == null && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
        }

        SwingUtilities.invokeLater {
            val frame = JFrame("MPCS Audit Lite").apply {
                defaultCloseOperation = JFrame.EXIT_ON_CLOSE
                layout = BorderLayout(12, 12)
                val info = JLabel(
                    "<html><body style='padding:12px;font-family:sans-serif;'>" +
                        "<b>MPCS Audit Lite is running</b><br/><br/>" +
                        "URL: <code>$url</code><br/>" +
                        "Keep this window open while using the app in your browser." +
                        "</body></html>",
                )
                val openBtn = JButton("Open in Browser").apply {
                    addActionListener {
                        runCatching { Desktop.getDesktop().browse(URI(url)) }
                    }
                }
                val quitBtn = JButton("Stop & Exit").apply {
                    addActionListener {
                        server.stop()
                        storage.close()
                        System.exit(0)
                    }
                }
                val btnPanel = JPanel(FlowLayout(FlowLayout.RIGHT)).apply {
                    add(openBtn)
                    add(quitBtn)
                }
                add(info, BorderLayout.CENTER)
                add(btnPanel, BorderLayout.SOUTH)
                preferredSize = Dimension(460, 180)
                pack()
                setLocationRelativeTo(null)
                isVisible = true
            }
            Runtime.getRuntime().addShutdownHook(Thread {
                runCatching { server.stop() }
                runCatching { storage.close() }
            })
            frame.toFront()
        }
    } catch (t: Throwable) {
        val logFile = File(appDir, "lite_error.log")
        logFile.writeText(t.stackTraceToString())
        runCatching {
            JOptionPane.showMessageDialog(
                null,
                "Failed to start MPCS Audit Lite:\n${t.message}\n\nDetails saved to: ${logFile.absolutePath}",
                "MPCS Audit Lite Error",
                JOptionPane.ERROR_MESSAGE,
            )
        }
        System.exit(1)
    }
}
