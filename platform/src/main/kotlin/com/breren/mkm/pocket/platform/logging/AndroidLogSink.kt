/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.503885
+ Revised: 	2026/12/10 13:59:10.312273
*/

/*
 * Writes the model's structured log records to Android's log (logcat), one
 * line per record, tagged with the logger's name. Records below the sink's
 * level are dropped: release builds keep INFO and up, debug builds DEBUG.
 */
package com.breren.mkm.pocket.platform.logging

import android.util.Log
import com.breren.mkm.pocket.model.logging.LogLevel
import com.breren.mkm.pocket.model.logging.LogRecord
import com.breren.mkm.pocket.model.logging.LogSink

/** Android's log as a [LogSink]. */
class AndroidLogSink(
    private val minimum: LogLevel,
) : LogSink {
    override fun write(record: LogRecord) {
        if (record.level < minimum) return
        val message = record.message()
        when (record.level) {
            LogLevel.DEBUG -> Log.d(record.logger, message)
            LogLevel.INFO -> Log.i(record.logger, message)
            LogLevel.WARN -> Log.w(record.logger, message)
            LogLevel.ERROR -> Log.e(record.logger, message, record.error)
        }
    }
}
