package com.studyroom.app

import android.app.Application
import com.studyroom.app.data.FirebaseSetup

/** Runs once when the app process starts, before any screen. */
class StudyRoomApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseSetup.initialize(this)
    }
}
