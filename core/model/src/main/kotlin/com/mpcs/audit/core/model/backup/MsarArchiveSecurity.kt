package com.mpcs.audit.core.model.backup

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Shared security boundaries for portable `.msar` archive encoding/decoding across Android and Desktop:
 * - Bounded stream reads prevent Zip-Bomb / OOM denial-of-service.
 * - Zip-Slip path validation rejects directory traversal or absolute entry names.
 * - Safe filename sanitization protects filesystem export targets.
 */
object MsarArchiveSecurity {
    const val MAX_ARCHIVE_BYTES: Int = 32 * 1024 * 1024
    const val MAX_ENTRY_UNCOMPRESSED_BYTES: Int = 32 * 1024 * 1024
    const val MAX_ZIP_ENTRIES: Int = 32

    private val unsafeFilenameChars = Regex("[^A-Za-z0-9_-]")
    private val multiUnderscore = Regex("_+")

    fun readBoundedBytes(
        input: InputStream,
        maxBytes: Int = MAX_ARCHIVE_BYTES,
        label: String = ".msar stream",
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            require(total <= maxBytes) {
                "$label exceeds safety limit of ${maxBytes / (1024 * 1024)} MiB."
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun validateZipEntryName(name: String): String {
        require(name.isNotBlank()) { "Archive contains empty entry name." }
        require(!name.startsWith("/") && !name.startsWith("\\")) { "Archive entry '$name' must be relative." }
        require(!name.contains("..") && !name.contains('\\') && '\u0000' !in name) {
            "Unsafe archive entry path rejected: $name"
        }
        return name
    }

    fun sanitizeFileComponent(raw: String, fallback: String = "export"): String {
        val cleaned = raw.trim()
            .replace(unsafeFilenameChars, "_")
            .replace(multiUnderscore, "_")
            .trim('_')
        return if (cleaned.isBlank()) fallback else cleaned.take(64)
    }
}
