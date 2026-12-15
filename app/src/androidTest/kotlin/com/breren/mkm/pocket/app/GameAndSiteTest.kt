/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:23:35.020383
+ Revised: 	2026/12/15 11:52:29.990536
*/

/*
 * The card game and the desktop site in the real activity, by real taps:
 * the picker comes first while no game was ever chosen, and the game chosen
 * is where Cardmarket opens; Settings changes it and opens the new game's
 * page; Cardmarket's own game chooser gives way to the chosen game's page;
 * with "Another game" the game picked on that chooser is remembered; the
 * bar's Desktop site switch lays Cardmarket's pages out at a desktop's
 * width, never changes the web view's user agent (Cloudflare's robot check
 * refuses a phone that claims to be a desktop) and is kept; the Settings
 * switch for pressing Log in is kept;
 * Back leaves the picker for Settings and Settings for Cardmarket; a lock
 * closes Settings;
 * Forget leaves both settings.
 */
package com.breren.mkm.pocket.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.browse.CardGames
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.workspace.Overlay
import com.breren.mkm.pocket.ui.workspace.Question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** The picker on first start: the app starts with no game chosen. */
@RunWith(AndroidJUnit4::class)
class FirstGameTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness(GameChoice.Unset) { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    @Test
    fun thePickerComesFirstAndTheGameChosenIsWhereCardmarketOpens() {
        compose.onNodeWithTag(TestTags.GAMES).assertIsDisplayed()

        compose.onNodeWithTag(TestTags.game("Digimon")).performScrollTo().performClick()

        compose.onNodeWithTag(TestTags.SETUP).assertIsDisplayed()
        assertEquals(GameChoice.Game(CardGames.bySlug("Digimon")!!), harness.settings().game)
        harness.setUpAndOpen()
        assertEquals(TestPocketApplication.TEST_HOME + "en/Digimon", (harness.state as AccessState.Open).url)
    }

    @Test
    fun backOnTheFirstPickerAsksBeforeClosing() {
        compose.onNodeWithTag(TestTags.GAMES).assertIsDisplayed()

        harness.pressBack()

        compose.onNodeWithTag(TestTags.CLOSE_DIALOG).assertIsDisplayed()
    }
}

/** Changing the game and the site once Cardmarket is open. */
@RunWith(AndroidJUnit4::class)
class GameAndSiteTest {
    private val compose = createEmptyComposeRule()
    private val harness = AppHarness { compose.waitForIdle() }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(compose).around(harness)

    @Test
    fun settingsChangesTheGameAndOpensItsPage() {
        harness.setUpAndOpen()
        assertEquals(TestPocketApplication.TEST_HOME + "en/${TEST_GAME.slug}", openUrl())

        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Settings and About").performClick()
        compose.onNodeWithTag(TestTags.SETTINGS_GAME).performClick()
        compose.onNodeWithTag(TestTags.game("Magic")).performScrollTo().performClick()

        harness.waitFor("Magic's page") { openUrl() == TestPocketApplication.TEST_HOME + "en/Magic" }
        compose.onNodeWithTag(TestTags.SETTINGS).assertIsDisplayed()
        compose.onNodeWithText("Magic: The Gathering").assertIsDisplayed()
        assertEquals(Overlay.SETTINGS, overlay())
    }

    @Test
    fun backLeavesThePickerForSettingsAndSettingsForCardmarket() {
        harness.setUpAndOpen()
        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Settings and About").performClick()
        compose.onNodeWithTag(TestTags.SETTINGS_GAME).performClick()

        harness.pressBack()
        harness.waitFor("Settings") { overlay() == Overlay.SETTINGS }
        harness.pressBack()

        harness.waitFor("Cardmarket") { overlay() == Overlay.NONE }
        compose.onNodeWithTag(TestTags.BROWSER_BAR).assertIsDisplayed()
    }

    @Test
    fun aLockClosesSettingsAndQuestionsSoTheLockScreenShows() {
        harness.setUpAndOpen()
        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Settings and About").performClick()

        harness.scenario.onActivity { it.question.value = Question.FORGET }
        AppHarness.onMain { harness.container.access.lock() }

        harness.waitFor("Settings closed") { overlay() == Overlay.NONE }
        compose.onNodeWithTag(TestTags.LOCKED).assertIsDisplayed()
        compose.onNodeWithTag(TestTags.FORGET_DIALOG).assertDoesNotExist()
    }

    @Test
    fun cardmarketsGameChooserGivesWayToTheChosenGame() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL.replace("www.cardmarket.com", "cardmarket.invalid"), PAGE)

        harness.runScript("location.href = '${TestPocketApplication.TEST_HOME}en'")

        harness.waitFor("the game's page instead") {
            harness.webViewUrl() == TestPocketApplication.TEST_HOME + "en/${TEST_GAME.slug}"
        }
    }

    @Test
    fun theGamePickedOnCardmarketsChooserIsRemembered() {
        AppHarness.onMain { harness.container.browserSettings.choose(GameChoice.AskCardmarket) }
        harness.setUpAndOpen()

        AppHarness.onMain {
            harness.bridge().pageShown(TestPocketApplication.TEST_HOME + "en")
            harness.bridge().pageShown(TestPocketApplication.TEST_HOME + "en/FleshAndBlood/Products")
        }

        assertEquals(GameChoice.Game(CardGames.bySlug("FleshAndBlood")!!), harness.settings().game)
    }

    @Test
    fun aGamePageThatFailedToLoadTeachesNoGame() {
        AppHarness.onMain { harness.container.browserSettings.choose(GameChoice.AskCardmarket) }
        harness.setUpAndOpen()

        AppHarness.onMain {
            harness.bridge().pageShown(TestPocketApplication.TEST_HOME + "en")
            // The error page of a load that failed: its address isn't the game the person chose.
            harness.bridge().pageProblem(Problem.NO_NETWORK)
            harness.bridge().pageShown(TestPocketApplication.TEST_HOME + "en/FleshAndBlood/Products")
        }

        assertEquals(GameChoice.AskCardmarket, harness.settings().game)
    }

    @Test
    fun theDesktopSiteSwitchWidensCardmarketsPagesKeepsTheAgentAndIsKept() {
        harness.setUpAndOpen()
        val mobile = userAgent()

        compose.onNodeWithTag(TestTags.DESKTOP).performClick()
        harness.waitFor("the desktop site") { harness.settings().view == SiteView.DESKTOP }
        harness.showPage(FakeCardmarket.LOGIN_URL, PHONE_PAGE)

        waitForWidth { it == DESKTOP_WIDTH }
        assertEquals(mobile, userAgent())
        assertEquals("desktop", preferences().getString("site_view", null))

        compose.onNodeWithTag(TestTags.DESKTOP).performClick()
        harness.waitFor("the phone site") { harness.settings().view == SiteView.MOBILE }
        harness.showPage(FakeCardmarket.LOGIN_URL, PHONE_PAGE)

        waitForWidth { it != DESKTOP_WIDTH }
        assertEquals(mobile, userAgent())
        assertEquals("mobile", preferences().getString("site_view", null))
    }

    @Test
    fun anotherSitesPageKeepsItsPhoneLayoutOnTheDesktopSite() {
        harness.setUpAndOpen()
        compose.onNodeWithTag(TestTags.DESKTOP).performClick()
        harness.waitFor("the desktop site") { harness.settings().view == SiteView.DESKTOP }

        harness.showPage(FakeCardmarket.OTHER_SITE_URL, PHONE_PAGE)

        // Give a wrongly widened page the time to lay out, then check it didn't.
        Thread.sleep(SETTLE_MILLIS)
        assertNotEquals(DESKTOP_WIDTH, harness.runScript("window.innerWidth"))
    }

    @Test
    fun thePressLogInSwitchIsKept() {
        harness.setUpAndOpen()
        assertTrue(harness.settings().pressLogIn)
        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Settings and About").performClick()

        compose.onNodeWithTag(TestTags.SETTINGS_PRESS).performScrollTo().performClick()

        harness.waitFor("pressing off") { !harness.settings().pressLogIn }
        assertFalse(preferences().getBoolean("press_log_in", true))
    }

    @Test
    fun forgetLeavesTheGameAndTheSite() {
        harness.setUpAndOpen()
        compose.onNodeWithTag(TestTags.DESKTOP).performClick()

        compose.onNodeWithTag(TestTags.MENU).performClick()
        compose.onNodeWithText("Forget my sign-in").performClick()
        compose.onNodeWithText("Forget").performClick()

        harness.waitFor("the empty form") { harness.state is AccessState.Setup }
        assertEquals(GameChoice.Game(TEST_GAME), harness.settings().game)
        assertEquals(SiteView.DESKTOP, harness.settings().view)
        assertTrue(preferences().contains("card_game"))
    }

    // Polled from the test thread: the page answers a script on the main thread, which waitFor would hold.
    private fun waitForWidth(matches: (String) -> Boolean) {
        val end = System.currentTimeMillis() + WIDTH_TIMEOUT_MILLIS
        var width = ""
        while (System.currentTimeMillis() < end) {
            width = harness.runScript("window.innerWidth")
            if (matches(width)) return
            Thread.sleep(POLL_MILLIS)
        }
        throw AssertionError("the page is $width wide")
    }

    private fun openUrl(): String? = (harness.state as? AccessState.Open)?.url

    private fun overlay(): Overlay {
        var overlay = Overlay.NONE
        harness.scenario.onActivity { overlay = it.overlay.value }
        return overlay
    }

    private fun userAgent(): String {
        var agent = ""
        harness.scenario.onActivity {
            agent =
                it.webViews.current
                    ?.view
                    ?.settings
                    ?.userAgentString
                    .orEmpty()
        }
        return agent
    }

    private fun preferences() = harness.app.getSharedPreferences("browser", Context.MODE_PRIVATE)

    private companion object {
        const val PAGE = "<html><body><p>A page.</p></body></html>"

        // A page that asks for the phone's width, as a site with a phone layout does.
        const val PHONE_PAGE =
            "<html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"></head>" +
                "<body><p>A page.</p></body></html>"
        const val DESKTOP_WIDTH = "1280"
        const val SETTLE_MILLIS = 1_500L
        const val WIDTH_TIMEOUT_MILLIS = 10_000L
        const val POLL_MILLIS = 200L
    }
}
