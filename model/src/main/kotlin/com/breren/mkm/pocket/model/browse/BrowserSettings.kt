/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:26:03.317331
+ Revised: 	2026/12/15 10:09:55.429953
*/

/*
 * The browser's own settings, kept between runs (not in the vault: they
 * hold nothing secret, and Forget leaves them): the card game Cardmarket
 * opens on, whether it shows Cardmarket's desktop site, and whether the app
 * presses Log in after filling the sign-in (SignInPresses). The store is
 * :platform's (shared preferences).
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
    val pressLogIn: Boolean = true,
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

    /** The app presses Log in (and the code step's button) after filling them. */
    fun pressLogIn() {
        change { it.copy(pressLogIn = true) }
        log.info("press_log_in", "on" to true)
    }

    /** The app only fills the sign-in; the person presses Log in. */
    fun leaveLogInToMe() {
        change { it.copy(pressLogIn = false) }
        log.info("press_log_in", "on" to false)
    }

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
