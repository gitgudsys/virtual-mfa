package com.tools.virtualmfa

import com.tools.virtualmfa.otp.Base32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class Base32Test {

    @Test
    fun rfc4648EncodeVectors() {
        val vectors = mapOf(
            "" to "",
            "f" to "MY======",
            "fo" to "MZXQ====",
            "foo" to "MZXW6===",
            "foob" to "MZXW6YQ=",
            "fooba" to "MZXW6YTB",
            "foobar" to "MZXW6YTBOI======"
        )
        vectors.forEach { (plain, encoded) ->
            assertEquals(encoded, Base32.encode(plain.toByteArray(Charsets.US_ASCII)))
        }
    }

    @Test
    fun rfc4648DecodeVectors() {
        val vectors = mapOf(
            "" to "",
            "MY======" to "f",
            "MZXQ====" to "fo",
            "MZXW6===" to "foo",
            "MZXW6YQ=" to "foob",
            "MZXW6YTB" to "fooba",
            "MZXW6YTBOI======" to "foobar"
        )
        vectors.forEach { (encoded, plain) ->
            assertArrayEquals(plain.toByteArray(Charsets.US_ASCII), Base32.decode(encoded))
        }
    }

    @Test
    fun decodeToleratesLowercaseSpacesAndDashes() {
        assertArrayEquals(
            Base32.decode("JBSWY3DPEHPK3PXP"),
            Base32.decode("jbsw y3dp-ehpk 3pxp")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeRejectsInvalidChars() {
        Base32.decode("0189!")
    }

    @Test
    fun decodeEmptyReturnsEmpty() {
        assertEquals(0, Base32.decode("").size)
        assertEquals(0, Base32.decode("   ").size)
    }

    @Test
    fun normalizeRoundTrip() {
        assertEquals("JBSWY3DPEHPK3PXP", Base32.normalize("jbsw y3dp ehpk 3pxp"))
    }
}