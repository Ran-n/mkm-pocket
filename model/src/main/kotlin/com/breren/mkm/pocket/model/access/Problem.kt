/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.666441
+ Revised: 	2026/12/19 23:56:53.709398
*/

/*
 * Every problem the person using the app can meet, by name. :ui turns each
 * into its sentence in every language (ui/.../shared/Texts.kt); the model
 * only decides which one applies and what the screen offers next.
 */
package com.breren.mkm.pocket.model.access

/** A problem shown to the person, with what the screen offers to do about it. */
enum class Problem(
    val remedy: Remedy,
) {
    /** The phone has no network connection. */
    NO_NETWORK(Remedy.RETRY),

    /** Cardmarket can't be reached or answered with a server error. */
    SITE_DOWN(Remedy.RETRY),

    /** The site's certificate wasn't trusted; never skippable. */
    CERTIFICATE(Remedy.RETRY),

    /** The vault's key is gone, or Android invalidated it: no screen lock, or a new fingerprint before Android 11. */
    KEY_INVALIDATED(Remedy.ENTER_AGAIN),

    /** The saved login can't be read. */
    VAULT_UNREADABLE(Remedy.ENTER_AGAIN),

    /** The phone has no screen lock, so no key can be protected. */
    NO_SCREEN_LOCK(Remedy.RETRY),

    /** The fingerprint or face sensor is busy or unavailable for now. */
    SENSOR_UNAVAILABLE(Remedy.RETRY),

    /** Too many failed attempts; the phone's lock must be used first. */
    LOCKED_OUT(Remedy.RETRY),

    /** The person closed the fingerprint prompt. */
    CANCELLED(Remedy.RETRY),

    /** Forget couldn't delete all of the saved sign-in (Cardmarket is signed out); saving a new one tries again. */
    FORGET_INCOMPLETE(Remedy.ENTER_AGAIN),

    /** Something in the app went wrong (logged as an error). */
    APP_FAILURE(Remedy.RETRY),
}

/** What a problem's screen offers. */
enum class Remedy {
    /** Try the same thing again. */
    RETRY,

    /** Type the login in again. */
    ENTER_AGAIN,
}
