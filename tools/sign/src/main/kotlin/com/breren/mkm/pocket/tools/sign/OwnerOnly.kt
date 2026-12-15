/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/14 22:45:42.739900
+ Revised: 	2026/12/14 23:00:40.167755
*/

/*
 * A fresh secret key is a plain file until it is encrypted (docs/development.md,
 * "Release keys"), so it is made readable by its owner alone before the
 * secret goes in: mode 600 where the file system has POSIX permissions, an
 * access list naming only the owner on Windows (where java.io.File's
 * setReadable(false, false) can't take anyone's access away).
 */
package com.breren.mkm.pocket.tools.sign

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermissions

/** Makes files readable and writable by their owner only. */
object OwnerOnly {
    /** Restricts [file] to its owner; [IOException] when the file system allows neither way. */
    fun restrict(file: File) {
        val path = file.toPath()
        val posix = Files.getFileAttributeView(path, PosixFileAttributeView::class.java)
        if (posix != null) {
            posix.setPermissions(PosixFilePermissions.fromString("rw-------"))
            return
        }
        val acl =
            Files.getFileAttributeView(path, AclFileAttributeView::class.java)
                ?: throw IOException("the file system keeps no permissions")
        acl.acl =
            listOf(
                AclEntry
                    .newBuilder()
                    .setType(AclEntryType.ALLOW)
                    .setPrincipal(acl.owner)
                    .setPermissions(AclEntryPermission.entries.toSet())
                    .build(),
            )
    }
}
