package com.studyroom.app.navigation

/**
 * Names of the 5 screens (destinations) in the app.
 */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val ROOMS = "rooms"
    const val MY_BOOKINGS = "my_bookings"

    /** Room Detail needs to know which room to show, so its route carries the room id. */
    const val ROOM_ID_ARG = "roomId"
    const val ROOM_DETAIL = "room_detail/{$ROOM_ID_ARG}"
    fun roomDetail(roomId: String) = "room_detail/$roomId"
}
