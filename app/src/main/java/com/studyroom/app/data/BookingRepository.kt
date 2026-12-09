package com.studyroom.app.data

/** Booking rooms for the logged-in user. */
interface BookingRepository {

    /** Which start hours of [date] are already booked in this room (by anyone). */
    suspend fun getTakenSlots(roomId: String, date: String): Result<Set<Int>>

    /** Books one hour. Fails if someone else booked it first. */
    suspend fun book(room: Room, date: String, slot: Int): Result<Unit>

    /** The logged-in user's own bookings, sorted by date and time. */
    suspend fun getMyBookings(): Result<List<Booking>>

    /** Deletes one of the logged-in user's bookings. */
    suspend fun cancel(bookingId: String): Result<Unit>
}
