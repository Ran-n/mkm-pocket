/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/19 23:54:00.285081
+ Revised: 	2026/12/19 23:54:00.285081
*/

/*
 * The first update on a phone: Android first sends the person to its
 * settings to allow installs from mkm pocket, and on coming back (seen on
 * Android 14) ends the install as if they had said no. When installs
 * weren't allowed before and are now, that answer was about the trip to the
 * settings, so the install is started once more and the person lands on
 * Android's Update window. With installs allowed all along, a no is a no.
 * Someone who allows installs and then really says no, on a phone that
 * carries on by itself, is asked one time more.
 */
package com.breren.mkm.pocket.platform.install

import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.update.InstallReason
import com.breren.mkm.pocket.model.update.UpdateException
import com.breren.mkm.pocket.model.update.UpdateFailure

/** Runs an install, again when the first one ended only because installs had to be [allowed] first. */
internal class InstallPermission(
    private val allowed: () -> Boolean,
    private val log: Logger,
) {
    suspend fun installing(once: suspend () -> Unit) {
        val allowedBefore = allowed()
        try {
            once()
        } catch (error: UpdateException) {
            val refused = error.failure == UpdateFailure.Install(InstallReason.REFUSED)
            if (!refused || allowedBefore || !allowed()) throw error
            log.info("install_again_once_allowed")
            once()
        }
    }
}
