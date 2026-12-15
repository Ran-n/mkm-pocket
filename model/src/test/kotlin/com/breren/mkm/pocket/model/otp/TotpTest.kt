/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.773928
+ Revised: 	2026/12/14 22:50:26.462146
*/

/*
 * Codes match RFC 6238's own test vectors (appendix B) for SHA-1, SHA-256
 * and SHA-512, the six-digit form authenticator apps show, and the seconds
 * a code has left.
 */
package com.breren.mkm.pocket.model.otp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Instant

class TotpTest {
    // RFC 6238 appendix B: the ASCII digits "1234567890" repeated to 20, 32 and 64 bytes.
    private val sha1Key = rfcKey(20)
    private val sha256Key = rfcKey(32)
    private val sha512Key = rfcKey(64)

    private fun rfcKey(length: Int): ByteArray = "1234567890".repeat(7).take(length).toByteArray()

    @ParameterizedTest
    @CsvSource(
        "59, 94287082, 46119246, 90693936",
        "1111111109, 07081804, 68084774, 25091201",
        "1111111111, 14050471, 67062674, 99943326",
        "1234567890, 89005924, 91819424, 93441116",
        "2000000000, 69279037, 90698825, 38618901",
        "20000000000, 65353130, 77737706, 47863826",
    )
    fun `eight-digit codes match the RFC vectors`(
        seconds: Long,
        sha1: String,
        sha256: String,
        sha512: String,
    ) {
        val time = Instant.ofEpochSecond(seconds)

        assertEquals(sha1, Totp.code(TotpSecret(sha1Key, digits = 8), time).digits)
        assertEquals(sha256, Totp.code(TotpSecret(sha256Key, 8, 30, TotpAlgorithm.SHA256), time).digits)
        assertEquals(sha512, Totp.code(TotpSecret(sha512Key, 8, 30, TotpAlgorithm.SHA512), time).digits)
    }

    @Test
    fun `the default code is the last six digits, grouped in threes`() {
        val code = Totp.code(TotpSecret(sha1Key), Instant.ofEpochSecond(59))

        assertEquals("287082", code.digits)
        assertEquals("287 082", code.grouped)
    }

    @Test
    fun `a code knows how many seconds it has left`() {
        assertEquals(1, Totp.code(TotpSecret(sha1Key), Instant.ofEpochSecond(59)).secondsLeft)
        assertEquals(30, Totp.code(TotpSecret(sha1Key), Instant.ofEpochSecond(60)).secondsLeft)
    }

    @Test
    fun `codes keep their leading zeros`() {
        assertEquals("081804", Totp.code(TotpSecret(sha1Key), Instant.ofEpochSecond(1111111109)).digits)
    }

    @Test
    fun `a code never shows its digits`() {
        val code = TotpCode("287082", 12)

        assertFalse(code.toString().contains("287"))
    }

    @ParameterizedTest
    @CsvSource("5, 30", "9, 30", "6, 0", "6, 14", "6, 121")
    fun `a secret with settings no authenticator uses can't be made`(
        digits: Int,
        period: Long,
    ) {
        assertThrows<IllegalArgumentException> { TotpSecret(sha1Key, digits, period) }
    }
}
