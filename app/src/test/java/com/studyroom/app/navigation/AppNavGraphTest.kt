package com.studyroom.app.navigation

import android.app.Application
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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

    /** Scrolls the bookings list until a row with [text] is on screen (LazyColumn only composes visible rows). */
    private fun assertInList(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertExists()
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
    fun crud_create_read_update_delete_throughTheScreens() {
        startApp(loggedInUser = "uid-anna")

        // CREATE: Rooms -> Room A101 -> form
        click("Room A101")
        click("Tomorrow")
        click("19:00–20:00") // tap a free hour: fills start 19:00, end 20:00
        type("Purpose", "Exam prep")
        click("Request booking")
        val created = bookingRepository.bookings.values.single()
        assertEquals("uid-anna", created.userId)
        assertEquals(19, created.startHour)
        assertEquals("Exam prep", created.purpose)

        // READ: My Bookings shows it, Pending until the server decides
        click("Back")
        click("My bookings")
        composeRule.onNodeWithText("Room A101").assertExists()
        composeRule.onNodeWithText("Pending – waiting for the server").assertExists()
        bookingRepository.decidePending()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Confirmed").assertExists()

        // UPDATE: the same form, prefilled
        click("Edit")
        composeRule.onNodeWithText("Edit booking").assertExists()
        composeRule.onNodeWithText("Exam prep").assertExists()
        composeRule.onNodeWithText("Purpose").performScrollTo().performTextReplacement("Exam prep (group)")
        click("Save changes")
        assertEquals(Routes.MY_BOOKINGS, currentRoute())
        assertEquals("Exam prep (group)", bookingRepository.bookings.values.single().purpose)
        composeRule.onNodeWithText("Pending – waiting for the server").assertExists()

        // DELETE: confirmation names the booking
        click("Delete")
        composeRule.onNodeWithText("Delete your booking of Room A101", substring = true).assertExists()
        composeRule.onNode(hasText("Delete") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("You have no bookings yet").assertExists()
        assertEquals(0, bookingRepository.bookings.size)
    }

    @Test
    fun invalidForm_showsErrors_andSendsNothing() {
        startApp(loggedInUser = "uid-anna")
        click("Room A101")
        click("Request booking")
        composeRule.onNodeWithText("Please choose a start time.").assertExists()
        composeRule.onNodeWithText("Please enter what the room is for.").assertExists()
        assertEquals(0, bookingRepository.writeCalls)
    }

    @Test
    fun myBookings_searchFiltersTheList_andClearShowsEverythingAgain() {
        startApp(loggedInUser = "uid-anna")
        val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
        kotlinx.coroutines.runBlocking {
            bookingRepository.requestBooking(FakeRoomRepository.SAMPLE_ROOMS[0], tomorrow, 10, 11, "Exam prep")
            bookingRepository.requestBooking(FakeRoomRepository.SAMPLE_ROOMS[1], tomorrow, 12, 13, "Group project")
        }
        click("My bookings")
        assertInList("Room A101")
        assertInList("Library Room 1")
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Search bookings").performTextInput("GROUP")
        composeRule.waitForIdle()
        assertInList("Library Room 1")
        composeRule.onNodeWithText("Room A101").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitForIdle()
        assertInList("Room A101")
        assertInList("Library Room 1")
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()
    }

    @Test
    fun myBookings_showsEmptyMessage_whenThereAreNoBookings() {
        startApp(loggedInUser = "uid-anna")
        click("My bookings")
        composeRule.onNodeWithText("You have no bookings yet").assertExists()
        composeRule.onNodeWithText("choose a room", substring = true).assertExists()
    }

    @Test
    fun myBookings_showsNoResultsMessage_andShowAllClearsTheSearch() {
        startApp(loggedInUser = "uid-anna")
        val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
        kotlinx.coroutines.runBlocking {
            bookingRepository.requestBooking(FakeRoomRepository.SAMPLE_ROOMS[0], tomorrow, 10, 11, "Exam prep")
        }
        click("My bookings")
        composeRule.onNodeWithContentDescription("Search bookings").performTextInput("chemistry")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No bookings match \"chemistry\"").assertExists()
        composeRule.onNodeWithText("You have no bookings yet").assertDoesNotExist()
        composeRule.onNodeWithText("Room A101").assertDoesNotExist()

        click("Show all bookings")
        composeRule.onNodeWithText("Room A101").assertExists()
        composeRule.onNodeWithText("No bookings match", substring = true).assertDoesNotExist()
    }

    @Test
    fun myBookings_showsStatisticsHeader() {
        startApp(loggedInUser = "uid-anna")
        val tomorrow = java.time.LocalDate.now().plusDays(1).toString()
        kotlinx.coroutines.runBlocking {
            bookingRepository.requestBooking(FakeRoomRepository.SAMPLE_ROOMS[0], tomorrow, 10, 12, "Exam prep")
            bookingRepository.requestBooking(FakeRoomRepository.SAMPLE_ROOMS[1], tomorrow, 14, 15, "Group project")
        }
        click("My bookings")
        composeRule.onNodeWithContentDescription("Upcoming: 2").assertExists()
        composeRule.onNodeWithContentDescription("Pending: 2").assertExists()
        composeRule.onNodeWithContentDescription("Rejected: 0").assertExists()
        composeRule.onNodeWithContentDescription("Hours ahead: 3").assertExists()

        bookingRepository.decidePending()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Pending: 0").assertExists()

        // cancelling (deleting) a booking updates the header straight away
        composeRule.onAllNodes(hasText("Delete") and hasClickAction())[0].performScrollTo().performClick()
        composeRule.onNode(hasText("Delete") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Upcoming: 1").assertExists()
    }
}
