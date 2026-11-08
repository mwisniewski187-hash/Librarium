plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "pl.librarium"
    compileSdk = 35
    defaultConfig {
        applicationId = "pl.librarium.reader"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "0.16.0-research-desk"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            it.systemProperties["robolectric.dependency.repo.url"] = "https://repo.maven.apache.org/maven2"
            // In CI we prepare the exact SDK jar with Gradle, then deny runtime downloads.
            if (System.getenv("LIBRARIUM_ROBOLECTRIC_OFFLINE") == "true") {
                it.systemProperties["robolectric.offline"] = "true"
                it.systemProperties["robolectric.dependency.dir"] =
                    layout.buildDirectory.dir("robolectric-runtime").get().asFile.absolutePath
            }
        }
    }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// Robolectric 4.14.1 pins Android 15 to the 12650502-i7 instrumented runtime.
// Download through Gradle's normal dependency resolution/caching, not its un-retried
// MavenArtifactFetcher (which can hit HTTP 429 on CI).
val robolectricSdk35 = configurations.create("robolectricSdk35") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

tasks.register<org.gradle.api.tasks.Copy>("prefetchRobolectricSdk35") {
    from(robolectricSdk35)
    into(layout.buildDirectory.dir("robolectric-runtime"))
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // Stable Material 3 adaptive navigation suite for automatic rail/bar switching.
    implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.3.0")
    implementation("androidx.compose.material:material-icons-extended")
    // Coil 3.3.0 matches the Kotlin 2.2 toolchain. Local images only; no network fetcher.
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    // Custom EPUB paper/ink color wheel, pinned to Kotlin-2.2-compatible line.
    implementation("com.github.skydoves:colorpicker-compose:1.1.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // Roborazzi snapshots of real Jetpack Compose screens using JVM Robolectric.
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.77.0")
    add("robolectricSdk35", "org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
