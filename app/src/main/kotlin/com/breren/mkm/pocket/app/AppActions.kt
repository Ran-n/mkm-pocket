/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.694788
+ Revised: 	2026/12/15 10:16:43.050390
*/

/*
 * Every action of :ui's screens, dispatched: access actions to
 * AccessController, update actions to UpdateController (UpdateDispatch),
 * the card game, desktop site and pressing Log in to
 * BrowserSettingsController (a new game opens its page), page and question
 * changes to the activity's view state, the fill, the code and reload to
 * the web view, the code to the clipboard on request, links to the browser.
 * Saving a sign-in or asking for the fill lets the next form be pressed
 * again (SignInPresses).
 */
package com.breren.mkm.pocket.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.widget.Toast
import androidx.core.net.toUri
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.update.UpdateController
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.settings.SettingsActions
import com.breren.mkm.pocket.ui.update.UpdateActions
import com.breren.mkm.pocket.ui.workspace.Overlay
import com.breren.mkm.pocket.ui.workspace.PocketActions
import com.breren.mkm.pocket.ui.workspace.Question

/** [PocketActions] for the app; the update actions go to [UpdateDispatch], the settings to [SettingsDispatch]. */
class AppActions(
    private val activity: MainActivity,
    private val container: PocketContainer,
) : PocketActions,
    UpdateActions by UpdateDispatch(container.update),
    SettingsActions by SettingsDispatch(activity, container) {
    private val access = container.access
    private val log = container.log.child("actions")

    // A saved sign-in (a corrected password, say) gets its press on the next form.
    override fun save(draft: CardmarketLogin) {
        container.signInPresses.allowAgain()
        access.save(draft)
    }

    override fun cancelEdit() = access.cancelEdit()

    override fun unlock() = access.unlock()

    override fun fillSignIn() {
        val browser = activity.webViews.current ?: return
        browser.filler.fillAsked(browser.view, browser.view.url.orEmpty())
    }

    override fun enterCode() {
        val browser = activity.webViews.current ?: return
        browser.filler.enterCode(browser.view) { entered ->
            if (!entered) Toast.makeText(activity, R.string.code_no_field, Toast.LENGTH_LONG).show()
        }
    }

    // Marked sensitive so Android 13 and up hide it in the clipboard preview; cleared once it expired, if the
    // clipboard still holds it (Android 10 and up let only the app in front read it, so it's left alone otherwise).
    override fun copyCode() {
        val code = access.login?.let(container.loginFill::code) ?: return
        val clip = ClipData.newPlainText(activity.getString(R.string.menu_copy_code), code.digits)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        val clipboard = activity.applicationContext.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(clip)
        Handler(Looper.getMainLooper()).postDelayed(
            {
                if (clipboard.primaryClip
                        ?.getItemAt(0)
                        ?.text
                        ?.toString() == code.digits
                ) {
                    clipboard.clearPrimaryClip()
                }
            },
            (code.secondsLeft + 1) * MILLIS,
        )
        Toast.makeText(activity, R.string.code_copied, Toast.LENGTH_SHORT).show()
        log.info("code_copied")
    }

    override fun reload() {
        access.reload()
        activity.webViews.current
            ?.view
            ?.reload()
    }

    override fun editLogin() = access.editLogin()

    override fun lock() = access.lock()

    override fun askToForget() {
        activity.question.value = Question.FORGET
    }

    override fun confirmForget() {
        activity.question.value = Question.NONE
        access.forget()
    }

    override fun showSettings() {
        activity.overlay.value = Overlay.SETTINGS
    }

    override fun readLicense() {
        activity.overlay.value = Overlay.LICENSE
    }

    override fun back() {
        activity.overlay.value = activity.overlay.value.back()
    }

    override fun openLink(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (error: ActivityNotFoundException) {
            log.warn("no_app_for_link", "error" to error::class.simpleName)
            Toast.makeText(activity, R.string.link_no_app, Toast.LENGTH_LONG).show()
        }
    }

    // Closing locks: opening the app again (the process may still live) asks to unlock.
    override fun confirmClose() {
        activity.question.value = Question.NONE
        access.lock()
        activity.finish()
    }

    override fun dismissQuestion() {
        activity.question.value = Question.NONE
    }
}

/** Settings' and the bar's site actions, to BrowserSettingsController and the activity's pages. */
class SettingsDispatch(
    private val activity: MainActivity,
    container: PocketContainer,
) : SettingsActions {
    private val access = container.access
    private val settings = container.browserSettings

    override fun desktopSite() = settings.desktopSite()

    override fun mobileSite() = settings.mobileSite()

    override fun pressLogIn() = settings.pressLogIn()

    override fun leaveLogInToMe() = settings.leaveLogInToMe()

    // Chosen from Settings: back to Settings. Either way Cardmarket opens the game's page.
    override fun chooseGame(choice: GameChoice) {
        settings.choose(choice)
        if (activity.overlay.value == Overlay.GAMES) activity.overlay.value = Overlay.SETTINGS
        access.goHome()
    }

    override fun changeGame() {
        activity.overlay.value = Overlay.GAMES
    }
}

/** The update banner's and About's update actions, to [UpdateController]. */
class UpdateDispatch(
    private val update: UpdateController,
) : UpdateActions {
    override fun update() = update.update()

    override fun cancel() = update.cancel()

    override fun skip() = update.skip()

    override fun hideBanner() = update.hideBanner()

    override fun checkNow() = update.checkNow()

    override fun stopSkipping() = update.stopSkipping()

    override fun checkAutomatically() = update.checkAutomatically()

    override fun checkOnlyByHand() = update.checkOnlyByHand()
}

/** The page Back returns to from this one. */
fun Overlay.back(): Overlay =
    when (this) {
        Overlay.LICENSE, Overlay.GAMES -> Overlay.SETTINGS
        Overlay.SETTINGS, Overlay.NONE -> Overlay.NONE
    }

private const val MILLIS = 1_000L
