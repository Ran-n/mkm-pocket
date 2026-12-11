/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 16:30:55.964544
+ Revised: 	2026/12/11 17:59:50.408181
*/

/*
 * The real vault on the phone's keystore. Forget: the vault file, any
 * leftover a cut-short write left beside it and the key all go; a leftover
 * that can't be deleted is reported, and the key and the vault file still go.
 * Save, up to its unlock prompt (no window here, so it stops there): the
 * leftovers go as far as they can, a new key takes the old vault file with
 * it, and a leftover that stays never stops a save.
 */
package com.breren.mkm.pocket.app

import android.app.KeyguardManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import com.breren.mkm.pocket.platform.keys.ActivityHolder
import com.breren.mkm.pocket.platform.keys.BiometricUnlock
import com.breren.mkm.pocket.platform.keys.VaultKey
import com.breren.mkm.pocket.platform.storage.KeystoreLoginVault
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class KeystoreVaultTest {
    @get:Rule
    val harness = AppHarness()

    private lateinit var folder: File
    private lateinit var file: File
    private lateinit var key: VaultKey
    private lateinit var vault: KeystoreLoginVault

    @Before
    fun makeVault() {
        val log = harness.container.log.child("test")
        folder = File(harness.app.noBackupFilesDir, "keystore-vault-test").apply { mkdirs() }
        file = File(folder, "vault.bin").apply { writeBytes(ByteArray(SEALED_BYTES)) }
        key = VaultKey(harness.app.packageManager, log, "keystore-vault-test")
        // A run killed before its clean-up may have left the key: each test starts without one.
        key.delete()
        vault = KeystoreLoginVault(file, key, BiometricUnlock(ActivityHolder(), log), log)
    }

    @After
    fun removeVault() {
        folder.deleteRecursively()
        runCatching { key.delete() }
    }

    @Test
    fun forgetDeletesTheVaultItsLeftoversAndTheKey() {
        assumeScreenLock()
        key.create()
        val leftover = File(folder, "vault.bin.tmp").apply { writeBytes(ByteArray(SEALED_BYTES)) }

        runBlocking { vault.forget() }

        assertFalse(file.exists())
        assertFalse(leftover.exists())
        assertNull(key.existing())
        assertFalse(vault.hasLogin())
    }

    @Test
    fun aLeftoverThatCantGoIsReportedAndTheKeyStillGoes() {
        assumeScreenLock()
        key.create()
        // A folder with something in it: File.delete() refuses it.
        File(folder, "vault.bin.stuck").apply { mkdirs() }.resolve("inside").writeBytes(ByteArray(1))

        val failure = runCatching { runBlocking { vault.forget() } }.exceptionOrNull()

        assertTrue("forget didn't report the leftover", failure is VaultException)
        assertEquals(VaultProblem.FAILED, (failure as VaultException).problem)
        assertFalse("the vault file stayed", file.exists())
        assertNull("the key stayed", key.existing())
    }

    @Test
    fun aSaveWithTheKeyKeptSweepsTheLeftoversAndKeepsTheVault() {
        assumeScreenLock()
        key.create()
        val leftover = File(folder, "vault.bin.tmp").apply { writeBytes(ByteArray(SEALED_BYTES)) }

        val failure = runCatching { runBlocking { vault.save(TEST_LOGIN) } }.exceptionOrNull()

        assertEquals("not the missing window", VaultProblem.FAILED, (failure as VaultException).problem)
        assertFalse("the leftover stayed", leftover.exists())
        assertTrue("the vault went before any unlock", file.exists())
    }

    @Test
    fun aSaveWithANewKeyTakesTheOldVaultAndAStuckLeftoverDoesntStopIt() {
        assumeScreenLock()
        File(folder, "vault.bin.stuck").apply { mkdirs() }.resolve("inside").writeBytes(ByteArray(1))

        val failure = runCatching { runBlocking { vault.save(TEST_LOGIN) } }.exceptionOrNull()

        assertEquals("not the missing window", VaultProblem.FAILED, (failure as VaultException).problem)
        assertFalse("the old vault stayed", file.exists())
        assertNotNull("no key made: the stuck leftover stopped the save", key.existing())
    }

    private fun assumeScreenLock() =
        assumeTrue(
            "the emulator needs a screen lock (adb shell locksettings set-pin 1111)",
            harness.app.getSystemService(KeyguardManager::class.java).isDeviceSecure,
        )

    private companion object {
        const val SEALED_BYTES = 40
    }
}
