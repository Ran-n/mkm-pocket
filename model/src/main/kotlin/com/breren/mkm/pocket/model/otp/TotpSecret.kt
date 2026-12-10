/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:04.452512
+ Revised: 	2026/12/10 13:59:04.452512
*/

/*
 * The authenticator secret as the person pastes it: either the bare base32
 * key ("JBSW Y3DP …") or the whole `otpauth://totp/…` address a setup QR
 * code holds, whose digits, period and algorithm are kept. Anything else is
 * refused with why, so the setup screen can say what to paste instead.
 * Codes are made by Totp.kt.
 */
package com.breren.mkm.pocket.model.otp

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/** The HMAC an authenticator uses; SHA-1 unless the setup address says otherwise. */
enum class TotpAlgorithm(
    val macName: String,
) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512"),
}

/** A usable secret. [toString] never shows the key. */
class TotpSecret(
    key: ByteArray,
    val digits: Int = DEFAULT_DIGITS,
    val periodSeconds: Long = DEFAULT_PERIOD_SECONDS,
    val algorithm: TotpAlgorithm = TotpAlgorithm.SHA1,
) {
    private val keyBytes = key.copyOf()

    /** A copy of the key. */
    val key: ByteArray
        get() = keyBytes.copyOf()

    override fun toString(): String = "TotpSecret(<hidden>, digits=$digits, period=$periodSeconds, $algorithm)"

    companion object {
        const val DEFAULT_DIGITS = 6
        const val DEFAULT_PERIOD_SECONDS = 30L
    }
}

/** Why pasted text isn't a usable secret. */
enum class SecretProblem {
    /** Nothing was pasted. */
    EMPTY,

    /** A character outside base32, or too short to be a real key. */
    NOT_BASE32,

    /** An `otpauth://` address that isn't a TOTP one, has no secret, or has settings no authenticator uses. */
    BAD_ADDRESS,

    /** A Google Authenticator export (`otpauth-migration://`), which bundles many accounts in its own format. */
    MIGRATION_EXPORT,
}

/** The result of reading pasted text. */
sealed interface SecretReading {
    data class Valid(
        val secret: TotpSecret,
    ) : SecretReading

    data class Invalid(
        val problem: SecretProblem,
    ) : SecretReading
}

/** Reads what the person pasted into a [TotpSecret]. */
object TotpSecretReader {
    private const val OTPAUTH = "otpauth://"
    private const val MIGRATION = "otpauth-migration://"
    private const val MIN_KEY_BYTES = 10
    private val ALLOWED_DIGITS = 6..8
    private val ALLOWED_PERIODS = 15L..120L

    /** Reads [text]: a base32 key or an `otpauth://totp/` address. */
    fun read(text: String): SecretReading {
        val trimmed = text.trim()
        return when {
            trimmed.isEmpty() -> SecretReading.Invalid(SecretProblem.EMPTY)
            trimmed.startsWith(MIGRATION, ignoreCase = true) -> SecretReading.Invalid(SecretProblem.MIGRATION_EXPORT)
            trimmed.startsWith(OTPAUTH, ignoreCase = true) -> readAddress(trimmed)
            else -> keyOf(trimmed)?.let { SecretReading.Valid(TotpSecret(it)) } ?: notBase32()
        }
    }

    private fun readAddress(text: String): SecretReading {
        val uri = parse(text)?.takeIf { it.host.equals("totp", ignoreCase = true) } ?: return badAddress()
        val query = queryOf(uri)
        val key = query["secret"]?.let(::keyOf)
        val digits = query["digits"]?.toIntOrNull() ?: TotpSecret.DEFAULT_DIGITS
        val period = query["period"]?.toLongOrNull() ?: TotpSecret.DEFAULT_PERIOD_SECONDS
        val algorithm = algorithmOf(query["algorithm"])
        val settingsUsable = digits in ALLOWED_DIGITS && period in ALLOWED_PERIODS
        return if (key == null || algorithm == null || !settingsUsable) {
            badAddress()
        } else {
            SecretReading.Valid(TotpSecret(key, digits, period, algorithm))
        }
    }

    private fun keyOf(text: String): ByteArray? = Base32.decode(text)?.takeIf { it.size >= MIN_KEY_BYTES }

    private fun algorithmOf(name: String?): TotpAlgorithm? =
        if (name == null) TotpAlgorithm.SHA1 else TotpAlgorithm.entries.firstOrNull { it.name.equals(name, true) }

    private fun queryOf(uri: URI): Map<String, String> =
        uri.rawQuery
            .orEmpty()
            .split('&')
            .filter { '=' in it }
            .associate { pair ->
                val (name, value) = pair.split('=', limit = 2)
                name.lowercase() to URLDecoder.decode(value, Charsets.UTF_8)
            }

    private fun parse(text: String): URI? =
        try {
            URI(text)
        } catch (_: URISyntaxException) {
            null
        }

    private fun notBase32() = SecretReading.Invalid(SecretProblem.NOT_BASE32)

    private fun badAddress() = SecretReading.Invalid(SecretProblem.BAD_ADDRESS)
}
