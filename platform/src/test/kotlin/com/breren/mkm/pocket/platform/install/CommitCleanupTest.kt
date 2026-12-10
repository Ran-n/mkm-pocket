/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 21:43:08.738533
+ Revised: 	2026/12/10 13:59:11.275337
*/

/*
 * A commit Android refuses releases the receiver and the session first,
 * then fails the install; a commit that works releases nothing.
 */
package com.breren.mkm.pocket.platform.install

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CommitCleanupTest {
    private val steps = mutableListOf<String>()

    @Test
    fun `a refused commit releases everything, then fails with the error`() {
        val refused = IOException("session gone")
        CommitCleanup.commitOrRelease(
            commit = { throw refused },
            release = { steps += "release" },
            fail = { steps += "fail:${it.message}" },
        )
        assertEquals(listOf("release", "fail:session gone"), steps)
    }

    @Test
    fun `a commit that works releases nothing and fails nothing`() {
        CommitCleanup.commitOrRelease(
            commit = { steps += "commit" },
            release = { steps += "release" },
            fail = { steps += "fail" },
        )
        assertEquals(listOf("commit"), steps)
    }
}
