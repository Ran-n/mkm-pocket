/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.815874
+ Revised: 	2026/12/11 12:34:23.655607
*/

/*
 * Connects Cardmarket's web view to the model: pages and load problems from
 * CardmarketWebViewClient go to AccessController, mail and phone links to
 * the phone. Cardmarket's game chooser gives way to the chosen game's page,
 * a game picked on that chooser is remembered (while the app lets
 * Cardmarket ask), and whether the page asks for a code is kept for the
 * bar's Enter code. Also hosts the web view in Compose (BrowserView), on the
 * phone or desktop site as set. One web view
 * lives as long as the window: a lock only hides it, so unlocking returns to
 * the same page as it was; it is replaced only when its renderer dies.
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.breren.mkm.pocket.model.access.AccessController
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.browse.BrowserSettingsController
import com.breren.mkm.pocket.model.browse.CardmarketPages
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.platform.browse.BrowserEvents
import com.breren.mkm.pocket.platform.browse.BrowserHost
import com.breren.mkm.pocket.platform.browse.CardmarketBrowser
import com.breren.mkm.pocket.platform.browse.CardmarketWebViewFactory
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

    /** How far the page has loaded (100: done); the browser slot draws a bar below 100. */
    var progress by mutableIntStateOf(DONE)
        private set

    /** Whether the page shown asks for an authenticator code (the bar then offers Enter code). */
    var codeAsked by mutableStateOf(false)
        private set

    override fun pageShown(url: String) {
        pages.learnedGame(lastShown, url)?.let(settings::learned)
        lastShown = url
        access.pageShown(url)
    }

    override fun pageInstead(url: String): String? = pages.replacement(url, settings.settings.value.game)

    override fun codeField(field: CodeField) {
        codeAsked = field == CodeField.ASKED
    }

    override fun pageProgress(percent: Int) {
        progress = percent
    }

    // A load that fails may never report 100: the bar goes with the problem card.
    override fun pageProblem(problem: Problem) {
        progress = DONE
        access.pageProblem(problem)
    }

    /** A new web view replaces the dead one, behind the problem screen; Try again loads the page in it. */
    override fun rendererGone() {
        renewWebView()
        access.pageProblem(Problem.APP_FAILURE)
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

/** The window's web view, made on first use and again when [renew] is called (its renderer died). */
class WebViewHolder(
    private val activity: MainActivity,
    private val factory: CardmarketWebViewFactory,
    private val host: BrowserHost,
) {
    private var browser: CardmarketBrowser? = null

    /** Changes when the web view is replaced, so its slot is rebuilt. */
    var generation by mutableIntStateOf(0)
        private set

    /** The web view, if one was made. */
    val current: CardmarketBrowser?
        get() = browser

    /** The web view, made now if there is none. */
    fun obtain(): CardmarketBrowser = browser ?: factory.create(activity, host).also { browser = it }

    /** Drops the dead web view; the next [obtain] makes a new one. */
    fun renew() {
        destroy()
        generation++
    }

    /** Destroys the web view (the window is going away). */
    fun destroy() {
        browser?.let {
            it.filler.stop()
            it.view.stopLoading()
            it.view.destroy()
        }
        browser = null
    }
}

/** The page to show ([open]'s) and the site to show it as. */
class PageView(
    val open: AccessState.Open,
    val site: SiteView,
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
        WebViewSlot(Modifier.fillMaxSize(), page.open, page.site, holder)
        val percent = progress()
        if (percent < DONE) {
            LinearProgressIndicator(
                progress = { percent / DONE.toFloat() },
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun WebViewSlot(
    modifier: Modifier,
    open: AccessState.Open,
    site: SiteView,
    holder: WebViewHolder,
) {
    key(holder.generation) {
        val browser = holder.obtain()
        // Before the load below, so a new web view (first one, or after its renderer died) loads as set.
        LaunchedEffect(browser, site) {
            if (browser.show(site) && browser.view.url != null) browser.view.reload()
        }
        LaunchedEffect(browser, open.visit) {
            if (browser.view.url != open.url) browser.view.loadUrl(open.url)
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
