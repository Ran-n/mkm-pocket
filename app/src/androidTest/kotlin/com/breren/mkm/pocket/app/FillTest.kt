/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.608079
+ Revised: 	2026/12/19 23:56:49.246495
*/

/*
 * The filler in the real web view, on stand-in pages (FakeCardmarket.kt):
 * Cardmarket's sign-in form gets the username, password and the "stay
 * signed in" tick, its code page the authenticator code of this moment
 * (also a code field known only by its label), and with pressing switched
 * off nothing is ever submitted (pressing is PressLogInTest's); a code the
 * person typed, or a code field they emptied and are typing in, is left
 * alone when the page is filled again. The same form on another site, or with the app
 * locked, gets nothing. Fields that aren't the sign-in's (search, postcode)
 * stay empty.
 */
package com.breren.mkm.pocket.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.SetupKind
import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun withPressingOffTheSignInFormIsFilledAndNeverSubmitted() {
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.browserSettings.leaveLogInToMe() }

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals(quoted(TEST_LOGIN.username), harness.field("username"))
        assertEquals("true", harness.runScript("document.getElementById('remember').checked"))
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun aStaySignedInBoxKnownOnlyByItsLabelIsTickedAndANewslettersIsnt() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, PressPages.LOGIN_STAY_LABELLED)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals("true", harness.runScript("document.getElementById('c1').checked"))
        assertEquals("true", harness.runScript("document.getElementById('c2').checked"))
        assertEquals("false", harness.runScript("document.getElementById('c3').checked"))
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
        // Pressing the code step is PressLogInTest's: here, only what is filled.
        AppHarness.onMain { harness.container.browserSettings.leaveLogInToMe() }

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun aCodeFieldKnownOnlyByItsLabelIsFilledByItself() {
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.browserSettings.leaveLogInToMe() }

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_LABELLED)

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun aCodeThePersonTypedIsNeverReplaced() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        waitForField("code") { it.trim('"').length == CODE_DIGITS }

        harness.runScript("document.getElementById('code').value = '000000'")
        fillAgain()

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"000000\"", harness.field("code"))
    }

    @Test
    fun aCodeFieldThePersonEmptiedAndIsTypingInStaysTheirs() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        waitForField("code") { it.trim('"').length == CODE_DIGITS }

        harness.runScript("var f = document.getElementById('code'); f.focus(); f.value = ''")
        fillAgain()

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("code"))
    }

    @Test
    fun aCodeTheAppPutInIsReplacedByTheCurrentOne() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        waitForField("code") { it.trim('"').length == CODE_DIGITS }

        // As after a lock: the field still holds an older code the app put in.
        harness.runScript("var f = document.getElementById('code'); f.value = '111111'; f.mkmCode = '111111'")
        fillAgain()

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
    }

    // As when the page changes its address without loading.
    private fun fillAgain() =
        harness.scenario.onActivity {
            val browser = it.webViews.current!!
            browser.filler.fill(browser.view, browser.view.url.orEmpty())
        }

    @Test
    fun aCodeFieldNamedInCamelCaseIsFilledByItself() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_CAMEL)

        waitForField("c1") { it.trim('"').length == CODE_DIGITS }
    }

    @Test
    fun aCodeFieldLabelledInSpanishIsFilledByItself() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_SPANISH)

        waitForField("code") { it.trim('"').length == CODE_DIGITS }
    }

    @Test
    fun aCodeSentToTheCardIsFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_SENT_TO_CARD)

        waitForField("code") { it.trim('"').length == CODE_DIGITS }
    }

    @Test
    fun aLabelPartNeverJoinsTheNextOne() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_CARD_PLACEHOLDER)

        waitForField("code") { it.trim('"').length == CODE_DIGITS }
    }

    @Test
    fun aBareSecurityCodeIsNeverFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.BARE_SECURITY_CODE)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("sec"))
        assertFalse("Enter code offered for a CVV", harness.bridge().codeAsked)
    }

    @Test
    fun aCardSecurityCodeInAnyLanguageIsNoCodeField() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.FOREIGN_SECURITY_CODES)

        Thread.sleep(SETTLE_MILLIS)
        listOf("en", "de", "es", "it", "fr", "frcard").forEach { assertEquals(it, "\"\"", harness.field(it)) }
        assertFalse("Enter code offered for a CVV", harness.bridge().codeAsked)
    }

    @Test
    fun aFrenchCodeLabelIsFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_FRENCH)

        listOf("code", "auth", "once").forEach { id -> waitForField(id) { it.trim('"').length == CODE_DIGITS } }
    }

    @Test
    fun aHiddenCodeFieldIsFilledButNotOffered() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.HIDDEN_CODE)

        listOf("code", "kept").forEach { id -> waitForField(id) { it.trim('"').length == CODE_DIGITS } }
        assertFalse("Enter code offered for a hidden field", harness.bridge().codeAsked)
    }

    @Test
    fun codesLabelledInGermanItalianOrBySmsAreFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_OTHER_LANGUAGES)

        listOf("de", "it", "sms", "smses", "smsit").forEach { id ->
            waitForField(id) {
                it.trim('"').length ==
                    CODE_DIGITS
            }
        }
    }

    @Test
    fun cardFieldsAndAnSmsPhoneNumberNeverGetTheCode() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CARD_CODES_AND_SMS_PHONE)

        Thread.sleep(SETTLE_MILLIS)
        listOf("es", "it", "cv", "tel").forEach { assertEquals(it, "\"\"", harness.field(it)) }
        assertFalse("Enter code offered for card fields", harness.bridge().codeAsked)
    }

    @Test
    fun aCardSecurityCodeIsNeverFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CARD_SECURITY_CODE)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("f1"))
        assertFalse("Enter code offered for a CVV", harness.bridge().codeAsked)
    }

    @Test
    fun aFormWhoseLogInButtonSendsElsewhereStaysEmpty() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.FORMACTION_ELSEWHERE)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("username"))
        assertEquals("\"\"", harness.field("password"))
    }

    @Test
    fun aFormlessPasswordTakesTheFormlessFieldBeforeIt() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.PASSWORD_WITHOUT_FORM)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals(quoted(TEST_LOGIN.username), harness.field("username"))
        assertEquals("\"\"", harness.field("foreign-user"))
    }

    @Test
    fun fieldsBoundToTheSignInFormFromOutsideAreFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.FIELDS_BOUND_TO_THE_FORM)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals(quoted(TEST_LOGIN.username), harness.field("username"))
        assertEquals("\"\"", harness.field("search-box"))
    }

    @Test
    fun aFieldOfAFormSendingElsewhereNeverGetsTheUsername() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.PASSWORD_AFTER_FOREIGN_FORM)

        waitForField("password", quoted(TEST_LOGIN.password))
        assertEquals("\"\"", harness.field("foreign-user"))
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
    fun unlockingPutsTheCurrentCodeInPlaceOfTheOneFromBeforeTheLock() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        waitForField("code") { it.trim('"').length == CODE_DIGITS }
        AppHarness.onMain { harness.container.access.lock() }
        harness.waitFor("the lock") { harness.state is AccessState.Locked }

        // Expired while locked: the field still holds a code the app put in.
        harness.runScript("var f = document.getElementById('code'); f.value = '111111'; f.mkmCode = '111111'")
        AppHarness.onMain { harness.container.access.unlock() }
        harness.waitFor("Cardmarket again") { harness.state is AccessState.Open }

        val secret = TEST_LOGIN.totp!!
        val expected = setOf(Instant.now().minusSeconds(SLACK), Instant.now()).map { Totp.code(secret, it).digits }
        waitForField("code") { it.trim('"') in expected }
    }

    @Test
    fun theFormAskingForTheUsernameAfterAnUnlockFillsNothing() {
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.access.lock() }
        harness.waitFor("the lock") { harness.state is AccessState.Locked }
        // A login saved by 0.1.0, with the e-mail as its username: the unlock asks for the username first.
        MemoryLoginVault.saved = TEST_LOGIN.copy(username = "buyer@example.com")
        AppHarness.onMain { harness.container.access.unlock() }
        harness.waitFor("the username form") { (harness.state as? AccessState.Setup)?.kind == SetupKind.EDIT }

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        Thread.sleep(SETTLE_MILLIS)
        assertEquals("\"\"", harness.field("password"))
    }

    @Test
    fun aSignInFormDrawnAfterThePageLoadedIsFilled() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN_DRAWN_LATE)

        waitForField("password", quoted(TEST_LOGIN.password))
    }

    @Test
    fun aCodeThatExpiresIsReplacedByTheNextOne() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)
        waitForField("code") { it.trim('"').length == CODE_DIGITS }
        // Past the re-checks after the load (they fill a new code too): only the refresh can change it next.
        Thread.sleep(RECHECKS_OVER_MILLIS)
        val first = harness.field("code")

        // A code lasts 30 seconds: the next one replaces it once it expired.
        waitForField("code", CODE_LIFETIME_MILLIS + TIMEOUT) { it != first && it.trim('"').length == CODE_DIGITS }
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
        timeout: Long = TIMEOUT,
        matches: (String) -> Boolean,
    ) {
        val end = System.currentTimeMillis() + timeout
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
        const val CODE_DIGITS = 6
        const val CODE_LIFETIME_MILLIS = 30_000L
        const val RECHECKS_OVER_MILLIS = 4_000L
    }
}
