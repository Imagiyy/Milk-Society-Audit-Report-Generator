package com.mpcs.audit.desktop

import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mpcs.audit.core.data.desktop.DesktopFileSecurity
import com.mpcs.audit.core.data.desktop.DesktopSqliteStorage
import kotlinx.coroutines.delay
import java.awt.Dimension
import java.io.File

private fun defaultDbPath(): String {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val baseDir = if (os.contains("win")) {
        val localAppData = System.getenv("LOCALAPPDATA")
        if (!localAppData.isNullOrBlank()) File(localAppData, "MpcsAudit")
        else File(System.getProperty("user.home"), "AppData/Local/MpcsAudit")
    } else {
        File(System.getProperty("user.home"), ".local/share/mpcs-audit")
    }
    DesktopFileSecurity.restrictDirectoryToOwner(baseDir)
    return File(baseDir, "mpcs_audit.db").absolutePath
}

fun main() {
    // Windows 7 (NT 6.1) often lacks Direct3D 11.1+ / updated GPU drivers; use Skiko software rendering automatically.
    val osName = System.getProperty("os.name").orEmpty()
    val osVer = System.getProperty("os.version").orEmpty()
    if (osName.contains("Windows 7", ignoreCase = true) || (osName.contains("Windows", ignoreCase = true) && osVer.startsWith("6.1"))) {
        if (System.getProperty("skiko.renderApi").isNullOrBlank()) {
            System.setProperty("skiko.renderApi", "SOFTWARE")
        }
    }
    application {
    val storage = remember { DesktopSqliteStorage(defaultDbPath()) }
    val controller = remember { DesktopAppController(storage) }
    val state by controller.state.collectAsState()
    val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)

    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            controller.checkIdleTimeout()
        }
    }

    Window(
        onCloseRequest = {
            controller.shutdown()
            storage.close()
            exitApplication()
        },
        state = windowState,
        title = "MPCS Audit Report Generator (Desktop)",
    ) {
        LaunchedEffect(window) {
            window.minimumSize = Dimension(1024, 700)
        }

        DesktopAuditTheme {
            when {
                state.isInitializing -> DesktopBrandLoadingScreen()
                state.isLocked -> DesktopAppLockScreen(
                    lang = state.settings.appLanguage,
                    onUnlock = { pin -> controller.unlockWithPin(pin) },
                    lockoutSeconds = { controller.pinLockoutRemainingSeconds() },
                )
                else -> DesktopMainShell(controller = controller, state = state)
            }
        }
    }
}
}

