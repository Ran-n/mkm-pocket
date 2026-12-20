/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:09:55.384479
+ Revised: 	2026/12/19 23:56:54.254186
*/

/*
 * Pressing Log in for the person: Log in by itself a few times a day, half
 * an hour apart, the
 * code step once and only within minutes of a pressed Log in, each press
 * recorded before the click (a lost answer still counts) and given back
 * when the page wasn't pressed (only the claim still open), kept across
 * restarts, lifted when a sign-in is saved or the fill asked for, never
 * when the switch is off; a clock set back starts the wait over.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.RecordingSink
import com.breren.mkm.pocket.model.TestClock
import com.breren.mkm.pocket.model.logging.LogLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

class SignInPressesTest {
    private val store = MemoryPressedStore()
    private val sink = RecordingSink()
    private val clock = TestClock()
    private var on = true
    private val presses = make()

    private fun make() = SignInPresses(store, PressRules({ on }, clock), sink.logger())

    @Test
    fun `a first sign-in form and its code step are both pressed`() {
        presses.claim(SignInStep.LOGIN)?.let(presses::pressed)

        assertNotNull(presses.claim(SignInStep.CODE))
        assertEquals(listOf("sign_in_pressed"), sink.events(LogLevel.INFO))
    }

    @Test
    fun `a claim is recorded before the click, so a lost answer still counts`() {
        presses.claim(SignInStep.LOGIN)

        // No answer ever came (the page navigated first): the press is kept, here and after a restart.
        assertEquals(SignInStep.LOGIN, store.record.step)
        assertFalse(make().mayPress(SignInStep.LOGIN))
    }

    @Test
    fun `Log in isn't pressed again within half an hour, and is when a session ended after that`() {
        presses.claim(SignInStep.LOGIN)

        clock.advance(SignInPresses.LOGIN_SPACING.minusSeconds(1))
        assertNull(presses.claim(SignInStep.LOGIN), "a wrong password brings the form back: the person presses")

        clock.advance(Duration.ofSeconds(1))
        assertNotNull(presses.claim(SignInStep.LOGIN), "Cardmarket ended the session")
    }

    @Test
    fun `Log in is pressed at most four times in any 24 hours, over restarts too`() {
        repeat(SignInPresses.LOGINS_A_DAY) {
            assertNotNull(make().claim(SignInStep.LOGIN))
            clock.advance(Duration.ofHours(2))
        }
        assertNull(make().claim(SignInStep.LOGIN), "the day's presses are used up")

        // 8 hours have passed since the first: it leaves the last 24 hours in 16 more.
        clock.advance(Duration.ofHours(16).minusSeconds(1))
        assertNull(make().claim(SignInStep.LOGIN))
        clock.advance(Duration.ofSeconds(1))
        assertNotNull(make().claim(SignInStep.LOGIN))
        assertEquals(SignInPresses.LOGINS_A_DAY, store.record.logins.size, "older presses are dropped")
    }

    @Test
    fun `a Log in given back doesn't count towards the day`() {
        repeat(SignInPresses.LOGINS_A_DAY * 2) { presses.claim(SignInStep.LOGIN)?.let(presses::release) }

        assertEquals(SignInPresses.NOTHING, store.record)
    }

    @Test
    fun `the code step is pressed once, and only within minutes of a pressed Log in`() {
        presses.claim(SignInStep.LOGIN)
        clock.advance(SignInPresses.CODE_WINDOW.minusSeconds(1))
        assertNotNull(presses.claim(SignInStep.CODE))
        assertNull(presses.claim(SignInStep.CODE), "a code asked again failed")

        presses.allowAgain()
        presses.claim(SignInStep.LOGIN)
        clock.advance(SignInPresses.CODE_WINDOW)
        assertNull(presses.claim(SignInStep.CODE), "too long after: a payout or 2FA change confirms with a code too")
    }

    @Test
    fun `a code claim held while its press waits lapses with the window, a Log in claim only with the switch`() {
        val login = presses.claim(SignInStep.LOGIN)!!
        val code = presses.claim(SignInStep.CODE)!!
        assertTrue(presses.stillMay(code))

        clock.advance(SignInPresses.CODE_WINDOW)
        assertFalse(presses.stillMay(code), "a robot check that took too long: the code is the person's")
        assertTrue(presses.stillMay(login))

        on = false
        assertFalse(presses.stillMay(login))
    }

    @Test
    fun `a code page without a pressed Log in before it is left to the person`() {
        assertNull(presses.claim(SignInStep.CODE))
    }

    @Test
    fun `a claim the page didn't press is given back as it was`() {
        presses.claim(SignInStep.LOGIN)?.let(presses::release)
        assertEquals(SignInPresses.NOTHING, store.record)
        assertTrue(presses.mayPress(SignInStep.LOGIN))

        presses.claim(SignInStep.LOGIN)
        presses.claim(SignInStep.CODE)?.let(presses::release)
        assertEquals(SignInStep.LOGIN, store.record.step)
        assertTrue(presses.mayPress(SignInStep.CODE))
    }

    @Test
    fun `a late answer never gives back a newer claim`() {
        val old = presses.claim(SignInStep.LOGIN)!!
        presses.allowAgain()
        presses.claim(SignInStep.LOGIN)

        presses.release(old)

        assertEquals(SignInStep.LOGIN, store.record.step)
    }

    @Test
    fun `a restart keeps the wait, and a clock set back starts it over from now`() {
        presses.claim(SignInStep.LOGIN)
        assertFalse(make().mayPress(SignInStep.LOGIN))

        clock.advance(Duration.ofDays(-2))
        val restarted = make()
        assertFalse(restarted.mayPress(SignInStep.LOGIN), "the press time ahead of the clock is moved to now")
        assertEquals(listOf(clock.now()), store.record.logins)
        assertFalse(restarted.mayPress(SignInStep.CODE), "no code page is pressed on a guessed time")

        clock.advance(SignInPresses.LOGIN_SPACING)
        assertTrue(restarted.mayPress(SignInStep.LOGIN))
    }

    @Test
    fun `a clock set back closes a code page asked about first`() {
        presses.claim(SignInStep.LOGIN)

        clock.advance(Duration.ofDays(-2))
        val restarted = make()

        assertFalse(restarted.mayPress(SignInStep.CODE), "no code page is pressed on a guessed time")
        assertEquals(SignInStep.CODE, store.record.step)
        assertEquals(listOf(clock.now()), store.record.logins)
    }

    @Test
    fun `a saved sign-in or a fill asked for lifts the wait at once`() {
        presses.claim(SignInStep.LOGIN)
        presses.claim(SignInStep.CODE)

        presses.allowAgain()

        assertTrue(presses.mayPress(SignInStep.LOGIN))
        assertFalse(presses.mayPress(SignInStep.CODE), "the code waits for the next pressed Log in")
        assertEquals(SignInPresses.NOTHING, store.record)
    }

    @Test
    fun `nothing is claimed while the switch is off`() {
        on = false

        assertNull(presses.claim(SignInStep.LOGIN))
        assertFalse(presses.switchedOn)
        assertEquals(SignInPresses.NOTHING, store.record)
    }

    @Test
    fun `allowing again with nothing pressed writes nothing`() {
        presses.allowAgain()

        assertEquals(0, store.saves)
        assertTrue(sink.records.isEmpty())
    }

    private class MemoryPressedStore : PressedStepStore {
        var record = SignInPresses.NOTHING
        var saves = 0

        override fun load(): PressRecord = record

        override fun save(record: PressRecord) {
            this.record = record
            saves++
        }
    }
}
