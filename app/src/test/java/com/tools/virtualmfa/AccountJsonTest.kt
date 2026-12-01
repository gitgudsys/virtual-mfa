package com.tools.virtualmfa

import com.tools.virtualmfa.data.Account
import com.tools.virtualmfa.data.AccountJson
import com.tools.virtualmfa.data.OtpAlgorithm
import com.tools.virtualmfa.data.OtpType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountJsonTest {

    @Test
    fun serializeDeserializeRoundTrip() {
        val accounts = listOf(
            Account(
                id = "id-1",
                issuer = "GitHub",
                label = "alice",
                secret = "JBSWY3DPEHPK3PXP",
                type = OtpType.TOTP,
                algorithm = OtpAlgorithm.SHA256,
                digits = 8,
                period = 60,
                counter = 0,
                sortIndex = 0,
                createdAt = 1700000000000L
            ),
            Account(
                id = "id-2",
                issuer = "VPN",
                label = "bob",
                secret = "GEZDGNBVGY3TQOJQ",
                type = OtpType.HOTP,
                algorithm = OtpAlgorithm.SHA1,
                digits = 6,
                period = 30,
                counter = 42,
                sortIndex = 1,
                createdAt = 1700000001000L
            )
        )
        val json = AccountJson.serialize(accounts)
        val restored = AccountJson.deserialize(json)
        assertEquals(accounts, restored)
    }

    @Test
    fun deserializeEmpty() {
        assertEquals(0, AccountJson.deserialize("{\"version\":1}").size)
    }
}