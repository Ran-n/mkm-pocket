/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.809651
+ Revised: 	2026/12/11 16:58:22.600299
*/

/*
 * Each problem gets its own message and the way out it needs: a site whose
 * certificate the phone doesn't trust (a real HTTPS server with a
 * self-signed certificate; the app never lets it through), a page that
 * can't load, a page engine that crashes, a cancelled unlock (Try again) and
 * a key a new fingerprint invalidated (the form, to enter the login again).
 */
package com.breren.mkm.pocket.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.access.SetupKind
import com.breren.mkm.pocket.model.vault.VaultProblem
import com.breren.mkm.pocket.ui.shared.TestTags
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkProblemTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    private val pageProblem: Problem?
        get() = (harness.state as? AccessState.Open)?.problem

    @Test
    fun anUntrustedCertificateIsRefusedAndCantBeSkipped() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val https = MockWebServer()
        https.useHttps(
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
                .sslSocketFactory(),
            false,
        )
        https.start()
        try {
            val address = https.url("/en/OnePiece").toString() // resolved here: the main thread may not
            harness.setUpAndOpen()
            harness.waitFor("the home page's problem") { pageProblem != null }

            harness.scenario.onActivity {
                it.webViews.current!!
                    .view
                    .loadUrl(address)
            }

            harness.waitFor("the certificate problem") { pageProblem == Problem.CERTIFICATE }
            compose.onNodeWithText("This can't be skipped", substring = true).assertIsDisplayed()
            assertEquals("the app never sent a request past the handshake", 0, https.requestCount)
        } finally {
            https.shutdown()
        }
    }

    @Test
    fun aPageThatCantLoadShowsTheProblemWithTryAgain() {
        harness.setUpAndOpen()

        harness.waitFor("the page problem") { pageProblem == Problem.SITE_DOWN || pageProblem == Problem.NO_NETWORK }

        compose.onNodeWithTag(TestTags.PROBLEM).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.REMEDY).performClick()
        harness.waitFor("the problem cleared for the retry") { harness.state is AccessState.Open }
    }

    @Test
    fun aRendererThatDiesIsReplacedAndTheAppStays() {
        harness.setUpAndOpen()
        var before: Any? = null
        harness.scenario.onActivity { before = it.webViews.current }

        harness.scenario.onActivity {
            it.webViews.current!!
                .view
                .loadUrl("chrome://crash")
        }

        // The new web view waits behind the problem for Try again (a page that kills the renderer can't loop).
        harness.waitFor("a new web view") {
            var current: Any? = null
            harness.scenario.onActivity { current = it.webViews.current }
            current != null && current !== before
        }
        harness.waitFor("a problem over the page") { pageProblem != null }
        compose.onNodeWithTag(TestTags.REMEDY).assertIsDisplayed()
        Thread.sleep(SETTLE_MILLIS)
        assertNull("the new web view loaded a page by itself", harness.webViewUrl())
    }

    @Test
    fun tryAgainAfterARendererDiedOpensThePageShownLast() {
        harness.setUpAndOpen()
        // An address that never resolves, so nothing is fetched.
        val last = "${TestPocketApplication.TEST_HOME}en/OnePiece/Products"
        AppHarness.onMain { harness.container.access.pageShown(last) }
        var before: Any? = null
        harness.scenario.onActivity { before = it.webViews.current }

        harness.scenario.onActivity {
            it.webViews.current!!
                .view
                .loadUrl("chrome://crash")
        }
        harness.waitFor("a new web view") {
            var current: Any? = null
            harness.scenario.onActivity { current = it.webViews.current }
            current != null && current !== before
        }
        harness.waitFor("a problem over the page") { pageProblem != null }
        compose.onNodeWithTag(TestTags.REMEDY).performClick()

        harness.waitFor("the page shown last") { harness.webViewUrl() == last }
    }

    @Test
    fun aCancelledUnlockStaysLockedWithTryAgain() {
        MemoryLoginVault.saved = TEST_LOGIN
        MemoryLoginVault.nextProblem = VaultProblem.CANCELLED

        AppHarness.onMain { harness.container.access.start() }

        harness.waitFor("the locked screen") { harness.state == AccessState.Locked(Problem.CANCELLED) }
        compose.onNodeWithText("Unlocking was cancelled.").assertIsDisplayed()
        compose.onNodeWithTag(TestTags.REMEDY).performClick()
        harness.waitFor("Cardmarket open") { harness.state is AccessState.Open }
    }

    @Test
    fun anInvalidatedKeyAsksForTheLoginAgain() {
        MemoryLoginVault.saved = TEST_LOGIN
        MemoryLoginVault.nextProblem = VaultProblem.KEY_INVALIDATED

        AppHarness.onMain { harness.container.access.start() }

        harness.waitFor("the form") {
            harness.state ==
                AccessState.Setup(SetupKind.REENTER, problem = Problem.KEY_INVALIDATED)
        }
        compose.onNodeWithText("Enter your sign-in again").assertIsDisplayed()
        compose.onNodeWithText("a new fingerprint was added", substring = true).assertIsDisplayed()
    }

    private companion object {
        const val SETTLE_MILLIS = 1_500L
    }
}
