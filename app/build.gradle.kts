plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Reads app/google-services.json (not in Git, see README) to connect the app to Firebase.
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.studyroom.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.studyroom.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Release builds always talk to the real (cloud) Firebase project.
        buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
        buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"")
    }

    buildTypes {
        debug {
            // Debug builds talk to the local Firebase Emulator Suite (see README).
            // Override with -Pstudyroom.useEmulator=false or in ~/.gradle/gradle.properties.
            val useEmulator = providers.gradleProperty("studyroom.useEmulator").orElse("true").get()
            // 10.0.2.2 is the computer running the emulators, as seen from the Android emulator.
            val emulatorHost = providers.gradleProperty("studyroom.emulatorHost").orElse("10.0.2.2").get()
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", useEmulator)
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$emulatorHost\"")
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        // Needed so Robolectric can run Compose UI tests on the JVM (no emulator).
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // Firebase: the BoM picks matching versions for all Firebase libraries.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    // Lets Kotlin coroutines wait for Firebase tasks with await().
    implementation(libs.kotlinx.coroutines.play.services)
    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}