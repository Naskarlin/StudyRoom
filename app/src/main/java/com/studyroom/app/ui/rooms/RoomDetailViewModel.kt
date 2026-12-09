package com.studyroom.app.ui.rooms

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingRepository
import com.studyroom.app.data.Room
import com.studyroom.app.data.RoomRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** One 1-hour slot in the availability overview. */
data class SlotUi(
    val slot: Int,
    val isTaken: Boolean,
    /** Today's hours that have already started cannot be booked. */
    val isPast: Boolean
) {
    val isFree get() = !isTaken && !isPast
}

data class RoomDetailUiState(
    val room: Room? = null,
    val isLoadingRoom: Boolean = true,
    val roomError: String? = null,

    /** Null when creating a new booking; the booking's id when editing it. */
    val editingBookingId: String? = null,

    val today: LocalDate? = null,

    // Form fields
    val dates: List<LocalDate> = emptyList(),
    val selectedDate: LocalDate? = null,
    val startHour: Int? = null,
    val endHour: Int? = null,
    val purpose: String = "",

    /** Shown under the fields once the user has tried to save. */
    val errors: BookingFormErrors = BookingFormErrors(),
    val showErrors: Boolean = false,

    val slots: List<SlotUi> = emptyList(),
    val isLoadingSlots: Boolean = false,
    val isSaving: Boolean = false,
    /** Result of the last save, shown under the form. */
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** True after an edit was saved: the screen goes back to My Bookings. */
    val editSaved: Boolean = false
) {
    val isEditing: Boolean get() = editingBookingId != null
}

/**
 * The booking form (Lab 2): ONE form for creating and editing a booking.
 *
 * - Create: opened from Rooms with a room id.
 * - Edit: opened from My Bookings with the booking id; the fields start with the booking's values.
 *
 * [save] validates with [BookingFormValidator] and sends nothing to Firestore while
 * any rule fails.
 *
 * @param now the current time; tests pass a fixed time.
 */
class RoomDetailViewModel(
    private val roomId: String,
    private val roomRepository: RoomRepository,
    private val bookingRepository: BookingRepository,
    private val editBookingId: String? = null,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    var uiState by mutableStateOf(RoomDetailUiState())
        private set

    /** Confirmed hours of the selected date: hour → booking id (from the server). */
    private var takenHours: Map<Int, String> = emptyMap()
    private var slotsJob: Job? = null

    init {
        val today = now().toLocalDate()
        val dates = (0L until BookingFormValidator.DAYS_AHEAD).map { today.plusDays(it) }
        uiState = uiState.copy(today = today, dates = dates, selectedDate = today, editingBookingId = editBookingId)
        loadRoom()
    }

    fun loadRoom() {
        uiState = uiState.copy(isLoadingRoom = true, roomError = null)
        viewModelScope.launch {
            val room = roomRepository.getRoom(roomId).getOrElse {
                uiState = uiState.copy(isLoadingRoom = false, roomError = it.message)
                return@launch
            }
            if (editBookingId != null) {
                val booking = bookingRepository.getBooking(editBookingId).getOrElse {
                    uiState = uiState.copy(isLoadingRoom = false, roomError = it.message)
                    return@launch
                }
                val date = LocalDate.parse(booking.date)
                uiState = uiState.copy(
                    selectedDate = date,
                    // Keep an old date visible in the list so the user sees what they are changing.
                    dates = if (date in uiState.dates) uiState.dates else listOf(date) + uiState.dates,
                    startHour = booking.startHour,
                    endHour = booking.endHour,
                    purpose = booking.purpose
                )
            }
            uiState = uiState.copy(room = room, isLoadingRoom = false)
            listenToSlots()
        }
    }

    fun selectDate(date: LocalDate) {
        uiState = uiState.copy(selectedDate = date, message = null)
        listenToSlots()
    }

    /** Tapping a free slot in the overview fills in a 1-hour booking at that time. */
    fun selectSlot(slot: Int) {
        if (uiState.slots.firstOrNull { it.slot == slot }?.isFree != true) return
        uiState = uiState.copy(startHour = slot, endHour = slot + 1, message = null)
        revalidate()
    }

    fun setStartHour(hour: Int) {
        // Keep the same length when possible, so changing the start does not break the end.
        val length = (uiState.endHour ?: 0) - (uiState.startHour ?: 0)
        val end = if (uiState.startHour != null && length in 1..Booking.MAX_HOURS) hour + length else uiState.endHour
        uiState = uiState.copy(startHour = hour, endHour = end?.coerceAtMost(Booking.CLOSING_HOUR), message = null)
        revalidate()
    }

    fun setEndHour(hour: Int) {
        uiState = uiState.copy(endHour = hour, message = null)
        revalidate()
    }

    fun setPurpose(text: String) {
        uiState = uiState.copy(purpose = text, message = null)
        revalidate()
    }

    /** Validates; only if everything is valid is the request sent to Firestore. */
    fun save() {
        val room = uiState.room ?: return
        val errors = validate()
        uiState = uiState.copy(errors = errors, showErrors = true, message = null)
        if (!errors.isValid) return // invalid input never reaches the backend

        val date = uiState.selectedDate!!.toString()
        val start = uiState.startHour!!
        val end = uiState.endHour!!
        val purpose = uiState.purpose.trim()
        uiState = uiState.copy(isSaving = true)
        viewModelScope.launch {
            val id = editBookingId
            val result = if (id == null) {
                bookingRepository.requestBooking(room, date, start, end, purpose)
            } else {
                bookingRepository.updateBooking(id, date, start, end, purpose)
            }
            uiState = result.fold(
                onSuccess = {
                    if (id != null) {
                        uiState.copy(isSaving = false, editSaved = true)
                    } else {
                        uiState.copy(
                            isSaving = false,
                            startHour = null,
                            endHour = null,
                            purpose = "",
                            showErrors = false,
                            errors = BookingFormErrors(),
                            message = "Request sent for ${room.name}, $date, " +
                                "${Booking.timeRangeLabel(start, end)}. Status: Pending. " +
                                "See My bookings for the result.",
                            messageIsError = false
                        )
                    }
                },
                onFailure = {
                    uiState.copy(isSaving = false, message = it.message, messageIsError = true)
                }
            )
        }
    }

    /** Hours taken by OTHER bookings; when editing, the booking's own hours do not count. */
    private fun takenByOthers(): Set<Int> =
        takenHours.filterValues { it != editBookingId }.keys

    private fun validate(): BookingFormErrors = BookingFormValidator.validate(
        BookingInput(uiState.selectedDate, uiState.startHour, uiState.endHour, uiState.purpose),
        now(),
        takenByOthers()
    )

    /** After the first save attempt, errors update while the user fixes the fields. */
    private fun revalidate() {
        if (uiState.showErrors) uiState = uiState.copy(errors = validate())
    }

    private fun listenToSlots() {
        val date = uiState.selectedDate ?: return
        slotsJob?.cancel()
        uiState = uiState.copy(isLoadingSlots = true)
        slotsJob = viewModelScope.launch {
            bookingRepository.observeTakenHours(roomId, date.toString()).collect { result ->
                result.fold(
                    onSuccess = { taken ->
                        takenHours = taken
                        uiState = uiState.copy(isLoadingSlots = false, slots = buildSlots(date))
                        revalidate()
                    },
                    onFailure = {
                        uiState = uiState.copy(
                            isLoadingSlots = false,
                            slots = emptyList(),
                            message = it.message,
                            messageIsError = true
                        )
                    }
                )
            }
        }
    }

    private fun buildSlots(date: LocalDate): List<SlotUi> {
        val current = now()
        val others = takenByOthers()
        return Booking.ALL_SLOTS.map { slot ->
            SlotUi(
                slot = slot,
                isTaken = slot in others,
                isPast = date == current.toLocalDate() && slot <= current.hour
            )
        }
    }
}
