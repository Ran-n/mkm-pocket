/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:07.358865
+ Revised: 	2026/12/10 14:00:59.764194
*/

/*
 * The release public keys built into the app. The first signs every
 * release; the second is the backup, kept only in the owner's KeePass for
 * a key rotation. The app accepts a release signed by either, so the backup
 * can sign the release that brings a new signing key. README "Check that a
 * download is genuine" lists both in minisign's form, and SignToolTest
 * (tools/sign) keeps the README and this list equal.
 */
package com.breren.mkm.pocket.model.update.signature

/** The trusted release keys, signing key first. */
object ReleaseKeys {
    val BUILT_IN: List<ReleaseKey> =
        listOf(
            ReleaseKey.fromHex(SIGNING_KEY_HEX),
            ReleaseKey.fromHex(BACKUP_KEY_HEX),
        )
}

private const val SIGNING_KEY_HEX = "5586117da74a21764cff183b41ff9d4eb2a951e3aaf231d77754c6b81a0dc96c"
private const val BACKUP_KEY_HEX = "45c8604007f1cb56e29f13cdde61c6991a4eb2a7377441b2bcfff1c40b431a1f"
