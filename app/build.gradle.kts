/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:02.900971
+ Revised: 	2026/12/20 01:01:28.382346
*/

// :app — the Android application: the entry Activity, the wiring of every
// concrete type (PocketContainer), the manifest. Release builds come out
// unsigned (packaging/android/sign-release.sh signs them with apksigner, so
// the keystore never meets Gradle or CI) and carry their update target from
// MKM_POCKET_RELEASE_TARGET; any other build is a build from source.

plugins {
    id("mkm-pocket.android-application")
    id("mkm-pocket.compose")
}

val appVersion: String = providers.gradleProperty("mkmPocketVersion").get()
val releaseTarget: String = providers.environmentVariable("MKM_POCKET_RELEASE_TARGET").getOrElse("")

/** 1.2.3 -> 10203: each part up to 99, so a newer version always installs over an older one. */
fun versionCodeOf(version: String): Int {
    val (major, minor, patch) = version.substringBefore('-').split('.').map(String::toInt)
    require(minor < 100 && patch < 100) { "version parts above 99 don't fit the version code: $version" }
    return major * 10_000 + minor * 100 + patch
}

android {
    namespace = "com.breren.mkm.pocket.app"

    defaultConfig {
        applicationId = "com.breren.mkm.pocket"
        versionName = appVersion
        versionCode = versionCodeOf(appVersion)
        testInstrumentationRunner = "com.breren.mkm.pocket.app.PocketTestRunner"
        // Each instrumented test in a fresh process with no saved login (Test Orchestrator).
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        buildConfigField("String", "RELEASE_TARGET", "\"\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "RELEASE_TARGET", "\"$releaseTarget\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        animationsDisabled = true
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    packaging {
        resources.excludes += listOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/DEPENDENCIES")
    }
}

// PublicSourceTest reads the whole repository and the release APK: nothing may name a server.
val releaseApkDir = layout.buildDirectory.dir("outputs/apk/release")
val repoRoot: String = rootDir.absolutePath
tasks.withType<Test>().configureEach {
    dependsOn("assembleRelease")
    systemProperty("mkmPocket.repoRoot", repoRoot)
    systemProperty("mkmPocket.releaseApkDir", releaseApkDir.get().asFile.absolutePath)
    // The repository is its input, which Gradle doesn't track here: always run.
    outputs.upToDateWhen { false }
}

// The device tests install, wipe and at the end uninstall the app on every device Gradle sees, and the uninstall runs
// even where the install was refused: a phone plugged in meanwhile loses the real app and its saved sign-in. So they
// only run pinned to emulators; Gradle itself keeps to the devices ANDROID_SERIAL names.
val testDevices = providers.environmentVariable("ANDROID_SERIAL").orElse("")
tasks.matching { it.name.startsWith("connected") || it.name == "uninstallAll" }.configureEach {
    val devices = testDevices
    doFirst {
        val serials = devices.get().split(',').map(String::trim)
        check(serials.all { it.matches(Regex("""emulator-\d+""")) }) {
            "Set ANDROID_SERIAL to the emulator (ANDROID_SERIAL=emulator-5554): these tasks uninstall the app, " +
                "with its saved sign-in, from every connected phone."
        }
    }
}

val licenseAsset =
    tasks.register<LicenseAsset>("licenseAsset") {
        license.set(rootProject.layout.projectDirectory.file("LICENSE"))
        outputDir.set(layout.buildDirectory.dir("generated/licenseAsset"))
    }

androidComponents {
    onVariants { variant -> variant.sources.assets?.addGeneratedSourceDirectory(licenseAsset, LicenseAsset::outputDir) }
}

dependencies {
    implementation(project(":model"))
    implementation(project(":platform"))
    implementation(project(":ui"))
    implementation(libs.activity.compose)
    implementation(libs.fragment)
    implementation(libs.lifecycle.process)
    implementation(libs.lifecycle.runtime.compose)

    testImplementation(libs.junit4)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.okhttp.tls)
    androidTestImplementation(libs.androidx.test.services.storage)
    androidTestImplementation(libs.biometric)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestUtil(libs.androidx.test.services)
}
