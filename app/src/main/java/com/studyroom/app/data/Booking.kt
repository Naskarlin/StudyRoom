package com.studyroom.app.data

/**
 * One booked hour, stored in the Firestore collection `bookings`.
 *
 * The document id is `{roomId}_{date}_{slot}` (for example `a101_2026-12-15_10`),
 * so each room, date and hour can exist only once. It stores only the user's id,
 * never their name or email, because anyone may read a single booking to see
 * whether a slot is taken.
 */
data class Booking(
    val id: String,
    val roomId: String,
    val roomName: String,
    val userId: String,
    /** ISO date, e.g. "2026-12-15". */
    val date: String,
    /** Start hour: 8 means 08:00–09:00. */
    val slot: Int
) {
    companion object {
        /** First and last bookable start hours: 08:00–09:00 up to 19:00–20:00. */
        const val FIRST_SLOT = 8
        const val LAST_SLOT = 19
        val ALL_SLOTS = FIRST_SLOT..LAST_SLOT

        fun bookingId(roomId: String, date: String, slot: Int) = "${roomId}_${date}_$slot"

        /** "08:00–09:00" */
        fun slotLabel(slot: Int) = "%02d:00–%02d:00".format(slot, slot + 1)

        fun fromFirestore(id: String, data: Map<String, Any?>): Booking = Booking(
            id = id,
            roomId = data["roomId"] as? String ?: "",
            roomName = data["roomName"] as? String ?: "",
            userId = data["userId"] as? String ?: "",
            date = data["date"] as? String ?: "",
            slot = (data["slot"] as? Number)?.toInt() ?: 0
        )
    }
}
