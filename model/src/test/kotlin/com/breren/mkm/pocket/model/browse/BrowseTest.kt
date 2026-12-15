/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.512203
+ Revised: 	2026/12/14 22:50:26.264723
*/

/*
 * Where links go, which pages are Cardmarket (the only ones the login is
 * filled into), and the values a fill gets.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.Samples
import com.breren.mkm.pocket.model.TestClock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant

class BrowseTest {
    @Test
    fun `a Cardmarket address with characters the web view leaves unescaped still opens inside`() {
        val url = "https://www.cardmarket.com/en/Magic/Products/Search?filter[rarity]=1|2&q={x}"

        assertEquals(LinkTarget.INSIDE, LinkPolicy.target(url))
        assertTrue(CardmarketSite.isCardmarket(url))
    }

    @Test
    fun `escaping never turns another site into Cardmarket`() {
        assertFalse(CardmarketSite.isCardmarket("https://evil.example/?x=|www.cardmarket.com"))
        assertFalse(CardmarketSite.isCardmarket("https://evil.example|.cardmarket.com/"))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://www.cardmarket.com/en/OnePiece",
            "https://payments.example/checkout",
            "HTTPS://example.com/",
        ],
    )
    fun `https pages open inside`(url: String) {
        assertEquals(LinkTarget.INSIDE, LinkPolicy.target(url))
    }

    @ParameterizedTest
    @ValueSource(strings = ["mailto:help@example.com", "tel:112"])
    fun `mail and phone links go to the phone`(url: String) {
        assertEquals(LinkTarget.OUTSIDE, LinkPolicy.target(url))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "http://www.cardmarket.com/",
            "javascript:alert(1)",
            "file:///sdcard/x",
            "intent://scan#Intent;end",
            "data:text/html,hi",
            "not a url",
        ],
    )
    fun `anything else opens nowhere`(url: String) {
        assertEquals(LinkTarget.BLOCKED, LinkPolicy.target(url))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://www.cardmarket.com/en/Magic/Login",
            "https://cardmarket.com/",
            "https://help.cardmarket.com/x",
            "https://WWW.CARDMARKET.COM:443/",
        ],
    )
    fun `Cardmarket's own https pages get the login`(url: String) {
        assertTrue(CardmarketSite.isCardmarket(url))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "http://www.cardmarket.com/",
            "https://www.cardmarket.com.evil.example/",
            "https://cardmarket.com@evil.example/",
            "https://www.cardmarket.com:8443/",
            "https://evil.example/?next=https://www.cardmarket.com/",
            "javascript:location='https://www.cardmarket.com/'",
        ],
    )
    fun `nothing else ever gets it`(url: String) {
        assertFalse(CardmarketSite.isCardmarket(url))
    }

    @Test
    fun `the home page is Cardmarket`() {
        assertTrue(CardmarketSite.isCardmarket(CardmarketSite.HOME))
    }

    @Test
    fun `a fill carries the login and this moment's code`() {
        val fill = LoginFill(TestClock(Instant.ofEpochSecond(59))).values(Samples.login)

        assertEquals(Samples.login.username, fill.username)
        assertEquals(Samples.login.password, fill.password)
        assertEquals("287082", fill.code?.digits)
        assertFalse(fill.toString().contains(Samples.login.password))
        assertFalse(fill.toString().contains(Samples.login.username))
    }

    @Test
    fun `a login without a key fills no code`() {
        assertNull(LoginFill(TestClock()).values(Samples.login.copy(authenticatorSecret = "")).code)
    }
}
