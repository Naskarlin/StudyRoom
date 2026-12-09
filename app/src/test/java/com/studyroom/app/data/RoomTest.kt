package com.studyroom.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomTest {

    @Test
    fun fromFirestore_readsAllFields() {
        val room = Room.fromFirestore(
            "a101",
            mapOf(
                "name" to "Room A101",
                "building" to "Main Building",
                "capacity" to 4L, // Firestore returns numbers as Long
                "equipment" to listOf("Whiteboard", "Screen")
            )
        )
        assertEquals(Room("a101", "Room A101", "Main Building", 4, listOf("Whiteboard", "Screen")), room)
    }

    @Test
    fun fromFirestore_missingFields_useSafeDefaults() {
        val room = Room.fromFirestore("x1", emptyMap())
        assertEquals(Room("x1", "x1", "", 0, emptyList()), room)
    }

    @Test
    fun fromFirestore_wrongTypes_areIgnored() {
        val room = Room.fromFirestore(
            "x2",
            mapOf("name" to 5, "capacity" to "four", "equipment" to listOf("Projector", 3))
        )
        assertEquals("x2", room.name)
        assertEquals(0, room.capacity)
        assertEquals(listOf("Projector"), room.equipment)
    }

    @Test
    fun fromFirestore_readsTheServersTakenMap() {
        val room = Room.fromFirestore(
            "a101",
            mapOf("taken" to mapOf("2026-12-16" to mapOf("10" to "b1", "11" to "b1"), "2026-12-17" to mapOf("9" to "b2")))
        )
        assertEquals(mapOf(10 to "b1", 11 to "b1"), room.takenHours("2026-12-16"))
        assertEquals(mapOf(9 to "b2"), room.takenHours("2026-12-17"))
        assertEquals(emptyMap<Int, String>(), room.takenHours("2026-12-18"))
    }
}
