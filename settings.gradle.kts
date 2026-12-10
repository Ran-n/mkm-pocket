/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.962059
+ Revised: 	2026/12/10 13:59:58.134471
*/

// mkm-pocket: Cardmarket on the phone, signed in, behind the fingerprint. Modules follow the
// approved Kotlin + Android skeleton (docs/design-decisions.md): app, model,
// platform, ui, plus the signing tool under tools/ and the convention
// plugins in build-logic/.

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "mkm-pocket"

include(":app", ":model", ":platform", ":ui", ":tools:sign")
