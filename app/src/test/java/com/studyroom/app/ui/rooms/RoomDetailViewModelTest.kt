package com.studyroom.app.ui.rooms

import com.studyroom.app.data.BookingStatus
import com.studyroom.app.data.FakeBookingRepository
import com.studyroom.app.data.FakeRoomRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class RoomDetailViewModelTest {

    // Fixed "now": 15 Dec 2026, 10:30. Slots 8, 9 and 10 have already started today.
    private val now = LocalDateTime.of(2026, 12, 15, 10, 30)
    private val today = now.toLocalDate()
    private val tomorrow: LocalDate = today.plusDays(1)

    private val bookings = FakeBookingRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(roomId: String = "a101") =
        RoomDetailViewModel(roomId, FakeRoomRepository(), bookings, now = { now })

    private fun RoomDetailViewModel.slot(hour: Int) = uiState.slots.first { it.slot == hour }

    @Test
    fun loadsRoom_andShows12SlotsForToday() {
        val vm = viewModel()
        assertEquals("Room A101", vm.uiState.room?.name)
        assertEquals(today, vm.uiState.selectedDate)
        assertEquals((8..19).toList(), vm.uiState.slots.map { it.slot })
    }

    @Test
    fun datesStartToday_andCover14Days() {
        val vm = viewModel()
        assertEquals(today, vm.uiState.dates.first())
        assertEquals(14, vm.uiState.dates.size)
    }

    @Test
    fun startedSlotsToday_arePast_butNotTomorrow() {
        val vm = viewModel()
        assertTrue(vm.slot(10).isPast)
        assertFalse(vm.slot(11).isPast)
        vm.selectDate(tomorrow)
        assertFalse(vm.slot(8).isPast)
    }

    @Test
    fun slotBookedByAnotherUser_isTaken_andCannotBeSelected() {
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 14)
        val vm = viewModel()
        vm.selectDate(tomorrow)
        assertTrue(vm.slot(14).isTaken)
        vm.selectSlot(14)
        assertNull(vm.uiState.selectedSlot)
    }

    @Test
    fun anotherUsersPendingRequest_doesNotBlockTheSlot() {
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 14, status = BookingStatus.PENDING)
        val vm = viewModel()
        vm.selectDate(tomorrow)
        assertFalse(vm.slot(14).isTaken)
    }

    @Test
    fun pastSlot_cannotBeSelected() {
        val vm = viewModel()
        vm.selectSlot(9)
        assertNull(vm.uiState.selectedSlot)
    }

    @Test
    fun booking_sendsAPendingRequest_andTheSlotUpdatesLiveWhenTheServerConfirms() {
        val vm = viewModel()
        vm.selectDate(tomorrow)
        vm.selectSlot(12)
        vm.bookSelectedSlot()

        val sent = bookings.bookings.values.single()
        assertEquals(BookingStatus.PENDING, sent.status)
        assertEquals("uid-anna", sent.userId)
        assertEquals(12, sent.startHour)
        assertEquals(13, sent.endHour)
        assertFalse(vm.uiState.messageIsError)
        assertTrue(vm.uiState.message!!.contains("Status: Pending"))
        assertFalse(vm.slot(12).isTaken) // not confirmed yet

        bookings.decidePending() // the server confirms
        assertTrue(vm.slot(12).isTaken)
    }

    @Test
    fun selectedSlotTakenBySomeoneElse_isUnselectedLive() {
        val vm = viewModel()
        vm.selectDate(tomorrow)
        vm.selectSlot(15)
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 15)
        assertNull(vm.uiState.selectedSlot)
        assertTrue(vm.slot(15).isTaken)
    }

    @Test
    fun requestFailure_showsError() {
        val vm = viewModel()
        vm.selectDate(tomorrow)
        vm.selectSlot(16)
        bookings.failWith = "Could not send the booking request."
        vm.bookSelectedSlot()
        assertTrue(vm.uiState.messageIsError)
        assertEquals("Could not send the booking request.", vm.uiState.message)
    }

    @Test
    fun unknownRoom_showsError() {
        val vm = viewModel(roomId = "nope")
        assertNull(vm.uiState.room)
        assertEquals("This room does not exist.", vm.uiState.roomError)
    }
}
