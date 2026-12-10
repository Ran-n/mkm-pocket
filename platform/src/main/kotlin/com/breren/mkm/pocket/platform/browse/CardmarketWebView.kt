/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.339857
+ Revised: 	2026/12/10 16:53:58.240914
*/

/*
 * Makes the web view Cardmarket opens in: JavaScript and web storage on
 * (the site needs them), cookies kept between runs, third-party ones
 * included as in a browser (Cloudflare's checks and payment pages use
 * them); file and content access, mixed content, extra windows, location
 * and remote debugging off; no JavaScript bridge, so a page can never call
 * into the app or read the login (LoginFiller only writes into fields).
 * File upload goes to the app's picker (FileChooser), downloads to the
 * system's download manager (WebDownloads). The navigation rules are
 * CardmarketWebViewClient's.
 */
package com.breren.mkm.pocket.platform.browse

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.platform.network.NetworkStatus

/** Opens the system file picker for an upload field; the app owns the activity result. */
fun interface FileChooser {
    /** Shows the picker for [request]; [onChosen] gets the files, or null when the person cancels. */
    fun choose(
        request: FileRequest,
        onChosen: (Array<Uri>?) -> Unit,
    )
}

/** What a web view needs from the app. */
class BrowserHost(
    val events: BrowserEvents,
    val fileChooser: FileChooser,
    val fillSource: FillSource,
    val network: NetworkStatus,
)

/** A web view and the filler that runs in it (stopped when the view goes away). */
class CardmarketBrowser(
    val view: WebView,
    val filler: LoginFiller,
)

/** Builds web views for Cardmarket. */
class CardmarketWebViewFactory(
    private val downloads: WebDownloads,
    private val log: Logger,
) {
    /** A web view under the app's rules. */
    fun create(
        context: Context,
        host: BrowserHost,
    ): CardmarketBrowser {
        val filler = LoginFiller(host.fillSource, log.child("fill"))
        val view =
            WebView(context).apply {
                configure(settings)
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = CardmarketWebViewClient(host.events, filler, host.network, log)
                webChromeClient = BrowserChromeClient(host.fileChooser, host.events)
                setDownloadListener { url, userAgent, disposition, mimeType, _ ->
                    downloads.start(WebDownload(url, userAgent, disposition, mimeType))
                }
            }
        return CardmarketBrowser(view, filler)
    }

    @SuppressLint("SetJavaScriptEnabled") // Cardmarket's pages need JavaScript; no bridge is added
    private fun configure(settings: WebSettings) {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.setSupportMultipleWindows(false)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setGeolocationEnabled(false)
    }
}

/** Hands `<input type=file>` to the app's picker, and the loading progress to the bar. */
private class BrowserChromeClient(
    private val chooser: FileChooser,
    private val events: BrowserEvents,
) : WebChromeClient() {
    override fun onProgressChanged(
        view: WebView,
        newProgress: Int,
    ) = events.pageProgress(newProgress)

    override fun onShowFileChooser(
        webView: WebView,
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams,
    ): Boolean {
        val types =
            AcceptTypes.mimeTypes(fileChooserParams.acceptTypes.orEmpty().toList()) {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(it)
            }
        val multiple = fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE
        val request = FileRequest(types, if (multiple) FileCount.MANY else FileCount.ONE)
        chooser.choose(request) { filePathCallback.onReceiveValue(it) }
        return true
    }
}
