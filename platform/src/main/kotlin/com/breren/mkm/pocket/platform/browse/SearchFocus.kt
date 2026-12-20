/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/19 23:54:00.192109
+ Revised: 	2026/12/20 00:14:46.409618
*/

/*
 * Keeps a new page from pulling the person into its search box. Two things
 * do: Cardmarket's pages may focus the box themselves, and Android's web
 * view gives a page's first field the focus when the view gets it. Either
 * one opens the keyboard over the page. The second is switched off
 * (needInitialFocus); for the first, a script run at the start of every
 * Cardmarket page takes the focus away from a search field until the
 * person has touched the page or pressed a key. Only search fields: the
 * sign-in and code fields keep their focus.
 *
 * Web views without document-start scripts (older than about 2021) only
 * get the setting.
 */
package com.breren.mkm.pocket.platform.browse

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.breren.mkm.pocket.model.logging.Logger

/** Leaves the search box alone until the person goes there. */
internal object SearchFocus {
    val SCRIPT =
        """
        (function () {
          var touched = false;
          function person(event) { if (event.isTrusted) touched = true; }
          ['pointerdown', 'touchstart', 'mousedown', 'keydown'].forEach(function (name) {
            window.addEventListener(name, person, { capture: true, passive: true });
          });
          var search = /search|suche|busca|b.squeda|cerca|recherch/i;
          function leave(event) {
            var field = event.target;
            if (touched || !field || !/^(input|textarea)$/i.test(field.tagName)) return;
            var words = [field.type, field.name, field.id, field.placeholder, field.getAttribute('aria-label')];
            if (search.test(words.join(' '))) field.blur();
          }
          // While the web view itself has no focus, a page moves its own silently; once the view gets it, only a
          // plain "focus" tells. Both are heard on the way down (capture), as "focus" doesn't bubble.
          window.addEventListener('focusin', leave, true);
          window.addEventListener('focus', leave, true);
        })();
        """.trimIndent()

    /** Applies both to [view], for every page it loads from now on. */
    fun leaveToThePerson(
        view: WebView,
        log: Logger,
    ) {
        view.settings.setNeedInitialFocus(false)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(view, SCRIPT, CardmarketOrigins.ALL)
        } else {
            log.warn("search_focus_unsupported")
        }
    }
}
