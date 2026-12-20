/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:07.177244
+ Revised: 	2026/12/19 23:56:53.822984
*/

/*
 * The current time, injected wherever a rule depends on it (the lock, the
 * update schedule, download limits, the sign-in code) so tests set it. The
 * lock and the download limits use the monotonic clock
 * (app/PocketContainer.kt), so changing the phone's date can't unlock the
 * app or stretch a download; the code and the update schedule use the wall
 * clock, as an authenticator code and a day's count of presses are about the date.
 */
package com.breren.mkm.pocket.model.time

import java.time.Instant

/** A source of the current time. */
fun interface Clock {
    fun now(): Instant
}
