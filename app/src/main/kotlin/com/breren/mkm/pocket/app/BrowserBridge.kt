/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.815874
+ Revised: 	2026/12/10 16:53:57.376329
*/

/*
 * Connects Cardmarket's web view to the model: pages and load problems from
 * CardmarketWebViewClient go to AccessController, mail and phone links to
 * the phone. Also hosts the web view in Compose (BrowserView). One web view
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.breren.mkm.pocket.model.access.AccessController
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.platform.browse.BrowserEvents
import com.breren.mkm.pocket.platform.browse.BrowserHost
import com.breren.mkm.pocket.platform.browse.CardmarketBrowser
import com.breren.mkm.pocket.platform.browse.CardmarketWebViewFactory
import com.breren.mkm.pocket.ui.R

/** The web view's events, dispatched to the model and the system. */
class BrowserBridge(
    private val activity: MainActivity,
    private val access: AccessController,
    private val log: Logger,
    private val renewWebView: () -> Unit,
) : BrowserEvents {
    /** How far the page has loaded (100: done); the browser slot draws a bar below 100. */
    var progress by mutableIntStateOf(DONE)
        private set

    override fun pageShown(url: String) = access.pageShown(url)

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

/** Cardmarket's web view, loading [open]'s page when it shows another one. */
@Composable
fun BrowserView(
    modifier: Modifier,
    open: AccessState.Open,
    holder: WebViewHolder,
    progress: () -> Int,
) {
    Box(modifier = modifier) {
        WebViewSlot(Modifier.fillMaxSize(), open, holder)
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
    holder: WebViewHolder,
) {
    key(holder.generation) {
        val browser = holder.obtain()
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
