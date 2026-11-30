package com.xyoye.common_component.crypto

import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keystore-backed AES-GCM string crypto helper.
 *
 * - Output format: `ddenc1:<base64(iv)>:<base64(cipherText)>`
 * - AES key stored in AndroidKeyStore (minimum supported API: 25)
 */
class KeystoreAesGcmCrypto(
    private val aesKeyAlias: String
) {
    fun isEncrypted(value: String?): Boolean = value?.startsWith(ENCRYPTED_PREFIX) == true

    fun encrypt(plainText: String): String? =
        runCatching {
            val secretKey = getOrCreateSecretKey() ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            ENCRYPTED_PREFIX + base64Encode(iv) + ENCRYPTED_DELIMITER + base64Encode(cipherText)
        }.getOrNull()

    fun decrypt(encrypted: String): String? =
        runCatching {
            if (!encrypted.startsWith(ENCRYPTED_PREFIX)) {
                return null
            }
            val payload = encrypted.removePrefix(ENCRYPTED_PREFIX)
            val parts = payload.split(ENCRYPTED_DELIMITER, limit = 2)
            if (parts.size != 2) return null

            val iv = base64Decode(parts[0])
            val cipherText = base64Decode(parts[1])

            val secretKey = getOrCreateSecretKey() ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrNull()

    private fun base64Encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun base64Decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)

    private fun getOrCreateSecretKey(): SecretKey? =
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(aesKeyAlias)) {
                return keyStore.getKey(aesKeyAlias, null) as? SecretKey
            }
            // Only a new key may fall back to 128 bits; read failures must preserve existing keys.
            runCatching { generateSecretKey(256) }
                .recoverCatching { generateSecretKey(128) }
                .getOrThrow()
        }.getOrNull()

    private fun generateSecretKey(keySize: Int): SecretKey {
        val keyGenerator = KeyGenerator.getInstance("AES", KEYSTORE_PROVIDER)
        val spec =
            android.security.keystore.KeyGenParameterSpec
                .Builder(
                    aesKeyAlias,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                        android.security.keystore.KeyProperties.PURPOSE_DECRYPT
                ).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(keySize)
                .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        private const val ENCRYPTED_PREFIX = "ddenc1:"
        private const val ENCRYPTED_DELIMITER = ":"

        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    }
}
