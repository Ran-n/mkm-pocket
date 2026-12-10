/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.236750
+ Revised: 	2026/12/10 13:59:09.100947
*/

// :platform — Android access behind :model's interfaces: the Keystore key and
// biometric prompt, the encrypted login vault, HTTP (OkHttp, for updates),
// the Cardmarket web view and its form filling, the package installer and
// logging.

plugins {
    id("mkm-pocket.android-library")
}

android {
    namespace = "com.breren.mkm.pocket.platform"
}

dependencies {
    api(project(":model"))
    implementation(libs.kotlinx.coroutines.android)
    api(libs.okhttp)
    implementation(libs.core)
    implementation(libs.fragment)
    implementation(libs.biometric)

    testImplementation(libs.junit4)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
