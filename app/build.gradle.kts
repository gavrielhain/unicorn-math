plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Build number from GitHub Actions (fallback 1 for local builds).
val runNumber: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.unicornmath.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.unicornmath.app"
        minSdk = 26
        targetSdk = 35
        versionCode = runNumber
        versionName = "1.0.$runNumber"
        // Where the in-app updater looks for new builds.
        buildConfigField("String", "UPDATE_REPO", "\"gavrielhain/unicorn-math\"")
    }

    signingConfigs {
        create("release") {
            // Personal project: the keystore and its passwords live in the repo so that every
            // CI build is signed with the same key and updates install over the old version.
            storeFile = file("signing/app.jks")
            storePassword = "unicorn-magic-2026"
            keyAlias = "unicornmath"
            keyPassword = "unicorn-magic-2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Screenshot tests (Robolectric) render screens to PNG for visual checks during development.
// They only run on the debug variant and only with -Pscreenshots=true.
tasks.withType<Test>().configureEach {
    systemProperty("screenshots", project.findProperty("screenshots")?.toString() ?: "false")
    systemProperty("screenshotDir", rootProject.file("app/screenshots").absolutePath)
    // Optional Maven mirror for Robolectric's runtime downloads (-ProbolectricRepo=<url>).
    project.findProperty("robolectricRepo")?.let { systemProperty("robolectric.dependency.repo.url", it.toString()) }
    if (name.contains("Release")) exclude("**/screenshots/**")
}
