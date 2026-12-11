/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.420606
+ Revised: 	2026/12/11 15:23:53.444663
*/

/*
 * The web view's rules (LinkPolicy in the model decides): https pages open
 * inside, mail and phone links go to the phone, `javascript:`/`file:`/
 * `intent:`/plain http open nowhere. A certificate error is never skipped.
 * Main-frame load failures become the model's problems (no network, site
 * down, certificate). Each finished Cardmarket page gets the saved login
 * filled in (LoginFiller), and so does a page that changes its address
 * without a load. Cardmarket's own first page, which asks for a game, is
 * replaced by the chosen game's (BrowserEvents.pageInstead). Events go to
 * the app through BrowserEvents (dispatched to AccessController by app/BrowserBridge.kt).
 */
package com.breren.mkm.pocket.platform.browse

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.browse.LinkPolicy
import com.breren.mkm.pocket.model.browse.LinkTarget
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.platform.network.NetworkStatus

/** What the web view tells the app. */
interface BrowserEvents {
    /** A page finished loading. */
    fun pageShown(url: String)

    /** The page to open instead of [url] (Cardmarket's game chooser, when a game is chosen), or null. */
    fun pageInstead(url: String): String?

    /** Whether the page shown asks for an authenticator code. */
    fun codeField(field: CodeField)

    /** How far the page has loaded, 0 to 100 (100: done). */
    fun pageProgress(percent: Int)

    /** A mail or phone link: hand it to the phone. */
    fun openOutside(url: String)

    /** The page couldn't load. */
    fun pageProblem(problem: Problem)

    /** The web view's renderer died; the view can't be used again and must be replaced. */
    fun rendererGone()
}

/** Applies the rules to one web view. */
class CardmarketWebViewClient(
    private val events: BrowserEvents,
    private val filler: LoginFiller,
    private val network: NetworkStatus,
    private val log: Logger,
) : WebViewClient() {
    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        if (!request.isForMainFrame) return false
        val url = request.url.toString()
        return when (LinkPolicy.target(url)) {
            LinkTarget.INSIDE ->
                events.pageInstead(url)?.let { instead -> true.also { view.loadUrl(instead) } }
                    ?: false
            LinkTarget.OUTSIDE -> true.also { events.openOutside(url) }
            LinkTarget.BLOCKED -> true.also { log.warn("link_blocked", "scheme" to request.url.scheme) }
        }
    }

    override fun onPageStarted(
        view: WebView,
        url: String,
        favicon: Bitmap?,
    ) {
        filler.stop()
        // Loads shouldOverrideUrlLoading never sees (a form POST, a load the app starts) get the same link rules
        // (not the chooser's replacement: the app only ever starts the game's own page).
        if (LinkPolicy.target(url) != LinkTarget.INSIDE) {
            view.stopLoading()
            log.warn("load_blocked", "scheme" to url.substringBefore(':', "").take(MAX_SCHEME))
        }
    }

    override fun onPageFinished(
        view: WebView,
        url: String,
    ) {
        if (LinkPolicy.target(url) != LinkTarget.INSIDE) return
        // Written now, not when Android gets to it: a process killed in the background keeps the sign-in.
        CookieManager.getInstance().flush()
        events.pageShown(url)
        filler.fill(view, url)
    }

    // A page that swaps its content and address without loading (a sign-in step drawn by script) is filled too.
    override fun doUpdateVisitedHistory(
        view: WebView,
        url: String,
        isReload: Boolean, // flag-ok: WebViewClient's own signature
    ) {
        if (view.progress != DONE || LinkPolicy.target(url) != LinkTarget.INSIDE) return
        // The new address is the page to come back to, as after a load.
        events.pageShown(url)
        filler.fill(view, url)
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError,
    ) {
        // Any frame's bad certificate covers the page with the problem: the callback doesn't say which frame,
        // and showing a page with a refused part is worse than asking to try again.
        handler.cancel()
        log.warn("certificate_refused", "primary_error" to error.primaryError)
        events.pageProblem(Problem.CERTIFICATE)
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError,
    ) {
        if (!request.isForMainFrame) return
        val problem = WebErrors.problemOf(error.errorCode, network)
        log.warn("page_failed", "code" to error.errorCode, "problem" to problem)
        events.pageProblem(problem)
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse,
    ) {
        if (!request.isForMainFrame || errorResponse.statusCode < SERVER_ERROR) return
        // Cardmarket answers its own error pages with text and links back; the page stays, the log keeps it.
        log.warn("page_server_error", "status" to errorResponse.statusCode)
    }

    // Without this the system kills the whole app with the renderer (the default answer is false).
    override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail,
    ): Boolean {
        log.error("renderer_gone", null, "crashed" to detail.didCrash())
        filler.stop()
        events.rendererGone()
        return true
    }

    private companion object {
        const val SERVER_ERROR = 500
        const val DONE = 100
        const val MAX_SCHEME = 16
    }
}

/** The web view's error codes as the model's problems. */
object WebErrors {
    fun problemOf(
        errorCode: Int,
        network: NetworkStatus,
    ): Problem =
        when {
            errorCode == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> Problem.CERTIFICATE
            network.isOnline() -> Problem.SITE_DOWN
            else -> Problem.NO_NETWORK
        }
}
