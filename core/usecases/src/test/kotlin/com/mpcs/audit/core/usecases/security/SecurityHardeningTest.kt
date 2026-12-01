package com.mpcs.audit.core.usecases.security

import com.mpcs.audit.core.model.backup.MsarArchiveSecurity
import java.io.ByteArrayInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SecurityHardeningTest {

    @Test
    fun `pin attempt guard enforces exponential lockout and resets on success`() {
        var now = 1_000L
        val guard = PinAttemptGuard(maxFreeAttempts = 3, baseLockoutMs = 30_000L, maxLockoutMs = 120_000L, nowMs = { now })

        assertEquals(0L, guard.remainingLockSeconds())
        assertEquals(0L, guard.recordFailure()) // 1
        assertEquals(0L, guard.recordFailure()) // 2
        assertEquals(30L, guard.recordFailure()) // 3 triggers 30s cooldown
        assertEquals(30L, guard.remainingLockSeconds())

        now += 10_000L
        assertEquals(20L, guard.remainingLockSeconds())

        now += 25_000L
        assertEquals(0L, guard.remainingLockSeconds())

        assertEquals(60L, guard.recordFailure()) // 4 triggers 60s exponential backoff
        guard.recordSuccess()
        assertEquals(0L, guard.remainingLockSeconds())
        assertEquals(0L, guard.recordFailure()) // reset counter cleanly
    }

    @Test
    fun `msar archive guard rejects zip slip zip bombs and sanitizes export components`() {
        assertFailsWith<IllegalArgumentException> { MsarArchiveSecurity.validateZipEntryName("../evil.json") }
        assertFailsWith<IllegalArgumentException> { MsarArchiveSecurity.validateZipEntryName("/etc/passwd") }
        assertFailsWith<IllegalArgumentException> { MsarArchiveSecurity.validateZipEntryName("sub\\evil.json") }
        assertEquals("manifest.json", MsarArchiveSecurity.validateZipEntryName("manifest.json"))

        val oversized = ByteArray(1024) { 1 }
        assertFailsWith<IllegalArgumentException> {
            MsarArchiveSecurity.readBoundedBytes(ByteArrayInputStream(oversized), maxBytes = 512, label = "test")
        }
        assertTrue(MsarArchiveSecurity.readBoundedBytes(ByteArrayInputStream(oversized), maxBytes = 2048).size == 1024)

        assertEquals("etc_passwd", MsarArchiveSecurity.sanitizeFileComponent("../../../etc/passwd"))
        val safe = MsarArchiveSecurity.sanitizeFileComponent("../../TPD/728 2024-25")
        assertTrue(!safe.contains('/') && !safe.contains('\\') && !safe.contains(".."))
    }
}
