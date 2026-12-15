/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/14 22:45:42.667957
+ Revised: 	2026/12/14 23:00:40.019547
*/

/*
 * Which failures from the keystore are the vault's own. The keystore fails
 * with GeneralSecurityException and also with ProviderException and
 * IllegalStateException (as VaultKey expects): each becomes a vault failure,
 * logged, so saving and unlocking both show a problem instead of nothing.
 * Cancellation is an IllegalStateException too and stays one; anything else
 * (a VaultException already, a bug) is passed on as it is.
 */
package com.breren.mkm.pocket.platform.storage

import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import kotlinx.coroutines.CancellationException
import java.security.GeneralSecurityException
import java.security.ProviderException

/** Maps keystore failures to [VaultException]s. */
object VaultFailures {
    /** [error] as the vault's failure when the keystore threw it, else [error] itself. */
    fun of(
        error: Throwable,
        log: Logger,
    ): Throwable {
        if (error is CancellationException) return error
        val keystore = error is GeneralSecurityException || error is ProviderException || error is IllegalStateException
        if (!keystore) return error
        log.error("vault_key_unusable", error)
        return VaultException(VaultProblem.FAILED, error)
    }
}
