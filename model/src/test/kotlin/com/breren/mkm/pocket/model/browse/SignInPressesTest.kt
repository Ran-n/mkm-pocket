/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:09:55.384479
+ Revised: 	2026/12/15 10:09:55.384479
*/

/*
 * Pressing Log in for the person: each step at most once until a sign-in is
 * seen to work, kept across restarts, given another try when the person
 * saves a sign-in or asks for the fill, never when the switch is off.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.RecordingSink
import com.breren.mkm.pocket.model.logging.LogLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SignInPressesTest {
    private val store = MemoryPressedStore()
    private val sink = RecordingSink()
    private var on = true
    private val presses = SignInPresses(store, { on }, sink.logger())

    @Test
    fun `a first sign-in form and its code step are both pressed`() {
        assertTrue(presses.mayPress(SignInStep.LOGIN))
        presses.pressed(SignInStep.LOGIN)

        assertTrue(presses.mayPress(SignInStep.CODE))
    }

    @Test
    fun `a sign-in form back after its press is left to the person`() {
        presses.pressed(SignInStep.LOGIN)

        assertFalse(presses.mayPress(SignInStep.LOGIN))
    }

    @Test
    fun `a code step back after its press is left to the person, and so is the sign-in form`() {
        presses.pressed(SignInStep.LOGIN)
        presses.pressed(SignInStep.CODE)

        assertFalse(presses.mayPress(SignInStep.CODE))
        assertFalse(presses.mayPress(SignInStep.LOGIN))
    }

    @Test
    fun `a code step the person reached by pressing Log in themselves is pressed`() {
        assertTrue(presses.mayPress(SignInStep.CODE))
    }

    @Test
    fun `a restart doesn't buy another try`() {
        presses.pressed(SignInStep.LOGIN)

        val restarted = SignInPresses(store, { on }, sink.logger())

        assertFalse(restarted.mayPress(SignInStep.LOGIN))
    }

    @Test
    fun `a page without a sign-in after a press allows the next try`() {
        presses.pressed(SignInStep.LOGIN)

        presses.noSignInShown()

        assertTrue(presses.mayPress(SignInStep.LOGIN))
        assertNull(store.step)
        assertEquals(listOf("sign_in_pressed", "sign_in_passed"), sink.events(LogLevel.INFO))
    }

    @Test
    fun `saving a sign-in or asking for the fill allows the next try`() {
        presses.pressed(SignInStep.LOGIN)
        presses.pressed(SignInStep.CODE)

        presses.allowAgain()

        assertTrue(presses.mayPress(SignInStep.LOGIN))
        assertTrue(presses.mayPress(SignInStep.CODE))
    }

    @Test
    fun `nothing is pressed while the switch is off`() {
        on = false

        assertFalse(presses.mayPress(SignInStep.LOGIN))
        assertFalse(presses.mayPress(SignInStep.CODE))
    }

    @Test
    fun `pages without a sign-in write nothing while no try is pending`() {
        presses.noSignInShown()
        presses.allowAgain()

        assertEquals(0, store.saves)
        assertTrue(sink.records.isEmpty())
    }

    private class MemoryPressedStore : PressedStepStore {
        var step: SignInStep? = null
        var saves = 0

        override fun load(): SignInStep? = step

        override fun save(step: SignInStep?) {
            this.step = step
            saves++
        }
    }
}
