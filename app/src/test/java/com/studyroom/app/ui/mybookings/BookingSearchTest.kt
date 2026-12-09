package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking
import org.junit.Assert.assertEquals
import org.junit.Test

/** E1: pure Kotlin tests for the My Bookings search. */
class BookingSearchTest {

    private fun booking(id: String, room: String, purpose: String, date: String = "2026-12-16") =
        Booking(id, roomId = "r", roomName = room, userId = "u", date = date, startHour = 10, endHour = 11, purpose = purpose)

    private val bookings = listOf(
        booking("1", "Room A101", "Exam prep"),
        booking("2", "Library Room 1", "Group project", date = "2026-12-17"),
        booking("3", "Room B201", "Reading")
    )

    private fun ids(query: String) = BookingSearch.filter(bookings, query).map { it.id }

    @Test
    fun emptyQuery_returnsEverything() {
        assertEquals(listOf("1", "2", "3"), ids(""))
    }

    @Test
    fun blankQuery_returnsEverything() {
        assertEquals(listOf("1", "2", "3"), ids("   "))
    }

    @Test
    fun matchesRoomName() {
        assertEquals(listOf("2"), ids("Library"))
    }

    @Test
    fun matchesPurpose() {
        assertEquals(listOf("1"), ids("exam"))
    }

    @Test
    fun matchesDate() {
        assertEquals(listOf("2"), ids("12-17"))
    }

    @Test
    fun ignoresLetterCase() {
        assertEquals(listOf("2"), ids("GROUP PROJECT"))
        assertEquals(listOf("3"), ids("rOoM b201"))
    }

    @Test
    fun ignoresSpacesAroundTheQuery() {
        assertEquals(listOf("3"), ids("  reading  "))
    }

    @Test
    fun matchesPartOfAWord_inAnyField() {
        // "room" is in all three room names
        assertEquals(listOf("1", "2", "3"), ids("room"))
    }

    @Test
    fun noMatch_returnsEmptyList() {
        assertEquals(emptyList<String>(), ids("chemistry"))
    }

    @Test
    fun keepsTheOriginalOrder() {
        // "re" is in "Exam prep" (1) and "Reading" (3); the result keeps list order.
        assertEquals(listOf("1", "3"), ids("re"))
        assertEquals(listOf("3", "1"), BookingSearch.filter(bookings.reversed(), "re").map { it.id })
    }
}
