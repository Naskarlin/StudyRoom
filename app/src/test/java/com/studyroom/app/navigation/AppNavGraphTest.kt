package com.studyroom.app.navigation

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks that the buttons on each placeholder screen open the right screen.
 * Runs on the JVM with Robolectric, so no emulator is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppNavGraphTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        composeRule.setContent {
            navController = rememberNavController()
            AppNavGraph(navController = navController)
        }
    }

    private fun currentRoute() = navController.currentDestination?.route

    private fun click(text: String) {
        composeRule.onNodeWithText(text).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun appStartsOnLogin() {
        composeRule.onNodeWithText("Login").assertExists()
        assertEquals(Routes.LOGIN, currentRoute())
    }

    @Test
    fun loginOpensRooms_andLoginIsRemovedFromBackStack() {
        click("Log in")
        assertEquals(Routes.ROOMS, currentRoute())
        composeRule.onNodeWithText("Rooms").assertExists()
        // Nothing behind Rooms, so Back would close the app instead of returning to Login.
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun createAccountOpensRegister_andBackReturnsToLogin() {
        click("Create account")
        assertEquals(Routes.REGISTER, currentRoute())
        click("Back to login")
        assertEquals(Routes.LOGIN, currentRoute())
    }

    @Test
    fun registerOpensRooms_andAuthScreensAreRemovedFromBackStack() {
        click("Create account")
        // "Register" is both the screen title and the button text, so pick the clickable one.
        composeRule.onNode(hasText("Register") and hasClickAction()).performClick()
        composeRule.waitForIdle()
        assertEquals(Routes.ROOMS, currentRoute())
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun roomDetailOpensFromRooms_andBackReturnsToRooms() {
        click("Log in")
        click("Open room (example)")
        assertEquals(Routes.ROOM_DETAIL, currentRoute())
        composeRule.onNodeWithText("Room Detail").assertExists()
        click("Back")
        assertEquals(Routes.ROOMS, currentRoute())
    }

    @Test
    fun myBookingsOpensFromRooms_andBackReturnsToRooms() {
        click("Log in")
        click("My bookings")
        assertEquals(Routes.MY_BOOKINGS, currentRoute())
        composeRule.onNodeWithText("My Bookings").assertExists()
        click("Back")
        assertEquals(Routes.ROOMS, currentRoute())
    }

    @Test
    fun logoutReturnsToLogin_andRoomsIsRemovedFromBackStack() {
        click("Log in")
        click("Log out")
        assertEquals(Routes.LOGIN, currentRoute())
        assertNull(navController.previousBackStackEntry)
    }

}
