package com.studyroom.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BookingTest {

    @Test
    fun slots_runFrom8To19_whichIs12Hours() {
        assertEquals(8, Booking.ALL_SLOTS.first)
        assertEquals(19, Booking.ALL_SLOTS.last)
        assertEquals(12, Booking.ALL_SLOTS.count())
    }

    @Test
    fun labels_showStartAndEndTime() {
        assertEquals("08:00–09:00", Booking.slotLabel(8))
        assertEquals("10:00–12:00", Booking.timeRangeLabel(10, 12))
    }

    @Test
    fun fromFirestore_readsAllFieldsIncludingServerDecision() {
        val booking = Booking.fromFirestore(
            "abc",
            mapOf(
                "roomId" to "a101", "roomName" to "Room A101", "userId" to "u1", "date" to "2026-12-15",
                "startHour" to 10L, "endHour" to 12L, "purpose" to "Study",
                "status" to "Rejected", "decisionReason" to "The room is already booked at 11:00–12:00."
            )
        )
        assertEquals(
            Booking("abc", "a101", "Room A101", "u1", "2026-12-15", 10, 12, "Study",
                BookingStatus.REJECTED, "The room is already booked at 11:00–12:00."),
            booking
        )
    }

    @Test
    fun status_unknownOrMissing_isTreatedAsPending() {
        assertEquals(BookingStatus.PENDING, BookingStatus.fromFirestore(null))
        assertEquals(BookingStatus.PENDING, BookingStatus.fromFirestore("Approved"))
        assertEquals(BookingStatus.CONFIRMED, BookingStatus.fromFirestore("Confirmed"))
    }
}
