/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.328577
+ Revised: 	2026/12/11 18:13:19.445975
*/

/*
 * Unlocking, each prompt failure where it belongs, locking that keeps
 * Cardmarket's session, coming back after the timeout, forgetting that ends
 * the session, and page problems.
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.Samples
import com.breren.mkm.pocket.model.browse.CardmarketSite
import com.breren.mkm.pocket.model.logging.LogLevel
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.FieldProblem
import com.breren.mkm.pocket.model.vault.VaultProblem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AccessLockTest {
    private val harness = AccessHarness()
    private val controller = harness.controller

    @Test
    fun `a saved login asks to unlock and opens Cardmarket`() {
        val state = harness.open(Samples.login)

        assertEquals(AccessState.Open(CardmarketSite.HOME, 1), state)
        assertEquals(Samples.login, controller.login)
    }

    @Test
    fun `a start after process death returns to the page it was on`() {
        harness.vault.saved = Samples.login
        controller.start("https://www.cardmarket.com/en/OnePiece/Orders")

        assertEquals("https://www.cardmarket.com/en/OnePiece/Orders", (harness.state() as AccessState.Open).url)
    }

    @Test
    fun `a cancelled unlock stays locked with Try again`() {
        harness.vault.saved = Samples.login
        harness.vault.nextProblem = VaultProblem.CANCELLED

        controller.start()

        assertEquals(AccessState.Locked(Problem.CANCELLED), harness.state())
        assertNull(controller.login)
    }

    @Test
    fun `a key a new fingerprint invalidated asks for the login again`() {
        harness.vault.saved = Samples.login
        harness.vault.nextProblem = VaultProblem.KEY_INVALIDATED

        controller.start()

        assertEquals(AccessState.Setup(SetupKind.REENTER, problem = Problem.KEY_INVALIDATED), harness.state())
    }

    @Test
    fun `an unreadable vault asks for the login again`() {
        harness.vault.saved = Samples.login
        harness.vault.nextProblem = VaultProblem.UNREADABLE

        controller.start()

        assertEquals(AccessState.Setup(SetupKind.REENTER, problem = Problem.VAULT_UNREADABLE), harness.state())
    }

    @Test
    fun `a phone failure is an app failure, logged as an error`() {
        harness.vault.saved = Samples.login
        harness.vault.nextProblem = VaultProblem.FAILED

        controller.start()

        assertEquals(AccessState.Locked(Problem.APP_FAILURE), harness.state())
        assertTrue("vault_failed" in harness.sink.events(LogLevel.ERROR))
    }

    @Test
    fun `locking forgets the opened login but never Cardmarket's session`() {
        harness.open(Samples.login)

        controller.lock()

        assertEquals(AccessState.Locked(), harness.state())
        assertNull(controller.login)
        assertEquals(0, harness.browserData.clears)
    }

    @Test
    fun `unlocking after a lock returns to the page shown last`() {
        harness.open(Samples.login)
        controller.pageShown("https://www.cardmarket.com/en/OnePiece/Wants")
        controller.lock()

        controller.unlock()

        assertEquals("https://www.cardmarket.com/en/OnePiece/Wants", (harness.state() as AccessState.Open).url)
    }

    @Test
    fun `coming back after the timeout asks to unlock again`() {
        harness.open(Samples.login)

        controller.pageShown("https://www.cardmarket.com/en/OnePiece/Orders")
        val before = harness.state() as AccessState.Open

        controller.relock()

        val after = harness.state() as AccessState.Open
        assertEquals("https://www.cardmarket.com/en/OnePiece/Orders", after.url)
        assertTrue(after.visit > before.visit)
        assertEquals(2, harness.vault.opens)
    }

    @Test
    fun `coming back to a locked app asks nothing`() {
        harness.open(Samples.login)
        controller.lock()

        controller.relock()

        assertEquals(AccessState.Locked(), harness.state())
        assertEquals(1, harness.vault.opens)
    }

    @Test
    fun `forgetting deletes the login and signs out of Cardmarket`() {
        harness.open(Samples.login)

        controller.forget()

        assertEquals(AccessState.Setup(SetupKind.FIRST), harness.state())
        assertNull(harness.vault.saved)
        assertNull(controller.login)
        assertEquals(1, harness.browserData.clears)
    }

    @Test
    fun `a page problem shows over Cardmarket until a reload`() {
        harness.open(Samples.login)

        controller.pageProblem(Problem.NO_NETWORK)
        assertEquals(Problem.NO_NETWORK, (harness.state() as AccessState.Open).problem)

        controller.reload()
        assertNull((harness.state() as AccessState.Open).problem)
    }

    @Test
    fun `a new card game opens its home and forgets the page shown before`() {
        harness.open(Samples.login)
        controller.pageShown("https://www.cardmarket.com/en/Magic/Orders")
        val before = harness.state() as AccessState.Open

        controller.goHome()

        val after = harness.state() as AccessState.Open
        assertEquals(CardmarketSite.HOME, after.url)
        assertTrue(after.visit > before.visit)
        assertNull(controller.lastPageUrl)
    }

    @Test
    fun `a new card game while locked only forgets the page`() {
        harness.open(Samples.login)
        controller.pageShown("https://www.cardmarket.com/en/Magic/Orders")
        controller.lock()

        controller.goHome()

        assertTrue(harness.state() is AccessState.Locked)
        assertNull(controller.lastPageUrl)
    }

    @Test
    fun `a sign-in saved by 0_1_0 with an e-mail as the username asks for the username first`() {
        val old = Samples.login.copy(username = "buyer@example.org")

        val state = harness.open(old)

        assertEquals(AccessState.Setup(SetupKind.EDIT, old, listOf(FieldProblem.USERNAME_IS_EMAIL)), state)
        controller.cancelEdit()
        assertTrue(harness.state() is AccessState.Open)
    }

    @Test
    fun `a save that fails unexpectedly on that form keeps what was typed`() {
        harness.open(Samples.login.copy(username = "buyer@example.org"))
        val corrected = Samples.login.copy(username = "card-buyer", password = "new password")
        harness.vault.saveCrash = IllegalStateException("the prompt couldn't start")

        controller.save(corrected)

        assertEquals(AccessState.Setup(SetupKind.EDIT, corrected, problem = Problem.APP_FAILURE), harness.state())
    }

    @Test
    fun `pages still loading while Forget signs out aren't remembered`() {
        harness.open(Samples.login)

        controller.forget()
        controller.pageShown("https://www.cardmarket.com/en/Magic/Orders")

        assertNull(controller.lastPageUrl)
    }

    @Test
    fun `a page that finishes while locked is the one unlocking returns to`() {
        harness.open(Samples.login)
        controller.lock()

        controller.pageShown("https://www.cardmarket.com/en/Magic/Orders")

        assertEquals("https://www.cardmarket.com/en/Magic/Orders", controller.lastPageUrl)
    }
}
