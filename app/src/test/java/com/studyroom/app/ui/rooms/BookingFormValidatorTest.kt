package com.studyroom.app.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** One or more tests for every rule of [BookingFormValidator]. */
class BookingFormValidatorTest {

    // "Now" is 15 Dec 2026, 10:30.
    private val now = LocalDateTime.of(2026, 12, 15, 10, 30)
    private val today = now.toLocalDate()
    private val tomorrow = today.plusDays(1)

    private fun validate(
        date: java.time.LocalDate? = tomorrow,
        start: Int? = 10,
        end: Int? = 12,
        purpose: String = "Group study",
        taken: Set<Int> = emptySet()
    ) = BookingFormValidator.validate(BookingInput(date, start, end, purpose), now, taken)

    @Test
    fun validInput_hasNoErrors() {
        assertTrue(validate().isValid)
    }

    // Rule 1: purpose
    @Test
    fun purpose_isRequired() {
        assertEquals("Please enter what the room is for.", validate(purpose = "   ").purpose)
    }

    @Test
    fun purpose_needsAtLeast3Characters_afterTrimming() {
        assertEquals("Purpose must be at least 3 characters.", validate(purpose = " ab ").purpose)
        assertNull(validate(purpose = "abc").purpose)
    }

    @Test
    fun purpose_atMost100Characters() {
        assertNull(validate(purpose = "x".repeat(100)).purpose)
        assertEquals("Purpose must be at most 100 characters.", validate(purpose = "x".repeat(101)).purpose)
    }

    // Rule 2: date
    @Test
    fun date_cannotBeInThePast() {
        assertEquals("The date cannot be in the past.", validate(date = today.minusDays(1)).date)
    }

    @Test
    fun date_atMost13DaysAhead() {
        assertNull(validate(date = today.plusDays(13)).date)
        assertEquals("You can book at most 13 days ahead.", validate(date = today.plusDays(14)).date)
    }

    @Test
    fun date_isRequired() {
        assertEquals("Please choose a date.", validate(date = null).date)
    }

    // Rule 3: start time
    @Test
    fun start_isRequired_andWithinOpeningHours() {
        assertEquals("Please choose a start time.", validate(start = null).startHour)
        assertEquals("Start time must be between 08:00 and 19:00.", validate(start = 7, end = 9).startHour)
    }

    @Test
    fun start_todayCannotHaveAlreadyStarted() {
        assertEquals("This time has already started.", validate(date = today, start = 10, end = 11).startHour)
        assertNull(validate(date = today, start = 11, end = 12).startHour)
    }

    // Rule 4: CROSS-FIELD end after start
    @Test
    fun end_mustBeAfterStart_crossField() {
        assertEquals("End time must be after start time.", validate(start = 12, end = 12).endHour)
        assertEquals("End time must be after start time.", validate(start = 12, end = 10).endHour)
    }

    @Test
    fun end_isRequired() {
        assertEquals("Please choose an end time.", validate(end = null).endHour)
    }

    // Rule 5: CROSS-FIELD duration
    @Test
    fun duration_atMost3Hours_crossField() {
        assertNull(validate(start = 9, end = 12).endHour)
        assertEquals("A booking can be at most 3 hours.", validate(start = 9, end = 13).endHour)
    }

    // Rule 6: CROSS-FIELD availability
    @Test
    fun hoursAlreadyBooked_areRejected_crossField() {
        val errors = validate(start = 10, end = 12, taken = setOf(11))
        assertEquals("Part of this time is already booked. Choose free hours.", errors.availability)
        assertFalse(errors.isValid)
        // Back-to-back is fine: 12:00 is the end, not a booked hour.
        assertNull(validate(start = 10, end = 12, taken = setOf(12)).availability)
    }

    @Test
    fun severalErrors_areReportedAtOnce() {
        val errors = validate(date = null, start = null, end = null, purpose = "")
        assertFalse(errors.isValid)
        listOf(errors.date, errors.startHour, errors.endHour, errors.purpose).forEach { assertTrue(it != null) }
    }
}
