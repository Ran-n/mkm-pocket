/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.217095
+ Revised: 	2026/12/11 17:59:50.281944
*/

/*
 * The app as the instrumented tests run it: the real container with the
 * parts that need a person, the internet or the release key swapped out.
 * The vault keeps the login in memory and opens it without a prompt (the
 * emulator has no finger to scan; the real Keystore vault is checked on its
 * own in KeystoreVaultTest, its key's protections in SecurityTest), the site is an address that never resolves (so
 * no test reaches Cardmarket; fake Cardmarket pages are loaded locally,
 * FakeCardmarket.kt), and the updater asks the fake forges on this phone
 * (FakeForges.kt), trusts a test release key and installs into a recorder
 * instead of Android's installer; the build counts as a release so it looks
 * for updates.
 */
package com.breren.mkm.pocket.app

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.breren.mkm.pocket.model.update.AppInstaller
import com.breren.mkm.pocket.model.update.ReleaseTarget
import com.breren.mkm.pocket.model.update.signature.ReleaseKey
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.LoginVault
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** Starts [TestPocketApplication] instead of the real one. */
class PocketTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        cl: ClassLoader?,
        className: String?,
        context: Context?,
    ): Application = super.newApplication(cl, TestPocketApplication::class.java.name, context)
}

/** [PocketApplication] with the test vault, home, forges and installer. */
class TestPocketApplication : PocketApplication() {
    override fun config(): ContainerConfig =
        ContainerConfig(
            vault = { _, _, _ -> MemoryLoginVault },
            site = TEST_HOME,
            releaseTarget = ReleaseTarget.ANDROID_UNIVERSAL,
            releaseKeys = listOf(TestRelease.key),
            forges = FakeForges.FORGES,
            installer = { _, _, _ -> RecordingInstaller },
        )

    companion object {
        /** `.invalid` never resolves (RFC 6761): the home page fails at once, offline, without leaving the phone. */
        const val TEST_HOME = "https://cardmarket.invalid/"
    }
}

/** The test release key: signs what the fake server offers. */
object TestRelease {
    val secret: ByteArray = ByteArray(ReleaseKey.KEY_BYTES) { (it * 7 + 3).toByte() }
    val key: ReleaseKey = ReleaseKey.fromSecret(secret)
}

/** A vault in memory that opens without a prompt; [nextProblem] makes the next save, open or forget fail with it. */
object MemoryLoginVault : LoginVault {
    @Volatile var saved: CardmarketLogin? = null

    @Volatile var nextProblem: VaultProblem? = null

    override fun hasLogin(): Boolean = saved != null

    override suspend fun save(login: CardmarketLogin) {
        failIfAsked()
        saved = login
    }

    override suspend fun open(): CardmarketLogin {
        failIfAsked()
        return saved ?: throw VaultException(VaultProblem.KEY_INVALIDATED)
    }

    // A failed Forget keeps the record here, as a vault file that couldn't be deleted stays on the phone.
    override suspend fun forget() {
        failIfAsked()
        saved = null
    }

    /** Back to an empty vault (each test runs in a fresh process, but the object outlives a scenario). */
    fun reset() {
        saved = null
        nextProblem = null
    }

    private fun failIfAsked() {
        nextProblem?.let {
            nextProblem = null
            throw VaultException(it)
        }
    }
}

/** Keeps a copy of each APK the updater hands over, instead of installing it. */
object RecordingInstaller : AppInstaller {
    val installed = CopyOnWriteArrayList<ByteArray>()

    override suspend fun install(apk: File) {
        installed += apk.readBytes()
    }
}
