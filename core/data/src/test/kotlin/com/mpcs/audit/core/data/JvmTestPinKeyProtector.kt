package com.mpcs.audit.core.data

import com.mpcs.audit.core.data.security.PinHasher
import com.mpcs.audit.core.data.security.PinKeyProtector
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * JVM-only test double for [PinKeyProtector]; lives exclusively under `src/test/` and is never
 * packaged into production builds or APKs.
 */
class JvmTestPinKeyProtector : PinKeyProtector {
    private val aesKey = SecretKeySpec(ByteArray(32) { (it + 17).toByte() }, "AES")
    private val random = SecureRandom()

    override fun protectRecord(pbkdf2Record: String): String {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(pbkdf2Record.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val encB64 = Base64.getEncoder().encodeToString(enc)
        return "test_ks\$$ivB64\$$encB64"
    }

    override fun verifyProtectedPin(pin: String, storedValue: String): Boolean {
        val parts = storedValue.split('$')
        if (parts.size != 3 || parts[0] != "test_ks") return false
        val pbkdf2 = runCatching {
            val iv = Base64.getDecoder().decode(parts[1])
            val enc = Base64.getDecoder().decode(parts[2])
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(enc), Charsets.UTF_8)
        }.getOrNull() ?: return false
        return PinHasher.verifyPin(pin, pbkdf2)
    }

    override fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val enc = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + iv.size + enc.size)
            .putInt(iv.size)
            .put(iv)
            .put(enc)
            .array()
    }

    override fun decryptBytes(encryptedPayload: ByteArray): ByteArray? = runCatching {
        val buf = ByteBuffer.wrap(encryptedPayload)
        val ivLen = buf.int
        val iv = ByteArray(ivLen).also { buf.get(it) }
        val enc = ByteArray(buf.remaining()).also { buf.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        cipher.doFinal(enc)
    }.getOrNull()
}

