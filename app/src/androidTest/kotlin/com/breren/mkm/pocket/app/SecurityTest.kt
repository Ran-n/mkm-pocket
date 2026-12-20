/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.137404
+ Revised: 	2026/12/19 23:56:52.086732
*/

/*
 * Security checks on the installed app: the login form is kept out of
 * screenshots, only the main screen is exported, nothing is backed up, no
 * cleartext except to this computer in debug builds, neither the password
 * nor the key reaches logcat through a whole setup and fill, and the real
 * vault key has the protections the app asks for and opens nothing without
 * the person.
 */
package com.breren.mkm.pocket.app

import android.app.KeyguardManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.security.NetworkSecurityPolicy
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.platform.keys.VaultKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

@RunWith(AndroidJUnit4::class)
class SecurityTest {
    @get:Rule
    val harness = AppHarness()

    @Test
    fun theLoginFormIsKeptOutOfScreenshotsAndCardmarketIsNot() {
        harness.waitFor("the form") { harness.state is AccessState.Setup }
        harness.waitFor("the secure window") { isSecure() }

        harness.setUpAndOpen()

        harness.waitFor("an ordinary window") { !isSecure() }
    }

    @Test
    fun onlyTheMainScreenIsExportedAndNothingIsBackedUp() {
        val info = packageInfo()
        val activities = info.activities.orEmpty().filter { it.exported && it.name != DEBUG_TEST_ACTIVITY }
        val receivers = info.receivers.orEmpty().filter { it.exported && it.permission !in SYSTEM_ONLY }
        val others = info.services.orEmpty().filter { it.exported } + info.providers.orEmpty().filter { it.exported }
        assertEquals(listOf(MainActivity::class.java.name), activities.map { it.name })
        assertEquals(emptyList<String>(), (receivers + others).map { it.name })
        assertEquals(0, info.applicationInfo!!.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun cleartextOnlyToThisComputerInDebugBuilds() {
        val policy = NetworkSecurityPolicy.getInstance()
        assertFalse(policy.isCleartextTrafficPermitted("www.cardmarket.com"))
        assertFalse(policy.isCleartextTrafficPermitted("example.org"))
        assertEquals(BuildConfig.DEBUG, policy.isCleartextTrafficPermitted("10.0.2.2"))
    }

    @Test
    fun neitherThePasswordNorTheKeyReachesLogcat() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        Thread.sleep(SETTLE_MILLIS)

        val log = ownLogcat()
        assertTrue("the app logged its flow", log.contains("form_filled"))
        assertFalse("the password reached logcat", log.contains(TEST_LOGIN.password))
        assertFalse("the key reached logcat", log.contains(TEST_LOGIN.authenticatorSecret))
    }

    @Test
    fun theRealVaultKeyNeedsThePersonForEveryUseAndDiesWithANewFingerprint() {
        assumeTrue(
            "the emulator needs a screen lock (adb shell locksettings set-pin 1111)",
            harness.app.getSystemService(KeyguardManager::class.java).isDeviceSecure,
        )
        val key = VaultKey(harness.app.packageManager, harness.container.log.child("test"), "security-test")
        try {
            val secret = key.create()
            val factory = SecretKeyFactory.getInstance(secret.algorithm, KEYSTORE)
            val info = factory.getKeySpec(secret, KeyInfo::class.java) as KeyInfo
            assertTrue(info.isUserAuthenticationRequired)
            // Only says the flag was asked for: from Android 11 it changes nothing for a key the screen lock opens
            // too (docs/design-decisions.md, "The vault"). The emulator has no fingerprint, so it is skipped there.
            if (hasStrongBiometric()) assertTrue(info.isInvalidatedByBiometricEnrollment)
            assertEquals(KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT, info.purposes)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                assertEquals(0, info.userAuthenticationValidityDurationSeconds)
                assertEquals(
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                    info.userAuthenticationType,
                )
            }
            assertNothingSealedWithoutThePerson(secret)
        } finally {
            key.delete()
        }
    }

    /** Sealing anything with the key fails (at set-up or at the seal, by Android version) until the person unlocks. */
    private fun assertNothingSealedWithoutThePerson(secret: SecretKey) {
        val sealed =
            runCatching {
                Cipher
                    .getInstance(
                        "AES/GCM/NoPadding",
                    ).apply { init(Cipher.ENCRYPT_MODE, secret) }
                    .doFinal(ByteArray(BLOCK))
            }
        assertTrue("the key sealed without an unlock", sealed.isFailure)
    }

    private fun isSecure(): Boolean {
        var secure = false
        harness.scenario.onActivity {
            secure = it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        }
        return secure
    }

    private fun hasStrongBiometric(): Boolean =
        BiometricManager.from(harness.app).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    private fun packageInfo() =
        harness.app.packageManager.getPackageInfo(
            harness.app.packageName,
            PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS,
        )

    private fun ownLogcat(): String {
        val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "--pid=${Process.myPid()}"))
        return process.inputStream
            .bufferedReader()
            .use { it.readText() }
            .also { process.waitFor() }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val SETTLE_MILLIS = 1_500L
        const val BLOCK = 16

        // compose ui-test-manifest's empty activity, in debug builds only.
        const val DEBUG_TEST_ACTIVITY = "androidx.activity.ComponentActivity"

        // Receivers only the system may send to (the profile installer's, guarded by DUMP).
        val SYSTEM_ONLY = setOf("android.permission.DUMP")
    }
}
