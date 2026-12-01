package com.mpcs.audit.core.usecases.security

/**
 * Exponential brute-force cooldown guard for 4-8 digit App Lock PIN verification across Android and Desktop.
 */
class PinAttemptGuard(
    private val maxFreeAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    private val baseLockoutMs: Long = DEFAULT_BASE_LOCKOUT_MS,
    private val maxLockoutMs: Long = DEFAULT_MAX_LOCKOUT_MS,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private var consecutiveFailures: Int = 0
    private var lockedUntilMs: Long = 0L

    @Synchronized
    fun remainingLockSeconds(): Long {
        val remMs = lockedUntilMs - nowMs()
        if (remMs <= 0L) return 0L
        return (remMs + 999L) / 1000L
    }

    @Synchronized
    fun recordSuccess() {
        consecutiveFailures = 0
        lockedUntilMs = 0L
    }

    /**
     * Records a failed PIN attempt and returns the resulting cooldown in whole seconds (0 if below threshold).
     */
    @Synchronized
    fun recordFailure(): Long {
        consecutiveFailures++
        if (consecutiveFailures < maxFreeAttempts) return 0L
        val shift = (consecutiveFailures - maxFreeAttempts).coerceAtMost(4)
        val durationMs = (baseLockoutMs shl shift).coerceAtMost(maxLockoutMs)
        lockedUntilMs = nowMs() + durationMs
        return (durationMs + 999L) / 1000L
    }

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 5
        const val DEFAULT_BASE_LOCKOUT_MS = 30_000L
        const val DEFAULT_MAX_LOCKOUT_MS = 300_000L
    }
}

