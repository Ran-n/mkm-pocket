/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.777619
+ Revised: 	2026/12/10 13:59:09.777619
*/

/*
 * The web view's stored data as the model's BrowserData. Clearing it (only
 * when the person chooses Forget) removes every cookie, so Cardmarket's
 * session ends on this phone, and everything else pages left behind: web
 * storage (localStorage, IndexedDB) and the HTTP cache.
 */
package com.breren.mkm.pocket.platform.browse

import android.content.Context
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.BrowserData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** [BrowserData] in Android's web view stores. */
class WebViewBrowserData(
    private val context: Context,
    private val log: Logger,
) : BrowserData {
    override suspend fun clear() =
        withContext(Dispatchers.Main) {
            val manager = CookieManager.getInstance()
            suspendCancellableCoroutine { continuation -> manager.removeAllCookies { continuation.resume(Unit) } }
            WebStorage.getInstance().deleteAllData()
            clearCache()
            withContext(Dispatchers.IO) { manager.flush() }
            log.info("browser_data_cleared")
        }

    // The HTTP cache is the app's, not one web view's: a short-lived hidden view clears it. It shares the
    // renderer with the visible one, so it must answer a renderer's death too, or Android kills the app.
    private fun clearCache() {
        val cleaner =
            WebView(context).apply {
                webViewClient =
                    object : WebViewClient() {
                        override fun onRenderProcessGone(
                            view: WebView,
                            detail: RenderProcessGoneDetail,
                        ): Boolean {
                            log.error("renderer_gone", null, "crashed" to detail.didCrash())
                            return true
                        }
                    }
            }
        cleaner.clearCache(true)
        cleaner.destroy()
    }
}
