package com.example.data

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import com.example.domain.EnvelopeCryptoEngine
import java.security.KeyStore
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM key provider (2026 best practice).
 *
 * Replaces legacy deprecated Jetpack crypto file/preference wrappers by managing non-exportable
 * hardware-backed AES-256-GCM keys directly inside `AndroidKeyStore`, opportunistically preferring
 * `StrongBox` on API 28+ devices when present.
 *
 * All cryptographic calls should be invoked off the main thread (e.g. `Dispatchers.IO`).
 */
class AndroidKeystoreKeyProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) {
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "crestlend_kek_aes256_gcm_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val NONCE_SIZE_BYTES = 12
        private const val TAG_SIZE_BITS = 128
        private const val WRAP_VERSION: Byte = 0x01
    }

    /**
     * Retrieves or generates a non-exportable AES-256-GCM Key Encryption Key (KEK)
     * in Android Keystore, preferring StrongBox HSM when available on API 28+.
     */
    fun getOrCreateWrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                generateKey(useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                generateKey(useStrongBox = false)
            }
        } else {
            generateKey(useStrongBox = false)
        }
    }

    /**
     * Wraps a software Data Encryption Key (DEK) or small local secret using the hardware KEK.
     * Wire format: `[Ver:1B][IV:12B][Ciphertext+Tag]` encoded as unpadded Base64url.
     */
    fun wrapSecret(plaintextBytes: ByteArray, context: String): String {
        val secretKey = getOrCreateWrappingKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        // AndroidKeyStore generates the random 12-byte IV internally (randomized encryption required).
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv.size == NONCE_SIZE_BYTES) { "Unexpected GCM IV length: ${iv.size}" }
        val aad = byteArrayOf(WRAP_VERSION) + context.toByteArray(StandardCharsets.UTF_8)
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plaintextBytes)

        val payload = ByteBuffer.allocate(1 + iv.size + encrypted.size)
            .put(WRAP_VERSION)
            .put(iv)
            .put(encrypted)
            .array()
        return EnvelopeCryptoEngine.encodeBase64UrlNoPadding(payload)
    }

    /**
     * Unwraps a previously wrapped secret after verifying the GCM tag and context AAD.
     */
    fun unwrapSecret(wrappedToken: String, context: String): ByteArray {
        val raw = EnvelopeCryptoEngine.decodeBase64UrlTolerant(wrappedToken)
        require(raw.size > 1 + NONCE_SIZE_BYTES + 16) { "Malformed wrapped key blob." }
        require(raw[0] == WRAP_VERSION) { "Unsupported wrapped key version: ${raw[0]}" }

        val iv = raw.copyOfRange(1, 1 + NONCE_SIZE_BYTES)
        val ciphertextAndTag = raw.copyOfRange(1 + NONCE_SIZE_BYTES, raw.size)
        val aad = byteArrayOf(WRAP_VERSION) + context.toByteArray(StandardCharsets.UTF_8)

        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateWrappingKey(),
                GCMParameterSpec(TAG_SIZE_BITS, iv),
            )
            cipher.updateAAD(aad)
            cipher.doFinal(ciphertextAndTag)
        } finally {
            Arrays.fill(iv, 0)
            Arrays.fill(ciphertextAndTag, 0)
            Arrays.fill(aad, 0)
            Arrays.fill(raw, 0)
        }
    }

    private fun generateKey(useStrongBox: Boolean): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }
}
