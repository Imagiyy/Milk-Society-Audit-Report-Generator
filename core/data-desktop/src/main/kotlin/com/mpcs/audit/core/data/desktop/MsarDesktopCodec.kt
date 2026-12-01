package com.mpcs.audit.core.data.desktop

import com.mpcs.audit.core.model.backup.MsarArchiveSecurity
import com.mpcs.audit.core.model.domain.PortableAuditBundle
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class DesktopMsarManifest(
    val schemaVersion: Int,
    val societyCode: String,
    val yearLabel: String,
    val exportedAtIso: String,
)

enum class DesktopMsarWireFormat {
    PLAIN_ZIP,
    PASSWORD_ENCRYPTED,
    KEYSTORE_ENCRYPTED,
    DPAPI_ENCRYPTED,
}

class DesktopMsarPasswordRequiredException :
    IllegalStateException("Backup file is password-encrypted. Enter passphrase to decrypt.")

class DesktopMsarDecryptionException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

/**
 * Pure-JVM `.msar` codec & `MSARENC1` AES-256-GCM crypto compatible byte-for-byte with Android.
 */
object MsarDesktopCodec {
    private val MAGIC_PASSWORD = "MSARENC1".toByteArray(Charsets.US_ASCII)
    private val MAGIC_KEYSTORE = "MSARKS01".toByteArray(Charsets.US_ASCII)
    private val MAGIC_DPAPI = "MSARDP01".toByteArray(Charsets.US_ASCII)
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
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun detectFormat(bytes: ByteArray): DesktopMsarWireFormat {
        if (bytes.size >= MAGIC_PASSWORD.size &&
            bytes.copyOfRange(0, MAGIC_PASSWORD.size).contentEquals(MAGIC_PASSWORD)
        ) return DesktopMsarWireFormat.PASSWORD_ENCRYPTED
        if (bytes.size >= MAGIC_KEYSTORE.size &&
            bytes.copyOfRange(0, MAGIC_KEYSTORE.size).contentEquals(MAGIC_KEYSTORE)
        ) return DesktopMsarWireFormat.KEYSTORE_ENCRYPTED
        if (bytes.size >= MAGIC_DPAPI.size &&
            bytes.copyOfRange(0, MAGIC_DPAPI.size).contentEquals(MAGIC_DPAPI)
        ) return DesktopMsarWireFormat.DPAPI_ENCRYPTED
        return DesktopMsarWireFormat.PLAIN_ZIP
    }

    fun encodeBundle(bundle: PortableAuditBundle, password: String? = null): ByteArray {
        val manifest = DesktopMsarManifest(
            schemaVersion = bundle.schemaVersion,
            societyCode = bundle.input.society.code,
            yearLabel = bundle.input.year.label,
            exportedAtIso = bundle.exportedAtIso.ifBlank { Instant.now().toString() },
        )
        val zipBytes = ByteArrayOutputStream().also { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_MANIFEST_ENTRY))
                zip.write(json.encodeToString(DesktopMsarManifest.serializer(), manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry(PortableAuditBundle.ARCHIVE_JSON_ENTRY))
                zip.write(json.encodeToString(PortableAuditBundle.serializer(), bundle).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()

        return if (!password.isNullOrBlank()) {
            encryptWithPassword(zipBytes, password)
        } else {
            zipBytes
        }
    }

    fun decodeBundle(bytes: ByteArray, password: String? = null): PortableAuditBundle {
        val plainZip = when (detectFormat(bytes)) {
            DesktopMsarWireFormat.PLAIN_ZIP -> bytes
            DesktopMsarWireFormat.PASSWORD_ENCRYPTED -> {
                if (password.isNullOrBlank()) throw DesktopMsarPasswordRequiredException()
                decryptWithPassword(bytes, password)
            }
            DesktopMsarWireFormat.KEYSTORE_ENCRYPTED -> {
                throw DesktopMsarDecryptionException("Android Keystore-bound backup cannot be decrypted on Desktop. Export a password-protected .msar from Android Settings.")
            }
            DesktopMsarWireFormat.DPAPI_ENCRYPTED -> WindowsDpapiProtector.unprotect(bytes)
        }

        var bundleJson: String? = null
        ZipInputStream(ByteArrayInputStream(plainZip)).use { zip ->
            var entries = 0
            var entry = zip.nextEntry
            while (entry != null) {
                entries++
                require(entries <= MsarArchiveSecurity.MAX_ZIP_ENTRIES) { "Too many archive entries" }
                val safeName = MsarArchiveSecurity.validateZipEntryName(entry.name)
                if (safeName == PortableAuditBundle.ARCHIVE_JSON_ENTRY) {
                    bundleJson = MsarArchiveSecurity.readBoundedBytes(
                        zip,
                        MsarArchiveSecurity.MAX_ENTRY_UNCOMPRESSED_BYTES,
                        safeName,
                    ).toString(Charsets.UTF_8)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val raw = bundleJson ?: throw DesktopMsarDecryptionException("Missing ${PortableAuditBundle.ARCHIVE_JSON_ENTRY} in .msar archive.")
        return json.decodeFromString(PortableAuditBundle.serializer(), raw)
    }

    fun writeToFile(file: File, bundle: PortableAuditBundle, password: String? = null) {
        file.parentFile?.let { DesktopFileSecurity.restrictDirectoryToOwner(it) }
        file.writeBytes(encodeBundle(bundle, password))
        DesktopFileSecurity.restrictFileToOwner(file)
    }

    fun readFromFile(file: File, password: String? = null): PortableAuditBundle {
        val raw = file.inputStream().use {
            MsarArchiveSecurity.readBoundedBytes(it, MsarArchiveSecurity.MAX_ARCHIVE_BYTES, file.name)
        }
        return decodeBundle(raw, password)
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
            throw DesktopMsarDecryptionException("Encrypted .msar archive is truncated or invalid.")
        }
        if (detectFormat(payload) != DesktopMsarWireFormat.PASSWORD_ENCRYPTED) {
            throw DesktopMsarDecryptionException("Unexpected header for password-encrypted .msar archive.")
        }
        val buf = ByteBuffer.wrap(payload)
        buf.position(MAGIC_PASSWORD.size)
        val version = buf.get()
        if (version != VERSION_1) {
            throw DesktopMsarDecryptionException("Unsupported encrypted .msar format version $version.")
        }
        val iterations = buf.int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw DesktopMsarDecryptionException("Invalid key derivation parameters in .msar header.")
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
        }.getOrElse { t ->
            throw DesktopMsarDecryptionException("Incorrect password or corrupted/tampered .msar archive.", t)
        }
    }

    private fun deriveAesKey(chars: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        return try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

