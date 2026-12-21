// Over-the-air updates need a rising versionCode: use the commit count.
val gitCommitCount: Int = providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
    .standardOutput.asText.get().trim().toIntOrNull() ?: 1

// The release tag this build belongs to (e.g. "20261129-1100"), used by the
// GitHub auto-update check. Pass -PbuildTag=<tag> or set BUILD_TAG when
// building a release; plain dev builds get "dev" and are offered any release.
val buildTag: String = (project.findProperty("buildTag") as String?)
    ?: System.getenv("BUILD_TAG") ?: "dev"

// The newest changes, shown once on the Echo after an update.
val whatsNew: String = providers.exec { commandLine("git", "log", "-6", "--format=%s") }
    .standardOutput.asText.get().trim().lines().filter { it.isNotBlank() }
    .joinToString("\n") { "• " + it.trim() }

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// JA fork build note: this build environment cannot accept the Gradle Worker
// Daemon's localhost connection (child-process TCP is intercepted; verified
// 2026-11-29: a Java client cannot connect to a Java server on 127.0.0.1 in
// the same shell). AGP 9 always runs JavaCompile in a worker daemon and
// ignores options.isFork, so the javac tasks are disabled instead. This is
// safe here: the project contains no .java sources at all (main and test
// source sets are 100% Kotlin), so these tasks would produce empty output.
tasks.configureEach {
    if (name.contains("JavaWithJavac")) enabled = false
}

// Verification-only task for this build environment: the Gradle Test worker
// also talks back over a localhost socket, which this environment intercepts
// (its result processor never connects, so testDebugUnitTest fails inside
// Gradle's own test infrastructure, not in the tests). This task runs the
// same compiled unit tests with the stock JUnit console runner in a plain
// JavaExec process (stdio only, no socket), reusing the test task's exact
// runtime classpath. Test failures still fail the build.
tasks.register<JavaExec>("runUnitTestsDirect") {
    description = "Runs the debug unit tests with JUnitCore directly (no Gradle test worker)."
    group = "verification"
    dependsOn("compileDebugUnitTestKotlin", "processDebugUnitTestJavaRes", "bundleDebugClassesToRuntimeJar")
    val testTask = tasks.named<Test>("testDebugUnitTest")
    mainClass.set("org.junit.runner.JUnitCore")
    doFirst {
        classpath = testTask.get().classpath
        val classesDir = layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes").get().asFile
        val names = classesDir.walkTopDown()
            .filter { it.isFile && it.name.endsWith("Test.class") && !it.name.contains("$") }
            .map { it.relativeTo(classesDir).path.removeSuffix(".class").replace(File.separatorChar, '.') }
            .sorted().toList()
        check(names.isNotEmpty()) { "no test classes found in $classesDir" }
        args = names
        logger.lifecycle("runUnitTestsDirect: ${names.size} test classes")
    }
}

android {
    namespace = "com.rusty.museecho"

    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        // Round 77: renamed to エコーダッシュボード (Echo Dashboard).
        // The muse-echo features are gone, so the app starts over under a
        // new applicationId: it installs as a NEW app alongside the old
        // ミューズホーム (com.yyoo.echoshow5muse), which can then be
        // uninstalled. Version restarts at 1.0 / code 1 (first release
        // under the new name); the BUILD_TAG mechanism is unchanged.
        applicationId = "com.yyoo.echodashboard"
        // The Echo Show 5 runs LineageOS 18 (Android 11 / API 30).
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // Primary-dex keep list (round-11 lightweighting, item 3):
        // in the shipped multidex APK the launcher activity was NOT
        // in classes.dex (it sat in classes3.dex — verified with
        // dexdump on MuseHome.apk), so first launch pays extra dex
        // loads. Keep the entry class in the primary dex; see
        // multidex-rules.txt.
        multiDexKeepFile = file("multidex-rules.txt")
        buildConfigField("String", "BUILD_TAG", "\"" + buildTag.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
        buildConfigField("String", "WHATS_NEW", "\"" + whatsNew.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"")
        // Locale resources (round-6 lightweighting): the app itself
        // ships Japanese and English strings only, but the AndroidX
        // libraries bundle dozens of locales' worth of resources
        // into the APK. Keep just the two the app ships; every other
        // locale falls back to them, which is what it did anyway —
        // the app has no other translations to show.
        ndk {
            // Echo Show 5 is 32-bit (armeabi-v7a); arm64-v8a is added so the
            // same APK also installs on modern 64-bit-only phones for testing.
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    buildTypes {
        release {
            // The Echo Show's CPU is slow: shrink and optimize with R8 (debug
            // builds are several times slower for Compose).
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Same key as the debug builds so it installs over them in place and
            // keeps the pairing.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }

    // See the locale note in defaultConfig (round-6 lightweighting):
    // keep only the ja/en resources in the APK.
    androidResources {
        localeFilters += listOf("ja", "en")
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

// Compose stability configuration (round-11 lightweighting, item 5):
// the listed types are data classes whose every property is a
// primitive or a String (verified by hand — no List/Map/interface
// properties), so the compiler may treat them as stable. See
// compose_compiler_config.conf.
composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose_compiler_config.conf"))
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    // HTTP for the GitHub update check/download (the dashboard page
    // does its own fetching inside the WebView).
    implementation(libs.okhttp)
    // BouncyCastle for the echo-muse protocol stack (§91): Pairing v5
    // HKDF / P-256 and the Noise X25519 primitives.
    implementation(libs.bouncycastle)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    // Real org.json on the unit-test classpath (the android.jar stub
    // throws): the echo-muse protocol tests and vectors need it.
    testImplementation(libs.json)
}

