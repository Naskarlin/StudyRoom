package com.studyroom.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BookingTest {

    @Test
    fun bookingId_hasTheFormRoomDateSlot() {
        assertEquals("a101_2026-12-15_8", Booking.bookingId("a101", "2026-12-15", 8))
    }

    @Test
    fun slots_runFrom8To19_whichIs12Hours() {
        assertEquals(8, Booking.ALL_SLOTS.first)
        assertEquals(19, Booking.ALL_SLOTS.last)
        assertEquals(12, Booking.ALL_SLOTS.count())
    }

    @Test
    fun slotLabel_showsStartAndEndTime() {
        assertEquals("08:00–09:00", Booking.slotLabel(8))
        assertEquals("19:00–20:00", Booking.slotLabel(19))
    }

    @Test
    fun fromFirestore_readsAllFields() {
        val booking = Booking.fromFirestore(
            "a101_2026-12-15_10",
            mapOf(
                "roomId" to "a101", "roomName" to "Room A101", "userId" to "u1",
                "date" to "2026-12-15", "slot" to 10L
            )
        )
        assertEquals(Booking("a101_2026-12-15_10", "a101", "Room A101", "u1", "2026-12-15", 10), booking)
    }
}
