/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:23:34.986945
+ Revised: 	2026/12/11 12:23:34.986945
*/

/*
 * Cardmarket's code step in the real activity, by real taps: the bar's
 * Enter code shows only while the page asks for a code, types the code of
 * this moment into a field nothing marks as a code field for sure, and
 * into the field the person is in when there are several; a page with no
 * such field shows no button, and nothing is ever submitted.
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

    private fun codesNow(): Set<String> {
        val secret = TEST_LOGIN.totp!!
        val now = Instant.now()
        val codes = setOf(now.minusSeconds(SLACK), now).map { Totp.code(secret, it).digits }.toSet()
        assertTrue(codes.isNotEmpty())
        return codes
    }

    private companion object {
        const val SLACK = 30L
    }
}
