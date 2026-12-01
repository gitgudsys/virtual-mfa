package com.tools.virtualmfa

import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.otp.Otp
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpTest {

    private val sha1Key = "12345678901234567890".toByteArray(Charsets.US_ASCII)
    private val sha256Key = "12345678901234567890123456789012".toByteArray(Charsets.US_ASCII)
    private val sha512Key =
        "1234567890123456789012345678901234567890123456789012345678901234".toByteArray(Charsets.US_ASCII)

    @Test
    fun rfc4226HotpVectors() {
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489"
        )
        expected.forEachIndexed { counter, code ->
            assertEquals("counter=$counter", code, Otp.hotp(sha1Key, counter.toLong(), 6, OtpAlgorithm.SHA1))
        }
    }

    @Test
    fun rfc6238TotpSha1Vectors() {
        val vectors = mapOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130"
        )
        vectors.forEach { (time, code) ->
            assertEquals("time=$time", code, Otp.totp(sha1Key, time * 1000, 30, 8, OtpAlgorithm.SHA1))
        }
    }

    @Test
    fun rfc6238TotpSha256Vectors() {
        val vectors = mapOf(
            59L to "46119246",
            1111111109L to "68084774",
            1111111111L to "67062674",
            1234567890L to "91819424",
            2000000000L to "90698825",
            20000000000L to "77737706"
        )
        vectors.forEach { (time, code) ->
            assertEquals("time=$time", code, Otp.totp(sha256Key, time * 1000, 30, 8, OtpAlgorithm.SHA256))
        }
    }

    @Test
    fun rfc6238TotpSha512Vectors() {
        val vectors = mapOf(
            59L to "90693936",
            1111111109L to "25091201",
            1111111111L to "99943326",
            1234567890L to "93441116",
            2000000000L to "38618901",
            20000000000L to "47863826"
        )
        vectors.forEach { (time, code) ->
            assertEquals("time=$time", code, Otp.totp(sha512Key, time * 1000, 30, 8, OtpAlgorithm.SHA512))
        }
    }

    @Test
    fun sixDigitTotpAtRfcTime() {
        assertEquals("287082", Otp.totp(sha1Key, 59_000, 30, 6, OtpAlgorithm.SHA1))
    }

    @Test
    fun remainingSeconds() {
        assertEquals(30, Otp.remainingSeconds(0, 30))
        assertEquals(1, Otp.remainingSeconds(29_000, 30))
        assertEquals(30, Otp.remainingSeconds(30_000, 30))
        assertEquals(5, Otp.remainingSeconds(25_000, 30))
    }
}