package com.studyroom.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.studyroom.app.BuildConfig

/**
 * Starts Firebase.
 *
 * - **Debug** builds: the local Firebase Emulator Suite (`cd backend && npm run emulators`),
 *   project `demo-studyroom`, with the seed rooms and test users.
 * - **Release** builds: the real cloud project from `app/google-services.json`.
 */
object FirebaseSetup {

    /** Must match the project id the emulators are started with (backend/package.json). */
    const val EMULATOR_PROJECT_ID = "demo-studyroom"
    const val AUTH_EMULATOR_PORT = 9099
    const val FIRESTORE_EMULATOR_PORT = 8080

    fun initialize(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) return

        if (BuildConfig.USE_FIREBASE_EMULATOR) {
            // "demo-" projects only exist in the emulators, so nothing can reach the cloud.
            val options = FirebaseOptions.Builder()
                .setProjectId(EMULATOR_PROJECT_ID)
                .setApplicationId("1:000000000000:android:0000000000000000")
                .setApiKey("demo-api-key")
                .build()
            FirebaseApp.initializeApp(context, options)
            val host = BuildConfig.FIREBASE_EMULATOR_HOST
            FirebaseAuth.getInstance().useEmulator(host, AUTH_EMULATOR_PORT)
            FirebaseFirestore.getInstance().useEmulator(host, FIRESTORE_EMULATOR_PORT)
            Log.i("FirebaseSetup", "Using Firebase emulators at $host")
        } else {
            FirebaseApp.initializeApp(context)
        }
    }
}
