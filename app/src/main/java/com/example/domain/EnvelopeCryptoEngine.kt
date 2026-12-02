package com.example.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 2026 Authenticated Envelope Encryption Engine (AES-256-GCM + RFC 5869 HKDF-SHA256).
 *
 * Wire format (Envelope v1, big-endian):
 *   [ Version: 1B (0x01) ] || [ KeyID: 4B ] || [ Nonce: 12B ] || [ Ciphertext: N ] || [ Tag: 16B ]
 *
 * Security invariants:
 * - NIST FIPS 197 + NIST SP 800-38D: 256-bit AES key, 96-bit CSPRNG nonce, 128-bit GCM auth tag.
 * - Strict AAD binding: `header (5B) || contextBytes` is authenticated via GCM AAD to prevent
 *   version downgrade, KeyID swapping, or cross-record/cross-user ciphertext transplantation.
 * - RFC 5869 HKDF-SHA256 domain separation: never reuse a raw master key directly across contexts.
 * - Wire-compatible with unpadded RFC 4648 Base64url (and tolerant of padded Base64url on decode
 *   for cross-runtime Python/Node.js interoperability).
 * - Memory hygiene: temporary key and nonce byte arrays are zeroized immediately after use.
 *
 * Note on End-to-End Encryption (E2EE):
 * This engine provides authenticated symmetric envelope encryption for application data and
 * device/vault storage. For multi-party true E2EE where the cloud must never possess decryption
 * keys, wrap per-session DEKs using a post-quantum hybrid KEM (X25519 + NIST FIPS 203 ML-KEM-768)
 * inside HPKE (RFC 9180) and pass the derived symmetric key into this envelope layer.
 */
object EnvelopeCryptoEngine {

    const val ENVELOPE_VERSION_V1: Byte = 0x01
    const val HEADER_SIZE_BYTES: Int = 5 // 1B version + 4B big-endian KeyID
    const val NONCE_SIZE_BYTES: Int = 12 // 96-bit nonce (NIST SP 800-38D)
    const val TAG_SIZE_BITS: Int = 128   // 128-bit authentication tag
    const val TAG_SIZE_BYTES: Int = 16
    const val KEY_SIZE_BYTES: Int = 32   // 256-bit AES key (FIPS 197)

    private const val AES_ALGORITHM = "AES"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val HMAC_SHA256_ALGORITHM = "HmacSHA256"
    private const val SHA256_HASH_LEN = 32

    private val secureRandom = SecureRandom()

    /**
     * Generates a fresh 256-bit (32-byte) root key using the platform CSPRNG.
     */
    fun generateMasterKey(): ByteArray {
        val key = ByteArray(KEY_SIZE_BYTES)
        secureRandom.nextBytes(key)
        return key
    }

    /**
     * Derives a domain-separated subkey using RFC 5869 HKDF-SHA256 (Extract + Expand).
     *
     * @param inputKeyMaterial High-entropy master key material (at least 16 bytes; 32 bytes recommended).
     * @param info Context/domain separation label (e.g. "crestlend:kyc:pii:v1").
     * @param salt Optional salt (32 zero bytes used per RFC 5869 §2.2 when null/empty).
     * @param outputLengthBytes Derived key length in bytes (default 32 bytes for AES-256).
     */
    fun deriveSubkey(
        inputKeyMaterial: ByteArray,
        info: ByteArray,
        salt: ByteArray? = null,
        outputLengthBytes: Int = KEY_SIZE_BYTES,
    ): ByteArray {
        require(inputKeyMaterial.isNotEmpty()) { "Input key material must not be empty." }
        require(outputLengthBytes in 1..(255 * SHA256_HASH_LEN)) {
            "HKDF output length out of bounds: $outputLengthBytes"
        }

        val effectiveSalt = if (salt == null || salt.isEmpty()) ByteArray(SHA256_HASH_LEN) else salt
        val prk = hmacSha256(effectiveSalt, inputKeyMaterial)
        val okm = ByteArray(outputLengthBytes)
        var previousBlock = ByteArray(0)

        try {
            var offset = 0
            var counter = 1
            while (offset < outputLengthBytes) {
                val mac = Mac.getInstance(HMAC_SHA256_ALGORITHM)
                mac.init(SecretKeySpec(prk, HMAC_SHA256_ALGORITHM))
                mac.update(previousBlock)
                mac.update(info)
                mac.update(counter.toByte())
                val block = mac.doFinal()
                val toCopy = minOf(block.size, outputLengthBytes - offset)
                System.arraycopy(block, 0, okm, offset, toCopy)
                Arrays.fill(previousBlock, 0)
                previousBlock = block
                offset += toCopy
                counter++
            }
            return okm
        } finally {
            Arrays.fill(prk, 0)
            Arrays.fill(previousBlock, 0)
        }
    }

    /**
     * Convenience overload accepting a UTF-8 domain label string.
     */
    fun deriveSubkey(
        masterKey: ByteArray,
        purpose: String,
        salt: ByteArray? = null,
    ): ByteArray = deriveSubkey(
        inputKeyMaterial = masterKey,
        info = purpose.toByteArray(StandardCharsets.UTF_8),
        salt = salt,
        outputLengthBytes = KEY_SIZE_BYTES,
    )

    /**
     * Encrypts UTF-8 plaintext into an unpadded Base64url Versioned Envelope v1 token.
     *
     * @param plaintext UTF-8 string payload to protect.
     * @param subkey 32-byte (256-bit) domain-separated AES key.
     * @param keyId Positive 32-bit key version identifier for zero-downtime key rotation.
     * @param context Immutable application context bound into AAD (e.g. "uid:collection:recordId").
     */
    fun encrypt(
        plaintext: String,
        subkey: ByteArray,
        keyId: Int = 1,
        context: String = "",
    ): String {
        val plaintextBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        val contextBytes = context.toByteArray(StandardCharsets.UTF_8)
        return try {
            val envelopeBytes = encryptBytes(plaintextBytes, subkey, keyId, contextBytes)
            encodeBase64UrlNoPadding(envelopeBytes)
        } finally {
            Arrays.fill(plaintextBytes, 0)
        }
    }

    /**
     * Encrypts raw bytes into a Versioned Envelope v1 byte array:
     * `[Ver:1B][KeyID:4B][Nonce:12B][Ciphertext:N][Tag:16B]`.
     */
    fun encryptBytes(
        plaintext: ByteArray,
        subkey: ByteArray,
        keyId: Int = 1,
        context: ByteArray = ByteArray(0),
    ): ByteArray {
        require(subkey.size == KEY_SIZE_BYTES) {
            "AES-256-GCM requires a 32-byte key (received ${subkey.size} bytes)."
        }
        require(keyId > 0) { "Key ID must be a positive integer." }

        val header = buildHeader(ENVELOPE_VERSION_V1, keyId)
        val aad = concat(header, context)
        val nonce = ByteArray(NONCE_SIZE_BYTES)
        secureRandom.nextBytes(nonce)

        try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val keySpec = SecretKeySpec(subkey, AES_ALGORITHM)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(TAG_SIZE_BITS, nonce))
            cipher.updateAAD(aad)
            val ciphertextAndTag = cipher.doFinal(plaintext)

            return ByteBuffer.allocate(HEADER_SIZE_BYTES + NONCE_SIZE_BYTES + ciphertextAndTag.size)
                .put(header)
                .put(nonce)
                .put(ciphertextAndTag)
                .array()
        } finally {
            Arrays.fill(nonce, 0)
            Arrays.fill(aad, 0)
        }
    }

    /**
     * Validates envelope version, resolves the key from [keyRing] by KeyID, verifies the
     * 128-bit GCM authentication tag against `header || context` AAD, and returns UTF-8 plaintext.
     *
     * Accepts both unpadded (Node.js / RFC 4648) and padded (Python) Base64url tokens.
     */
    fun decrypt(
        token: String,
        keyRing: Map<Int, ByteArray>,
        context: String = "",
    ): String {
        val raw = decodeBase64UrlTolerant(token)
        val plaintextBytes = decryptBytes(raw, keyRing, context.toByteArray(StandardCharsets.UTF_8))
        return try {
            String(plaintextBytes, StandardCharsets.UTF_8)
        } finally {
            Arrays.fill(plaintextBytes, 0)
            Arrays.fill(raw, 0)
        }
    }

    /**
     * Decrypts a raw Versioned Envelope v1 byte array and verifies integrity before releasing plaintext.
     */
    fun decryptBytes(
        envelope: ByteArray,
        keyRing: Map<Int, ByteArray>,
        context: ByteArray = ByteArray(0),
    ): ByteArray {
        val minEnvelopeSize = HEADER_SIZE_BYTES + NONCE_SIZE_BYTES + TAG_SIZE_BYTES
        if (envelope.size < minEnvelopeSize) {
            throw IllegalArgumentException(
                "Malformed ciphertext envelope: expected at least $minEnvelopeSize bytes, got ${envelope.size}."
            )
        }

        val header = envelope.copyOfRange(0, HEADER_SIZE_BYTES)
        val parsed = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        val version = parsed.get()
        val keyId = parsed.getInt()

        if (version != ENVELOPE_VERSION_V1) {
            throw IllegalArgumentException("Unsupported envelope version: 0x${version.toUByte().toString(16)}")
        }

        val subkey = keyRing[keyId]
            ?: throw NoSuchElementException("Unknown Key ID in key ring: $keyId")
        require(subkey.size == KEY_SIZE_BYTES) {
            "Key ID $keyId must be 32 bytes for AES-256-GCM."
        }

        val nonce = envelope.copyOfRange(HEADER_SIZE_BYTES, HEADER_SIZE_BYTES + NONCE_SIZE_BYTES)
        val ciphertextAndTag = envelope.copyOfRange(HEADER_SIZE_BYTES + NONCE_SIZE_BYTES, envelope.size)
        val aad = concat(header, context)

        try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val keySpec = SecretKeySpec(subkey, AES_ALGORITHM)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(TAG_SIZE_BITS, nonce))
            cipher.updateAAD(aad)
            return cipher.doFinal(ciphertextAndTag)
        } catch (ex: GeneralSecurityException) {
            throw SecurityException("Authenticated decryption failed (tampered payload or mismatched context).", ex)
        } finally {
            Arrays.fill(nonce, 0)
            Arrays.fill(aad, 0)
            Arrays.fill(ciphertextAndTag, 0)
        }
    }

    /**
     * Inspects envelope metadata (version and keyId) without decrypting, useful for key-rotation audits.
     */
    fun inspectHeader(token: String): Pair<Byte, Int> {
        val raw = decodeBase64UrlTolerant(token)
        if (raw.size < HEADER_SIZE_BYTES) {
            throw IllegalArgumentException("Envelope shorter than 5-byte header.")
        }
        val buf = ByteBuffer.wrap(raw, 0, HEADER_SIZE_BYTES).order(ByteOrder.BIG_ENDIAN)
        return buf.get() to buf.getInt()
    }

    private fun buildHeader(version: Byte, keyId: Int): ByteArray =
        ByteBuffer.allocate(HEADER_SIZE_BYTES)
            .order(ByteOrder.BIG_ENDIAN)
            .put(version)
            .putInt(keyId)
            .array()

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_SHA256_ALGORITHM)
        mac.init(SecretKeySpec(key, HMAC_SHA256_ALGORITHM))
        return mac.doFinal(data)
    }

    private fun concat(a: ByteArray, b: ByteArray): ByteArray {
        val out = ByteArray(a.size + b.size)
        System.arraycopy(a, 0, out, 0, a.size)
        System.arraycopy(b, 0, out, a.size, b.size)
        return out
    }

    private const val BASE64URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    internal fun encodeBase64UrlNoPadding(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i++].toInt() and 0xFF
            val hasB1 = i < bytes.size
            val b1 = if (hasB1) bytes[i++].toInt() and 0xFF else 0
            val hasB2 = i < bytes.size
            val b2 = if (hasB2) bytes[i++].toInt() and 0xFF else 0

            sb.append(BASE64URL_ALPHABET[b0 ushr 2])
            sb.append(BASE64URL_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                sb.append(BASE64URL_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                sb.append(BASE64URL_ALPHABET[b2 and 0x3F])
            }
        }
        return sb.toString()
    }

    /**
     * Decodes both unpadded (Node.js/RFC 4648) and padded (Python) Base64url strings safely
     * across API 24–36 without requiring java.util.Base64 (API 26+).
     */
    internal fun decodeBase64UrlTolerant(token: String): ByteArray {
        val trimmed = token.trim().trimEnd('=')
        require(trimmed.isNotEmpty()) { "Encrypted token must not be empty." }
        require(trimmed.length % 4 != 1) { "Invalid Base64url length: ${trimmed.length}" }

        val outLen = (trimmed.length * 3) / 4
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < trimmed.length) {
            val c0 = decodeBase64UrlChar(trimmed[i++])
            val c1 = decodeBase64UrlChar(trimmed[i++])
            val hasC2 = i < trimmed.length
            val c2 = if (hasC2) decodeBase64UrlChar(trimmed[i++]) else 0
            val hasC3 = i < trimmed.length
            val c3 = if (hasC3) decodeBase64UrlChar(trimmed[i++]) else 0

            out[outIdx++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (hasC2 && outIdx < outLen) {
                out[outIdx++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            }
            if (hasC3 && outIdx < outLen) {
                out[outIdx++] = (((c2 and 0x03) shl 6) or c3).toByte()
            }
        }
        return out
    }

    private fun decodeBase64UrlChar(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch - 'A'
        in 'a'..'z' -> ch - 'a' + 26
        in '0'..'9' -> ch - '0' + 52
        '-', '+' -> 62
        '_', '/' -> 63
        else -> throw IllegalArgumentException("Invalid Base64url character: '$ch'")
    }
}
