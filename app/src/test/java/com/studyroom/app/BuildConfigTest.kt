package com.studyroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests run against the debug build, which must use the local emulators. */
class BuildConfigTest {

    @Test
    fun debugBuild_usesFirebaseEmulators() {
        assertTrue(BuildConfig.DEBUG)
        assertTrue(BuildConfig.USE_FIREBASE_EMULATOR)
        assertEquals("10.0.2.2", BuildConfig.FIREBASE_EMULATOR_HOST)
    }
}
