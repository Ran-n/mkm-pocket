/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.608536
+ Revised: 	2026/12/19 23:56:54.661709
*/

/*
 * What the app last pressed (SignInPresses' PressRecord) in shared
 * preferences: the step pressed last, and when Log in was pressed in the
 * last day, so a restart buys a failed sign-in no other try. 0.3.0 kept
 * only the last time, under its own name: it is read until the first save.
 * A step that isn't one (edited or damaged preferences) reads as a step
 * pressed, and times that aren't (or a step without any) as Log in and its
 * code step pressed just now, each with a warning: the person presses the
 * next form, rather than the app pressing one that may have failed, and no
 * code page is pressed on a guessed time. Written at once (commit): the
 * click it records may start a navigation that ends the process.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences
import androidx.core.content.edit
import com.breren.mkm.pocket.model.browse.PressRecord
import com.breren.mkm.pocket.model.browse.PressedStepStore
import com.breren.mkm.pocket.model.browse.SignInStep
import com.breren.mkm.pocket.model.logging.Logger
import java.time.Instant

/** [PressedStepStore] in shared preferences. */
class PreferencesPressedStepStore(
    private val preferences: SharedPreferences,
    private val log: Logger,
) : PressedStepStore {
    override fun load(): PressRecord {
        val step = stepOf()
        val logins = loginTimes()
        if (logins != null && (step == null || logins.isNotEmpty())) return PressRecord(step, logins)
        // A step without its time, or times that couldn't be read (damaged preferences): Log in counts as pressed
        // just now, and its code step as done too, so no code page is pressed on a guessed time. The repair is kept.
        if (logins != null) log.warn("pressed_time_missing")
        return PressRecord(SignInStep.CODE, listOf(nowInMillis())).also(::save)
    }

    override fun save(record: PressRecord) {
        preferences.edit(commit = true) {
            val step = record.step
            if (step == null) remove(PRESSED) else putString(PRESSED, step.name)
            remove(LAST_LOGIN_0_3_0)
            if (record.logins.isEmpty()) {
                remove(LOGINS)
            } else {
                putString(LOGINS, record.logins.joinToString(SEPARATOR) { it.toEpochMilli().toString() })
            }
        }
    }

    /** When Log in was pressed, or null when what is stored can't be read (damaged preferences). */
    private fun loginTimes(): List<Instant>? =
        try {
            val stored = preferences.getString(LOGINS, null)
            stored?.split(SEPARATOR)?.map { Instant.ofEpochMilli(it.toLong()) } ?: lastLoginOf030()
        } catch (_: ClassCastException) {
            unreadable()
        } catch (_: NumberFormatException) {
            unreadable()
        }

    private fun lastLoginOf030(): List<Instant> =
        listOf(preferences.getLong(LAST_LOGIN_0_3_0, NONE)).filter { it != NONE }.map(Instant::ofEpochMilli)

    private fun unreadable(): List<Instant>? {
        log.warn("pressed_time_unreadable")
        return null
    }

    // A step stored as anything else (damaged preferences) reads as a step pressed.
    private fun stepOf(): SignInStep? {
        val text =
            try {
                preferences.getString(PRESSED, null) ?: return null
            } catch (_: ClassCastException) {
                null
            }
        return SignInStep.entries.firstOrNull { it.name == text }
            ?: SignInStep.CODE.also { log.warn("pressed_step_unreadable") }
    }

    // As stored: milliseconds, so what is read back equals what was kept.
    private fun nowInMillis(): Instant = Instant.ofEpochMilli(System.currentTimeMillis())

    private companion object {
        const val PRESSED = "sign_in_pressed"
        const val LOGINS = "log_in_presses"
        const val LAST_LOGIN_0_3_0 = "log_in_pressed_at"
        const val SEPARATOR = ","
        const val NONE = -1L
    }
}
