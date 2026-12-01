package com.tools.virtualmfa

import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.data.OtpType
import com.tools.virtualmfa.otp.OtpAuthUri
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpAuthUriTest {

    @Test
    fun parseStandardTotp() {
        val a = OtpAuthUri.parse(
            "otpauth://totp/Example:alice@google.com?secret=JBSWY3DPEHPK3PXP&issuer=Example"
        )
        assertEquals("Example", a.issuer)
        assertEquals("alice@google.com", a.label)
        assertEquals("JBSWY3DPEHPK3PXP", a.secret)
        assertEquals(OtpType.TOTP, a.type)
        assertEquals(OtpAlgorithm.SHA1, a.algorithm)
        assertEquals(6, a.digits)
        assertEquals(30, a.period)
    }

    @Test
    fun parseIssuerFromLabel() {
        val a = OtpAuthUri.parse("otpauth://totp/GitHub:alice?secret=JBSWY3DPEHPK3PXP")
        assertEquals("GitHub", a.issuer)
        assertEquals("alice", a.label)
    }

    @Test
    fun parseHotpWithCounter() {
        val a = OtpAuthUri.parse(
            "otpauth://hotp/Example:alice?secret=JBSWY3DPEHPK3PXP&counter=5"
        )
        assertEquals(OtpType.HOTP, a.type)
        assertEquals(5L, a.counter)
    }

    @Test
    fun parseAdvancedParams() {
        val a = OtpAuthUri.parse(
            "otpauth://totp/ACME%20Co:john.doe@email.com?secret=JBSWY3DPEHPK3PXP&issuer=ACME%20Co&algorithm=SHA256&digits=8&period=60"
        )
        assertEquals("ACME Co", a.issuer)
        assertEquals("john.doe@email.com", a.label)
        assertEquals(OtpAlgorithm.SHA256, a.algorithm)
        assertEquals(8, a.digits)
        assertEquals(60, a.period)
    }

    @Test
    fun parseEncodedLabelWithoutIssuer() {
        val a = OtpAuthUri.parse(
            "otpauth://totp/%E9%98%BF%E9%87%8C%E4%BA%91:user%40test.com?secret=JBSWY3DPEHPK3PXP"
        )
        assertEquals("阿里云", a.issuer)
        assertEquals("user@test.com", a.label)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsMissingSecret() {
        OtpAuthUri.parse("otpauth://totp/Example:alice?issuer=Example")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsWrongScheme() {
        OtpAuthUri.parse("https://example.com")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRejectsUnknownType() {
        OtpAuthUri.parse("otpauth://xotp/Example?secret=JBSWY3DPEHPK3PXP")
    }

    @Test
    fun buildParseRoundTrip() {
        val original = OtpAuthUri.parse(
            "otpauth://totp/Example:alice?secret=JBSWY3DPEHPK3PXP&issuer=Example&algorithm=SHA512&digits=8&period=60"
        )
        val rebuilt = OtpAuthUri.parse(OtpAuthUri.build(original))
        assertEquals(original.issuer, rebuilt.issuer)
        assertEquals(original.label, rebuilt.label)
        assertEquals(original.secret, rebuilt.secret)
        assertEquals(original.algorithm, rebuilt.algorithm)
        assertEquals(original.digits, rebuilt.digits)
        assertEquals(original.period, rebuilt.period)
    }
}