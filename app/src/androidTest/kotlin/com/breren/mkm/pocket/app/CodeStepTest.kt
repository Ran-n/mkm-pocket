/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:23:34.986945
+ Revised: 	2026/12/15 10:19:38.866584
*/

/*
 * Cardmarket's code step in the real activity, by real taps: the bar's
 * Enter code shows only while the page asks for a code, types the code of
 * this moment into a field nothing marks as a code field for sure, into a
 * shown sure one, and into the field the person is in when there are
 * several; never into a hidden one; a page with no such field shows no
 * button, and a code typed by Enter code into a field that isn't surely a
 * code field is never submitted (only a sure one is pressed).
 */
package com.breren.mkm.pocket.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.ui.shared.TestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class CodeStepTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    @Test
    fun enterCodeTypesTheCodeIntoALikelyCodeField() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_LIKELY)
        harness.waitFor("Enter code") { harness.bridge().codeAsked }
        assertEquals("not filled by itself", "\"\"", harness.field("code"))
        compose.onNodeWithTag(TestTags.ENTER_CODE).assertIsDisplayed().performClick()

        harness.waitForField("code") { it.trim('"') in codesNow() }
        assertEquals("false", harness.runScript("window.submitted"))
    }

    @Test
    fun enterCodeTypesIntoTheFieldThePersonIsIn() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.TWO_CODE_FIELDS)
        harness.waitFor("Enter code") { harness.bridge().codeAsked }
        harness.runScript("document.getElementById('second').focus()")
        compose.onNodeWithTag(TestTags.ENTER_CODE).performClick()

        harness.waitForField("second") { it.trim('"') in codesNow() }
        assertEquals("\"\"", harness.field("first"))
    }

    @Test
    fun aPageWithoutACodeFieldShowsNoEnterCode() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_LIKELY)
        harness.waitFor("Enter code") { harness.bridge().codeAsked }

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.NO_FIELDS)

        harness.waitFor("Enter code gone") { !harness.bridge().codeAsked }
        compose.onNodeWithTag(TestTags.ENTER_CODE).assertDoesNotExist()
    }

    @Test
    fun aShortNumericFieldIsALikelyCodeField() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_BY_LENGTH)

        harness.waitFor("Enter code") { harness.bridge().codeAsked }
        assertEquals("not filled by itself", "\"\"", harness.field("t1"))
    }

    @Test
    fun aShortFieldThatIsntNumericIsNoCodeField() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.SIX_LETTERS)

        Thread.sleep(SETTLE_MILLIS)
        assertTrue("Enter code offered for a six-letter field", !harness.bridge().codeAsked)
    }

    @Test
    fun aShownSureCodeFieldOffersEnterCodeAndGetsIt() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE_AUTOCOMPLETE_ONLY)
        harness.waitFor("Enter code") { harness.bridge().codeAsked }
        harness.waitForField("c1") { it.trim('"') in codesNow() }
        // Text a recheck leaves alone, and no field focused: Enter code must find the sure field itself.
        harness.runScript("var f = document.getElementById('c1'); f.value = 'typed'; f.blur()")
        assertEquals("\"typed\"", harness.field("c1"))
        compose.onNodeWithTag(TestTags.ENTER_CODE).assertIsDisplayed().performClick()

        harness.waitForField("c1") { it.trim('"') in codesNow() }
    }

    @Test
    fun enterCodeNeverTypesIntoAHiddenField() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.HIDDEN_CODE)
        harness.waitForField("kept") { it.trim('"').isNotEmpty() }
        // Typed-looking values: a recheck refills an empty field, never one holding other text.
        harness.runScript("['code', 'kept'].forEach(function (id) { document.getElementById(id).value = 'typed' })")

        val answers = CopyOnWriteArrayList<Boolean>()
        harness.scenario.onActivity {
            val browser = it.webViews.current!!
            browser.filler.enterCode(browser.view) { entered -> answers.add(entered) }
        }

        harness.waitFor("Enter code answered") { answers.isNotEmpty() }
        assertEquals(listOf(false), answers.toList())
        assertEquals("\"typed\"", harness.field("code"))
        assertEquals("\"typed\"", harness.field("kept"))
    }

    @Test
    fun aQuantityBoxIsNoCodeField() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.QUANTITY)

        Thread.sleep(SETTLE_MILLIS)
        assertTrue("Enter code offered for a quantity box", !harness.bridge().codeAsked)
    }

    private fun codesNow(): Set<String> {
        val secret = TEST_LOGIN.totp!!
        val now = Instant.now()
        val codes = setOf(now.minusSeconds(SLACK), now).map { Totp.code(secret, it).digits }.toSet()
        assertTrue(codes.isNotEmpty())
        return codes
    }

    private companion object {
        const val SLACK = 30L
        const val SETTLE_MILLIS = 1_500L
    }
}
