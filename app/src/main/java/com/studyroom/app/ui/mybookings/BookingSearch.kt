package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking
import java.util.Locale

/**
 * Lab 2 extension E1: search in My Bookings.
 *
 * Pure Kotlin (no Android or Compose), so it is easy to unit test.
 * A booking matches when the search text appears in its **room name**, **purpose**
 * or **date** text. Letter case and spaces around the query are ignored.
 */
object BookingSearch {

    fun filter(bookings: List<Booking>, query: String): List<Booking> {
        val needle = normalize(query)
        if (needle.isEmpty()) return bookings
        return bookings.filter { matches(it, needle) }
    }

    /** True when [needle] (already normalized) appears in one of the searched fields. */
    private fun matches(booking: Booking, needle: String): Boolean =
        searchedFields(booking).any { normalize(it).contains(needle) }

    /** The text fields the search looks in. */
    fun searchedFields(booking: Booking): List<String> =
        listOf(booking.roomName, booking.purpose, booking.date)

    private fun normalize(text: String): String = text.trim().lowercase(Locale.ROOT)
}
