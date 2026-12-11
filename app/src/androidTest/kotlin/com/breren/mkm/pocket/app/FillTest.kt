/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.608079
+ Revised: 	2026/12/11 12:23:36.895098
*/

/*
 * The filler in the real web view, on stand-in pages (FakeCardmarket.kt):
 * Cardmarket's sign-in form gets the username, password and the "stay
 * signed in" tick, its code page the authenticator code of this moment
 * (also a code field known only by its label), and nothing is ever
 * submitted. The same form on another site, or with the app
 * locked, gets nothing. Fields that aren't the sign-in's (search, postcode)
 * stay empty.
 */
package com.breren.mkm.pocket.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class FillTest {
    @get:Rule
    val harness = AppHarness()

    @Test
    fun cardmarketsSignInFormIsFilledAndNeverSubmitted() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals(quoted(TEST_LOGIN.username), harness.field("username"))
        assertEquals("true", harness.runScript("document.getElementById('remember').checked"))
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun fieldsThatArentTheSignInsStayEmpty() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals("\"\"", harness.field("search-box"))
        assertEquals("\"\"", harness.field("postcode"))
    }

    @Test
    fun theCodePageGetsTheCodeOfThisMoment() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun aCodeFieldKnownOnlyByItsLabelIsFilledByItself() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_LABELLED)

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun theSameFormOnAnotherSiteGetsNothing() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.OTHER_SITE_URL, FakeCardmarket.LOGIN)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("username"))
        assertEquals("\"\"", harness.field("password"))
    }

    @Test
    fun formsThatChangeOrCreateAPasswordStayEmpty() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.CHANGE_PASSWORD)

        waitForField("password", quoted(TEST_LOGIN.password))
        for (id in listOf("account-name", "old-password", "new-password", "signup-email", "signup-password")) {
            assertEquals(id, "\"\"", harness.field(id))
        }
    }

    @Test
    fun formsThatPostAnywhereButCardmarketOverHttpsStayEmpty() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.OFF_SITE_FORM)

        waitForField("password", quoted(TEST_LOGIN.password))
        for (id in listOf(
            "elsewhere-user",
            "elsewhere-password",
            "clobbered-user",
            "clobbered-password",
            "plain-user",
            "plain-password",
        )) {
            assertEquals(id, "\"\"", harness.field(id))
        }
    }

    @Test
    fun aLockedAppFillsNothing() {
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.access.lock() }
        harness.waitFor("the lock") { harness.container.access.login == null }

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("password"))
    }

    @Test
    fun aLoginWithoutAKeyFillsNoCode() {
        MemoryLoginVault.saved = CardmarketLogin("card-buyer", "pw", "")
        AppHarness.onMain { harness.container.access.start() }
        harness.waitFor("the login open") { harness.container.access.login != null }
        harness.waitUntilHomeFailed()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("code"))
    }

    private fun waitForField(
        id: String,
        value: String,
    ) = waitForField(id) { it == value }

    private fun waitForField(
        id: String,
        matches: (String) -> Boolean,
    ) {
        val end = System.currentTimeMillis() + TIMEOUT
        var last = ""
        while (System.currentTimeMillis() < end) {
            last = harness.field(id)
            if (matches(last)) return
            Thread.sleep(POLL)
        }
        assertTrue("field $id is $last", matches(last))
    }

    private fun quoted(text: String) = "\"$text\""

    private companion object {
        const val TIMEOUT = 10_000L
        const val POLL = 100L
        const val SETTLE_MILLIS = 1_500L
        const val SLACK = 30L
    }
}
