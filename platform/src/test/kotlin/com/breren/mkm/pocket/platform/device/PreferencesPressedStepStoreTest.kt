/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:11:20.444854
+ Revised: 	2026/12/15 10:11:20.444854
*/

/*
 * The step last pressed survives a restart, clearing it leaves nothing, and
 * a stored value that isn't a step reads as pressed, so the app never
 * presses a form that may have failed.
 */
package com.breren.mkm.pocket.platform.device

import com.breren.mkm.pocket.model.browse.SignInStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferencesPressedStepStoreTest {
    private val preferences = MemoryPreferences()
    private val store = PreferencesPressedStepStore(preferences)

    @Test
    fun `nothing pressed at first`() {
        assertNull(store.load())
    }

    @Test
    fun `each step comes back after a restart`() {
        SignInStep.entries.forEach { step ->
            store.save(step)

            assertEquals(step, PreferencesPressedStepStore(preferences).load())
        }
    }

    @Test
    fun `clearing the step leaves nothing pressed`() {
        store.save(SignInStep.LOGIN)

        store.save(null)

        assertNull(store.load())
    }

    @Test
    fun `a damaged value reads as a step pressed`() {
        preferences.edit().putString("sign_in_pressed", "SOMETHING").apply()

        assertEquals(SignInStep.CODE, store.load())
    }
}
