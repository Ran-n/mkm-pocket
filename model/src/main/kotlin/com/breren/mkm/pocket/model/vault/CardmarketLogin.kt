/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:05.921252
+ Revised: 	2026/12/14 22:50:26.200079
*/

/*
 * What the app keeps to sign in to Cardmarket for the person: username
 * (Cardmarket signs in with the username, never the e-mail), password and
 * the authenticator secret (as pasted; TotpSecretReader reads it), plus the
 * account's e-mail, optional and kept only for the person's reference:
 * it is never filled into a page. LoginForm checks a filled-in form before anything is saved; the
 * JSON form saved inside the encrypted vault is LoginCodec's. Saving and
 * opening are LoginVault's (Ports.kt), implemented in :platform.
 */
package com.breren.mkm.pocket.model.vault

import com.breren.mkm.pocket.model.otp.SecretProblem
import com.breren.mkm.pocket.model.otp.SecretReading
import com.breren.mkm.pocket.model.otp.TotpSecret
import com.breren.mkm.pocket.model.otp.TotpSecretReader
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A Cardmarket sign-in. [toString] never shows the password, the secret or the e-mail. */
data class CardmarketLogin(
    val username: String,
    val password: String,
    val authenticatorSecret: String,
    val email: String = "",
) {
    /**
     * The secret to make codes with; null when none was given (an account without two-step sign-in) or the stored
     * one can't be read (the form refuses such a secret, so only a damaged record has one).
     */
    val totp: TotpSecret?
        get() = (TotpSecretReader.read(authenticatorSecret) as? SecretReading.Valid)?.secret

    // The username too: logs never hold it (logcat can be read over USB debugging).
    override fun toString(): String = "CardmarketLogin(<username, password, secret and e-mail hidden>)"
}

/** What is wrong with one field of the form. */
enum class FieldProblem {
    USERNAME_EMPTY,

    /** An e-mail in the username field: Cardmarket signs in with the username only. */
    USERNAME_IS_EMAIL,
    PASSWORD_EMPTY,
    SECRET_NOT_BASE32,
    SECRET_BAD_ADDRESS,
    SECRET_MIGRATION_EXPORT,

    /** Something in the optional e-mail field that isn't an e-mail address. */
    EMAIL_INVALID,
}

/** Checks a filled-in form. */
object LoginForm {
    /** Every problem of the form; empty when [login] can be saved. An empty secret is allowed. */
    fun problems(login: CardmarketLogin): List<FieldProblem> =
        buildList {
            usernameProblem(login.username)?.let(::add)
            if (login.password.isEmpty()) add(FieldProblem.PASSWORD_EMPTY)
            secretProblem(login.authenticatorSecret)?.let(::add)
            if (login.email.isNotBlank() && !EMAIL.matches(login.email.trim())) add(FieldProblem.EMAIL_INVALID)
        }

    // One @, something on both sides, a dot in the domain: enough to catch a slip, not a full RFC 5322 parse.
    private val EMAIL = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")

    private fun usernameProblem(username: String): FieldProblem? =
        when {
            username.isBlank() -> FieldProblem.USERNAME_EMPTY
            '@' in username -> FieldProblem.USERNAME_IS_EMAIL
            else -> null
        }

    /** The form as it is saved: the username, the secret and the e-mail without surrounding spaces. */
    fun cleaned(login: CardmarketLogin): CardmarketLogin =
        login.copy(
            username = login.username.trim(),
            authenticatorSecret = login.authenticatorSecret.trim(),
            email = login.email.trim(),
        )

    private fun secretProblem(secret: String): FieldProblem? {
        val reading = TotpSecretReader.read(secret) as? SecretReading.Invalid ?: return null
        return when (reading.problem) {
            SecretProblem.EMPTY -> null
            SecretProblem.NOT_BASE32 -> FieldProblem.SECRET_NOT_BASE32
            SecretProblem.BAD_ADDRESS -> FieldProblem.SECRET_BAD_ADDRESS
            SecretProblem.MIGRATION_EXPORT -> FieldProblem.SECRET_MIGRATION_EXPORT
        }
    }
}

/** The vault's plain JSON, versioned so a later app can read what an older one saved. */
object LoginCodec {
    private const val VERSION = 1
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Saved(
        @SerialName("v") val version: Int,
        val username: String,
        val password: String,
        @SerialName("authenticator_secret") val authenticatorSecret: String,
        // Added after 0.1.0, so optional: a record saved by 0.1.0 has none.
        val email: String = "",
    )

    fun encode(login: CardmarketLogin): String =
        json.encodeToString(
            Saved.serializer(),
            Saved(VERSION, login.username, login.password, login.authenticatorSecret, login.email),
        )

    /** The login in [text]; [VaultException] with [VaultProblem.UNREADABLE] when it isn't one this app can read. */
    fun decode(text: String): CardmarketLogin {
        val saved =
            try {
                json.decodeFromString(Saved.serializer(), text)
            } catch (ignored: IllegalArgumentException) {
                // SerializationException is one too: malformed JSON and missing fields both land here. Its message
                // can quote the JSON, password included, so it is never chained or logged; UNREADABLE says it all.
                throw VaultException(VaultProblem.UNREADABLE)
            }
        if (saved.version > VERSION) throw VaultException(VaultProblem.UNREADABLE)
        return CardmarketLogin(saved.username, saved.password, saved.authenticatorSecret, saved.email)
    }
}
