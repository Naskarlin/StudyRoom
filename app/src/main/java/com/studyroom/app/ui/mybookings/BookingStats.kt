package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingStatus
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Lab 2 extension E7: the numbers shown in the header of My Bookings.
 *
 * - [upcoming]: bookings from today onwards that are not rejected (Pending or Confirmed)
 * - [pending]: requests still waiting for the server's decision
 * - [rejected]: requests the server rejected (a cancelled booking is deleted from Firestore,
 *   so it cannot be counted; rejected requests are the "did not happen" number instead)
 * - [upcomingHours]: total hours of the upcoming bookings
 */
data class BookingStats(
    val upcoming: Int,
    val pending: Int,
    val rejected: Int,
    val upcomingHours: Int
) {
    companion object {
        /** Pure function: same bookings and same [today] always give the same numbers. */
        fun calculate(bookings: List<Booking>, today: LocalDate): BookingStats {
            val upcoming = bookings.filter { isUpcoming(it, today) }
            return BookingStats(
                upcoming = upcoming.size,
                pending = bookings.count { it.status == BookingStatus.PENDING },
                rejected = bookings.count { it.status == BookingStatus.REJECTED },
                upcomingHours = upcoming.sumOf { (it.endHour - it.startHour).coerceAtLeast(0) }
            )
        }

        /** Today or later, and not rejected. A date that cannot be read is not counted. */
        fun isUpcoming(booking: Booking, today: LocalDate): Boolean {
            if (booking.status == BookingStatus.REJECTED) return false
            val date = try {
                LocalDate.parse(booking.date)
            } catch (e: DateTimeParseException) {
                return false
            }
            return !date.isBefore(today)
        }
    }
}
