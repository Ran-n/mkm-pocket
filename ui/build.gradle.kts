/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.148303
+ Revised: 	2026/12/10 16:53:58.756635
*/

// :ui — the Compose screens and theme (light and dark), strings in English
// and Spanish. Draws from :model's state; never touches :platform.

plugins {
    id("mkm-pocket.android-library")
    id("mkm-pocket.compose")
}

android {
    namespace = "com.breren.mkm.pocket.ui"
}

dependencies {
    api(project(":model"))
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.material3)
    implementation(libs.compose.ui.graphics)

    testImplementation(libs.junit4)
}
