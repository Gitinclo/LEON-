package com.example

import com.example.domain.EnvelopeCryptoEngine
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Verifies 2026 Authenticated Envelope Encryption invariants:
 * - NIST SP 800-38D AES-256-GCM wire layout [Ver:1B][KeyID:4B][Nonce:12B][CT][Tag:16B]
 * - RFC 5869 HKDF-SHA256 official test vector compliance & domain separation
 * - Zero-downtime key rotation via KeyID key ring lookup
 * - Strict AAD context binding (anti-confused-deputy protection)
 * - Cross-runtime Python/Node.js Base64url padding interoperability
 */
class EnvelopeCryptoEngineTest {

    @Test
    fun hkdfSha256_matchesRfc5869TestCase1() {
        // RFC 5869 Appendix A.1 Basic Test Case with SHA-256
        val ikm = hexToBytes("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b")
        val salt = hexToBytes("000102030405060708090a0b0c")
        val info = hexToBytes("f0f1f2f3f4f5f6f7f8f9")
        val expectedOkm = hexToBytes(
            "3cb25f25faacd57a90434f64d0362f2a" +
                "2d2d0a90cf1a5a4c5db02d56ecc4c5bf" +
                "34007208d5b887185865"
        )

        val actualOkm = EnvelopeCryptoEngine.deriveSubkey(
            inputKeyMaterial = ikm,
            info = info,
            salt = salt,
            outputLengthBytes = 42,
        )

        assertArrayEquals(expectedOkm, actualOkm)
    }

    @Test
    fun hkdfDomainSeparation_producesDistinctKeysForDistinctPurposes() {
        val masterKey = EnvelopeCryptoEngine.generateMasterKey()
        val kycKey = EnvelopeCryptoEngine.deriveSubkey(masterKey, "crestlend:kyc:pii:v1")
        val ledgerKey = EnvelopeCryptoEngine.deriveSubkey(masterKey, "crestlend:ledger:audit:v1")

        assertEquals(32, kycKey.size)
        assertEquals(32, ledgerKey.size)
        assertNotEquals(kycKey.toList(), ledgerKey.toList())
    }

    @Test
    fun encryptDecrypt_roundTripAndWireFormatAreExact() {
        val masterKey = EnvelopeCryptoEngine.generateMasterKey()
        val subkey = EnvelopeCryptoEngine.deriveSubkey(masterKey, "crestlend:kyc:pii:v1")
        val keyRing = mapOf(7 to subkey)
        val context = "uid_42:borrower_profiles:kycId"
        val secret = "PAN:ABCDE1234F | Verified"

        val token = EnvelopeCryptoEngine.encrypt(secret, subkey, keyId = 7, context = context)
        // Verify unpadded Base64url output
        assertEquals(-1, token.indexOf('='))

        val (version, keyId) = EnvelopeCryptoEngine.inspectHeader(token)
        assertEquals(EnvelopeCryptoEngine.ENVELOPE_VERSION_V1, version)
        assertEquals(7, keyId)

        // Exact wire length = 5B header + 12B nonce + N bytes plaintext + 16B tag
        val raw = Base64.getUrlDecoder().decode(token)
        assertEquals(5 + 12 + secret.toByteArray().size + 16, raw.size)

        val decrypted = EnvelopeCryptoEngine.decrypt(token, keyRing, context = context)
        assertEquals(secret, decrypted)
    }

    @Test
    fun decrypt_supportsPythonPaddedBase64UrlTokens() {
        val subkey = EnvelopeCryptoEngine.generateMasterKey()
        val keyRing = mapOf(1 to subkey)
        val unpadded = EnvelopeCryptoEngine.encrypt("ab", subkey, keyId = 1, context = "ctx")
        val padNeeded = (4 - (unpadded.length % 4)) % 4
        val pythonStylePadded = unpadded + "=".repeat(padNeeded)

        val decrypted = EnvelopeCryptoEngine.decrypt(pythonStylePadded, keyRing, context = "ctx")
        assertEquals("ab", decrypted)
    }

    @Test
    fun keyRotation_decryptsOldAndNewKeyIdsSeamlessly() {
        val masterV1 = EnvelopeCryptoEngine.generateMasterKey()
        val masterV2 = EnvelopeCryptoEngine.generateMasterKey()
        val subkeyV1 = EnvelopeCryptoEngine.deriveSubkey(masterV1, "crestlend:kyc:pii:v1")
        val subkeyV2 = EnvelopeCryptoEngine.deriveSubkey(masterV2, "crestlend:kyc:pii:v1")

        val tokenV1 = EnvelopeCryptoEngine.encrypt("legacy-record", subkeyV1, keyId = 1, context = "uid:1")
        val tokenV2 = EnvelopeCryptoEngine.encrypt("rotated-record", subkeyV2, keyId = 2, context = "uid:1")

        val keyRing = mapOf(1 to subkeyV1, 2 to subkeyV2)
        assertEquals("legacy-record", EnvelopeCryptoEngine.decrypt(tokenV1, keyRing, context = "uid:1"))
        assertEquals("rotated-record", EnvelopeCryptoEngine.decrypt(tokenV2, keyRing, context = "uid:1"))
    }

    @Test
    fun decrypt_rejectsMismatchedContextOrTamperedHeaderOrCiphertext() {
        val subkey = EnvelopeCryptoEngine.generateMasterKey()
        val keyRing = mapOf(1 to subkey, 2 to subkey)
        val token = EnvelopeCryptoEngine.encrypt(
            plaintext = "sensitive-income-proof",
            subkey = subkey,
            keyId = 1,
            context = "uid_alice:kyc_documents:doc_1",
        )

        // 1. Confused deputy: transplanting ciphertext to another user's context MUST fail
        assertThrows(SecurityException::class.java) {
            EnvelopeCryptoEngine.decrypt(token, keyRing, context = "uid_bob:kyc_documents:doc_1")
        }

        // 2. Tampering KeyID header byte (even if keyId 2 maps to same bytes) MUST fail due to AAD binding
        val rawHeaderTampered = Base64.getUrlDecoder().decode(token)
        rawHeaderTampered[4] = 0x02
        val headerTamperedToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawHeaderTampered)
        assertThrows(SecurityException::class.java) {
            EnvelopeCryptoEngine.decrypt(headerTamperedToken, keyRing, context = "uid_alice:kyc_documents:doc_1")
        }

        // 3. Flipping a single bit in the authentication tag MUST fail
        val rawTagTampered = Base64.getUrlDecoder().decode(token)
        rawTagTampered[rawTagTampered.lastIndex] = (rawTagTampered.last().toInt() xor 0x01).toByte()
        val tagTamperedToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawTagTampered)
        assertThrows(SecurityException::class.java) {
            EnvelopeCryptoEngine.decrypt(tagTamperedToken, keyRing, context = "uid_alice:kyc_documents:doc_1")
        }

        // 4. Truncated / malformed envelope MUST fail before decryption
        val truncated = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(16))
        assertThrows(IllegalArgumentException::class.java) {
            EnvelopeCryptoEngine.decrypt(truncated, keyRing, context = "uid_alice:kyc_documents:doc_1")
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }
}
