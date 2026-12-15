/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:25:48.121105
+ Revised: 	2026/12/14 22:50:25.408242
*/

/*
 * The card game Cardmarket opens on. Cardmarket's own first page asks for a
 * game; the app opens the chosen game's pages instead (`/en/<Game>`: only
 * English addresses could be checked; TODO item 2 checks whether Cardmarket
 * then keeps the account's own language),
 * and sends a visit to that first page on to them too. KNOWN is one data
 * table: each address was checked against Cardmarket's own URLs in search
 * results on 2026-12-11 (Cardmarket refuses scripted visits, and its
 * robots.txt bars AI agents, so nothing here was fetched from it). Games
 * Cardmarket added in 2026 whose address couldn't be checked are left out:
 * "Another game" lets Cardmarket ask, and the game picked there is then
 * remembered (CardmarketPages.learnedGame).
 */
package com.breren.mkm.pocket.model.browse

import java.net.URI

/** One game: its address on Cardmarket (`OnePiece` in `/en/OnePiece`) and its name. */
data class CardGame(
    val slug: String,
    val title: String,
)

/** Which game the app opens. */
sealed interface GameChoice {
    /** Never chosen: the picker shows first. */
    data object Unset : GameChoice

    /** Cardmarket's own first page asks, and the game picked there is remembered. */
    data object AskCardmarket : GameChoice

    /** This game's pages. */
    data class Game(
        val game: CardGame,
    ) : GameChoice
}

/** The games the picker offers. */
object CardGames {
    val KNOWN: List<CardGame> =
        listOf(
            CardGame("BattleSpiritsSaga", "Battle Spirits Saga"),
            CardGame("Vanguard", "Cardfight!! Vanguard"),
            CardGame("Cyberpunk", "Cyberpunk"),
            CardGame("Digimon", "Digimon"),
            CardGame("DragonBallSuper", "Dragon Ball Super"),
            CardGame("FinalFantasy", "Final Fantasy"),
            CardGame("FleshAndBlood", "Flesh and Blood"),
            CardGame("FoW", "Force of Will"),
            CardGame("Lorcana", "Lorcana"),
            CardGame("Magic", "Magic: The Gathering"),
            CardGame("OnePiece", "One Piece"),
            CardGame("Pokemon", "Pokémon"),
            CardGame("Riftbound", "Riftbound"),
            CardGame("StarWarsUnlimited", "Star Wars: Unlimited"),
            CardGame("WeissSchwarz", "Weiß Schwarz"),
            CardGame("YuGiOh", "Yu-Gi-Oh!"),
        )

    private val SLUG = Regex("[A-Za-z][A-Za-z0-9]{1,39}")

    /** Whether [slug] can be a game's address part (letters and digits, starting with a letter). */
    fun isSlug(slug: String): Boolean = SLUG.matches(slug)

    /** The known game with [slug], or one named after it (a game learned from Cardmarket's page). */
    fun bySlug(slug: String): CardGame? =
        KNOWN.firstOrNull { it.slug == slug } ?: slug.takeIf(::isSlug)?.let { CardGame(it, it) }
}

/** Cardmarket's page addresses under [base] (`https://www.cardmarket.com/`; tests use a `.invalid` one). */
class CardmarketPages(
    private val base: String = CardmarketSite.HOME,
) {
    private val baseHost = URI(base).host
    private val baseScheme = URI(base).scheme

    /** Where the app opens for [choice]. */
    fun home(choice: GameChoice): String =
        when (choice) {
            is GameChoice.Game -> "$base$LANGUAGE_PATH/${choice.game.slug}"
            GameChoice.AskCardmarket, GameChoice.Unset -> base
        }

    /** Whether [url] is Cardmarket's first page, the one that asks for a game (`/` or `/<language>`). */
    fun isChooser(url: String): Boolean {
        val segments = segmentsOf(url) ?: return false
        return segments.isEmpty() || (segments.size == 1 && LANGUAGE.matches(segments[0]))
    }

    /** The page to open instead of [url]: the game's home when [url] is the first page and a game is chosen. */
    fun replacement(
        url: String,
        choice: GameChoice,
    ): String? = home(choice).takeIf { choice is GameChoice.Game && isChooser(url) }

    /** The game picked on Cardmarket's first page: [next] is a game's page and [previous] was that first page. */
    fun learnedGame(
        previous: String?,
        next: String,
    ): CardGame? {
        if (previous == null || !isChooser(previous)) return null
        val segments = segmentsOf(next)?.takeIf { it.size >= 2 && LANGUAGE.matches(it[0]) } ?: return null
        return segments[1].takeIf { it !in NOT_GAMES }?.let(CardGames::bySlug)
    }

    private fun segmentsOf(url: String): List<String>? {
        // Cardmarket's own first page only: its host (the chooser lives on www, not on other subdomains) and
        // its scheme, so a plain-http address is never taken for it.
        val uri =
            LinkPolicy.parse(url)?.takeIf {
                it.host.equals(baseHost, ignoreCase = true) && it.scheme.equals(baseScheme, ignoreCase = true)
            } ?: return null
        return uri.path
            .orEmpty()
            .split('/')
            .filter { it.isNotEmpty() }
    }

    companion object {
        private val LANGUAGE = Regex("[a-z]{2}")

        // The first page's links that aren't games: those seen in Cardmarket's own URLs, and the footer and
        // account pages a site like it links to. A game learned by mistake is changed in Settings.
        private val NOT_GAMES =
            setOf(
                "AboutUs",
                "Insight",
                "Signup",
                "Login",
                "Logout",
                "Register",
                "Help",
                "Faq",
                "Contact",
                "ContactUs",
                "Imprint",
                "Impressum",
                "Terms",
                "TermsOfUse",
                "TermsAndConditions",
                "Privacy",
                "PrivacyPolicy",
                "DataProtection",
                "Cookies",
                "Legal",
                "Fees",
                "Shipping",
                "Security",
                "Jobs",
                "Careers",
                "Press",
                "Partners",
                "Affiliate",
                "Blog",
                "News",
                "Magazine",
                "Account",
                "Messages",
                "Settings",
                "Cart",
                "ShoppingCart",
                "Search",
                "PostGetAction",
            )

        private const val LANGUAGE_PATH = "en"
    }
}
