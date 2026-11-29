package com.mpcs.audit.core.data.backup

import com.mpcs.audit.core.data.security.PinKeyProtector
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class MsarWireFormat {
    PLAIN_ZIP,
    PASSWORD_ENCRYPTED,
    KEYSTORE_ENCRYPTED,
}

class MsarPasswordRequiredException :
    IllegalStateException("Backup file is password-encrypted. Enter passphrase to decrypt.")

class MsarDecryptionException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/**
 * Versioned authenticated encryption for `.msar` archives (Phase 5/Pre-6 security hardening):
 *
 * 1. Password-protected portable `.msar` (`MSARENC1`):
 *    - 8-byte magic `"MSARENC1"`
 *    - 1-byte format version `0x01`
 *    - 4-byte PBKDF2 iteration count (`120_000`)
 *    - 16-byte random salt
 *    - 12-byte random GCM IV
 *    - Header (41 bytes total) bound as GCM AAD + AES-256-GCM ciphertext/128-bit tag
 *
 * 2. Device Keystore-wrapped local rolling backups (`MSARKS01`):
 *    - 8-byte magic `"MSARKS01"` + 1-byte version `0x01` + Keystore AES-GCM payload
 */
object MsarCrypto {
    private val MAGIC_PASSWORD = "MSARENC1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_KEYSTORE = "MSARKS01".toByteArray(Charsets.US_ASCII)
    private const val VERSION_1: Byte = 0x01
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    const val PBKDF2_ITERATIONS = 120_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val HEADER_LEN = 8 + 1 + 4 + SALT_BYTES + IV_BYTES // 41 bytes

    private val secureRandom = SecureRandom()

    fun detectFormat(bytes: ByteArray): MsarWireFormat {
        if (bytes.size >= MAGIC_PASSWORD.size &&
            bytes.copyOfRange(0, MAGIC_PASSWORD.size).contentEquals(MAGIC_PASSWORD)
        ) {
            return MsarWireFormat.PASSWORD_ENCRYPTED
        }
        if (bytes.size >= MAGIC_KEYSTORE.size &&
            bytes.copyOfRange(0, MAGIC_KEYSTORE.size).contentEquals(MAGIC_KEYSTORE)
        ) {
            return MsarWireFormat.KEYSTORE_ENCRYPTED
        }
        return MsarWireFormat.PLAIN_ZIP
    }

    fun encryptWithPassword(plainBytes: ByteArray, password: String): ByteArray {
        require(password.length >= 4) { "Backup encryption password must be at least 4 characters." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = deriveAesKey(password.toCharArray(), salt, PBKDF2_ITERATIONS)

        val header = ByteBuffer.allocate(HEADER_LEN)
            .put(MAGIC_PASSWORD)
            .put(VERSION_1)
            .putInt(PBKDF2_ITERATIONS)
            .put(salt)
            .put(iv)
            .array()

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(header)
        val cipherBytes = cipher.doFinal(plainBytes)

        return ByteArray(header.size + cipherBytes.size).apply {
            System.arraycopy(header, 0, this, 0, header.size)
            System.arraycopy(cipherBytes, 0, this, header.size, cipherBytes.size)
        }
    }

    fun decryptWithPassword(payload: ByteArray, password: String): ByteArray {
        if (payload.size <= HEADER_LEN + 16) {
            throw MsarDecryptionException("Encrypted .msar archive is truncated or invalid.")
        }
        if (detectFormat(payload) != MsarWireFormat.PASSWORD_ENCRYPTED) {
            throw MsarDecryptionException("Unexpected header for password-encrypted .msar archive.")
        }
        val buf = ByteBuffer.wrap(payload)
        val magic = ByteArray(MAGIC_PASSWORD.size).also { buf.get(it) }
        if (!magic.contentEquals(MAGIC_PASSWORD)) {
            throw MsarDecryptionException("Unsupported .msar encryption header.")
        }
        val version = buf.get()
        if (version != VERSION_1) {
            throw MsarDecryptionException("Unsupported encrypted .msar format version $version.")
        }
        val iterations = buf.int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw MsarDecryptionException("Invalid key derivation parameters in .msar header.")
        }
        val salt = ByteArray(SALT_BYTES).also { buf.get(it) }
        val iv = ByteArray(IV_BYTES).also { buf.get(it) }
        val header = payload.copyOfRange(0, HEADER_LEN)
        val cipherBytes = payload.copyOfRange(HEADER_LEN, payload.size)

        val key = deriveAesKey(password.toCharArray(), salt, iterations)
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(header)
            cipher.doFinal(cipherBytes)
        }.getOrElse { err ->
            throw MsarDecryptionException("Incorrect backup password or tampered encrypted archive.", err)
        }
    }

    fun encryptWithKeystore(plainBytes: ByteArray, protector: PinKeyProtector): ByteArray {
        val wrapped = protector.encryptBytes(plainBytes)
        return ByteBuffer.allocate(MAGIC_KEYSTORE.size + 1 + wrapped.size)
            .put(MAGIC_KEYSTORE)
            .put(VERSION_1)
            .put(wrapped)
            .array()
    }

    fun decryptWithKeystore(payload: ByteArray, protector: PinKeyProtector): ByteArray {
        val headerSize = MAGIC_KEYSTORE.size + 1
        if (payload.size <= headerSize || detectFormat(payload) != MsarWireFormat.KEYSTORE_ENCRYPTED) {
            throw MsarDecryptionException("Invalid Keystore-encrypted rolling backup header.")
        }
        val version = payload[MAGIC_KEYSTORE.size]
        if (version != VERSION_1) {
            throw MsarDecryptionException("Unsupported Keystore backup version $version.")
        }
        val wrapped = payload.copyOfRange(headerSize, payload.size)
        return protector.decryptBytes(wrapped)
            ?: throw MsarDecryptionException("Unable to decrypt local rolling backup (Keystore mismatch or tampered data).")
    }

    private fun deriveAesKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

