/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.608536
+ Revised: 	2026/12/15 14:59:03.984558
*/

/*
 * What the app last pressed (SignInPresses' PressRecord) in shared
 * preferences: the step pressed last, and when Log in last was, so a
 * restart buys a failed sign-in no other try. A
 * step that isn't one (edited or damaged preferences) reads as a step
 * pressed, and a time that isn't one (or a step without its time) as Log
 * in and its code step pressed just now, each with a warning: the person
 * presses the next form, rather than the app pressing one that may have
 * failed, and no code page is pressed on a guessed time. Written at once (commit): the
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
        val at = loginTime()
        // A step without its time, or a time that couldn't be read (damaged preferences): Log in counts as pressed
        // just now, and its code step as done too, so no code page is pressed on a guessed time. The repair is kept.
        if (at == GUESSED || (step != null && at == null)) {
            if (at == null) log.warn("pressed_time_missing")
            return PressRecord(SignInStep.CODE, nowInMillis()).also(::save)
        }
        return PressRecord(step, at)
    }

    override fun save(record: PressRecord) {
        preferences.edit(commit = true) {
            val step = record.step
            if (step == null) remove(PRESSED) else putString(PRESSED, step.name)
            val at = record.loginPressedAt
            if (at == null) remove(LOGIN_AT) else putLong(LOGIN_AT, at.toEpochMilli())
        }
    }

    // A time stored as something else (damaged preferences) is GUESSED: load() replaces it.
    private fun loginTime(): Instant? {
        val millis =
            try {
                preferences.getLong(LOGIN_AT, NONE)
            } catch (_: ClassCastException) {
                log.warn("pressed_time_unreadable")
                return GUESSED
            }
        return millis.takeIf { it != NONE }?.let(Instant::ofEpochMilli)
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
        const val LOGIN_AT = "log_in_pressed_at"
        const val NONE = -1L
        val GUESSED: Instant = Instant.MIN
    }
}
