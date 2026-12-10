/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.012778
+ Revised: 	2026/12/10 13:59:06.012778
*/

/*
 * What the access flow needs from the phone, as interfaces :platform
 * implements: the encrypted vault whose key opens only after a fingerprint
 * (LoginVault) and the web view's stored data (BrowserData). Their
 * failures are typed, so the model decides what the person sees.
 */
package com.breren.mkm.pocket.model.vault

/**
 * The saved login, sealed with a key in the phone's secure hardware that works only right after the
 * person unlocks (fingerprint, face or, on Android 11 and up, the screen lock). Saving and opening both
 * show the unlock prompt. Every failure is a [VaultException].
 */
interface LoginVault {
    /** Whether a login is saved (its key may still have been invalidated). */
    fun hasLogin(): Boolean

    /** Seals and saves [login] after the person unlocks, replacing any saved one. */
    suspend fun save(login: CardmarketLogin)

    /** Opens the saved login after the person unlocks. */
    suspend fun open(): CardmarketLogin

    /** Deletes the saved login and its key; nothing happens when there is none. */
    suspend fun forget()
}

/** Why the vault couldn't do what was asked. */
enum class VaultProblem {
    /** The key is gone or Android invalidated it (a new fingerprint was enrolled): the login must be entered again. */
    KEY_INVALIDATED,

    /** The person closed the prompt. */
    CANCELLED,

    /** Too many failed attempts for now. */
    LOCKED_OUT,

    /** The phone has no screen lock or fingerprint set up. */
    NO_SCREEN_LOCK,

    /** The fingerprint or face sensor is busy or unavailable for now (it passes). */
    SENSOR_UNAVAILABLE,

    /** The saved file can't be read or decrypted into a login: it must be entered again. */
    UNREADABLE,

    /** Anything else the phone reported (logged as an error). */
    FAILED,
}

/** A vault operation that failed, with why. */
class VaultException(
    val problem: VaultProblem,
    cause: Throwable? = null,
) : Exception("vault operation failed: $problem", cause)

/** Everything the web view keeps between runs: cookies (Cardmarket's session), web storage and cache. */
interface BrowserData {
    /** Removes it all, signing the person out of Cardmarket on this phone. */
    suspend fun clear()
}
