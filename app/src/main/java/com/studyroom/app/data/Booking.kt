package com.studyroom.app.data

/** Who decides: the app creates [PENDING]; only the server sets [CONFIRMED] or [REJECTED]. */
enum class BookingStatus(val label: String) {
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    REJECTED("Rejected");

    companion object {
        fun fromFirestore(value: Any?): BookingStatus =
            entries.firstOrNull { it.label == value } ?: PENDING
    }
}

/**
 * A booking request, stored in the Firestore collection `bookings` (automatic document id).
 *
 * It stores only the user's id, never their name or email.
 * The Cloud Function `decideBooking` sets [status], [decisionReason] and `decidedAt`.
 */
data class Booking(
    val id: String,
    val roomId: String,
    val roomName: String,
    val userId: String,
    /** ISO date, e.g. "2026-12-15". */
    val date: String,
    /** 10 means 10:00. */
    val startHour: Int,
    /** Exclusive: 12 means the booking ends at 12:00. */
    val endHour: Int,
    val purpose: String = "",
    val status: BookingStatus = BookingStatus.PENDING,
    val decisionReason: String? = null
) {
    val timeLabel: String get() = timeRangeLabel(startHour, endHour)

    companion object {
        /** Bookable hours: from 08:00 until 20:00. */
        const val OPENING_HOUR = 8
        const val CLOSING_HOUR = 20
        const val MAX_HOURS = 3

        /** Start hours of the 1-hour slots shown on Room Detail: 8..19. */
        val ALL_SLOTS = OPENING_HOUR until CLOSING_HOUR

        /** "08:00–09:00" */
        fun slotLabel(slot: Int) = timeRangeLabel(slot, slot + 1)

        /** "10:00–12:00" */
        fun timeRangeLabel(startHour: Int, endHour: Int) =
            "%02d:00–%02d:00".format(startHour, endHour)

        fun fromFirestore(id: String, data: Map<String, Any?>): Booking = Booking(
            id = id,
            roomId = data["roomId"] as? String ?: "",
            roomName = data["roomName"] as? String ?: "",
            userId = data["userId"] as? String ?: "",
            date = data["date"] as? String ?: "",
            startHour = (data["startHour"] as? Number)?.toInt() ?: 0,
            endHour = (data["endHour"] as? Number)?.toInt() ?: 0,
            purpose = data["purpose"] as? String ?: "",
            status = BookingStatus.fromFirestore(data["status"]),
            decisionReason = data["decisionReason"] as? String
        )
    }
}
