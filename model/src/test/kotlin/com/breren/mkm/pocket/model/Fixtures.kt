/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:07.769342
+ Revised: 	2026/12/10 13:59:06.089162
*/

/*
 * Test stand-ins shared by the model's tests: a recording log sink, a
 * settable clock and a sample login.
 */
package com.breren.mkm.pocket.model

import com.breren.mkm.pocket.model.logging.LogLevel
import com.breren.mkm.pocket.model.logging.LogRecord
import com.breren.mkm.pocket.model.logging.LogSink
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.time.Clock
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import java.time.Duration
import java.time.Instant

/** Keeps every record written. */
class RecordingSink : LogSink {
    val records = mutableListOf<LogRecord>()

    override fun write(record: LogRecord) {
        records += record
    }

    fun events(level: LogLevel): List<String> = records.filter { it.level == level }.map { it.event }

    fun logger(): Logger = Logger.root(this)

    /** Every message written, for secret checks. */
    fun allText(): String = records.joinToString("\n") { it.message() }
}

/** A clock the test moves. */
class TestClock(
    var instant: Instant = Instant.parse("2026-12-01T10:00:00Z"),
) : Clock {
    override fun now(): Instant = instant

    fun advance(duration: Duration) {
        instant = instant.plus(duration)
    }
}

object Samples {
    /** RFC 6238's SHA-1 test key ("12345678901234567890") in base32. */
    const val RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    val login = CardmarketLogin("card-buyer", "correct horse battery staple", RFC_SECRET)
}
