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

/** One 1-hour slot as shown on the screen. */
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
    val dates: List<LocalDate> = emptyList(),
    val selectedDate: LocalDate? = null,
    val slots: List<SlotUi> = emptyList(),
    val isLoadingSlots: Boolean = false,
    val selectedSlot: Int? = null,
    val isBooking: Boolean = false,
    /** Result of the last booking attempt, shown under the slots. */
    val message: String? = null,
    val messageIsError: Boolean = false
)

/**
 * Loads one room and the availability of its slots for the chosen date,
 * and books the selected slot.
 *
 * @param now the current time; tests pass a fixed time.
 */
class RoomDetailViewModel(
    private val roomId: String,
    private val roomRepository: RoomRepository,
    private val bookingRepository: BookingRepository,
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) : ViewModel() {

    var uiState by mutableStateOf(RoomDetailUiState())
        private set

    /** Listens to the taken hours of the selected date; replaced when the date changes. */
    private var slotsJob: Job? = null

    init {
        val today = now().toLocalDate()
        // The user can book today or any of the next 13 days.
        val dates = (0L until DAYS_AHEAD).map { today.plusDays(it) }
        uiState = uiState.copy(dates = dates, selectedDate = today)
        loadRoom()
    }

    fun loadRoom() {
        uiState = uiState.copy(isLoadingRoom = true, roomError = null)
        viewModelScope.launch {
            roomRepository.getRoom(roomId).fold(
                onSuccess = { room ->
                    uiState = uiState.copy(room = room, isLoadingRoom = false)
                    loadSlots()
                },
                onFailure = {
                    uiState = uiState.copy(isLoadingRoom = false, roomError = it.message)
                }
            )
        }
    }

    fun selectDate(date: LocalDate) {
        uiState = uiState.copy(selectedDate = date, selectedSlot = null, message = null)
        loadSlots()
    }

    fun selectSlot(slot: Int) {
        val slotUi = uiState.slots.firstOrNull { it.slot == slot } ?: return
        if (slotUi.isFree) uiState = uiState.copy(selectedSlot = slot, message = null)
    }

    fun bookSelectedSlot() {
        val room = uiState.room ?: return
        val date = uiState.selectedDate ?: return
        val slot = uiState.selectedSlot ?: return
        uiState = uiState.copy(isBooking = true, message = null)
        viewModelScope.launch {
            val result = bookingRepository.requestBooking(
                room = room,
                date = date.toString(),
                startHour = slot,
                endHour = slot + 1,
                purpose = ""
            )
            // The server decides; the slot list and My Bookings update by themselves.
            uiState = uiState.copy(
                isBooking = false,
                selectedSlot = null,
                message = result.fold(
                    onSuccess = {
                        "Request sent for ${room.name}, $date, ${Booking.slotLabel(slot)}. " +
                            "Status: Pending. See My bookings for the result."
                    },
                    onFailure = { it.message ?: "Could not send the booking request." }
                ),
                messageIsError = result.isFailure
            )
        }
    }

    private fun loadSlots() {
        val date = uiState.selectedDate ?: return
        slotsJob?.cancel()
        uiState = uiState.copy(isLoadingSlots = true)
        slotsJob = viewModelScope.launch {
            bookingRepository.observeTakenHours(roomId, date.toString()).collect { result ->
                result.fold(
                    onSuccess = { taken ->
                        val slots = buildSlots(date, taken)
                        // If the selected slot was just taken by someone else, unselect it.
                        val selected = uiState.selectedSlot?.takeIf { s -> slots.any { it.slot == s && it.isFree } }
                        uiState = uiState.copy(isLoadingSlots = false, slots = slots, selectedSlot = selected)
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

    private fun buildSlots(date: LocalDate, taken: Set<Int>): List<SlotUi> {
        val current = now()
        return Booking.ALL_SLOTS.map { slot ->
            val isPast = date == current.toLocalDate() && slot <= current.hour
            SlotUi(slot = slot, isTaken = slot in taken, isPast = isPast)
        }
    }

    companion object {
        const val DAYS_AHEAD = 14L
    }
}
