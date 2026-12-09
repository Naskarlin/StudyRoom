package com.studyroom.app.navigation

import android.app.Application
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.studyroom.app.data.FakeAuthRepository
import com.studyroom.app.data.FakeBookingRepository
import com.studyroom.app.data.FakeRoomRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Drives the real screens with a fake account repository and checks which
 * screen is shown and what is left on the back stack.
 * Runs on the JVM with Robolectric, so no emulator or Firebase is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppNavGraphTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController
    private lateinit var repository: FakeAuthRepository
    private val roomRepository = FakeRoomRepository()
    private val bookingRepository = FakeBookingRepository(currentUserId = { repository.currentUserId })

    private fun startApp(loggedInUser: String? = null) {
        repository = FakeAuthRepository(currentUserId = loggedInUser)
        composeRule.setContent {
            navController = rememberNavController()
            AppNavGraph(
                authRepository = repository,
                roomRepository = roomRepository,
                bookingRepository = bookingRepository,
                navController = navController
            )
        }
    }

    private fun currentRoute() = navController.currentDestination?.route

    private fun click(text: String) {
        val node = composeRule.onNode(hasText(text) and hasClickAction())
        // Forms scroll, so bring the button on screen first. Rooms' buttons are not in a scroll area.
        if (hasAnyAncestor(hasScrollAction()).matches(node.fetchSemanticsNode())) node.performScrollTo()
        node.performClick()
        composeRule.waitForIdle()
    }

    private fun type(label: String, value: String) {
        composeRule.onNodeWithText(label).performScrollTo().performTextInput(value)
    }

    private fun logIn() {
        type("Email", "anna@uni.edu")
        type("Password", "secret")
        click("Log in")
    }

    @Test
    fun loggedOut_appStartsOnLogin() {
        startApp()
        assertEquals(Routes.LOGIN, currentRoute())
    }

    @Test
    fun loggedIn_appStartsOnRooms() {
        startApp(loggedInUser = "uid-anna")
        assertEquals(Routes.ROOMS, currentRoute())
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun login_opensRooms_andLoginIsRemovedFromBackStack() {
        startApp()
        logIn()
        assertEquals(Routes.ROOMS, currentRoute())
        assertNull(navController.previousBackStackEntry)
    }

    @Test
    fun login_withEmptyFields_staysOnLoginAndShowsError() {
        startApp()
        click("Log in")
        assertEquals(Routes.LOGIN, currentRoute())
        composeRule.onNodeWithText("Please enter your email.").assertExists()
    }

    @Test
    fun login_whenFirebaseRejects_showsError() {
        startApp()
        repository.failWith = "Wrong email or password."
        logIn()
        assertEquals(Routes.LOGIN, currentRoute())
        composeRule.onNodeWithText("Wrong email or password.").assertExists()
    }

    @Test
    fun createAccount_opensRegister_andBackReturnsToLogin() {
        startApp()
        click("Create account")
        assertEquals(Routes.REGISTER, currentRoute())
        click("Back to login")
        assertEquals(Routes.LOGIN, currentRoute())
    }

    @Test
    fun register_opensRooms_andAuthScreensAreRemovedFromBackStack() {
        startApp()
        click("Create account")
        type("Name", "Anna")
        type("Email", "anna@uni.edu")
        type("Password", "secret")
        type("Confirm password", "secret")
        click("Register")
        assertEquals(Routes.ROOMS, currentRoute())
        assertNull(navController.previousBackStackEntry)
        assertEquals("Anna", repository.registeredUsers.single().first)
    }

    @Test
    fun rooms_listsRoomsFromRepository() {
        startApp(loggedInUser = "uid-anna")
        composeRule.onNodeWithText("Room A101").assertExists()
        composeRule.onNodeWithText("Library Room 1").assertExists()
        composeRule.onNodeWithText("Capacity: 8").assertExists()
    }

    @Test
    fun rooms_whenLoadingFails_showsErrorAndRetry() {
        roomRepository.failWith = "No internet connection."
        startApp(loggedInUser = "uid-anna")
        composeRule.onNodeWithText("No internet connection.").assertExists()
        roomRepository.failWith = null
        click("Try again")
        composeRule.onNodeWithText("Room A101").assertExists()
    }

    @Test
    fun tappingRoom_opensRoomDetailForThatRoom_andBackReturnsToRooms() {
        startApp(loggedInUser = "uid-anna")
        click("Library Room 1")
        assertEquals(Routes.ROOM_DETAIL, currentRoute())
        assertEquals("lib1", navController.currentBackStackEntry?.arguments?.getString(Routes.ROOM_ID_ARG))
        click("Back")
        assertEquals(Routes.ROOMS, currentRoute())
    }

    @Test
    fun myBookings_opensFromRooms_andBackReturnsToRooms() {
        startApp(loggedInUser = "uid-anna")
        click("My bookings")
        assertEquals(Routes.MY_BOOKINGS, currentRoute())
        click("Back")
        assertEquals(Routes.ROOMS, currentRoute())
    }

    @Test
    fun logout_signsOut_returnsToLogin_andRoomsIsRemovedFromBackStack() {
        startApp(loggedInUser = "uid-anna")
        click("Log out")
        assertEquals(Routes.LOGIN, currentRoute())
        assertNull(navController.previousBackStackEntry)
        assertEquals(1, repository.logoutCalls)
        assertNull(repository.currentUserId)
    }

    @Test
    fun bookFromRoomDetail_thenSeeAndCancelItInMyBookings() {
        startApp(loggedInUser = "uid-anna")
        click("Room A101")
        click("Tomorrow")
        click("19:00–20:00")
        click("Book 19:00–20:00")
        assertEquals(1, bookingRepository.bookings.size)
        val booking = bookingRepository.bookings.values.single()
        assertEquals("uid-anna", booking.userId)
        assertEquals(19, booking.startHour)

        click("Back")
        click("My bookings")
        composeRule.onNodeWithText("Room A101").assertExists()
        composeRule.onNodeWithText("Pending – waiting for the server").assertExists()
        bookingRepository.decidePending() // the server confirms
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Confirmed").assertExists()
        click("Cancel")
        click("Yes, cancel")
        composeRule.onNodeWithText("You have no bookings").assertExists()
        assertEquals(0, bookingRepository.bookings.size)
    }
}
