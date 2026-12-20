/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:03.222165
+ Revised: 	2026/12/19 23:56:51.541942
*/

/*
 * Rendered screens (the login form, the lock, the bar over Cardmarket, the
 * game picker, Settings with About), light and dark, English and Spanish, compared with the
 * reviewed baselines in androidTest/assets/screenshots (made on the
 * 1080x2400, 420 dpi API 34 emulator; docs/development.md, "Screenshots").
 * The login form can't be captured in the real activity (FLAG_SECURE blanks
 * it), so each screen is drawn alone in the test activity, with the phone's language and
 * dark setting replaced. A missing baseline fails, and each capture is
 * written to the test outputs (build/outputs/connected_android_test_additional_output)
 * for review. The comparison is in ScreenshotBaselines.kt, the looks in Look.kt.
 */
package com.breren.mkm.pocket.app

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.breren.mkm.pocket.model.about.AboutInfo
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.access.SetupKind
import com.breren.mkm.pocket.model.browse.BrowserSettings
import com.breren.mkm.pocket.model.browse.CardGames
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.model.update.BuildKind
import com.breren.mkm.pocket.model.update.ReleaseTarget
import com.breren.mkm.pocket.model.update.UpdateSettings
import com.breren.mkm.pocket.model.update.UpdateStatus
import com.breren.mkm.pocket.model.update.UpdateView
import com.breren.mkm.pocket.model.update.Version
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.FieldProblem
import com.breren.mkm.pocket.ui.lock.LockedScreen
import com.breren.mkm.pocket.ui.settings.GamePickerScreen
import com.breren.mkm.pocket.ui.settings.SettingsScreen
import com.breren.mkm.pocket.ui.settings.SettingsView
import com.breren.mkm.pocket.ui.setup.SetupScreen
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.workspace.BarView
import com.breren.mkm.pocket.ui.workspace.BrowserBar
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun setup() = everyLook("setup") { SetupScreen(AccessState.Setup(SetupKind.FIRST), NoActions) }

    /** Every field's problem at once; the key's line under it. */
    @Test
    fun setupProblems() =
        everyLook("setup-problems") {
            val draft = CardmarketLogin("buyer@example.org", "", "nope 1", "not an address")
            val problems =
                listOf(
                    FieldProblem.USERNAME_IS_EMAIL,
                    FieldProblem.PASSWORD_EMPTY,
                    FieldProblem.SECRET_NOT_BASE32,
                    FieldProblem.EMAIL_INVALID,
                )
            SetupScreen(AccessState.Setup(SetupKind.FIRST, draft, problems), NoActions)
        }

    /** Entering the login again after Android invalidated the key: the reason on top, no button of its own. */
    @Test
    fun setupReenter() =
        everyLook("setup-reenter") {
            SetupScreen(AccessState.Setup(SetupKind.REENTER, problem = Problem.KEY_INVALIDATED), NoActions)
        }

    /** After a Forget that couldn't delete everything: a note, no button (saving is the remedy). */
    @Test
    fun setupForgetIncomplete() =
        everyLook("setup-forget-incomplete") {
            SetupScreen(AccessState.Setup(SetupKind.FIRST, problem = Problem.FORGET_INCOMPLETE), NoActions)
        }

    @Test
    fun locked() = everyLook("locked") { LockedScreen(null, NoActions) }

    @Test
    fun lockedCancelled() = everyLook("locked-cancelled") { LockedScreen(Problem.CANCELLED, NoActions) }

    /** The bar over Cardmarket on an ordinary page: the Desktop site switch off, and the menu. */
    @Test
    fun browserBar() =
        everyLook("browser-bar", node = TestTags.BROWSER_BAR) {
            Column { BrowserBar(BarView(true, false, SiteView.MOBILE), NoActions) }
        }

    /** The bar on Cardmarket's code step, the desktop site on: Enter code shows. */
    @Test
    fun browserBarCode() =
        everyLook("browser-bar-code", node = TestTags.BROWSER_BAR) {
            Column { BrowserBar(BarView(true, true, SiteView.DESKTOP), NoActions) }
        }

    /** The game picker on first start (no Back), from its top. */
    @Test
    fun games() = everyLook("games") { GamePickerScreen(GameChoice.Unset, NoActions, onBack = null) }

    /** The picker from Settings, scrolled to its end: the chosen game marked, Another game and its help. */
    @Test
    fun gamesChosen() =
        everyLook("games-chosen", beforeCapture = { swipeToEnd(TestTags.GAMES) }) {
            GamePickerScreen(GameChoice.Game(CardGames.KNOWN.last()), NoActions) {}
        }

    /** Settings from its top: the card game, the desktop site, then About's title and build. */
    @Test
    fun settings() = everyLook("settings") { SettingsLook() }

    /** Settings scrolled to its end, so About's last links and Updates are in a baseline too. */
    @Test
    fun settingsBottom() =
        everyLook("settings-bottom", beforeCapture = {
            swipeToEnd(TestTags.SETTINGS)
        }) { SettingsLook() }

    @Composable
    private fun SettingsLook() {
        val build = BuildKind.Release(ReleaseTarget.ANDROID_UNIVERSAL)
        val update = UpdateView(build, Version.parse(VERSION)!!, UpdateStatus.NotChecked, UpdateSettings())
        val settings = BrowserSettings(GameChoice.Game(CardGames.bySlug("OnePiece")!!), SiteView.MOBILE)
        SettingsScreen(
            SettingsView(settings, AboutInfo(VERSION, BUILD, build), update),
            NoActions,
            NoActions,
            NoActions,
        )
    }

    /**
     * Draws [screen] in each language and scheme, one after another, and compares each with its baseline.
     * [beforeCapture] runs in each look first (for example a scroll); [node] captures only the node with that tag.
     */
    private fun everyLook(
        name: String,
        beforeCapture: () -> Unit = {},
        node: String? = null,
        screen: @Composable () -> Unit,
    ) {
        var look by mutableStateOf(LOOKS.first())
        compose.setContent { InLook(look, screen) }
        val failures =
            LOOKS.mapNotNull { next ->
                look = next
                compose.waitForIdle()
                beforeCapture()
                val file = "$name-${next.language}-${if (next.dark) "dark" else "light"}.png"
                val shot = node?.let(compose::onNodeWithTag) ?: compose.onRoot()
                checkBaseline(file, shot.captureToImage().asAndroidBitmap())
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** Swipes the scroll container up until it stops; each swipe is clamped at the end, so extras are harmless. */
    private fun swipeToEnd(tag: String) {
        repeat(SWIPES_TO_END) {
            compose.onNodeWithTag(tag).performTouchInput { swipeUp() }
            compose.waitForIdle()
        }
    }

    private companion object {
        const val VERSION = "1.0.0"
        const val BUILD = 10_000L
        const val SWIPES_TO_END = 8
    }
}
