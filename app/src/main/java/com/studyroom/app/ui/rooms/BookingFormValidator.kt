package com.studyroom.app.ui.rooms

import com.studyroom.app.data.Booking
import java.time.LocalDate
import java.time.LocalDateTime

/** What the user entered in the booking form. Null hours mean "not chosen yet". */
data class BookingInput(
    val date: LocalDate?,
    val startHour: Int?,
    val endHour: Int?,
    val purpose: String
)

/** One message per field, or null when that field is valid. */
data class BookingFormErrors(
    val date: String? = null,
    val startHour: String? = null,
    val endHour: String? = null,
    val purpose: String? = null,
    /** Cross-field: the chosen hours overlap a confirmed booking. */
    val availability: String? = null
) {
    val isValid: Boolean
        get() = listOf(date, startHour, endHour, purpose, availability).all { it == null }
}

/**
 * Validation rules of the booking form (Lab 2). The form sends nothing to Firestore
 * unless every rule passes; the security rules and the Cloud Function check again.
 *
 * 1. Purpose: required, 3–100 characters.
 * 2. Date: today or one of the next 13 days.
 * 3. Start time: chosen, between 08:00 and 19:00, and not already started (today).
 * 4. End time (cross-field): chosen and AFTER the start time.
 * 5. Duration (cross-field): at most 3 hours.
 * 6. Availability (cross-field): none of the chosen hours is already confirmed for someone else.
 */
object BookingFormValidator {

    const val PURPOSE_MIN = 3
    const val PURPOSE_MAX = 100
    const val DAYS_AHEAD = 14L

    fun validate(input: BookingInput, now: LocalDateTime, takenHours: Set<Int>): BookingFormErrors {
        val today = now.toLocalDate()
        val purpose = input.purpose.trim()
        val start = input.startHour
        val end = input.endHour

        val purposeError = when {
            purpose.isEmpty() -> "Please enter what the room is for."
            purpose.length < PURPOSE_MIN -> "Purpose must be at least $PURPOSE_MIN characters."
            purpose.length > PURPOSE_MAX -> "Purpose must be at most $PURPOSE_MAX characters."
            else -> null
        }

        val dateError = when {
            input.date == null -> "Please choose a date."
            input.date.isBefore(today) -> "The date cannot be in the past."
            !input.date.isBefore(today.plusDays(DAYS_AHEAD)) -> "You can book at most ${DAYS_AHEAD - 1} days ahead."
            else -> null
        }

        val startError = when {
            start == null -> "Please choose a start time."
            start < Booking.OPENING_HOUR || start >= Booking.CLOSING_HOUR ->
                "Start time must be between 08:00 and 19:00."
            input.date == today && start <= now.hour -> "This time has already started."
            else -> null
        }

        val endError = when {
            end == null -> "Please choose an end time."
            start != null && end <= start -> "End time must be after start time."
            end > Booking.CLOSING_HOUR -> "End time must be 20:00 or earlier."
            start != null && end - start > Booking.MAX_HOURS -> "A booking can be at most ${Booking.MAX_HOURS} hours."
            else -> null
        }

        val availabilityError =
            if (start != null && end != null && end > start && (start until end).any { it in takenHours }) {
                "Part of this time is already booked. Choose free hours."
            } else null

        return BookingFormErrors(dateError, startError, endError, purposeError, availabilityError)
    }
}
