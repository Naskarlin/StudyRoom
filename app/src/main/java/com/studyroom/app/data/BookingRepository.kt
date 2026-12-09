package com.studyroom.app.data

import kotlinx.coroutines.flow.Flow

/** Booking requests of the logged-in user. The server decides Confirmed or Rejected. */
interface BookingRepository {

    /** Live: the confirmed (taken) hours of [date] in this room: hour → booking id. */
    fun observeTakenHours(roomId: String, date: String): Flow<Result<Map<Int, String>>>

    /** One of the logged-in user's bookings (for editing). */
    suspend fun getBooking(bookingId: String): Result<Booking>

    /** Sends a booking request with status Pending. */
    suspend fun requestBooking(
        room: Room,
        date: String,
        startHour: Int,
        endHour: Int,
        purpose: String
    ): Result<Unit>

    /** Changes date, time and purpose. The booking goes back to Pending for a new server decision. */
    suspend fun updateBooking(
        bookingId: String,
        date: String,
        startHour: Int,
        endHour: Int,
        purpose: String
    ): Result<Unit>

    /** Live: the logged-in user's own bookings, sorted by date and time. Status updates arrive by themselves. */
    fun observeMyBookings(): Flow<Result<List<Booking>>>

    /** Deletes one of the logged-in user's bookings. */
    suspend fun cancel(bookingId: String): Result<Unit>
}
