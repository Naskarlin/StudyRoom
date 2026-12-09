package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** E3: pure Kotlin tests for choosing between the empty, no-results and list states. */
class BookingListContentTest {

    private fun booking(id: String, room: String, purpose: String) =
        Booking(id, roomId = "r", roomName = room, userId = "u", date = "2026-12-16", startHour = 10, endHour = 11, purpose = purpose)

    private val bookings = listOf(booking("1", "Room A101", "Exam prep"), booking("2", "Library Room 1", "Group project"))

    @Test
    fun noBookings_isEmpty() {
        assertEquals(BookingListContent.Empty, bookingListContent(emptyList(), ""))
    }

    @Test
    fun noBookings_isEmpty_evenWhileSearching() {
        // Nothing to search in: the helpful "how to book" message is more useful than "no results".
        assertEquals(BookingListContent.Empty, bookingListContent(emptyList(), "library"))
    }

    @Test
    fun searchWithoutMatches_isNoResults_withTheQuery() {
        assertEquals(BookingListContent.NoResults("chemistry"), bookingListContent(bookings, "chemistry"))
    }

    @Test
    fun noSearch_showsAllBookings() {
        assertEquals(BookingListContent.Results(bookings), bookingListContent(bookings, ""))
    }

    @Test
    fun searchWithMatches_showsOnlyMatches() {
        assertEquals(BookingListContent.Results(listOf(bookings[1])), bookingListContent(bookings, "library"))
    }

    @Test
    fun emptyAndNoResultsMessages_areDifferent_andNoResultsNamesTheSearch() {
        assertEquals("No bookings match \"chemistry\"", BookingListContent.noResultsMessage("  chemistry "))
        assertNotEquals(BookingListContent.EMPTY_TITLE, BookingListContent.noResultsMessage("chemistry"))
        assertNotEquals(BookingListContent.EMPTY_HINT, BookingListContent.NO_RESULTS_HINT)
    }
}
