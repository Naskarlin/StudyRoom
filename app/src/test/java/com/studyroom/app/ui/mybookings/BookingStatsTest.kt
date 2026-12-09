package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingStatus
import com.studyroom.app.data.BookingStatus.CONFIRMED
import com.studyroom.app.data.BookingStatus.PENDING
import com.studyroom.app.data.BookingStatus.REJECTED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** E7: pure Kotlin tests for the My Bookings statistics. */
class BookingStatsTest {

    private val today = LocalDate.of(2026, 12, 10)

    private fun booking(date: String, status: BookingStatus, start: Int = 10, end: Int = 11) =
        Booking("id-$date-$start", "r", "Room", "u", date, start, end, "Study", status)

    @Test
    fun noBookings_allZero() {
        assertEquals(BookingStats(0, 0, 0, 0), BookingStats.calculate(emptyList(), today))
    }

    @Test
    fun upcoming_countsTodayAndLater_pendingOrConfirmed() {
        val bookings = listOf(
            booking("2026-12-10", CONFIRMED),  // today -> upcoming
            booking("2026-12-11", PENDING),    // tomorrow -> upcoming
            booking("2026-12-09", CONFIRMED),  // yesterday -> past
            booking("2026-12-12", REJECTED)    // future but rejected -> not upcoming
        )
        assertEquals(2, BookingStats.calculate(bookings, today).upcoming)
    }

    @Test
    fun pending_countsAllPendingRequests() {
        val bookings = listOf(booking("2026-12-11", PENDING), booking("2026-12-12", PENDING, 12, 13), booking("2026-12-11", CONFIRMED, 14, 15))
        assertEquals(2, BookingStats.calculate(bookings, today).pending)
    }

    @Test
    fun rejected_countsRejectedRequests_pastAndFuture() {
        val bookings = listOf(booking("2026-12-01", REJECTED), booking("2026-12-20", REJECTED), booking("2026-12-11", CONFIRMED))
        assertEquals(2, BookingStats.calculate(bookings, today).rejected)
    }

    @Test
    fun upcomingHours_sumsDurationsOfUpcomingBookingsOnly() {
        val bookings = listOf(
            booking("2026-12-11", CONFIRMED, 9, 12),  // 3 h
            booking("2026-12-12", PENDING, 14, 15),   // 1 h
            booking("2026-12-01", CONFIRMED, 9, 11),  // past: not counted
            booking("2026-12-13", REJECTED, 9, 11)    // rejected: not counted
        )
        assertEquals(4, BookingStats.calculate(bookings, today).upcomingHours)
    }

    @Test
    fun sameInput_givesSameResult_andDependsOnToday() {
        val bookings = listOf(booking("2026-12-11", CONFIRMED))
        assertEquals(BookingStats.calculate(bookings, today), BookingStats.calculate(bookings, today))
        assertEquals(0, BookingStats.calculate(bookings, LocalDate.of(2026, 12, 12)).upcoming)
    }

    @Test
    fun unreadableDate_isNotUpcoming() {
        assertFalse(BookingStats.isUpcoming(booking("not-a-date", CONFIRMED), today))
        assertTrue(BookingStats.isUpcoming(booking("2026-12-10", PENDING), today))
    }

    @Test
    fun cancelledBooking_isNoLongerCounted() {
        // Cancelling deletes the booking, so it is simply absent from the list the stats get.
        val keep = booking("2026-12-11", CONFIRMED, 9, 11)
        val cancelled = booking("2026-12-12", PENDING, 14, 15)
        assertEquals(BookingStats(2, 1, 0, 3), BookingStats.calculate(listOf(keep, cancelled), today))
        assertEquals(BookingStats(1, 0, 0, 2), BookingStats.calculate(listOf(keep), today))
    }
}
