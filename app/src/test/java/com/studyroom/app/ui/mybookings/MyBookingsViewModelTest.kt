package com.studyroom.app.ui.mybookings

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

    @Test
    fun showsOnlyMyBookings_sortedByDateAndTime() = runBlocking {
        repository.book(roomLib, "2026-12-17", 9)
        repository.book(roomA, "2026-12-16", 14)
        repository.book(roomA, "2026-12-16", 10)
        repository.addOtherUsersBooking("a101", "2026-12-16", 11)

        val vm = MyBookingsViewModel(repository)
        assertEquals(
            listOf("a101_2026-12-16_10", "a101_2026-12-16_14", "lib1_2026-12-17_9"),
            vm.uiState.bookings.map { it.id }
        )
    }

    @Test
    fun noBookings_isEmpty() {
        val vm = MyBookingsViewModel(repository)
        assertTrue(vm.uiState.bookings.isEmpty())
        assertNull(vm.uiState.errorMessage)
    }

    @Test
    fun cancel_asksFirst_thenDeletesTheBooking() = runBlocking {
        repository.book(roomA, "2026-12-16", 10)
        val vm = MyBookingsViewModel(repository)
        val booking = vm.uiState.bookings.single()

        vm.askToCancel(booking)
        assertEquals(booking, vm.uiState.bookingToCancel)
        assertEquals(1, repository.bookings.size) // nothing deleted before confirming

        vm.confirmCancel()
        assertTrue(repository.bookings.isEmpty())
        assertTrue(vm.uiState.bookings.isEmpty())
        assertEquals("Booking cancelled.", vm.uiState.message)
    }

    @Test
    fun dismissingTheDialog_keepsTheBooking() = runBlocking {
        repository.book(roomA, "2026-12-16", 10)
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
}
