/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.349264
+ Revised: 	2026/12/10 13:59:09.869023
*/

/*
 * Small facts about the phone the model asks for: the clocks (monotonic for the
 * lock and download limits, so changing the date can't unlock the app; the
 * wall clock for "checked at" times), and where update settings are kept.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.core.content.edit
import com.breren.mkm.pocket.model.time.Clock
import com.breren.mkm.pocket.model.update.UpdateSettings
import com.breren.mkm.pocket.model.update.UpdateSettingsStore
import com.breren.mkm.pocket.model.update.Version
import java.time.Instant

/** Time since boot: never goes back, unaffected by the phone's date. */
object MonotonicClock : Clock {
    override fun now(): Instant = Instant.ofEpochMilli(SystemClock.elapsedRealtime())
}

/** The phone's date and time, for times saved across runs. */
object WallClock : Clock {
    override fun now(): Instant = Instant.now()
}

/** [UpdateSettings] in shared preferences (excluded from backups like everything else). */
class PreferencesUpdateSettingsStore(
    private val preferences: SharedPreferences,
) : UpdateSettingsStore {
    override fun load(): UpdateSettings =
        UpdateSettings(
            checkAutomatically = preferences.getBoolean(AUTOMATIC, true),
            lastCheck = preferences.getLong(LAST_CHECK, NEVER).takeIf { it != NEVER }?.let(Instant::ofEpochSecond),
            skippedVersion =
                preferences
                    .getString(SKIPPED, null)
                    ?.takeIf { it.length <= MAX_VERSION_LENGTH && Version.parse(it) != null },
        )

    override fun save(settings: UpdateSettings) {
        preferences.edit {
            putBoolean(AUTOMATIC, settings.checkAutomatically)
            putLong(LAST_CHECK, settings.lastCheck?.epochSecond ?: NEVER)
            putString(SKIPPED, settings.skippedVersion)
        }
    }

    private companion object {
        const val AUTOMATIC = "check_automatically"
        const val LAST_CHECK = "last_check"
        const val SKIPPED = "skipped_version"
        const val NEVER = -1L
        const val MAX_VERSION_LENGTH = 64
    }
}
