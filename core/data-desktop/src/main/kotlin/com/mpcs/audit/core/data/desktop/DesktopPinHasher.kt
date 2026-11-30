package com.mpcs.audit.core.data.desktop

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure-JVM PBKDF2-HMAC-SHA256 PIN hasher matching Android's `PinHasher` parameters
 * (120,000 iterations, 16-byte salt, 256-bit key).
 */
object DesktopPinHasher {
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
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(derived)
        return "$PREFIX\$$ITERATIONS\$$saltB64\$$hashB64"
    }

    fun verifyPin(pin: String, encodedHash: String): Boolean {
        val parts = encodedHash.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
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

class DpapiUnavailableException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

/**
 * Windows DPAPI (CurrentUser scope) protector for local rolling backups and PIN lock records.
 * On Windows, invokes `System.Security.Cryptography.ProtectedData` via PowerShell (`-EncodedCommand` / stdin)
 * so no native DLL or JNA dependency is needed. Refuses to store if DPAPI fails on Windows.
 */
object WindowsDpapiProtector {
    private val MAGIC_DPAPI = "MSARDP01".toByteArray(Charsets.US_ASCII)

    fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("win")

    fun protect(plainBytes: ByteArray): ByteArray {
        if (!isWindows()) {
            throw DpapiUnavailableException("Windows DPAPI is only available on Windows hosts.")
        }
        return try {
            val b64In = Base64.getEncoder().encodeToString(plainBytes)
            val script = """
                Add-Type -AssemblyName System.Security
                ${'$'}inBytes = [Convert]::FromBase64String('$b64In')
                ${'$'}outBytes = [System.Security.Cryptography.ProtectedData]::Protect(${'$'}inBytes, ${'$'}null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser)
                [Convert]::ToBase64String(${'$'}outBytes)
            """.trimIndent()
            val out = runPowerShell(script)
            val protectedBytes = Base64.getDecoder().decode(out.trim())
            MAGIC_DPAPI + protectedBytes
        } catch (ex: DpapiUnavailableException) {
            throw ex
        } catch (t: Throwable) {
            throw DpapiUnavailableException("Windows DPAPI Protect failed: ${t.message}", t)
        }
    }

    fun unprotect(payload: ByteArray): ByteArray {
        if (!isWindows()) {
            throw DpapiUnavailableException("Windows DPAPI is only available on Windows hosts.")
        }
        if (payload.size <= MAGIC_DPAPI.size ||
            !payload.copyOfRange(0, MAGIC_DPAPI.size).contentEquals(MAGIC_DPAPI)
        ) {
            throw DpapiUnavailableException("Invalid DPAPI payload header.")
        }
        return try {
            val cipher = payload.copyOfRange(MAGIC_DPAPI.size, payload.size)
            val b64In = Base64.getEncoder().encodeToString(cipher)
            val script = """
                Add-Type -AssemblyName System.Security
                ${'$'}inBytes = [Convert]::FromBase64String('$b64In')
                ${'$'}outBytes = [System.Security.Cryptography.ProtectedData]::Unprotect(${'$'}inBytes, ${'$'}null, [System.Security.Cryptography.DataProtectionScope]::CurrentUser)
                [Convert]::ToBase64String(${'$'}outBytes)
            """.trimIndent()
            val out = runPowerShell(script)
            Base64.getDecoder().decode(out.trim())
        } catch (ex: DpapiUnavailableException) {
            throw ex
        } catch (t: Throwable) {
            throw DpapiUnavailableException("Windows DPAPI Unprotect failed: ${t.message}", t)
        }
    }

    private fun runPowerShell(script: String): String {
        val pb = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
        pb.redirectErrorStream(true)
        val proc = pb.start()
        val output = proc.inputStream.bufferedReader().readText()
        val exit = proc.waitFor()
        if (exit != 0) {
            throw DpapiUnavailableException("PowerShell DPAPI exited with $exit: $output")
        }
        return output
    }
}

