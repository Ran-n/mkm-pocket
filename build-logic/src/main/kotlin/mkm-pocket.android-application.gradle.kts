/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:06.095675
+ Revised: 	2026/12/10 13:59:01.708804
*/

// The Android application module (app): the SDK levels, Java 17 and lint
// shared with the libraries (mkm-pocket.android-common).

plugins {
    id("com.android.application")
    id("mkm-pocket.android-common")
}

android {
    compileSdk = AndroidLevels.COMPILE_SDK
    defaultConfig {
        minSdk = AndroidLevels.MIN_SDK
        targetSdk = AndroidLevels.TARGET_SDK
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
        lintConfig = rootProject.file("config/lint/lint.xml")
    }
}
