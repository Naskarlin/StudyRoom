package com.studyroom.app.ui.mybookings

import com.studyroom.app.data.Booking

/**
 * Lab 2 extension E3: what the booking list area shows.
 *
 * Decided by the pure function [bookingListContent] so the three cases can be unit tested
 * without Compose. The screen only draws the case it is given.
 */
sealed interface BookingListContent {
    /** The user has no bookings at all. */
    data object Empty : BookingListContent

    /** The user has bookings, but none matches the search text. */
    data class NoResults(val query: String) : BookingListContent

    /** Bookings to show (all of them, or the ones matching the search). */
    data class Results(val bookings: List<Booking>) : BookingListContent

    companion object {
        const val EMPTY_TITLE = "You have no bookings yet"
        const val EMPTY_HINT = "Go back to Rooms, choose a room and pick a free hour to request your first booking."

        fun noResultsMessage(query: String) = "No bookings match \"${query.trim()}\""
        const val NO_RESULTS_HINT = "Try a room name, a purpose or a date such as 2026-12-16."
    }
}

/** Empty when there are no bookings; NoResults when a search hides all of them; otherwise Results. */
fun bookingListContent(allBookings: List<Booking>, query: String): BookingListContent {
    if (allBookings.isEmpty()) return BookingListContent.Empty
    val matches = BookingSearch.filter(allBookings, query)
    return if (matches.isEmpty()) BookingListContent.NoResults(query) else BookingListContent.Results(matches)
}
