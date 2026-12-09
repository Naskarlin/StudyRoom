package com.studyroom.app.data

/** A study room, stored in the Firestore collection `rooms`. */
data class Room(
    val id: String,
    val name: String,
    val building: String,
    val capacity: Int,
    val equipment: List<String>,
    /**
     * Confirmed hours, maintained by the server (Cloud Function), e.g.
     * {"2026-12-16": {"10": "<bookingId>"}}. Shows that an hour is taken, not by whom.
     */
    val taken: Map<String, Map<Int, String>> = emptyMap()
) {
    /** Confirmed hours of [date]: hour → id of the booking holding it. */
    fun takenHours(date: String): Map<Int, String> = taken[date].orEmpty()

    companion object {
        /**
         * Builds a [Room] from a Firestore document's fields.
         * Missing or wrongly typed fields get safe defaults instead of crashing the app.
         */
        fun fromFirestore(id: String, data: Map<String, Any?>): Room = Room(
            id = id,
            name = data["name"] as? String ?: id,
            building = data["building"] as? String ?: "",
            // Firestore stores whole numbers as Long.
            capacity = (data["capacity"] as? Number)?.toInt() ?: 0,
            equipment = (data["equipment"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            taken = parseTaken(data["taken"])
        )

        private fun parseTaken(value: Any?): Map<String, Map<Int, String>> {
            val dates = value as? Map<*, *> ?: return emptyMap()
            return dates.entries.associate { (date, hours) ->
                date.toString() to (hours as? Map<*, *>)?.entries
                    ?.mapNotNull { (hour, id) -> hour.toString().toIntOrNull()?.let { it to id.toString() } }
                    ?.toMap().orEmpty()
            }
        }
    }
}
