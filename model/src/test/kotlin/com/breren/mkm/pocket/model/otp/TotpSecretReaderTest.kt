/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.685240
+ Revised: 	2026/12/14 22:50:26.384487
*/

/*
 * Pasted secrets: bare base32 keys however they are spaced or cased, whole
 * otpauth addresses with their settings, and every kind of paste that isn't
 * a usable key, each with its reason.
 */
package com.breren.mkm.pocket.model.otp

import com.breren.mkm.pocket.model.Samples
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class TotpSecretReaderTest {
    private val rfcKey = "12345678901234567890".toByteArray()

    @Test
    fun `base32 decodes the RFC alphabet`() {
        assertArrayEquals("Hello!".toByteArray() + byteArrayOf(-34, -83, -66, -17), Base32.decode("JBSWY3DPEHPK3PXP"))
    }

    @Test
    fun `base32 refuses a character outside its alphabet`() {
        assertNull(Base32.decode("JBSWY3DPEHPK3PX1"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["JBSWY3DPEHPK3PXı", "JBSWY3DPEHPK3PXſ", "JBSWY3DPEHPK3Pß"])
    fun `base32 refuses letters that only uppercase into its alphabet`(text: String) {
        assertNull(Base32.decode(text))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            Samples.RFC_SECRET,
            "gezd gnbv gy3t qojq gezd gnbv gy3t qojq",
            "GEZD-GNBV-GY3T-QOJQ-GEZD-GNBV-GY3T-QOJQ===",
        ],
    )
    fun `a bare key is read however it is spaced or cased`(text: String) {
        val secret = valid(text)

        assertArrayEquals(rfcKey, secret.key)
        assertEquals(6, secret.digits)
        assertEquals(30, secret.periodSeconds)
        assertEquals(TotpAlgorithm.SHA1, secret.algorithm)
    }

    @Test
    fun `an otpauth address keeps its digits, period and algorithm`() {
        val secret =
            valid(
                "otpauth://totp/Cardmarket:buyer?secret=${Samples.RFC_SECRET}&issuer=Cardmarket" +
                    "&digits=8&period=60&algorithm=SHA256",
            )

        assertArrayEquals(rfcKey, secret.key)
        assertEquals(8, secret.digits)
        assertEquals(60, secret.periodSeconds)
        assertEquals(TotpAlgorithm.SHA256, secret.algorithm)
    }

    @Test
    fun `an otpauth address without settings uses the usual ones`() {
        val secret = valid("OTPAUTH://TOTP/x?secret=${Samples.RFC_SECRET}")

        assertEquals(6, secret.digits)
        assertEquals(TotpAlgorithm.SHA1, secret.algorithm)
    }

    @Test
    fun `nothing pasted is empty`() {
        assertEquals(SecretProblem.EMPTY, problem("   "))
    }

    @Test
    fun `a Google Authenticator export is named as one`() {
        assertEquals(SecretProblem.MIGRATION_EXPORT, problem("otpauth-migration://offline?data=CjEKCkhlbGxvId6tvu8"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["hello world 1", "JBSWY3DP"])
    fun `text that isn't a long enough base32 key is refused`(text: String) {
        assertEquals(SecretProblem.NOT_BASE32, problem(text))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "otpauth://hotp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&counter=1",
            "otpauth://totp/x?issuer=Cardmarket",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&digits=9",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&period=5",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&algorithm=MD5",
            "otpauth://totp/x?secret=not base32!",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&digits=abc",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&digits=",
            "otpauth://totp/x?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&period=x",
            "otpauth://totp/x?secret=%ZZ",
        ],
    )
    fun `an otpauth address that isn't a usable TOTP one is refused`(text: String) {
        assertEquals(SecretProblem.BAD_ADDRESS, problem(text))
    }

    @Test
    fun `a label with raw spaces and an encoded key is still read`() {
        val secret =
            valid("otpauth://totp/Cardmarket: my shop?secret=GEZDGNBV%47Y3TQOJQGEZDGNBVGY3TQOJQ&issuer=Card market")

        assertArrayEquals(valid(Samples.RFC_SECRET).key, secret.key)
    }

    @Test
    fun `a secret never shows its key`() {
        val shown = valid(Samples.RFC_SECRET).toString()

        listOf(Samples.RFC_SECRET, "1234", "31323334", "MTIzNDU2").forEach { form ->
            assertFalse(shown.contains(form, ignoreCase = true), form)
        }
    }

    private fun valid(text: String): TotpSecret = (TotpSecretReader.read(text) as SecretReading.Valid).secret

    private fun problem(text: String): SecretProblem = (TotpSecretReader.read(text) as SecretReading.Invalid).problem
}
