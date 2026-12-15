/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.444854
+ Revised: 	2026/12/15 14:59:12.223667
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
            store.save(PressRecord(step, at))

            assertEquals(PressRecord(step, at), PreferencesPressedStepStore(preferences, log).load())
        }
    }

    @Test
    fun `a cleared step keeps the Log in time, and clearing both leaves nothing`() {
        store.save(PressRecord(SignInStep.LOGIN, at))

        store.save(PressRecord(null, at))
        assertEquals(PressRecord(null, at), store.load())

        store.save(SignInPresses.NOTHING)
        assertEquals(SignInPresses.NOTHING, store.load())
    }

    @Test
    fun `a damaged time reads as Log in pressed just now`() {
        preferences.edit().putString("log_in_pressed_at", "yesterday").apply()
        val before = Instant.ofEpochMilli(System.currentTimeMillis())

        val record = store.load()

        assertEquals(SignInStep.CODE, record.step)
        assertTrue(!record.loginPressedAt!!.isBefore(before))
        assertEquals(listOf("pressed_time_unreadable"), events)
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(record.loginPressedAt!!.toEpochMilli(), preferences.getLong("log_in_pressed_at", -1))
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
        assertTrue(!repaired.loginPressedAt!!.isBefore(before))
        assertEquals(listOf("pressed_time_missing"), events)
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(repaired.loginPressedAt!!.toEpochMilli(), preferences.getLong("log_in_pressed_at", -1))
    }

    @Test
    fun `a damaged time after Log in is moved to now and kept, its code step counted as done`() {
        preferences.edit().putString("sign_in_pressed", "LOGIN").apply()
        preferences.edit().putString("log_in_pressed_at", "yesterday").apply()
        val before = Instant.ofEpochMilli(System.currentTimeMillis())

        val first = store.load()

        assertEquals(SignInStep.CODE, first.step)
        assertTrue(!first.loginPressedAt!!.isBefore(before))
        assertTrue(!first.loginPressedAt!!.isAfter(Instant.now()))
        assertEquals("CODE", preferences.getString("sign_in_pressed", null))
        assertEquals(first.loginPressedAt!!.toEpochMilli(), preferences.getLong("log_in_pressed_at", -1))
    }

    @Test
    fun `a damaged step reads as a step pressed`() {
        preferences.edit().putString("sign_in_pressed", "SOMETHING").apply()

        assertEquals(SignInStep.CODE, store.load().step)
        assertEquals(listOf("pressed_step_unreadable", "pressed_time_missing"), events)
    }
}
