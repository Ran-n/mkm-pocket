/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/14 22:45:42.701077
+ Revised: 	2026/12/14 23:00:40.111921
*/

/*
 * Keystore failures become the vault's own, logged, on the save and the
 * unlock alike; cancellation and anything else pass through untouched.
 */
package com.breren.mkm.pocket.platform.storage

import com.breren.mkm.pocket.model.logging.LogRecord
import com.breren.mkm.pocket.model.logging.LogSink
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.security.KeyStoreException
import java.security.NoSuchAlgorithmException
import java.security.ProviderException

class VaultFailuresTest {
    private val records = mutableListOf<LogRecord>()
    private val log = Logger("test", LogSink { records += it })

    private fun assertVaultFailure(error: Throwable) {
        val mapped = VaultFailures.of(error, log)

        assertEquals(VaultException::class.java, mapped.javaClass)
        assertEquals(VaultProblem.FAILED, (mapped as VaultException).problem)
        assertSame(error, mapped.cause)
        assertEquals(listOf("vault_key_unusable"), records.map { it.event })
    }

    private fun assertPassedOn(error: Throwable) {
        assertSame(error, VaultFailures.of(error, log))
        assertEquals(emptyList<LogRecord>(), records)
    }

    @Test
    fun `a keystore exception is the vault's failure`() = assertVaultFailure(KeyStoreException("busy"))

    @Test
    fun `a missing cipher is the vault's failure`() = assertVaultFailure(NoSuchAlgorithmException("AES/GCM"))

    @Test
    fun `a provider exception is the vault's failure`() = assertVaultFailure(ProviderException("keystore"))

    @Test
    fun `an illegal state is the vault's failure`() = assertVaultFailure(IllegalStateException("keystore"))

    @Test
    fun `cancellation stays cancellation`() = assertPassedOn(CancellationException("cancelled"))

    @Test
    fun `a vault exception is passed on as it is`() = assertPassedOn(VaultException(VaultProblem.KEY_INVALIDATED))

    @Test
    fun `anything else is passed on as it is`() = assertPassedOn(IllegalArgumentException("bug"))
}
