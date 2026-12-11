/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 16:46:26.919782
+ Revised: 	2026/12/11 17:25:33.418839
*/

/*
 * Actions that arrive while the unlock prompt is up (a vault call under
 * way): coming back after the timeout doesn't cancel a save, a second Save
 * tap keeps the form's kind, Forget during an unlock wins, and Forget runs
 * to its end even when another action starts meanwhile.
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.Samples
import com.breren.mkm.pocket.model.vault.VaultProblem
import kotlinx.coroutines.CompletableDeferred
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AccessRaceTest {
    private val harness = AccessHarness()
    private val controller = harness.controller
    private val vault = harness.vault

    private fun hold(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { vault.gate = it }

    @Test
    fun `coming back after the timeout doesn't cancel a first save`() {
        controller.start()
        harness.state()
        val gate = hold()
        controller.save(Samples.login)
        assertEquals(AccessState.Saving, harness.now())

        controller.relock()
        gate.complete(Unit)

        assertTrue(harness.state() is AccessState.Open)
        assertEquals(Samples.login, vault.saved)
    }

    @Test
    fun `a second save tap keeps the form a change`() {
        harness.open(Samples.login)
        controller.editLogin()
        val gate = hold()
        controller.save(Samples.login)
        assertEquals(AccessState.Saving, harness.now())

        vault.nextProblem = VaultProblem.CANCELLED
        controller.save(Samples.login)
        gate.complete(Unit)

        assertEquals(SetupKind.EDIT, (harness.state() as AccessState.Setup).kind)
    }

    @Test
    fun `forget during an unlock leaves nothing open`() {
        vault.saved = Samples.login
        val gate = hold()
        controller.start()
        assertEquals(AccessState.Unlocking, harness.now())

        controller.forget()
        gate.complete(Unit)

        assertEquals(AccessState.Setup(SetupKind.FIRST), harness.state())
        assertNull(controller.login)
        assertNull(vault.saved)
        assertEquals(1, harness.browserData.clears)
    }

    @Test
    fun `forget finishes even when another action starts meanwhile`() {
        harness.open(Samples.login)
        val gate = hold()
        controller.forget()
        harness.now()
        assertNull(controller.login)

        controller.unlock()
        gate.complete(Unit)

        assertTrue(harness.state() is AccessState.Setup)
        assertEquals(1, vault.forgets)
        assertEquals(1, harness.browserData.clears)
        assertNull(vault.saved)
    }

    @Test
    fun `coming back after the timeout doesn't cancel saving a change`() {
        harness.open(Samples.login)
        controller.editLogin()
        val changed = Samples.login.copy(password = "another one")
        val gate = hold()
        controller.save(changed)
        assertEquals(AccessState.Saving, harness.now())

        controller.relock()
        gate.complete(Unit)

        assertTrue(harness.state() is AccessState.Open)
        assertEquals(changed, vault.saved)
        assertEquals(changed, controller.login)
    }

    @Test
    fun `forget signs out of Cardmarket even when the vault fails`() {
        harness.open(Samples.login)
        vault.forgetProblem = VaultProblem.FAILED

        controller.forget()

        assertEquals(AccessState.Setup(SetupKind.FIRST, problem = Problem.FORGET_INCOMPLETE), harness.state())
        assertEquals(1, harness.browserData.clears)
        assertNull(controller.login)
    }
}
