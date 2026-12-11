/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:03.324278
+ Revised: 	2026/12/11 15:23:52.056990
*/

/*
 * The in-app update on the emulator, from the fake GitHub and GitLab
 * (FakeForges.kt): a newer, signed release is offered in the banner (also
 * over the first game picker and Settings) and,
 * once its signature and BLAKE3 checksum check out, handed to the installer
 * (RecordingInstaller here; Android's installer itself needs a person to
 * confirm, which is the owner's check on a real phone). A release whose
 * checksum doesn't match is never handed over, and an older one never
 * offered.
 */
package com.breren.mkm.pocket.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.update.ReleaseTarget
import com.breren.mkm.pocket.model.update.UpdateBanner
import com.breren.mkm.pocket.model.update.UpdateStatus
import com.breren.mkm.pocket.model.update.signature.B3Line
import com.breren.mkm.pocket.model.update.signature.FileHashes
import com.breren.mkm.pocket.model.update.signature.Minisign
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.workspace.Overlay
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    private val forges = FakeForges()

    @Before
    fun startForges() = forges.start()

    @After
    fun stopForges() = forges.stop()

    /** Publishes [offer] and looks for it, as Settings' Check now does. */
    private fun publishAndCheck(offer: Offer) {
        forges.offer = offer
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.update.checkNow() }
    }

    @Test
    fun aNewerSignedReleaseIsOfferedCheckedAndInstalled() {
        val apk = ByteArray(APK_SIZE) { (it % 251).toByte() }
        publishAndCheck(signedOffer(NEWER, apk))

        harness.waitFor("the offer") { harness.container.update.view.value.banner is UpdateBanner.Offer }
        compose.onNodeWithTag(TestTags.UPDATE_BANNER).assertIsDisplayed()
        compose.onNodeWithText("Install update").performClick()

        harness.waitFor("the install") { RecordingInstaller.installed.isNotEmpty() }
        assertArrayEquals(apk, RecordingInstaller.installed.single())
    }

    @Test
    fun aReleaseWhoseChecksumDoesntMatchIsNotInstalled() {
        val apk = ByteArray(APK_SIZE) { (it % 13).toByte() }
        val offer = signedOffer(NEWER, apk)
        publishAndCheck(Offer(offer.version, apk + 1, offer.b3, offer.minisig))
        harness.waitFor("the offer") { harness.container.update.view.value.banner is UpdateBanner.Offer }

        AppHarness.onMain { harness.container.update.update() }

        harness.waitFor("the refusal") { harness.container.update.view.value.banner is UpdateBanner.Failed }
        compose.onNodeWithText("didn't match its checksum", substring = true).assertIsDisplayed()
        assertTrue(RecordingInstaller.installed.isEmpty())
    }

    @Test
    fun anOlderReleaseIsNeverOffered() {
        publishAndCheck(signedOffer(OLDER, ByteArray(APK_SIZE)))

        harness.waitFor("the check") { harness.container.update.view.value.status is UpdateStatus.UpToDate }
        assertEquals(null, harness.container.update.view.value.banner)
    }

    /** The banner stays above the first game picker (where a 0.1.0 install lands after updating) and Settings. */
    @Test
    fun theOfferShowsOverTheFirstGamePickerAndSettings() {
        forges.offer = signedOffer(NEWER, ByteArray(APK_SIZE))
        AppHarness.onMain {
            harness.container.browserSettings.choose(GameChoice.Unset)
            harness.container.update.checkNow()
        }

        harness.waitFor("the offer") { harness.container.update.view.value.banner is UpdateBanner.Offer }
        compose.onNodeWithTag(TestTags.GAMES).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.UPDATE_BANNER).assertIsDisplayed()

        compose.onNodeWithTag(TestTags.game(TEST_GAME.slug)).performScrollTo().performClick()
        harness.scenario.onActivity { it.overlay.value = Overlay.SETTINGS }
        compose.onNodeWithTag(TestTags.SETTINGS).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.UPDATE_BANNER).assertIsDisplayed()
    }

    private fun signedOffer(
        version: String,
        apk: ByteArray,
    ): Offer {
        val name = ReleaseTarget.assetName(version)
        val digests = FileHashes().apply { update(apk, apk.size) }.finish()
        val comment = Minisign.trustedComment(version, name, digests.blake3Hex)
        return Offer(
            version,
            apk,
            B3Line.line(digests.blake3Hex, name),
            Minisign.sign(TestRelease.secret, digests.blake2b512, comment),
        )
    }

    private companion object {
        const val NEWER = "99.0.0"
        const val OLDER = "0.0.1"
        const val APK_SIZE = 64 * 1024
    }
}
