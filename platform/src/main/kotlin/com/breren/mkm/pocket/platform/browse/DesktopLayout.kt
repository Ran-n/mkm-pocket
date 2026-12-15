/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:13:14.260939
+ Revised: 	2026/12/15 10:13:14.260939
*/

/*
 * Cardmarket's desktop site without a disguise: the web view keeps its own
 * user agent and client hints (Cloudflare's robot check never lets a phone
 * through that claims to be a desktop: its scripts still see the phone),
 * and only the page's layout width changes. A script run at the start of
 * every Cardmarket page sets the page's viewport to 1280 pixels wide, the
 * width a desktop browser lays the site out at, and the web view fits that
 * page to the screen, with zoom. Only Cardmarket's own pages get it; a
 * payment page keeps its phone layout.
 *
 * Web views without document-start scripts (older than about 2021) get
 * only the wide viewport: a page that asks for the device's width keeps its
 * phone layout there.
 */
package com.breren.mkm.pocket.platform.browse

import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.breren.mkm.pocket.model.logging.Logger

/** Lays Cardmarket's pages out at a desktop's width in one web view. */
internal object DesktopLayout {
    const val WIDTH = 1280

    // The site and every subdomain (www): the rules are origins, and *. covers only subdomains.
    private val ORIGINS = setOf("https://cardmarket.com", "https://*.cardmarket.com")

    // Rewrites the viewport tags as the page's head is parsed, then stops watching once the document is read.
    val SCRIPT =
        """
        (function () {
          var wide = 'width=$WIDTH';
          function widen() {
            var tags = document.querySelectorAll('meta[name="viewport"]');
            for (var i = 0; i < tags.length; i++) if (tags[i].content !== wide) tags[i].content = wide;
          }
          var watch = new MutationObserver(widen);
          watch.observe(document, { childList: true, subtree: true });
          document.addEventListener('DOMContentLoaded', function () { widen(); watch.disconnect(); });
        })();
        """.trimIndent()

    /** Adds the script to [view]'s Cardmarket pages; null where the web view can't run document-start scripts. */
    fun add(
        view: WebView,
        log: Logger,
    ): ScriptHandler? =
        // Lint checks each call sits under this test, so it is repeated in remove().
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(view, SCRIPT, ORIGINS)
        } else {
            log.warn("desktop_layout_unsupported")
            null
        }

    /** Takes the script [handler] added away again: pages loaded from now on keep their own width. */
    fun remove(handler: ScriptHandler) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) handler.remove()
    }
}
