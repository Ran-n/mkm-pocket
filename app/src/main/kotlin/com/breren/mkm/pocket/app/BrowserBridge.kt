/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.815874
+ Revised: 	2026/12/14 23:00:39.419844
*/

/*
 * Connects Cardmarket's web view to the model: pages and load problems from
 * CardmarketWebViewClient go to AccessController, mail and phone links to
 * the phone. Cardmarket's game chooser gives way to the chosen game's page,
 * a game picked on that chooser is remembered (while the app lets
 * Cardmarket ask), and whether the page asks for a code is kept for the
 * bar's Enter code. Also hosts the web view in Compose (BrowserView), on the
 * phone or desktop site as set. One web view lives as long as the window
 * (WebViewHolder.kt): a lock only hides it, so unlocking returns to the
 * same page as it was; it is replaced when its renderer dies or once Forget
 * has signed out.
 */
package com.breren.mkm.pocket.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.breren.mkm.pocket.model.access.AccessController
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.browse.BrowserSettingsController
import com.breren.mkm.pocket.model.browse.CardmarketPages
import com.breren.mkm.pocket.model.browse.GameRedirect
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.platform.browse.BrowserEvents
import com.breren.mkm.pocket.platform.browse.CodeField
import com.breren.mkm.pocket.ui.R

/** The web view's events, dispatched to the model and the system. */
class BrowserBridge(
    private val activity: MainActivity,
    private val container: PocketContainer,
    private val renewWebView: () -> Unit,
) : BrowserEvents {
    private val access: AccessController = container.access
    private val settings: BrowserSettingsController = container.browserSettings
    private val pages: CardmarketPages = container.pages
    private val log: Logger = container.log.child("browser")
    private var lastShown: String? = null
    private var loadFailed = false
    private val redirect = GameRedirect(pages, { settings.settings.value.game }, log)

    /** How far the page has loaded (100: done); the browser slot draws a bar below 100. */
    var progress by mutableIntStateOf(DONE)
        private set

    /** Whether the page shown asks for an authenticator code (the bar then offers Enter code). */
    var codeAsked by mutableStateOf(false)
        private set

    // A load that failed teaches no game: its problem comes before its error page finishes.
    override fun pageShown(url: String) {
        if (!loadFailed) {
            pages.learnedGame(lastShown, url)?.let(settings::learned)
            lastShown = url
        }
        loadFailed = false
        redirect.pageShown()
        access.pageShown(url)
    }

    override fun pageInstead(url: String): String? = redirect.instead(url)

    override fun codeField(field: CodeField) {
        codeAsked = field == CodeField.ASKED
    }

    override fun pageProgress(percent: Int) {
        progress = percent
    }

    // A load that fails may never report 100: the bar goes with the problem card.
    override fun pageProblem(problem: Problem) {
        loadFailed = true
        progress = DONE
        access.pageProblem(problem)
    }

    /** A new web view replaces the dead one, behind the problem screen; Try again loads the page in it. */
    override fun rendererGone() {
        codeAsked = false
        progress = DONE
        // The problem first: the new web view's slot, rebuilt by the renewal, must see it to wait for Try again.
        access.pageProblem(Problem.APP_FAILURE)
        renewWebView()
    }

    override fun openOutside(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (error: ActivityNotFoundException) {
            log.warn("no_app_for_link", "scheme" to url.toUri().scheme, "error" to error::class.simpleName)
            Toast.makeText(activity, R.string.link_no_app, Toast.LENGTH_LONG).show()
        }
    }
}

/** The page to show ([open]'s) and the site to show it as. */
class PageView(
    val open: AccessState.Open,
    val site: SiteView,
    val lastPage: String?,
)

/** Cardmarket's web view, loading [page]'s address when it shows another one, as the site it is set to. */
@Composable
fun BrowserView(
    modifier: Modifier,
    page: PageView,
    holder: WebViewHolder,
    progress: () -> Int,
) {
    Box(modifier = modifier) {
        WebViewSlot(Modifier.fillMaxSize(), page, holder)
        val percent = progress()
        if (percent < DONE) {
            // Spoken by TalkBack, which otherwise says nothing while a page loads.
            val loading = stringResource(R.string.page_loading)
            LinearProgressIndicator(
                progress = { percent / DONE.toFloat() },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .semantics { contentDescription = loading },
            )
        }
    }
}

@Composable
private fun WebViewSlot(
    modifier: Modifier,
    page: PageView,
    holder: WebViewHolder,
) {
    key(holder.generation) {
        val browser = holder.obtain()
        // Before the load below, so a new web view (first one, or after its renderer died) loads as set.
        LaunchedEffect(browser, page.site) {
            if (browser.show(page.site) && browser.view.url != null) browser.view.reload()
        }
        LaunchedEffect(browser, page.open.visit) {
            // A new web view behind a problem (its renderer died) waits for Try again: a page that kills the
            // renderer would otherwise crash it again and again. Then, or after the window was made again, it goes
            // back to the page last shown.
            if (browser.view.url == null && page.open.problem != null) return@LaunchedEffect
            val target = if (browser.view.url == null) page.lastPage ?: page.open.url else page.open.url
            if (browser.view.url != target) browser.view.loadUrl(target)
        }
        AndroidView(
            factory = {
                // The same view comes back after a lock: take it out of the slot it was in before.
                (browser.view.parent as? ViewGroup)?.removeView(browser.view)
                browser.view
            },
            modifier = modifier,
        )
    }
}

private const val DONE = 100
