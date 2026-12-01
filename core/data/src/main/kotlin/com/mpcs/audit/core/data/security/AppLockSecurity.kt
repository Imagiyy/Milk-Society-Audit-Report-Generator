package com.mpcs.audit.core.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.mpcs.audit.core.usecases.security.PinAttemptGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thrown whenever hardware-backed Android Keystore wrapping/unwrapping fails on a device.
 * Production code MUST NOT silently downgrade to plaintext/JVM keys.
 */
class KeystoreUnavailableException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

data class BuildSecurityConfig(
    val isDebugBuild: Boolean,
) {
    val defaultHideInRecents: Boolean get() = !isDebugBuild
}

/**
 * Cryptographic wrapper protecting stored PBKDF2 PIN records and local rolling backups.
 */
interface PinKeyProtector {
    fun protectRecord(pbkdf2Record: String): String
    fun verifyProtectedPin(pin: String, storedValue: String): Boolean
    fun encryptBytes(plainBytes: ByteArray): ByteArray
    fun decryptBytes(encryptedPayload: ByteArray): ByteArray?
}

/**
 * PBKDF2-HMAC-SHA256 salted PIN hashing + Android Keystore AES-GCM wrapper (Phase 5C).
 */
object PinHasher {
    const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    private const val PREFIX = "pbkdf2_sha256"

    private val random = SecureRandom()

    fun hashPin(pin: String): String {
        val clean = pin.trim()
        require(clean.length in 4..8 && clean.all { it.isDigit() }) {
            "PIN must be 4 to 8 digits"
        }
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val derived = derive(clean.toCharArray(), salt, ITERATIONS)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$PREFIX\$$ITERATIONS\$$saltB64\$$hashB64"
    }

    fun verifyPin(pin: String, encodedHash: String): Boolean {
        val parts = encodedHash.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidate = derive(pin.trim().toCharArray(), salt, iterations)
        return MessageDigest.isEqual(candidate, expected)
    }

    private fun derive(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Production Android Keystore protector for salted PBKDF2 PIN records and local rolling backups.
 * Refuses to downgrade to plaintext or software-key storage if AndroidKeyStore is unavailable.
 */
object AndroidKeyStorePinProtector : PinKeyProtector {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PIN_KEY_ALIAS = "mpcs_audit_pin_wrap_v1"
    private const val BACKUP_KEY_ALIAS = "mpcs_audit_backup_wrap_v1"
    private const val KS_PREFIX = "ks_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    override fun protectRecord(pbkdf2Record: String): String {
        return try {
            val key = requireKeystoreKey(PIN_KEY_ALIAS)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val cipherBytes = cipher.doFinal(pbkdf2Record.toByteArray(Charsets.UTF_8))
            val cipherB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            "$KS_PREFIX\$$ivB64\$$cipherB64"
        } catch (ex: KeystoreUnavailableException) {
            throw ex
        } catch (t: Throwable) {
            throw KeystoreUnavailableException("Android Keystore failed while wrapping PIN: ${t.message}", t)
        }
    }

    override fun verifyProtectedPin(pin: String, storedValue: String): Boolean {
        if (!storedValue.startsWith("$KS_PREFIX\$")) return false
        val pbkdf2 = unwrapRecord(storedValue) ?: return false
        return PinHasher.verifyPin(pin, pbkdf2)
    }

    override fun encryptBytes(plainBytes: ByteArray): ByteArray {
        return try {
            val key = requireKeystoreKey(BACKUP_KEY_ALIAS)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainBytes)
            ByteBuffer.allocate(4 + iv.size + cipherBytes.size)
                .putInt(iv.size)
                .put(iv)
                .put(cipherBytes)
                .array()
        } catch (ex: KeystoreUnavailableException) {
            throw ex
        } catch (t: Throwable) {
            throw KeystoreUnavailableException("Android Keystore failed while encrypting backup: ${t.message}", t)
        }
    }

    override fun decryptBytes(encryptedPayload: ByteArray): ByteArray? = runCatching {
        val buf = ByteBuffer.wrap(encryptedPayload)
        val ivLen = buf.int
        if (ivLen !in 12..32 || buf.remaining() <= 16) return@runCatching null
        val iv = ByteArray(ivLen).also { buf.get(it) }
        val cipherBytes = ByteArray(buf.remaining()).also { buf.get(it) }
        val key = requireKeystoreKey(BACKUP_KEY_ALIAS)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(cipherBytes)
    }.getOrNull()

    private fun unwrapRecord(stored: String): String? {
        val parts = stored.split('$')
        if (parts.size != 3 || parts[0] != KS_PREFIX) return null
        return runCatching {
            val key = requireKeystoreKey(PIN_KEY_ALIAS)
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun requireKeystoreKey(alias: String): SecretKey = try {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey) ?: run {
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGen.init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            keyGen.generateKey()
        }
    } catch (t: Throwable) {
        throw KeystoreUnavailableException("Android Keystore is unavailable on this device: ${t.message}", t)
    }
}

/**
 * Sentinel [PinKeyProtector] for non-security unit tests; fails fast without any software fallback.
 */
object FailingPinProtector : PinKeyProtector {
    override fun protectRecord(pbkdf2Record: String): String =
        throw KeystoreUnavailableException("No PinKeyProtector injected; refusing plaintext storage.")

    override fun verifyProtectedPin(pin: String, storedValue: String): Boolean = false

    override fun encryptBytes(plainBytes: ByteArray): ByteArray =
        throw KeystoreUnavailableException("No PinKeyProtector injected; refusing plaintext backup encryption.")

    override fun decryptBytes(encryptedPayload: ByteArray): ByteArray? = null
}

/**
 * Pure policy helper evaluating whether an active session must re-lock on foreground resume.
 */
object LockTimeoutEvaluator {
    fun shouldLockOnResume(
        appLockEnabled: Boolean,
        hasPin: Boolean,
        lastBackgroundElapsedMs: Long?,
        nowElapsedMs: Long,
        timeoutSeconds: Int,
    ): Boolean {
        if (!appLockEnabled || !hasPin) return false
        if (lastBackgroundElapsedMs == null) return true
        val thresholdMs = timeoutSeconds.coerceAtLeast(0) * 1000L
        return (nowElapsedMs - lastBackgroundElapsedMs) >= thresholdMs
    }
}

@Singleton
class AppLockSessionState @Inject constructor() {
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()
    private val attemptGuard = PinAttemptGuard()

    var lastBackgroundElapsedMs: Long? = null
        private set

    fun remainingLockoutSeconds(): Long = attemptGuard.remainingLockSeconds()

    suspend fun verifyWithRateLimit(pin: String, verifier: suspend (String) -> Boolean): Long {
        val waitSec = attemptGuard.remainingLockSeconds()
        if (waitSec > 0L) return waitSec
        return if (verifier(pin)) {
            attemptGuard.recordSuccess()
            unlock()
            0L
        } else {
            val cooldown = attemptGuard.recordFailure()
            if (cooldown > 0L) cooldown else -1L
        }
    }

    fun evaluateColdStart(appLockEnabled: Boolean, hasPin: Boolean) {
        if (appLockEnabled && hasPin) {
            _isLocked.value = true
        }
    }

    fun markBackgrounded(nowElapsedMs: Long) {
        lastBackgroundElapsedMs = nowElapsedMs
    }

    fun evaluateResume(
        nowElapsedMs: Long,
        appLockEnabled: Boolean,
        hasPin: Boolean,
        timeoutSeconds: Int,
    ) {
        if (LockTimeoutEvaluator.shouldLockOnResume(
                appLockEnabled = appLockEnabled,
                hasPin = hasPin,
                lastBackgroundElapsedMs = lastBackgroundElapsedMs,
                nowElapsedMs = nowElapsedMs,
                timeoutSeconds = timeoutSeconds,
            )
        ) {
            _isLocked.value = true
        }
        lastBackgroundElapsedMs = null
    }

    fun unlock() {
        _isLocked.value = false
    }

    fun lockNow() {
        _isLocked.value = true
    }
}

