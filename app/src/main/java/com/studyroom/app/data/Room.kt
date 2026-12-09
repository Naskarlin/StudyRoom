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
    val taken: Map<String, Set<Int>> = emptyMap()
) {
    fun takenHours(date: String): Set<Int> = taken[date].orEmpty()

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

        private fun parseTaken(value: Any?): Map<String, Set<Int>> {
            val dates = value as? Map<*, *> ?: return emptyMap()
            return dates.entries.associate { (date, hours) ->
                date.toString() to (hours as? Map<*, *>)?.keys
                    ?.mapNotNull { it.toString().toIntOrNull() }?.toSet().orEmpty()
            }
        }
    }
}
