package com.studyroom.app.data

/** A study room, stored in the Firestore collection `rooms`. */
data class Room(
    val id: String,
    val name: String,
    val building: String,
    val capacity: Int,
    val equipment: List<String>
) {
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
            equipment = (data["equipment"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        )
    }
}
