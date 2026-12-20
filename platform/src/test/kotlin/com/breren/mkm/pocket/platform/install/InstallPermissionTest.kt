/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/19 23:54:00.393813
+ Revised: 	2026/12/19 23:54:00.393813
*/

/*
 * An install Android ended because the person first had to allow installs is
 * started once more; a real no, a failure, or installs still not allowed
 * end it as they are.
 */
package com.breren.mkm.pocket.platform.install

import com.breren.mkm.pocket.model.logging.LogSink
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.update.InstallReason
import com.breren.mkm.pocket.model.update.UpdateException
import com.breren.mkm.pocket.model.update.UpdateFailure
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InstallPermissionTest {
    private var allowed = false
    private var installs = 0
    private val permission = InstallPermission({ allowed }, Logger("test", LogSink { }))

    /** Each install: allows installs as the person would, then fails with the reason given for it, if any. */
    private fun install(vararg reasons: InstallReason?) =
        runBlocking {
            permission.installing {
                val reason = reasons[installs++]
                if (reason != null) throw UpdateException(UpdateFailure.Install(reason))
            }
        }

    @Test
    fun `an install ended by allowing installs is started again`() {
        runBlocking {
            permission.installing {
                installs++
                if (!allowed) {
                    allowed = true
                    throw UpdateException(UpdateFailure.Install(InstallReason.REFUSED))
                }
            }
        }

        assertEquals(2, installs)
    }

    @Test
    fun `a no with installs allowed all along is a no`() {
        allowed = true

        assertThrows(UpdateException::class.java) { install(InstallReason.REFUSED) }
        assertEquals(1, installs)
    }

    @Test
    fun `installs not allowed in the end stay refused`() {
        assertThrows(UpdateException::class.java) { install(InstallReason.REFUSED) }
        assertEquals(1, installs)
    }

    @Test
    fun `any other failure isn't tried again, nor is a second no`() {
        assertThrows(UpdateException::class.java) {
            runBlocking {
                permission.installing {
                    installs++
                    allowed = true
                    throw UpdateException(UpdateFailure.Install(InstallReason.NO_SPACE))
                }
            }
        }
        assertEquals(1, installs)

        installs = 0
        allowed = false
        assertThrows(UpdateException::class.java) {
            runBlocking {
                permission.installing {
                    installs++
                    allowed = true
                    throw UpdateException(UpdateFailure.Install(InstallReason.REFUSED))
                }
            }
        }
        assertEquals(2, installs)
    }

    @Test
    fun `an install that works runs once`() {
        install(null)

        assertEquals(1, installs)
    }
}
