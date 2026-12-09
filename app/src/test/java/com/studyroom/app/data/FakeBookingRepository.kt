package com.studyroom.app.data

/** In-memory [BookingRepository] for tests. Bookings are keyed by their id, like in Firestore. */
class FakeBookingRepository(
    private val currentUserId: () -> String? = { "uid-anna" }
) : BookingRepository {

    val bookings = linkedMapOf<String, Booking>()
    var failWith: String? = null

    /** Adds a booking as if another user had made it. */
    fun addOtherUsersBooking(roomId: String, date: String, slot: Int) {
        val id = Booking.bookingId(roomId, date, slot)
        bookings[id] = Booking(id, roomId, "Other room", "uid-other", date, slot)
    }

    override suspend fun getTakenSlots(roomId: String, date: String): Result<Set<Int>> {
        failWith?.let { return Result.failure(Exception(it)) }
        return Result.success(
            Booking.ALL_SLOTS.filter { Booking.bookingId(roomId, date, it) in bookings }.toSet()
        )
    }

    override suspend fun book(room: Room, date: String, slot: Int): Result<Unit> {
        failWith?.let { return Result.failure(Exception(it)) }
        val userId = currentUserId() ?: return Result.failure(Exception("You are not logged in."))
        val id = Booking.bookingId(room.id, date, slot)
        if (id in bookings) {
            return Result.failure(Exception("Sorry, this slot was just booked by someone else."))
        }
        bookings[id] = Booking(id, room.id, room.name, userId, date, slot)
        return Result.success(Unit)
    }

    override suspend fun getMyBookings(): Result<List<Booking>> {
        failWith?.let { return Result.failure(Exception(it)) }
        val userId = currentUserId()
        return Result.success(
            bookings.values.filter { it.userId == userId }.sortedWith(compareBy({ it.date }, { it.slot }))
        )
    }

    override suspend fun cancel(bookingId: String): Result<Unit> {
        failWith?.let { return Result.failure(Exception(it)) }
        val booking = bookings[bookingId]
        if (booking == null || booking.userId != currentUserId()) {
            return Result.failure(Exception("Could not cancel the booking."))
        }
        bookings.remove(bookingId)
        return Result.success(Unit)
    }
}
