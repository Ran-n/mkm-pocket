/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:46:03.986671
+ Revised: 	2026/12/11 12:23:37.626643
*/

/*
 * The update settings survive a restart as they were saved, start with
 * automatic checks on and no last check, and a skipped version that isn't
 * one (edited or corrupted preferences) is dropped instead of trusted.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences
import com.breren.mkm.pocket.model.update.UpdateSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PreferencesUpdateSettingsStoreTest {
    private val preferences = MemoryPreferences()
    private val store = PreferencesUpdateSettingsStore(preferences)

    @Test
    fun `nothing saved means automatic checks and never checked`() {
        val settings = store.load()
        assertTrue(settings.checkAutomatically)
        assertNull(settings.lastCheck)
        assertNull(settings.skippedVersion)
    }

    @Test
    fun `what is saved comes back`() {
        val saved = UpdateSettings(false, Instant.ofEpochSecond(1_765_000_000), "1.2.3")
        store.save(saved)
        assertEquals(saved, PreferencesUpdateSettingsStore(preferences).load())
    }

    @Test
    fun `clearing the skipped version and the last check is kept`() {
        store.save(UpdateSettings(true, Instant.ofEpochSecond(1), "1.2.3"))
        store.save(UpdateSettings(true, null, null))
        assertEquals(UpdateSettings(true, null, null), store.load())
    }

    @Test
    fun `a skipped version that isn't a version is dropped`() {
        preferences.edit().putString("skipped_version", "not-a-version").apply()
        assertNull(store.load().skippedVersion)
        preferences.edit().putString("skipped_version", "1." + "9".repeat(100) + ".0").apply()
        assertNull(store.load().skippedVersion)
    }
}
