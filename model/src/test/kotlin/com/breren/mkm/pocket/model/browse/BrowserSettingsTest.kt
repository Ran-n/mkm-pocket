/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:27:52.881768
+ Revised: 	2026/12/15 10:09:55.462273
*/

/*
 * The browser settings: each change is saved, a game is learned only while
 * Cardmarket is left to ask, and pressing Log in is on until switched off.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.RecordingSink
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrowserSettingsTest {
    private val store = MemorySettingsStore()
    private val controller = BrowserSettingsController(store, RecordingSink().logger())
    private val gundam = CardGame("Gundam", "Gundam")

    @Test
    fun `a new install has no game and the mobile site`() {
        assertEquals(BrowserSettings(GameChoice.Unset, SiteView.MOBILE), controller.settings.value)
    }

    @Test
    fun `every change is saved and shown`() {
        val onePiece = GameChoice.Game(CardGame("OnePiece", "One Piece"))

        controller.choose(onePiece)
        controller.desktopSite()

        val expected = BrowserSettings(onePiece, SiteView.DESKTOP)
        assertEquals(expected, controller.settings.value)
        assertEquals(expected, store.saved)

        controller.mobileSite()
        assertEquals(SiteView.MOBILE, store.saved?.view)
    }

    @Test
    fun `a game picked on Cardmarket is kept while Cardmarket is left to ask`() {
        controller.choose(GameChoice.AskCardmarket)

        controller.learned(gundam)

        assertEquals(GameChoice.Game(gundam), controller.settings.value.game)
    }

    @Test
    fun `a chosen game isn't replaced by browsing another one`() {
        val onePiece = GameChoice.Game(CardGame("OnePiece", "One Piece"))
        controller.choose(onePiece)

        controller.learned(gundam)

        assertEquals(onePiece, controller.settings.value.game)
    }

    @Test
    fun `pressing Log in is on by default and each choice is saved`() {
        assertTrue(controller.settings.value.pressLogIn)

        controller.leaveLogInToMe()
        assertFalse(store.saved!!.pressLogIn)

        controller.pressLogIn()
        assertTrue(store.saved!!.pressLogIn)
    }

    private class MemorySettingsStore : BrowserSettingsStore {
        var saved: BrowserSettings? = null

        override fun load(): BrowserSettings = saved ?: BrowserSettings()

        override fun save(settings: BrowserSettings) {
            saved = settings
        }
    }
}
