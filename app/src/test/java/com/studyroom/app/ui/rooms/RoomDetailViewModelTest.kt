package com.studyroom.app.ui.rooms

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
    private val rooms = FakeRoomRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createForm(roomId: String = "a101") =
        RoomDetailViewModel(roomId, rooms, bookings, now = { now })

    private fun editForm(bookingId: String) =
        RoomDetailViewModel("a101", rooms, bookings, editBookingId = bookingId, now = { now })

    private fun RoomDetailViewModel.slot(hour: Int) = uiState.slots.first { it.slot == hour }

    private fun RoomDetailViewModel.fill(start: Int, end: Int, purpose: String = "Group study", date: LocalDate = tomorrow) {
        selectDate(date)
        setStartHour(start)
        setEndHour(end)
        setPurpose(purpose)
    }

    // ---- Room and availability ----

    @Test
    fun loadsRoom_andShows12SlotsForToday() {
        val vm = createForm()
        assertEquals("Room A101", vm.uiState.room?.name)
        assertEquals(today, vm.uiState.selectedDate)
        assertEquals((8..19).toList(), vm.uiState.slots.map { it.slot })
        assertFalse(vm.uiState.isEditing)
    }

    @Test
    fun startedSlotsToday_arePast_butNotTomorrow() {
        val vm = createForm()
        assertTrue(vm.slot(10).isPast)
        assertFalse(vm.slot(11).isPast)
        vm.selectDate(tomorrow)
        assertFalse(vm.slot(8).isPast)
    }

    @Test
    fun confirmedBookingOfAnotherUser_isTaken_andTappingItDoesNothing() {
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 14)
        val vm = createForm()
        vm.selectDate(tomorrow)
        assertTrue(vm.slot(14).isTaken)
        vm.selectSlot(14)
        assertNull(vm.uiState.startHour)
    }

    @Test
    fun anotherUsersPendingRequest_doesNotBlockTheSlot() {
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 14, status = BookingStatus.PENDING)
        val vm = createForm()
        vm.selectDate(tomorrow)
        assertFalse(vm.slot(14).isTaken)
    }

    @Test
    fun tappingAFreeSlot_fillsInAOneHourBooking() {
        val vm = createForm()
        vm.selectDate(tomorrow)
        vm.selectSlot(15)
        assertEquals(15, vm.uiState.startHour)
        assertEquals(16, vm.uiState.endHour)
    }

    @Test
    fun changingStart_keepsTheLength() {
        val vm = createForm()
        vm.fill(10, 12)
        vm.setStartHour(14)
        assertEquals(16, vm.uiState.endHour)
    }

    // ---- Create ----

    @Test
    fun create_validForm_sendsOnePendingRequest_andClearsTheForm() {
        val vm = createForm()
        vm.fill(12, 14, purpose = "  Algorithms revision  ")
        vm.save()

        val sent = bookings.bookings.values.single()
        assertEquals(BookingStatus.PENDING, sent.status)
        assertEquals("uid-anna", sent.userId)
        assertEquals(tomorrow.toString(), sent.date)
        assertEquals(12, sent.startHour)
        assertEquals(14, sent.endHour)
        assertEquals("Algorithms revision", sent.purpose) // trimmed
        assertTrue(vm.uiState.message!!.contains("Status: Pending"))
        assertNull(vm.uiState.startHour)
        assertEquals("", vm.uiState.purpose)
    }

    @Test
    fun create_invalidForm_neverReachesTheBackend() {
        val vm = createForm()
        vm.fill(14, 12, purpose = "x") // end before start, purpose too short
        vm.save()
        assertEquals(0, bookings.writeCalls)
        assertTrue(vm.uiState.showErrors)
        assertEquals("End time must be after start time.", vm.uiState.errors.endHour)
        assertEquals("Purpose must be at least 3 characters.", vm.uiState.errors.purpose)
    }

    @Test
    fun create_emptyForm_neverReachesTheBackend() {
        val vm = createForm()
        vm.save()
        assertEquals(0, bookings.writeCalls)
        assertFalse(vm.uiState.errors.isValid)
    }

    @Test
    fun create_overlappingConfirmedHours_neverReachesTheBackend() {
        bookings.addOtherUsersBooking("a101", tomorrow.toString(), 11)
        val vm = createForm()
        vm.fill(10, 12)
        vm.save()
        assertEquals(0, bookings.writeCalls)
        assertEquals("Part of this time is already booked. Choose free hours.", vm.uiState.errors.availability)
    }

    @Test
    fun errorsUpdateWhileTheUserFixesTheForm() {
        val vm = createForm()
        vm.fill(14, 12)
        vm.save()
        assertEquals("End time must be after start time.", vm.uiState.errors.endHour)
        vm.setEndHour(15)
        assertNull(vm.uiState.errors.endHour)
    }

    @Test
    fun create_backendFailure_showsError() {
        val vm = createForm()
        vm.fill(16, 17)
        bookings.failWith = "Could not send the booking request."
        vm.save()
        assertTrue(vm.uiState.messageIsError)
        assertEquals("Could not send the booking request.", vm.uiState.message)
    }

    @Test
    fun theServersDecisionShowsLiveInTheOverview() {
        val vm = createForm()
        vm.fill(12, 13)
        vm.save()
        assertFalse(vm.slot(12).isTaken)
        bookings.decidePending() // the server confirms
        assertTrue(vm.slot(12).isTaken)
    }

    // ---- Edit (same form) ----

    private fun existingConfirmedBooking(): String = runBlocking {
        bookings.requestBooking(rooms.rooms[0], tomorrow.toString(), 10, 12, "Old purpose")
        bookings.decidePending()
        bookings.bookings.keys.single()
    }

    @Test
    fun edit_formStartsWithTheBookingsValues() {
        val id = existingConfirmedBooking()
        val vm = editForm(id)
        assertTrue(vm.uiState.isEditing)
        assertEquals(tomorrow, vm.uiState.selectedDate)
        assertEquals(10, vm.uiState.startHour)
        assertEquals(12, vm.uiState.endHour)
        assertEquals("Old purpose", vm.uiState.purpose)
    }

    @Test
    fun edit_ownHoursDoNotCountAsTaken() {
        val id = existingConfirmedBooking()
        val vm = editForm(id)
        assertFalse(vm.slot(10).isTaken)
        vm.setEndHour(13) // extend 10–12 to 10–13
        vm.save()
        assertEquals(1, bookings.writeCalls - 1) // one create earlier, one update now
    }

    @Test
    fun edit_save_updatesTheSameBooking_backToPending() {
        val id = existingConfirmedBooking()
        val vm = editForm(id)
        vm.setStartHour(15)
        vm.setPurpose("New purpose")
        vm.save()

        val updated = bookings.bookings.getValue(id)
        assertEquals(1, bookings.bookings.size) // no new booking created
        assertEquals(15, updated.startHour)
        assertEquals(17, updated.endHour) // length kept
        assertEquals("New purpose", updated.purpose)
        assertEquals(BookingStatus.PENDING, updated.status)
        assertTrue(vm.uiState.editSaved)
    }

    @Test
    fun edit_invalidChange_neverReachesTheBackend() {
        val id = existingConfirmedBooking()
        val writesBefore = bookings.writeCalls
        val vm = editForm(id)
        vm.setEndHour(9) // before start
        vm.save()
        assertEquals(writesBefore, bookings.writeCalls)
        assertFalse(vm.uiState.editSaved)
    }

    @Test
    fun unknownRoom_showsError() {
        val vm = createForm(roomId = "nope")
        assertNull(vm.uiState.room)
        assertEquals("This room does not exist.", vm.uiState.roomError)
    }
}
