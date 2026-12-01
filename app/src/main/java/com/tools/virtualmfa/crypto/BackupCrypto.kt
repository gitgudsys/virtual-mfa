package com.tools.virtualmfa.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private val MAGIC = byteArrayOf('V'.code.toByte(), 'M'.code.toByte(), 'F'.code.toByte(), 'A'.code.toByte())
    private const val VERSION: Byte = 1
    private const val ITERATIONS = 120_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size == IV_LEN) { "IV 长度异常" }
        val ct = cipher.doFinal(plain)
        return MAGIC + byteArrayOf(VERSION) + salt + iv + ct
    }

    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(data.size > MAGIC.size + 1 + SALT_LEN + IV_LEN + 16) { "备份文件无效" }
        require(data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "不是有效的虚拟MFA备份文件" }
        require(data[MAGIC.size] == VERSION) { "备份版本不受支持" }
        val saltStart = MAGIC.size + 1
        val salt = data.copyOfRange(saltStart, saltStart + SALT_LEN)
        val iv = data.copyOfRange(saltStart + SALT_LEN, saltStart + SALT_LEN + IV_LEN)
        val ct = data.copyOfRange(saltStart + SALT_LEN + IV_LEN, data.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}