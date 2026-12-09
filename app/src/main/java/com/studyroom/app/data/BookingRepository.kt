package com.studyroom.app.data

import kotlinx.coroutines.flow.Flow

/** Booking requests of the logged-in user. The server decides Confirmed or Rejected. */
interface BookingRepository {

    /** Live: the confirmed (taken) start hours of [date] in this room, for everyone. */
    fun observeTakenHours(roomId: String, date: String): Flow<Result<Set<Int>>>

    /** Sends a booking request with status Pending. */
    suspend fun requestBooking(
        room: Room,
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
