/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 19:10:45.885123
+ Revised: 	2026/12/11 19:10:45.885123
*/

/*
 * backTarget (BackHistory.kt): Back passes over Cardmarket's game chooser
 * in the history once a game is chosen, and with only choosers before the
 * page, there's nowhere to go back to.
 */
package com.breren.mkm.pocket.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackHistoryTest {
    private val chooser = "https://www.cardmarket.com/en"
    private val home = "https://www.cardmarket.com/en/OnePiece"
    private val products = "https://www.cardmarket.com/en/OnePiece/Products"

    @Test
    fun backGoesToThePreviousPage() {
        assertEquals(1, backTarget(listOf(home, products, "$products/Singles"), 2) { it == chooser })
    }

    @Test
    fun backPassesOverTheChooser() {
        assertEquals(0, backTarget(listOf(home, chooser, chooser, products), 3) { it == chooser })
    }

    @Test
    fun onlyChoosersBeforeThePageMeansNowhereToGo() {
        assertNull(backTarget(listOf(chooser, products), 1) { it == chooser })
    }

    @Test
    fun withNothingPassedOverTheChooserIsAPageLikeAnyOther() {
        assertEquals(0, backTarget(listOf(chooser, products), 1) { false })
    }
}
