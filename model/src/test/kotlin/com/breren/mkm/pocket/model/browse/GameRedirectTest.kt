/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 13:32:53.127719
+ Revised: 	2026/12/11 15:23:51.203591
*/

/*
 * GameRedirect: the chooser goes on to the game's page once per load, so a
 * site that sends the game's page back to the chooser can't loop.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.RecordingSink
import com.breren.mkm.pocket.model.logging.Logger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GameRedirectTest {
    private val sink = RecordingSink()
    private val onePiece = GameChoice.Game(CardGames.bySlug("OnePiece")!!)
    private var choice: GameChoice = onePiece
    private val redirect = GameRedirect(CardmarketPages(), { choice }, Logger.root(sink))

    @Test
    fun `the chooser goes on to the game's page`() {
        assertEquals("https://www.cardmarket.com/en/OnePiece", redirect.instead("https://www.cardmarket.com/en"))
    }

    @Test
    fun `a chooser coming straight back is shown, not sent on again`() {
        redirect.instead("https://www.cardmarket.com/en")

        assertNull(redirect.instead("https://www.cardmarket.com/en"))
        assertTrue(sink.records.any { it.event == "chooser_bounced" })
    }

    @Test
    fun `once a page has finished the chooser is sent on again`() {
        redirect.instead("https://www.cardmarket.com/en")
        redirect.pageShown()

        assertEquals("https://www.cardmarket.com/en/OnePiece", redirect.instead("https://www.cardmarket.com/"))
    }

    @Test
    fun `other pages, and the chooser while Cardmarket asks, open as they are`() {
        assertNull(redirect.instead("https://www.cardmarket.com/en/OnePiece/Products"))
        choice = GameChoice.AskCardmarket
        assertNull(redirect.instead("https://www.cardmarket.com/en"))
    }
}
