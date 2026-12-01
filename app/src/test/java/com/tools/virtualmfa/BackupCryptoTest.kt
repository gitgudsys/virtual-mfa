package com.tools.virtualmfa

import com.tools.virtualmfa.crypto.BackupCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class BackupCryptoTest {

    @Test
    fun encryptDecryptRoundTrip() {
        val plain = "{\"accounts\":[{\"secret\":\"JBSWY3DPEHPK3PXP\"}]}".toByteArray(Charsets.UTF_8)
        val password = "test-password-123".toCharArray()
        val encrypted = BackupCrypto.encrypt(plain, password)
        assertTrue(encrypted.size > plain.size)
        val decrypted = BackupCrypto.decrypt(encrypted, "test-password-123".toCharArray())
        assertArrayEquals(plain, decrypted)
    }

    @Test(expected = AEADBadTagException::class)
    fun wrongPasswordFails() {
        val plain = "secret data".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "correct-password".toCharArray())
        BackupCrypto.decrypt(encrypted, "wrong-password".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidMagicFails() {
        BackupCrypto.decrypt(ByteArray(100), "password".toCharArray())
    }

    @Test(expected = AEADBadTagException::class)
    fun tamperedCiphertextFails() {
        val plain = "secret data".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(plain, "password123".toCharArray())
        encrypted[encrypted.size - 1] = (encrypted[encrypted.size - 1].toInt() xor 0xFF).toByte()
        BackupCrypto.decrypt(encrypted, "password123".toCharArray())
    }

    @Test
    fun differentEncryptionsUseDifferentSalt() {
        val plain = "same".toByteArray(Charsets.UTF_8)
        val a = BackupCrypto.encrypt(plain, "password123".toCharArray())
        val b = BackupCrypto.encrypt(plain, "password123".toCharArray())
        assertTrue(!a.contentEquals(b))
    }
}