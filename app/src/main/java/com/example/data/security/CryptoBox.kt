package com.example.data.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM encryption helper backed by AndroidKeyStore on devices/emulators.
 * Under JVM Robolectric tests where the AndroidKeyStore provider is unavailable,
 * an ephemeral per-process test key is used so full AES-256-GCM ciphertexts are still verified.
 */
object CryptoBox {
    private const val KEY_ALIAS = "nl_finance_master_key_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LEN_BYTES = 12
    private const val PREFIX = "v1:"

    private val testKeyLock = Any()

    @Volatile
    private var robolectricTestKey: SecretKey? = null

    private fun isRobolectricRuntime(): Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private fun getOrCreateKey(): SecretKey {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            if (!isRobolectricRuntime()) {
                throw SecurityException("تعذر تهيئة مفتاح التشفير الآمن على الجهاز", e)
            }
            robolectricTestKey ?: synchronized(testKeyLock) {
                robolectricTestKey ?: run {
                    val bytes = ByteArray(32)
                    SecureRandom().nextBytes(bytes)
                    SecretKeySpec(bytes, "AES").also { robolectricTestKey = it }
                }
            }
        }
    }

    fun encrypt(plainText: String): String {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (isRobolectricRuntime() && key is SecretKeySpec) {
            val iv = ByteArray(IV_LEN_BYTES)
            SecureRandom().nextBytes(iv)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, key)
        }
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$PREFIX$ivB64:$dataB64"
    }

    fun decrypt(cipherText: String): String {
        if (!cipherText.startsWith(PREFIX)) {
            throw IllegalArgumentException("تنسيق البيانات المشفرة غير صالح")
        }
        val parts = cipherText.removePrefix(PREFIX).split(':', limit = 2)
        if (parts.size != 2) {
            throw IllegalArgumentException("بنية البيانات المشفرة غير مكتملة")
        }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val payload = Base64.decode(parts[1], Base64.NO_WRAP)
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = cipher.doFinal(payload)
        return String(plain, Charsets.UTF_8)
    }
}
