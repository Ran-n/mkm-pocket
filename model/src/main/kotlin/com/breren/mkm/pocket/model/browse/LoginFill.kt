/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.935586
+ Revised: 	2026/12/15 10:19:38.898901
*/

/*
 * What the app types into Cardmarket's sign-in forms: the saved username and
 * password, and the authenticator code of this moment. Made fresh for each
 * fill, so the code is never stale; the web view side (which fields, and
 * pressing the button as SignInPresses allows) is :platform's LoginFiller.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.model.otp.TotpCode
import com.breren.mkm.pocket.model.time.Clock
import com.breren.mkm.pocket.model.vault.CardmarketLogin

/** The values for one fill. [toString] never shows the username, the password or the code. */
class FillValues(
    val username: String,
    val password: String,
    val code: TotpCode?,
) {
    override fun toString(): String = "FillValues(<username and password hidden>, has_code=${code != null})"
}

/** Makes [FillValues] from the open login. */
class LoginFill(
    private val clock: Clock,
) {
    /** The values to fill on a page now. */
    fun values(login: CardmarketLogin): FillValues = FillValues(login.username, login.password, code(login))

    /** The authenticator code now, or null when the login has no secret. */
    fun code(login: CardmarketLogin): TotpCode? = login.totp?.let { Totp.code(it, clock.now()) }
}
