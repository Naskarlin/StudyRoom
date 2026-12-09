package com.studyroom.app.navigation

/**
 * Names of the 5 screens (destinations) in the app.
 */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val ROOMS = "rooms"
    const val MY_BOOKINGS = "my_bookings"

    /**
     * Room Detail is also the booking form. Its route carries the room id, and,
     * only when editing, the id of the booking to edit.
     */
    const val ROOM_ID_ARG = "roomId"
    const val BOOKING_ID_ARG = "bookingId"
    const val ROOM_DETAIL = "room_detail/{$ROOM_ID_ARG}?$BOOKING_ID_ARG={$BOOKING_ID_ARG}"

    /** Create a new booking for this room. */
    fun roomDetail(roomId: String) = "room_detail/$roomId"

    /** Edit an existing booking in the same form. */
    fun editBooking(roomId: String, bookingId: String) = "room_detail/$roomId?$BOOKING_ID_ARG=$bookingId"
}
