package com.mpcs.audit.core.data.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

/**
 * Enforces owner-only filesystem permissions (`0700` on private directories, `0600` on databases/backups/exports)
 * on POSIX hosts with cross-platform Java fallback on Windows.
 */
object DesktopFileSecurity {

    private val ownerDirPerms = runCatching { PosixFilePermissions.fromString("rwx------") }.getOrNull()
    private val ownerFilePerms = runCatching { PosixFilePermissions.fromString("rw-------") }.getOrNull()

    fun restrictDirectoryToOwner(dir: File) {
        if (!dir.exists()) dir.mkdirs()
        runCatching {
            val posix = ownerDirPerms
            if (posix != null) {
                Files.setPosixFilePermissions(dir.toPath(), posix)
                return
            }
        }
        runCatching {
            dir.setReadable(false, false)
            dir.setReadable(true, true)
            dir.setWritable(false, false)
            dir.setWritable(true, true)
            dir.setExecutable(false, false)
            dir.setExecutable(true, true)
        }
    }

    fun restrictFileToOwner(file: File) {
        if (!file.exists()) return
        runCatching {
            val posix = ownerFilePerms
            if (posix != null) {
                Files.setPosixFilePermissions(file.toPath(), posix)
                return
            }
        }
        runCatching {
            file.setReadable(false, false)
            file.setReadable(true, true)
            file.setWritable(false, false)
            file.setWritable(true, true)
        }
    }
}

