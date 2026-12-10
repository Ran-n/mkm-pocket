/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:45:47.995369
+ Revised: 	2026/12/10 13:59:11.825012
*/

/*
 * A logger for the platform's JVM tests that keeps nothing.
 */
package com.breren.mkm.pocket.platform.network

import com.breren.mkm.pocket.model.logging.LogSink
import com.breren.mkm.pocket.model.logging.Logger

/** Logs to nowhere. */
val quietLog = Logger("test", LogSink { })
