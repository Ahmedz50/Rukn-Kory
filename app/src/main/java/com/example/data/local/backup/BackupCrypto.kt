package com.example.data.local.backup

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private const val MAGIC = 0x41524B4E // "ARKN"
    private const val CRYPTO_VERSION = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "كلمة المرور فارغة" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainBytes)

        val buffer = ByteBuffer.allocate(4 + 1 + SALT_LEN + IV_LEN + cipherText.size)
        buffer.putInt(MAGIC)
        buffer.put(CRYPTO_VERSION.toByte())
        buffer.put(salt)
        buffer.put(iv)
        buffer.put(cipherText)
        return buffer.array()
    }

    fun decrypt(encryptedBytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "يرجى إدخال كلمة المرور" }
        val minHeader = 4 + 1 + SALT_LEN + IV_LEN + 16
        if (encryptedBytes.size < minHeader) {
            throw IllegalArgumentException("ملف النسخة المشفر تالف أو غير مكتمل")
        }
        val buffer = ByteBuffer.wrap(encryptedBytes)
        val magic = buffer.int
        if (magic != MAGIC) {
            throw IllegalArgumentException("تنسيق التشفير غير مدعوم أو تالف")
        }
        val version = buffer.get().toInt()
        if (version != CRYPTO_VERSION) {
            throw IllegalArgumentException("إصدار التشفير غير متوافق")
        }
        val salt = ByteArray(SALT_LEN).also { buffer.get(it) }
        val iv = ByteArray(IV_LEN).also { buffer.get(it) }
        val cipherText = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}
