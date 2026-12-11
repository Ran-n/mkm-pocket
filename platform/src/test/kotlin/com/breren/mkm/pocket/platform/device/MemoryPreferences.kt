/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:32:54.319233
+ Revised: 	2026/12/11 09:32:54.319233
*/

/*
 * SharedPreferences in memory, for the preference stores' tests.
 */
package com.breren.mkm.pocket.platform.device

import android.content.SharedPreferences

/** SharedPreferences in memory, for what the store uses. */
internal class MemoryPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = values.toMap()

    override fun getString(
        key: String,
        defValue: String?,
    ): String? = values[key] as String? ?: defValue

    override fun getStringSet(
        key: String,
        defValues: Set<String>?,
    ): Set<String>? = defValues

    override fun getInt(
        key: String,
        defValue: Int,
    ): Int = values[key] as Int? ?: defValue

    override fun getLong(
        key: String,
        defValue: Long,
    ): Long = values[key] as Long? ?: defValue

    override fun getFloat(
        key: String,
        defValue: Float,
    ): Float = values[key] as Float? ?: defValue

    override fun getBoolean(
        key: String,
        defValue: Boolean, // flag-ok: SharedPreferences' own signature
    ): Boolean = values[key] as Boolean? ?: defValue

    override fun contains(key: String): Boolean = key in values

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = Unit

    private inner class Editor : SharedPreferences.Editor {
        private val changes = mutableMapOf<String, Any?>()

        override fun putString(
            key: String,
            value: String?,
        ) = apply { changes[key] = value }

        override fun putStringSet(
            key: String,
            values: Set<String>?,
        ) = apply { changes[key] = values }

        override fun putInt(
            key: String,
            value: Int,
        ) = apply { changes[key] = value }

        override fun putLong(
            key: String,
            value: Long,
        ) = apply { changes[key] = value }

        override fun putFloat(
            key: String,
            value: Float,
        ) = apply { changes[key] = value }

        override fun putBoolean(
            key: String,
            value: Boolean, // flag-ok: SharedPreferences.Editor's own signature
        ) = apply { changes[key] = value }

        override fun remove(key: String) = apply { changes[key] = null }

        override fun clear() = apply { values.clear() }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
            changes.clear()
        }
    }
}
