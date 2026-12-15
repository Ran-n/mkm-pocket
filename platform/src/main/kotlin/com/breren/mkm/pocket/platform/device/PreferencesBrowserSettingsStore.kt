/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:32:54.264055
+ Revised: 	2026/12/15 10:11:20.693454
*/

/*
 * The browser settings (card game, mobile or desktop site, pressing Log
 * in) in shared preferences, excluded from backups like everything else. A game is kept
 * by its address part (`OnePiece`) and named from the model's table again
 * on load; a value that isn't a usable one (edited or damaged preferences)
 * reads as never chosen, so the picker asks again rather than open a wrong
 * address.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences
import androidx.core.content.edit
import com.breren.mkm.pocket.model.browse.BrowserSettings
import com.breren.mkm.pocket.model.browse.BrowserSettingsStore
import com.breren.mkm.pocket.model.browse.CardGames
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.browse.SiteView

/** [BrowserSettings] in shared preferences. */
class PreferencesBrowserSettingsStore(
    private val preferences: SharedPreferences,
) : BrowserSettingsStore {
    override fun load(): BrowserSettings =
        BrowserSettings(
            game = gameOf(preferences.getString(GAME, null)),
            view = if (preferences.getString(VIEW, null) == DESKTOP) SiteView.DESKTOP else SiteView.MOBILE,
            pressLogIn = preferences.getBoolean(PRESS_LOG_IN, true),
        )

    override fun save(settings: BrowserSettings) {
        preferences.edit {
            putString(GAME, textOf(settings.game))
            putString(VIEW, if (settings.view == SiteView.DESKTOP) DESKTOP else MOBILE)
            putBoolean(PRESS_LOG_IN, settings.pressLogIn)
        }
    }

    private fun gameOf(text: String?): GameChoice =
        when (text) {
            null -> GameChoice.Unset
            ASK -> GameChoice.AskCardmarket
            else -> CardGames.bySlug(text)?.let(GameChoice::Game) ?: GameChoice.Unset
        }

    private fun textOf(choice: GameChoice): String? =
        when (choice) {
            GameChoice.Unset -> null
            GameChoice.AskCardmarket -> ASK
            is GameChoice.Game -> choice.game.slug
        }

    private companion object {
        const val GAME = "card_game"
        const val VIEW = "site_view"
        const val PRESS_LOG_IN = "press_log_in"
        const val ASK = "-ask-"
        const val DESKTOP = "desktop"
        const val MOBILE = "mobile"
    }
}
