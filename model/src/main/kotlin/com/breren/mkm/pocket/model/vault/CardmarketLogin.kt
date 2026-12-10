/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:05.921252
+ Revised: 	2026/12/10 16:53:57.934168
*/

/*
 * What the app keeps to sign in to Cardmarket for the person: username,
 * password and the authenticator secret (as pasted; TotpSecretReader reads
 * it). LoginForm checks a filled-in form before anything is saved; the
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

/** A Cardmarket sign-in. [toString] never shows the password or the secret. */
data class CardmarketLogin(
    val username: String,
    val password: String,
    val authenticatorSecret: String,
) {
    /** The secret to make codes with; null when none was given (an account without two-step sign-in). */
    val totp: TotpSecret?
        get() = (TotpSecretReader.read(authenticatorSecret) as? SecretReading.Valid)?.secret

    override fun toString(): String = "CardmarketLogin(username=$username, <password and secret hidden>)"
}

/** What is wrong with one field of the form. */
enum class FieldProblem {
    USERNAME_EMPTY,
    PASSWORD_EMPTY,
    SECRET_NOT_BASE32,
    SECRET_BAD_ADDRESS,
    SECRET_MIGRATION_EXPORT,
}

/** Checks a filled-in form. */
object LoginForm {
    /** Every problem of the form; empty when [login] can be saved. An empty secret is allowed. */
    fun problems(login: CardmarketLogin): List<FieldProblem> =
        buildList {
            if (login.username.isBlank()) add(FieldProblem.USERNAME_EMPTY)
            if (login.password.isEmpty()) add(FieldProblem.PASSWORD_EMPTY)
            secretProblem(login.authenticatorSecret)?.let(::add)
        }

    /** The form as it is saved: the username without surrounding spaces, the secret trimmed. */
    fun cleaned(login: CardmarketLogin): CardmarketLogin =
        login.copy(username = login.username.trim(), authenticatorSecret = login.authenticatorSecret.trim())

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
    )

    fun encode(login: CardmarketLogin): String =
        json.encodeToString(
            Saved.serializer(),
            Saved(VERSION, login.username, login.password, login.authenticatorSecret),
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
        return CardmarketLogin(saved.username, saved.password, saved.authenticatorSecret)
    }
}
