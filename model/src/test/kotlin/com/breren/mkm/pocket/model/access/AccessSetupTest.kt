/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.425473
+ Revised: 	2026/12/15 14:51:31.977016
*/

/*
 * The login form's flow: first run, saving (checked, sealed behind the unlock),
 * a cancelled save, editing, and logs that never carry the password or key.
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

class AccessSetupTest {
    private val harness = AccessHarness()
    private val controller = harness.controller

    @Test
    fun `a first run opens the empty form`() {
        controller.start()

        assertEquals(AccessState.Setup(SetupKind.FIRST), harness.state())
    }

    @Test
    fun `an incomplete form is sent back with its problems and nothing is saved`() {
        controller.start()
        harness.state()
        val draft = CardmarketLogin("", "", "nope 1")

        controller.save(draft)

        val expected =
            listOf(FieldProblem.USERNAME_EMPTY, FieldProblem.PASSWORD_EMPTY, FieldProblem.SECRET_NOT_BASE32)
        assertEquals(AccessState.Setup(SetupKind.FIRST, draft, expected), harness.state())
        assertNull(harness.vault.saved)
        assertEquals(0, harness.saves, "no saved hook")
    }

    @Test
    fun `a complete form is saved cleaned and opens Cardmarket`() {
        controller.start()
        harness.state()

        controller.save(Samples.login.copy(username = "  card-buyer  "))

        assertTrue(harness.state() is AccessState.Open)
        assertEquals(Samples.login, harness.vault.saved)
        assertEquals(Samples.login, controller.login)
        assertEquals(1, harness.saves, "the saved hook ran once")
    }

    @Test
    fun `a cancelled save keeps the form as typed, with the problem`() {
        controller.start()
        harness.state()
        harness.vault.nextProblem = VaultProblem.CANCELLED

        controller.save(Samples.login)

        assertEquals(AccessState.Setup(SetupKind.FIRST, Samples.login, problem = Problem.CANCELLED), harness.state())
        assertNull(controller.login)
        assertEquals(0, harness.saves, "no saved hook")
    }

    @Test
    fun `changing the login opens the form with it, and Cancel goes back`() {
        harness.open(Samples.login)

        controller.editLogin()
        assertEquals(AccessState.Setup(SetupKind.EDIT, Samples.login), harness.state())

        controller.cancelEdit()
        assertTrue(harness.state() is AccessState.Open)
    }

    @Test
    fun `a changed login replaces the saved one`() {
        harness.open(Samples.login)
        controller.editLogin()
        val changed = Samples.login.copy(password = "new password")

        controller.save(changed)
        harness.state()

        assertEquals(changed, harness.vault.saved)
        assertEquals(changed, controller.login)
    }

    @Test
    fun `the form can't be edited while locked`() {
        harness.vault.saved = Samples.login
        controller.lock()

        controller.editLogin()

        assertEquals(AccessState.Locked(), harness.state())
    }

    @Test
    fun `no log line ever carries the password or the key`() {
        harness.open(Samples.login)
        controller.editLogin()
        controller.save(Samples.login)
        harness.state()

        val text = harness.sink.allText()
        assertFalse(text.contains(Samples.login.password))
        assertFalse(text.contains(Samples.RFC_SECRET))
    }
}
