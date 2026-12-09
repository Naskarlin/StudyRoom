package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.BookingStatus
import com.studyroom.app.data.FakeBookingRepository
import com.studyroom.app.data.FakeRoomRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyBookingsViewModelTest {

    private val repository = FakeBookingRepository()
    private val roomA = FakeRoomRepository.SAMPLE_ROOMS[0]
    private val roomLib = FakeRoomRepository.SAMPLE_ROOMS[1]

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun request(room: com.studyroom.app.data.Room, date: String, start: Int, end: Int = start + 1) =
        runBlocking { repository.requestBooking(room, date, start, end, "Study") }

    @Test
    fun showsOnlyMyBookings_sortedByDateAndTime() {
        request(roomLib, "2026-12-17", 9)
        request(roomA, "2026-12-16", 14)
        request(roomA, "2026-12-16", 10)
        repository.addOtherUsersBooking("a101", "2026-12-16", 11)

        val vm = MyBookingsViewModel(repository)
        assertEquals(
            listOf("2026-12-16 10", "2026-12-16 14", "2026-12-17 9"),
            vm.uiState.bookings.map { "${it.date} ${it.startHour}" }
        )
    }

    @Test
    fun statusChangesFromPendingToConfirmedOrRejected_live() {
        repository.addOtherUsersBooking("a101", "2026-12-16", 11)
        request(roomA, "2026-12-16", 9)   // free
        request(roomA, "2026-12-16", 11)  // clashes with the other user's booking
        val vm = MyBookingsViewModel(repository)
        assertTrue(vm.uiState.bookings.all { it.status == BookingStatus.PENDING })

        repository.decidePending()
        val byHour = vm.uiState.bookings.associateBy { it.startHour }
        assertEquals(BookingStatus.CONFIRMED, byHour[9]?.status)
        assertEquals(BookingStatus.REJECTED, byHour[11]?.status)
        assertEquals("The room is already booked.", byHour[11]?.decisionReason)
    }

    @Test
    fun noBookings_isEmpty() {
        val vm = MyBookingsViewModel(repository)
        assertTrue(vm.uiState.bookings.isEmpty())
        assertNull(vm.uiState.errorMessage)
    }

    @Test
    fun cancel_asksFirst_thenDeletesTheBooking() {
        request(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        val booking = vm.uiState.bookings.single()

        vm.askToCancel(booking)
        assertEquals(booking, vm.uiState.bookingToCancel)
        assertEquals(1, repository.bookings.size) // nothing deleted before confirming

        vm.confirmCancel()
        assertTrue(repository.bookings.isEmpty())
        assertTrue(vm.uiState.bookings.isEmpty())
        assertEquals("Booking deleted.", vm.uiState.message)
    }

    @Test
    fun dismissingTheDialog_keepsTheBooking() {
        request(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        vm.askToCancel(vm.uiState.bookings.single())
        vm.dismissCancel()
        assertNull(vm.uiState.bookingToCancel)
        assertEquals(1, repository.bookings.size)
    }

    @Test
    fun loadError_showsMessage() {
        repository.failWith = "Could not load your bookings."
        val vm = MyBookingsViewModel(repository)
        assertEquals("Could not load your bookings.", vm.uiState.errorMessage)
    }

    @Test
    fun deleteQuestion_namesTheBooking() {
        request(roomA, "2026-12-16", 10, 12)
        val vm = MyBookingsViewModel(repository)
        assertEquals(
            "Delete your booking of Room A101 on 2026-12-16, 10:00–12:00 (\"Study\")? This cannot be undone.",
            deleteQuestion(vm.uiState.bookings.single())
        )
    }

    // ---- E1: search ----

    @Test
    fun search_filtersVisibleBookings_byRoomOrPurpose_ignoringCase() {
        request(roomA, "2026-12-16", 10)
        runBlocking { repository.requestBooking(roomLib, "2026-12-17", 9, 10, "Group project") }
        val vm = MyBookingsViewModel(repository)

        vm.setSearchQuery("LIBRARY")
        assertEquals(listOf("Library Room 1"), vm.uiState.visibleBookings.map { it.roomName })

        vm.setSearchQuery("group")
        assertEquals(listOf("Library Room 1"), vm.uiState.visibleBookings.map { it.roomName })
        // the full list is untouched
        assertEquals(2, vm.uiState.bookings.size)
    }

    @Test
    fun clearSearch_showsAllBookingsAgain() {
        request(roomA, "2026-12-16", 10)
        request(roomLib, "2026-12-17", 9)
        val vm = MyBookingsViewModel(repository)
        vm.setSearchQuery("A101")
        assertEquals(1, vm.uiState.visibleBookings.size)

        vm.clearSearch()
        assertEquals("", vm.uiState.searchQuery)
        assertEquals(2, vm.uiState.visibleBookings.size)
    }

    @Test
    fun search_staysAppliedWhenTheListUpdatesLive() {
        request(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        vm.setSearchQuery("library")
        assertTrue(vm.uiState.visibleBookings.isEmpty())

        request(roomLib, "2026-12-17", 9) // arrives through the live listener
        assertEquals(listOf("Library Room 1"), vm.uiState.visibleBookings.map { it.roomName })
    }

    // ---- E3: empty and no-results states ----

    @Test
    fun noBookings_listContentIsEmpty() {
        val vm = MyBookingsViewModel(repository)
        assertEquals(BookingListContent.Empty, vm.uiState.listContent)
    }

    @Test
    fun searchWithoutMatches_listContentIsNoResults_andClearingShowsTheList() {
        request(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        vm.setSearchQuery("chemistry")
        assertEquals(BookingListContent.NoResults("chemistry"), vm.uiState.listContent)

        vm.clearSearch()
        assertTrue(vm.uiState.listContent is BookingListContent.Results)
    }

    @Test
    fun deletingTheLastBooking_switchesToEmpty() {
        request(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        vm.askToCancel(vm.uiState.bookings.single())
        vm.confirmCancel()
        assertEquals(BookingListContent.Empty, vm.uiState.listContent)
    }

    // ---- E7: statistics header ----

    @Test
    fun stats_followTheLiveList_andIgnoreTheSearch() {
        val today = java.time.LocalDate.of(2026, 12, 15)
        repository.addOtherUsersBooking("a101", "2026-12-16", 11)
        request(roomA, "2026-12-16", 9, 11)   // free -> Confirmed, 2 h
        request(roomA, "2026-12-16", 11)      // clashes -> Rejected
        request(roomLib, "2026-12-14", 9)     // yesterday
        val vm = MyBookingsViewModel(repository, today = { today })
        assertEquals(BookingStats(upcoming = 2, pending = 3, rejected = 0, upcomingHours = 3), vm.uiState.stats)

        repository.decidePending()
        assertEquals(BookingStats(upcoming = 1, pending = 0, rejected = 1, upcomingHours = 2), vm.uiState.stats)

        vm.setSearchQuery("library")
        assertEquals(1, vm.uiState.stats.rejected) // the header always describes all bookings
    }

    @Test
    fun stats_countOnlyTheCurrentUsersBookings() {
        repository.addOtherUsersBooking("a101", "2026-12-16", 11)
        repository.addOtherUsersBooking("lib1", "2026-12-16", 9, status = BookingStatus.PENDING)
        val vm = MyBookingsViewModel(repository, today = { java.time.LocalDate.of(2026, 12, 15) })
        assertEquals(BookingStats(0, 0, 0, 0), vm.uiState.stats)

        request(roomA, "2026-12-16", 14)
        assertEquals(BookingStats(upcoming = 1, pending = 1, rejected = 0, upcomingHours = 1), vm.uiState.stats)
    }

    @Test
    fun stats_updateWhenABookingIsCancelled() {
        val today = java.time.LocalDate.of(2026, 12, 15)
        request(roomA, "2026-12-16", 9, 11)
        request(roomLib, "2026-12-17", 14)
        val vm = MyBookingsViewModel(repository, today = { today })
        assertEquals(BookingStats(upcoming = 2, pending = 2, rejected = 0, upcomingHours = 3), vm.uiState.stats)

        vm.askToCancel(vm.uiState.bookings.first { it.roomId == "lib1" })
        vm.confirmCancel()
        assertEquals(BookingStats(upcoming = 1, pending = 1, rejected = 0, upcomingHours = 2), vm.uiState.stats)

        vm.askToCancel(vm.uiState.bookings.single())
        vm.confirmCancel()
        assertEquals(BookingStats(0, 0, 0, 0), vm.uiState.stats)
    }
}
