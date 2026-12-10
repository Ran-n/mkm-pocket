/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.694788
+ Revised: 	2026/12/10 16:53:57.346331
*/

/*
 * Every action of :ui's screens, dispatched: access actions to
 * AccessController, update actions to UpdateController (UpdateDispatch),
 * page and question changes to the activity's view state, the fill and
 * reload to the web view, the code to the clipboard, links to the browser.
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
import com.breren.mkm.pocket.model.update.UpdateController
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.update.UpdateActions
import com.breren.mkm.pocket.ui.workspace.Overlay
import com.breren.mkm.pocket.ui.workspace.PocketActions
import com.breren.mkm.pocket.ui.workspace.Question

/** [PocketActions] for the app; the update actions go to [UpdateDispatch]. */
class AppActions(
    private val activity: MainActivity,
    private val container: PocketContainer,
) : PocketActions,
    UpdateActions by UpdateDispatch(container.update) {
    private val access = container.access
    private val log = container.log.child("actions")

    override fun save(draft: CardmarketLogin) = access.save(draft)

    override fun cancelEdit() = access.cancelEdit()

    override fun unlock() = access.unlock()

    override fun fillSignIn() {
        val browser = activity.webViews.current ?: return
        browser.filler.fill(browser.view, browser.view.url.orEmpty())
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
        activity.webViews.renew()
        access.forget()
    }

    override fun showAbout() {
        activity.overlay.value = Overlay.ABOUT
    }

    override fun readLicense() {
        activity.overlay.value = Overlay.LICENSE
    }

    override fun back() {
        activity.overlay.value = if (activity.overlay.value == Overlay.LICENSE) Overlay.ABOUT else Overlay.NONE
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

private const val MILLIS = 1_000L
