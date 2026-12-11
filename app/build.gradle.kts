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
        versionCode = 51
        versionName = "0.51.0-polish-master-reader"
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
    lint {
        // SDK 35 target, pinned dependencies, and LocalConfiguration (required for Roborazzi qualifiers) are intentional.
        disable += setOf("OldTargetApi", "GradleDependency", "ConfigurationScreenWidthHeight")
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            it.systemProperties["robolectric.dependency.repo.url"] = "https://maven-central.storage-download.googleapis.com/maven2"
        }
    }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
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
    // Offline SVG rasterization for atlas thumbnails; animated portraits use bundled HTML.
    implementation("com.caverock:androidsvg-aar:1.4")
    // Custom EPUB paper/ink color wheel, pinned to Kotlin-2.2-compatible line.
    implementation("com.github.skydoves:colorpicker-compose:1.1.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // Bundled Latin OCR runs fully offline; no scanned PDF pages are uploaded.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // Roborazzi snapshots of real Jetpack Compose screens using JVM Robolectric.
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.77.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
