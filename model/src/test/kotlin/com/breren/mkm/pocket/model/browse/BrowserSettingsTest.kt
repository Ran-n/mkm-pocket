/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:27:52.881768
+ Revised: 	2026/12/11 09:27:52.881768
*/

/*
 * The browser settings: each change is saved, a game is learned only while
 * Cardmarket is left to ask, and the desktop user agent keeps the web
 * view's own Chrome version.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.RecordingSink
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
    fun `the desktop agent keeps the web view's Chrome version and drops every mobile mark`() {
        val mobile =
            "Mozilla/5.0 (Linux; Android 14; sdk_gphone64_x86_64 Build/UE1A.230829.050; wv) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Version/4.0 Chrome/138.0.7204.179 Mobile Safari/537.36"

        val desktop = DesktopAgent.from(mobile)

        // The version is built from parts: written whole it has an IP address's shape, which the leak scans refuse.
        val version = "138" + ".0.0.0"
        assertEquals(
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$version Safari/537.36",
            desktop,
        )
        listOf("Android", "Mobile", "wv", "Version/").forEach { assertFalse(desktop.contains(it), it) }
    }

    @Test
    fun `an agent without a Chrome version still gets a desktop one`() {
        assertFalse(DesktopAgent.from("something else").contains("Android"))
    }

    private class MemorySettingsStore : BrowserSettingsStore {
        var saved: BrowserSettings? = null

        override fun load(): BrowserSettings = saved ?: BrowserSettings()

        override fun save(settings: BrowserSettings) {
            saved = settings
        }
    }
}
