/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 13:32:53.034723
+ Revised: 	2026/12/11 19:06:45.220438
*/

/*
 * The window's one web view (BrowserBridge.kt hosts it in Compose): made on
 * first use, kept while the window lives (a lock only hides it), and
 * replaced when its renderer died or once Forget has signed out.
 */
package com.breren.mkm.pocket.app

import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.breren.mkm.pocket.platform.browse.BrowserHost
import com.breren.mkm.pocket.platform.browse.CardmarketBrowser
import com.breren.mkm.pocket.platform.browse.CardmarketWebViewFactory

/** The window's web view, made on first use and again after [renew] (its renderer died, or Forget signed out). */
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

    /** Drops the web view (dead, or the signed-out session's); the next [obtain] makes a new one. */
    fun renew() {
        destroy()
        generation++
    }

    /** Destroys the web view (the window is going away). */
    fun destroy() {
        browser?.let {
            it.filler.stop()
            it.view.stopLoading()
            // Out of the window first, as Android asks before a web view is destroyed.
            (it.view.parent as? ViewGroup)?.removeView(it.view)
            it.view.destroy()
        }
        browser = null
    }
}
