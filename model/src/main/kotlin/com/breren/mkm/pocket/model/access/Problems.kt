/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.751976
+ Revised: 	2026/12/10 13:59:03.751976
*/

/*
 * Which [Problem] a vault failure means.
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.vault.VaultProblem

/** Vault failure to [Problem]. */
object Problems {
    fun of(problem: VaultProblem): Problem =
        when (problem) {
            VaultProblem.KEY_INVALIDATED -> Problem.KEY_INVALIDATED
            VaultProblem.UNREADABLE -> Problem.VAULT_UNREADABLE
            VaultProblem.CANCELLED -> Problem.CANCELLED
            VaultProblem.LOCKED_OUT -> Problem.LOCKED_OUT
            VaultProblem.NO_SCREEN_LOCK -> Problem.NO_SCREEN_LOCK
            VaultProblem.SENSOR_UNAVAILABLE -> Problem.SENSOR_UNAVAILABLE
            VaultProblem.FAILED -> Problem.APP_FAILURE
        }
}
