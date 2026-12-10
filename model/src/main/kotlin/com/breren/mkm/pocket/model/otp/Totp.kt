/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:04.362213
+ Revised: 	2026/12/10 16:53:57.628273
*/

/*
 * Time-based one-time codes (RFC 6238 over RFC 4226's HOTP): the same
 * six digits the person's authenticator app shows, made from the saved
 * secret and the phone's clock. The clock is passed in, so tests use the
 * RFC's own vectors.
 */
package com.breren.mkm.pocket.model.otp

import java.nio.ByteBuffer
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** A code and how long it stays valid. [toString] never shows the code (codes are never logged). */
data class TotpCode(
    val digits: String,
    val secondsLeft: Long,
) {
    /** "123 456": the form authenticator apps show, easier to compare by eye. */
    val grouped: String
        get() = digits.chunked(digits.length / 2 + digits.length % 2).joinToString(" ")

    override fun toString(): String = "TotpCode(<hidden>, secondsLeft=$secondsLeft)"
}

/** Makes codes from a [TotpSecret]. */
object Totp {
    private const val OFFSET_MASK = 0x0F
    private const val POSITIVE_MASK = 0x7FFFFFFF
    private const val BYTE_MASK = 0xFF
    private const val COUNTER_BYTES = 8
    private const val TRUNCATED_BYTES = 4
    private const val DECIMAL = 10L

    /** The code for [secret] at [time]. */
    fun code(
        secret: TotpSecret,
        time: Instant,
    ): TotpCode {
        val seconds = time.epochSecond
        val counter = Math.floorDiv(seconds, secret.periodSeconds)
        val left = secret.periodSeconds - Math.floorMod(seconds, secret.periodSeconds)
        return TotpCode(hotp(secret, counter), left)
    }

    private fun hotp(
        secret: TotpSecret,
        counter: Long,
    ): String {
        val mac = Mac.getInstance(secret.algorithm.macName)
        mac.init(SecretKeySpec(secret.key, secret.algorithm.macName))
        val hash = mac.doFinal(ByteBuffer.allocate(COUNTER_BYTES).putLong(counter).array())
        // RFC 4226 §5.3 dynamic truncation: four bytes from the offset the last nibble names, sign bit dropped.
        val offset = hash.last().toInt() and OFFSET_MASK
        val truncated =
            (0 until TRUNCATED_BYTES).fold(0) { value, index ->
                (value shl Byte.SIZE_BITS) or (hash[offset + index].toInt() and BYTE_MASK)
            } and POSITIVE_MASK
        val modulus = generateSequence(1L) { it * DECIMAL }.elementAt(secret.digits)
        return (truncated % modulus).toString().padStart(secret.digits, '0')
    }
}
