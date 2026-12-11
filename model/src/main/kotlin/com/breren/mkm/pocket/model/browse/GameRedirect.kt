/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 13:32:53.098081
+ Revised: 	2026/12/11 17:16:14.607257
*/

/*
 * Sends Cardmarket's game chooser on to the chosen game's page, once per
 * load: if Cardmarket answers the game's page with the chooser again (a
 * redirect the app can't see coming), the chooser is shown instead of the
 * two pages sending the web view back and forth for ever. A finished page
 * arms it again. The web view client asks it on each main-frame link the
 * page follows (CardmarketWebViewClient.shouldOverrideUrlLoading, through
 * app/BrowserBridge.kt); loads the app starts itself don't ask.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.logging.Logger

/** The chooser's replacement for [choice], at most once until a page has finished. */
class GameRedirect(
    private val pages: CardmarketPages,
    private val choice: () -> GameChoice,
    private val log: Logger,
) {
    private var sent = false

    /** The page to open instead of [url], or null to open [url] itself. */
    fun instead(url: String): String? {
        val game = pages.replacement(url, choice()) ?: return null
        if (sent) {
            log.warn("chooser_bounced")
            return null
        }
        sent = true
        return game
    }

    /** A page finished loading: the next chooser may be sent on again. */
    fun pageShown() {
        sent = false
    }
}
