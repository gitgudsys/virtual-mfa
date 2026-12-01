package com.tools.virtualmfa.data

enum class OtpType { TOTP, HOTP }

enum class OtpAlgorithm(val macName: String) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512");

    companion object {
        fun fromName(name: String?): OtpAlgorithm = when (name?.trim()?.uppercase()) {
            "SHA256" -> SHA256
            "SHA512" -> SHA512
            else -> SHA1
        }
    }
}

data class Account(
    val id: String,
    val issuer: String,
    val label: String,
    val secret: String,
    val type: OtpType = OtpType.TOTP,
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val counter: Long = 0,
    val sortIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val displayName: String
        get() = issuer.ifBlank { label }
}