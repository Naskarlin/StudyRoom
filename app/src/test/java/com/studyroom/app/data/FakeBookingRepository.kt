package com.studyroom.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [BookingRepository] for tests.
 *
 * Requests are stored as Pending, like the real app. [decidePending] plays the role of the
 * Cloud Function (earliest first; confirmed when the hours are free). With [autoDecide]
 * the "server" decides immediately after every request.
 */
class FakeBookingRepository(
    private val currentUserId: () -> String? = { "uid-anna" },
    var autoDecide: Boolean = false
) : BookingRepository {

    private val state = MutableStateFlow<Map<String, Booking>>(emptyMap())
    private var nextId = 1
    var failWith: String? = null

    val bookings: Map<String, Booking> get() = state.value

    /** Adds a booking as if another user had made it (Confirmed by default). */
    fun addOtherUsersBooking(
        roomId: String, date: String, startHour: Int, endHour: Int = startHour + 1,
        status: BookingStatus = BookingStatus.CONFIRMED
    ) {
        val id = "other-${nextId++}"
        state.value += id to Booking(id, roomId, "Other room", "uid-other", date, startHour, endHour, "", status)
    }

    /** What the server does: decide every Pending request in order. */
    fun decidePending() {
        var current = state.value
        for (b in current.values.filter { it.status == BookingStatus.PENDING }) {
            val busy = current.values.any {
                it.id != b.id && it.status == BookingStatus.CONFIRMED && it.roomId == b.roomId && it.date == b.date &&
                    it.startHour < b.endHour && b.startHour < it.endHour
            }
            current = current + (b.id to b.copy(
                status = if (busy) BookingStatus.REJECTED else BookingStatus.CONFIRMED,
                decisionReason = if (busy) "The room is already booked." else "Confirmed."
            ))
        }
        state.value = current
    }

    /** Number of write calls (create/update) that reached the "backend". */
    var writeCalls = 0

    override fun observeTakenHours(roomId: String, date: String): Flow<Result<Map<Int, String>>> =
        state.map { all ->
            failWith?.let { return@map Result.failure(Exception(it)) }
            Result.success(
                all.values.filter { it.status == BookingStatus.CONFIRMED && it.roomId == roomId && it.date == date }
                    .flatMap { b -> (b.startHour until b.endHour).map { it to b.id } }.toMap()
            )
        }

    override suspend fun getBooking(bookingId: String): Result<Booking> {
        failWith?.let { return Result.failure(Exception(it)) }
        val booking = state.value[bookingId]
        return if (booking != null && booking.userId == currentUserId()) Result.success(booking)
        else Result.failure(Exception("This booking does not exist any more."))
    }

    override suspend fun updateBooking(
        bookingId: String, date: String, startHour: Int, endHour: Int, purpose: String
    ): Result<Unit> {
        writeCalls++
        failWith?.let { return Result.failure(Exception(it)) }
        val booking = state.value[bookingId] ?: return Result.failure(Exception("Could not save the changes."))
        if (booking.userId != currentUserId()) return Result.failure(Exception("Could not save the changes."))
        state.value += bookingId to booking.copy(
            date = date, startHour = startHour, endHour = endHour, purpose = purpose,
            status = BookingStatus.PENDING, decisionReason = null
        )
        if (autoDecide) decidePending()
        return Result.success(Unit)
    }

    override suspend fun requestBooking(
        room: Room, date: String, startHour: Int, endHour: Int, purpose: String
    ): Result<Unit> {
        writeCalls++
        failWith?.let { return Result.failure(Exception(it)) }
        val userId = currentUserId() ?: return Result.failure(Exception("You are not logged in."))
        val id = "bk${nextId++}"
        state.value += id to Booking(id, room.id, room.name, userId, date, startHour, endHour, purpose)
        if (autoDecide) decidePending()
        return Result.success(Unit)
    }

    override fun observeMyBookings(): Flow<Result<List<Booking>>> = state.map { all ->
        failWith?.let { return@map Result.failure(Exception(it)) }
        val userId = currentUserId()
        Result.success(all.values.filter { it.userId == userId }.sortedWith(compareBy({ it.date }, { it.startHour })))
    }

    override suspend fun cancel(bookingId: String): Result<Unit> {
        failWith?.let { return Result.failure(Exception(it)) }
        val booking = state.value[bookingId]
        if (booking == null || booking.userId != currentUserId()) {
            return Result.failure(Exception("Could not cancel the booking."))
        }
        state.value -= bookingId
        return Result.success(Unit)
    }
}
