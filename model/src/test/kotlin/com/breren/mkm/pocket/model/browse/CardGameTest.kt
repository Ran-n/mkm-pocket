/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:27:52.854708
+ Revised: 	2026/12/14 22:50:26.324973
*/

/*
 * The game table, where each choice opens, Cardmarket's first page sent on
 * to the chosen game, and the game picked on that first page remembered
 * (but never an "About us" link, another site or a page reached otherwise).
 */
package com.breren.mkm.pocket.model.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class CardGameTest {
    private val pages = CardmarketPages()
    private val onePiece = GameChoice.Game(CardGame("OnePiece", "One Piece"))

    @Test
    fun `every known game has a usable address and a name, once`() {
        val known = CardGames.KNOWN

        assertTrue(known.all { CardGames.isSlug(it.slug) && it.title.isNotBlank() })
        assertEquals(known.size, known.map { it.slug }.toSet().size)
        assertEquals(known.size, known.map { it.title }.toSet().size)
        assertTrue(known.any { it.slug == "OnePiece" })
    }

    @Test
    fun `a chosen game opens its own pages, anything else Cardmarket's first page`() {
        assertEquals("https://www.cardmarket.com/en/OnePiece", pages.home(onePiece))
        assertEquals("https://www.cardmarket.com/", pages.home(GameChoice.AskCardmarket))
        assertEquals("https://www.cardmarket.com/", pages.home(GameChoice.Unset))
        assertEquals(
            "https://cardmarket.invalid/en/OnePiece",
            CardmarketPages("https://cardmarket.invalid/").home(onePiece),
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://www.cardmarket.com/",
            "https://www.cardmarket.com",
            "https://www.cardmarket.com/en",
            "https://www.cardmarket.com/es/",
            "https://WWW.cardmarket.com/de?x=1",
        ],
    )
    fun `the first page is recognised however it is written`(url: String) {
        assertTrue(pages.isChooser(url))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://www.cardmarket.com/en/OnePiece",
            "https://www.cardmarket.com/en/OnePiece/Products",
            "https://www.example.org/",
            "https://shop.cardmarket.com/",
            "http://www.cardmarket.com/",
            "not a url",
        ],
    )
    fun `other pages aren't the first page`(url: String) {
        assertFalse(pages.isChooser(url))
    }

    @Test
    fun `the first page is replaced by the game's only when a game is chosen`() {
        assertEquals(
            "https://www.cardmarket.com/en/OnePiece",
            pages.replacement("https://www.cardmarket.com/en", onePiece),
        )
        assertNull(pages.replacement("https://www.cardmarket.com/en", GameChoice.AskCardmarket))
        assertNull(pages.replacement("https://www.cardmarket.com/en/Magic", onePiece))
    }

    @Test
    fun `the game picked on the first page is learned`() {
        val learned =
            pages.learnedGame(
                "https://www.cardmarket.com/en",
                "https://www.cardmarket.com/en/Gundam/Products",
            )

        assertEquals(CardGame("Gundam", "Gundam"), learned)
        assertEquals(
            CardGame("OnePiece", "One Piece"),
            pages.learnedGame("https://www.cardmarket.com/", "https://www.cardmarket.com/es/OnePiece"),
        )
    }

    @Test
    fun `nothing is learned from other pages, other links or other sites`() {
        assertNull(pages.learnedGame(null, "https://www.cardmarket.com/en/Gundam"))
        assertNull(pages.learnedGame("https://www.cardmarket.com/en/Magic", "https://www.cardmarket.com/en/Gundam"))
        assertNull(pages.learnedGame("https://www.cardmarket.com/en", "https://www.cardmarket.com/en/AboutUs"))
        listOf("Imprint", "Terms", "PrivacyPolicy", "Contact", "Jobs", "Faq").forEach { footer ->
            assertNull(pages.learnedGame("https://www.cardmarket.com/en", "https://www.cardmarket.com/en/$footer"))
        }
        assertNull(pages.learnedGame("https://www.cardmarket.com/en", "https://www.example.org/en/Gundam"))
        assertNull(pages.learnedGame("https://www.cardmarket.com/en", "https://www.cardmarket.com/en"))
        assertNull(pages.learnedGame("https://www.cardmarket.com/en", "https://www.cardmarket.com/en/9lives"))
    }

    @Test
    fun `a known game's name comes from the table, an unknown one is named after its address`() {
        assertEquals("Pokémon", CardGames.bySlug("Pokemon")?.title)
        assertEquals("Gundam", CardGames.bySlug("Gundam")?.title)
        assertNull(CardGames.bySlug("not a slug"))
    }
}
