/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.331297
+ Revised: 	2026/12/11 19:12:09.089065
*/

/*
 * The app's flow on the real activity, by real taps on the screens: the
 * form typed in and saved opens Cardmarket with the bar, the code hidden
 * until a page asks for it; an e-mail typed as the username is refused and
 * kept in its own field instead; an incomplete form says what is missing;
 * locking hides Cardmarket and unlocking returns to the same page without
 * reloading it, its cookies kept; forgetting asks
 * first, then empties the vault and the cookies; Back goes to the previous
 * page, then asks before closing.
 */
package com.breren.mkm.pocket.app

import android.webkit.CookieManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.access.SetupKind
import com.breren.mkm.pocket.model.vault.VaultProblem
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.workspace.Question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrowserFlowTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    @Test
    fun theFormTypedInAndSavedOpensCardmarketWithTheCode() {
        harness.waitFor("the form") { harness.state is AccessState.Setup }
        compose.onNodeWithTag(TestTags.USERNAME).performTextInput(TEST_LOGIN.username)
        compose.onNodeWithTag(TestTags.PASSWORD_FIELD).performTextInput(TEST_LOGIN.password)
        compose.onNodeWithTag(TestTags.SECRET).performTextInput(TEST_LOGIN.authenticatorSecret)
        compose.onNodeWithTag(TestTags.SECRET_CHECK).assertIsDisplayed()

        compose.onNodeWithTag(TestTags.SAVE).performClick()

        harness.waitFor("Cardmarket open") { harness.state is AccessState.Open }
        assertEquals(TEST_LOGIN, MemoryLoginVault.saved)
        compose.onNodeWithTag(TestTags.BROWSER_BAR).assertIsDisplayed()
        // The code shows only where Cardmarket asks for it (CodeStepTest).
        compose.onNodeWithTag(TestTags.ENTER_CODE).assertDoesNotExist()
    }

    @Test
    fun theEmailIsKeptButNeverTakenForTheUsername() {
        harness.waitFor("the form") { harness.state is AccessState.Setup }
        compose.onNodeWithTag(TestTags.USERNAME).performTextInput("buyer@example.org")
        compose.onNodeWithTag(TestTags.PASSWORD_FIELD).performTextInput(TEST_LOGIN.password)
        compose.onNodeWithTag(TestTags.SAVE).performClick()

        compose
            .onNodeWithText("Cardmarket signs in with your username, not your e-mail.", substring = true)
            .assertIsDisplayed()
        assertNull(MemoryLoginVault.saved)

        compose.onNodeWithTag(TestTags.USERNAME).performTextClearance()
        compose.onNodeWithTag(TestTags.USERNAME).performTextInput(TEST_LOGIN.username)
        compose.onNodeWithTag(TestTags.EMAIL).performScrollTo().performTextInput("buyer@example.org")
        compose.onNodeWithTag(TestTags.SAVE).performScrollTo().performClick()

        harness.waitFor("Cardmarket open") { harness.state is AccessState.Open }
        assertEquals("buyer@example.org", MemoryLoginVault.saved?.email)
        assertEquals(TEST_LOGIN.username, MemoryLoginVault.saved?.username)
    }

    @Test
    fun anIncompleteFormSaysWhatIsMissing() {
        harness.waitFor("the form") { harness.state is AccessState.Setup }

        compose.onNodeWithTag(TestTags.SAVE).performClick()

        compose.onNodeWithText("Enter your Cardmarket username.").assertIsDisplayed()
        compose.onNodeWithText("Enter your password.").assertIsDisplayed()
        assertNull(MemoryLoginVault.saved)
    }

    @Test
    fun lockingHidesCardmarketAndUnlockingReturnsToTheSamePage() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        AppHarness.onMain { harness.container.access.pageShown(FakeCardmarket.LOGIN_URL) }
        harness.runScript("window.marker = 'still here'")

        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Lock now").performClick()
        harness.waitFor("the lock") { harness.state is AccessState.Locked }
        compose.onNodeWithTag(TestTags.UNLOCK).performClick()

        harness.waitFor("Cardmarket again") { harness.state is AccessState.Open }
        harness.waitForWebView()
        assertEquals("the page wasn't reloaded", "\"still here\"", harness.runScript("window.marker"))
    }

    @Test
    fun lockingKeepsCardmarketsCookies() {
        harness.setUpAndOpen()
        AppHarness.onMain { CookieManager.getInstance().setCookie(FakeCardmarket.LOGIN_URL, "session=kept") }

        AppHarness.onMain { harness.container.access.lock() }
        harness.waitFor("the lock") { harness.state is AccessState.Locked }

        assertTrue(cookies().contains("session=kept"))
    }

    @Test
    fun forgettingAsksFirstThenEmptiesTheVaultAndTheCookies() {
        harness.setUpAndOpen()
        AppHarness.onMain { CookieManager.getInstance().setCookie(FakeCardmarket.LOGIN_URL, "session=gone") }
        AppHarness.onMain { harness.container.access.pageShown(FakeCardmarket.CODE_URL) }
        lateinit var activity: MainActivity
        harness.scenario.onActivity { activity = it }
        var before: Any? = null
        AppHarness.onMain { before = activity.webViews.current }

        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Forget my sign-in").performClick()
        compose.onNodeWithTag(TestTags.FORGET_DIALOG).assertIsDisplayed()
        compose.onNodeWithText("Forget").performClick()

        harness.waitFor("the empty form") { harness.state == AccessState.Setup(SetupKind.FIRST) }
        assertNull(MemoryLoginVault.saved)
        harness.waitFor("the cookies gone") {
            !CookieManager
                .getInstance()
                .getCookie(FakeCardmarket.LOGIN_URL)
                .orEmpty()
                .contains("session=gone")
        }
        harness.waitFor("the old web view gone") { activity.webViews.current !== before }

        // The next sign-in: a new web view, on the home page, not the page shown before Forget.
        AppHarness.onMain { harness.container.access.save(TEST_LOGIN) }
        harness.waitUntilHomeFailed()
        AppHarness.onMain { assertTrue(activity.webViews.current.let { it != null && it !== before }) }
        assertEquals(TestPocketApplication.TEST_HOME + "en/${TEST_GAME.slug}", harness.webViewUrl())
    }

    @Test
    fun aForgetThatCantDeleteEverythingSaysSoOnTheEmptyForm() {
        harness.setUpAndOpen()
        MemoryLoginVault.nextProblem = VaultProblem.FAILED

        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Forget my sign-in").performClick()
        compose.onNodeWithText("Forget").performClick()

        harness.waitFor("the empty form with the problem") {
            harness.state == AccessState.Setup(SetupKind.FIRST, problem = Problem.FORGET_INCOMPLETE)
        }
        compose.onNodeWithText("couldn't delete all of it", substring = true).assertIsDisplayed()
    }

    @Test
    fun backGoesToThePreviousPageThenAsksBeforeClosing() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        harness.pressBack()
        harness.waitFor("the previous page") { harness.webViewUrl() == FakeCardmarket.LOGIN_URL }

        // back through whatever history is left (the home page that failed may or may not be in it)
        var backs = 0
        while (!asksToClose() && backs++ < MAX_BACKS) harness.pressBack()
        compose.onNodeWithTag(TestTags.CLOSE_DIALOG).assertIsDisplayed()
    }

    private fun asksToClose(): Boolean {
        var asking = false
        harness.scenario.onActivity { asking = it.question.value == Question.CLOSE }
        return asking
    }

    private fun cookies(): String {
        var cookies = ""
        AppHarness.onMain { cookies = CookieManager.getInstance().getCookie(FakeCardmarket.LOGIN_URL).orEmpty() }
        return cookies
    }

    private companion object {
        const val MAX_BACKS = 3
    }
}
