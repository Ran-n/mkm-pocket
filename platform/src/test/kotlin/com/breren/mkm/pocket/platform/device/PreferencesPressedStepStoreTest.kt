/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.444854
+ Revised: 	2026/12/19 23:56:54.865498
*/

/*
 * The record of what was pressed survives a restart, clearing it leaves
 * nothing, a stored step that isn't one reads as pressed and a time that
 * isn't one (or is missing) as Log in and its code pressed just now, each
 * with a warning and the repair kept, so the app
 * never presses a form that may have failed.
 */
package com.breren.mkm.pocket.platform.device

import com.breren.mkm.pocket.model.browse.PressRecord
import com.breren.mkm.pocket.model.browse.SignInPresses
import com.breren.mkm.pocket.model.browse.SignInStep
import com.breren.mkm.pocket.model.logging.LogRecord
import com.breren.mkm.pocket.model.logging.LogSink
import com.breren.mkm.pocket.model.logging.Logger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PreferencesPressedStepStoreTest {
    private val preferences = MemoryPreferences()
    private val events = mutableListOf<String>()
    private val log = Logger("test", LogSink { record: LogRecord -> events += record.event })
    private val store = PreferencesPressedStepStore(preferences, log)
    private val at = Instant.ofEpochMilli(1_765_000_000_000)

    @Test
    fun `nothing pressed at first`() {
        assertEquals(SignInPresses.NOTHING, store.load())
    }

    @Test
    fun `each step and the Log in time come back after a restart`() {
        SignInStep.entries.forEach { step ->
            store.save(PressRecord(step, listOf(at)))

            assertEquals(PressRecord(step, listOf(at)), PreferencesPressedStepStore(preferences, log).load())
        }
    }

    @Test
    fun `a cleared step keeps the Log in time, and clearing both leaves nothing`() {
        store.save(PressRecord(SignInStep.LOGIN, listOf(at)))

        store.save(PressRecord(null, listOf(at)))
        assertEquals(PressRecord(null, listOf(at)), store.load())

        store.save(SignInPresses.NOTHING)
        assertEquals(SignInPresses.NOTHING, store.load())
    }

    @Test
    fun `a damaged time reads as Log in pressed just now`() {
        preferences.edit().putString("log_in_pressed_at", "yesterday").apply()
        val before = Instant.ofEpochMilli(System.currentTimeMillis())

        val record = store.load()

        assertEquals(SignInStep.CODE, record.step)
        assertTrue(!record.logins.single().isBefore(before))
        assertEquals(listOf("pressed_time_unreadable"), events)
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(
            record.logins
                .single()
                .toEpochMilli()
                .toString(),
            preferences.getString("log_in_presses", null),
        )
    }

    @Test
    fun `a step stored as another type reads as a step pressed`() {
        preferences.edit().putLong("sign_in_pressed", 1).apply()

        assertEquals(SignInStep.CODE, store.load().step)
        assertEquals(listOf("pressed_step_unreadable", "pressed_time_missing"), events)
    }

    @Test
    fun `a step without its time counts as Log in and its code pressed now, and the repair is kept`() {
        preferences.edit().putString("sign_in_pressed", "LOGIN").apply()
        val before = Instant.ofEpochMilli(System.currentTimeMillis())

        val repaired = store.load()

        assertEquals("no code page is pressed on a guessed time", SignInStep.CODE, repaired.step)
        assertTrue(!repaired.logins.single().isBefore(before))
        assertEquals(listOf("pressed_time_missing"), events)
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(
            repaired.logins
                .single()
                .toEpochMilli()
                .toString(),
            preferences.getString("log_in_presses", null),
        )
    }

    @Test
    fun `a damaged time after Log in is moved to now and kept, its code step counted as done`() {
        preferences.edit().putString("sign_in_pressed", "LOGIN").apply()
        preferences.edit().putString("log_in_pressed_at", "yesterday").apply()
        val before = Instant.ofEpochMilli(System.currentTimeMillis())

        val first = store.load()

        assertEquals(SignInStep.CODE, first.step)
        assertTrue(!first.logins.single().isBefore(before))
        assertTrue(!first.logins.single().isAfter(Instant.now()))
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(
            first.logins
                .single()
                .toEpochMilli()
                .toString(),
            preferences.getString("log_in_presses", null),
        )
    }

    @Test
    fun `several Log in times come back in order`() {
        val record = PressRecord(SignInStep.LOGIN, listOf(at, at.plusSeconds(3_600), at.plusSeconds(7_200)))

        store.save(record)

        assertEquals(record, PreferencesPressedStepStore(preferences, log).load())
    }

    @Test
    fun `the single time 0_3_0 kept is read, and replaced at the next save`() {
        preferences.edit().putString("sign_in_pressed", "CODE").apply()
        preferences.edit().putLong("log_in_pressed_at", at.toEpochMilli()).apply()

        val record = store.load()
        assertEquals(PressRecord(SignInStep.CODE, listOf(at)), record)

        store.save(record)
        assertEquals(false, preferences.contains("log_in_pressed_at"))
        assertEquals(record, store.load())
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `a list holding anything but times reads as Log in pressed just now`() {
        preferences.edit().putString("sign_in_pressed", "LOGIN").apply()
        preferences.edit().putString("log_in_presses", "${at.toEpochMilli()},soon").apply()

        assertEquals(SignInStep.CODE, store.load().step)
        assertEquals(listOf("pressed_time_unreadable"), events)
        assertTrue(
            !store
                .load()
                .logins
                .single()
                .isBefore(at),
        )
    }

    @Test
    fun `a damaged step reads as a step pressed`() {
        preferences.edit().putString("sign_in_pressed", "SOMETHING").apply()

        assertEquals(SignInStep.CODE, store.load().step)
        assertEquals(listOf("pressed_step_unreadable", "pressed_time_missing"), events)
    }
}
