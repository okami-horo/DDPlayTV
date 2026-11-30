package com.xyoye.common_component.config

import com.xyoye.common_component.crypto.KeystoreAesGcmCrypto

internal object CredentialCrypto {
    private val crypto = KeystoreAesGcmCrypto("dandanplay.developer.credential.aes")

    fun encrypt(plainText: String): String? = crypto.encrypt(plainText)

    fun decrypt(encrypted: String): String? = crypto.decrypt(encrypted)
}
