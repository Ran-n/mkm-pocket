/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.608536
+ Revised: 	2026/12/15 10:11:20.608536
*/

/*
 * The sign-in step the app last pressed (SignInPresses) in shared
 * preferences, so a restart doesn't buy a failed sign-in another try. A
 * value that isn't a step (edited or damaged preferences) reads as a step
 * pressed: the person presses the next form, rather than the app pressing
 * one that may have failed.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences
import androidx.core.content.edit
import com.breren.mkm.pocket.model.browse.PressedStepStore
import com.breren.mkm.pocket.model.browse.SignInStep

/** [PressedStepStore] in shared preferences. */
class PreferencesPressedStepStore(
    private val preferences: SharedPreferences,
) : PressedStepStore {
    override fun load(): SignInStep? {
        val text = preferences.getString(PRESSED, null) ?: return null
        return SignInStep.entries.firstOrNull { it.name == text } ?: SignInStep.CODE
    }

    override fun save(step: SignInStep?) {
        preferences.edit { if (step == null) remove(PRESSED) else putString(PRESSED, step.name) }
    }

    private companion object {
        const val PRESSED = "sign_in_pressed"
    }
}
