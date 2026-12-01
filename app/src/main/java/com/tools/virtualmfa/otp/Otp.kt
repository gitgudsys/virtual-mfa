package com.tools.virtualmfa.otp

import com.tools.virtualmfa.data.OtpAlgorithm
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

object Otp {
    fun hotp(
        key: ByteArray,
        counter: Long,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        require(digits in 6..8) { "位数必须为 6 或 8" }
        val mac = Mac.getInstance(algorithm.macName)
        mac.init(SecretKeySpec(key, algorithm.macName))
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array())
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val mod = 10.0.pow(digits).toLong()
        return (binary % mod).toString().padStart(digits, '0')
    }

    fun totp(
        key: ByteArray,
        timeMillis: Long,
        period: Int = 30,
        digits: Int = 6,
        algorithm: OtpAlgorithm = OtpAlgorithm.SHA1
    ): String {
        require(period > 0) { "周期必须大于 0" }
        return hotp(key, timeMillis / 1000 / period, digits, algorithm)
    }

    fun remainingSeconds(timeMillis: Long, period: Int = 30): Int =
        (period - timeMillis / 1000 % period).toInt()
}