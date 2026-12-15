/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:26:03.317331
+ Revised: 	2026/12/14 22:50:25.348510
*/

/*
 * The browser's own settings, kept between runs (not in the vault: they
 * hold nothing secret, and Forget leaves them): the card game Cardmarket
 * opens on, and whether it shows Cardmarket's desktop site. The store is
 * :platform's (shared preferences). DesktopAgent turns the web view's own
 * user agent into the desktop one Chrome sends for "Desktop site", so the
 * engine version stays the real one.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.logging.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Which site Cardmarket shows. */
enum class SiteView { MOBILE, DESKTOP }

/** The browser settings. */
data class BrowserSettings(
    val game: GameChoice = GameChoice.Unset,
    val view: SiteView = SiteView.MOBILE,
)

/** Where [BrowserSettings] are kept. */
interface BrowserSettingsStore {
    fun load(): BrowserSettings

    fun save(settings: BrowserSettings)
}

/** Changes the browser settings and saves each change. */
class BrowserSettingsController(
    private val store: BrowserSettingsStore,
    private val log: Logger,
) {
    private val state = MutableStateFlow(store.load())

    val settings: StateFlow<BrowserSettings> = state.asStateFlow()

    /** The game Cardmarket opens on from now on. */
    fun choose(choice: GameChoice) {
        change { it.copy(game = choice) }
        log.info("game_chosen", "game" to slugOf(choice))
    }

    /** A game picked on Cardmarket's own first page; kept only while the app lets Cardmarket ask. */
    fun learned(game: CardGame) {
        if (state.value.game != GameChoice.AskCardmarket) return
        choose(GameChoice.Game(game))
    }

    fun desktopSite() = showSite(SiteView.DESKTOP)

    fun mobileSite() = showSite(SiteView.MOBILE)

    private fun showSite(view: SiteView) {
        change { it.copy(view = view) }
        log.info("site_view", "view" to view)
    }

    private fun change(edit: (BrowserSettings) -> BrowserSettings) {
        state.update(edit)
        store.save(state.value)
    }

    private fun slugOf(choice: GameChoice): String =
        when (choice) {
            is GameChoice.Game -> choice.game.slug
            GameChoice.AskCardmarket -> "ask"
            GameChoice.Unset -> "unset"
        }
}

/** The user agent of Cardmarket's desktop site. */
object DesktopAgent {
    private val CHROME = Regex("""Chrome/(\d+)""")

    // Only for a web view whose own agent names no Chrome version (none seen so far): a recent major, so the
    // site serves its current desktop page. The real version is used whenever there is one.
    private const val FALLBACK_MAJOR = "131"

    /**
     * What Chrome sends for "Desktop site", with the major version of the web view's own [mobileAgent]:
     * `Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/<major>.0.0.0 Safari/537.36`.
     */
    fun from(mobileAgent: String): String {
        val major = CHROME.find(mobileAgent)?.groupValues?.get(1) ?: FALLBACK_MAJOR
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/$major.0.0.0 Safari/537.36"
    }
}
