/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:32:54.292498
+ Revised: 	2026/12/15 10:11:20.651145
*/

/*
 * The browser settings survive a restart as they were saved, start with no
 * game, the mobile site and pressing Log in on, and a stored game that isn't a usable address
 * (edited or damaged preferences) reads as never chosen.
 */
package com.breren.mkm.pocket.platform.device

import com.breren.mkm.pocket.model.browse.BrowserSettings
import com.breren.mkm.pocket.model.browse.CardGame
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.browse.SiteView
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesBrowserSettingsStoreTest {
    private val preferences = MemoryPreferences()
    private val store = PreferencesBrowserSettingsStore(preferences)

    @Test
    fun `nothing saved means no game yet and the mobile site`() {
        assertEquals(BrowserSettings(GameChoice.Unset, SiteView.MOBILE), store.load())
    }

    @Test
    fun `a known game and the desktop site come back named from the table`() {
        val saved = BrowserSettings(GameChoice.Game(CardGame("Pokemon", "Pokémon")), SiteView.DESKTOP)

        store.save(saved)

        assertEquals(saved, PreferencesBrowserSettingsStore(preferences).load())
    }

    @Test
    fun `pressing Log in starts on and its switch comes back off once turned off`() {
        assertEquals(true, store.load().pressLogIn)

        store.save(BrowserSettings(pressLogIn = false))

        assertEquals(false, PreferencesBrowserSettingsStore(preferences).load().pressLogIn)
    }

    @Test
    fun `a learned game and letting Cardmarket ask come back too`() {
        store.save(BrowserSettings(GameChoice.Game(CardGame("Gundam", "Gundam"))))
        assertEquals(GameChoice.Game(CardGame("Gundam", "Gundam")), store.load().game)

        store.save(BrowserSettings(GameChoice.AskCardmarket))
        assertEquals(GameChoice.AskCardmarket, store.load().game)
    }

    @Test
    fun `a stored game that isn't an address is asked again`() {
        listOf("../evil", "One Piece", "", "x").forEach { text ->
            preferences.edit().putString("card_game", text).apply()

            assertEquals(text, GameChoice.Unset, store.load().game)
        }
    }
}
