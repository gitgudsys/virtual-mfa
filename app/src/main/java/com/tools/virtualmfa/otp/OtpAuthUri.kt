package com.tools.virtualmfa.otp

import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.data.OtpType
import java.net.URLDecoder
import java.util.UUID

object OtpAuthUri {

    fun parse(uri: String): Account {
        val trimmed = uri.trim()
        require(trimmed.startsWith("otpauth://", ignoreCase = true)) { "不是有效的 otpauth 链接" }
        val body = trimmed.substring("otpauth://".length)
        val typePart = body.substringBefore('/')
        val type = when (typePart.lowercase()) {
            "totp" -> OtpType.TOTP
            "hotp" -> OtpType.HOTP
            else -> throw IllegalArgumentException("不支持的验证码类型：$typePart")
        }
        val rest = body.substringAfter('/', "")
        val labelPart = rest.substringBefore('?')
        val queryPart = rest.substringAfter('?', "")
        val params = queryPart.split('&')
            .filter { it.isNotEmpty() }
            .associate {
                URLDecoder.decode(it.substringBefore('='), "UTF-8") to
                    URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
            }
        val secretParam = params["secret"] ?: throw IllegalArgumentException("链接缺少 secret 参数")
        val secret = Base32.normalize(secretParam)
        require(secret.isNotEmpty()) { "链接缺少 secret 参数" }
        val label = URLDecoder.decode(labelPart, "UTF-8").trim()
        var issuer = params["issuer"]?.trim().orEmpty()
        var accountName = label
        if (label.contains(':')) {
            if (issuer.isEmpty()) issuer = label.substringBefore(':').trim()
            accountName = label.substringAfter(':').trim()
        }
        val algorithm = OtpAlgorithm.fromName(params["algorithm"])
        val digits = params["digits"]?.toIntOrNull() ?: 6
        require(digits == 6 || digits == 8) { "位数必须为 6 或 8" }
        val period = params["period"]?.toIntOrNull() ?: 30
        require(period in 1..300) { "周期超出范围" }
        val counter = params["counter"]?.toLongOrNull() ?: 0
        require(counter >= 0) { "计数器无效" }
        return Account(
            id = UUID.randomUUID().toString(),
            issuer = issuer,
            label = accountName.ifEmpty { issuer },
            secret = secret,
            type = type,
            algorithm = algorithm,
            digits = digits,
            period = period,
            counter = counter
        )
    }

    fun build(account: Account): String {
        val label = if (account.issuer.isNotBlank()) "${account.issuer}:${account.label}" else account.label
        val sb = StringBuilder("otpauth://")
        sb.append(account.type.name.lowercase()).append('/')
        sb.append(percentEncode(label))
        sb.append("?secret=").append(account.secret)
        if (account.issuer.isNotBlank()) sb.append("&issuer=").append(percentEncode(account.issuer))
        sb.append("&algorithm=").append(account.algorithm.name)
        sb.append("&digits=").append(account.digits)
        if (account.type == OtpType.TOTP) sb.append("&period=").append(account.period)
        else sb.append("&counter=").append(account.counter)
        return sb.toString()
    }

    private fun percentEncode(s: String): String {
        val sb = StringBuilder()
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '.' || c == '_' || c == '~') {
                sb.append(c)
            } else {
                sb.append('%').append(String.format("%02X", b.toInt() and 0xFF))
            }
        }
        return sb.toString()
    }
}