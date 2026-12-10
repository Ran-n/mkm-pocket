/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:06.538803
+ Revised: 	2026/12/10 13:59:03.390935
*/

/*
 * The facts the About screen shows (ui/.../AboutScreen.kt): the app, its
 * version and build, the author, the publisher, the license and the links.
 * The version comes from the build (gradle.properties via BuildConfig),
 * never typed here.
 */
package com.breren.mkm.pocket.model.about

import com.breren.mkm.pocket.model.update.BuildKind
import com.breren.mkm.pocket.model.update.ReleaseTarget

/** One bundled third-party component and its license. */
data class ThirdParty(
    val name: String,
    val license: String,
)

/** Everything About shows. */
data class AboutInfo(
    val version: String,
    val versionCode: Long,
    val build: BuildKind,
) {
    val appName: String = ReleaseTarget.APP_NAME
    val author: String = AUTHOR
    val authorEmail: String = AUTHOR_EMAIL
    val company: String = COMPANY
    val companyUrl: String = COMPANY_URL
    val license: String = LICENSE
    val links: AboutLinks = AboutLinks()
    val thirdParty: List<ThirdParty> = THIRD_PARTY

    companion object {
        const val AUTHOR = "Ran#"
        const val AUTHOR_EMAIL = "ran.hash@proton.me"
        const val COMPANY = "Breren"
        const val COMPANY_URL = "https://breren.com"

        /** Read from the LICENSE file's "Version" line; a test keeps the two equal. */
        const val LICENSE = "PayBack License (PBL) v2.0"

        val THIRD_PARTY: List<ThirdParty> =
            listOf(
                ThirdParty("AndroidX, Jetpack Compose", "Apache License 2.0"),
                ThirdParty("Kotlin, kotlinx.coroutines, kotlinx.serialization", "Apache License 2.0"),
                ThirdParty("OkHttp", "Apache License 2.0"),
                ThirdParty("Bouncy Castle", "Bouncy Castle License (MIT)"),
            )
    }
}

/** The project's public links. */
data class AboutLinks(
    val source: String = "https://github.com/Ran-n/mkm-pocket",
    val releases: String = "https://github.com/Ran-n/mkm-pocket/releases",
    val gitlabReleases: String = "https://gitlab.com/Ran-n/mkm-pocket/-/releases",
    val codebergReleases: String = "https://codeberg.org/Ran-n/mkm-pocket/releases",
    val changelog: String = "https://github.com/Ran-n/mkm-pocket/blob/main/CHANGELOG.md",
    val issues: String = "https://github.com/Ran-n/mkm-pocket/issues",
)
