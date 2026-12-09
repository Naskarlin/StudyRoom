package com.studyroom.app.ui.mybookings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingRepository
import kotlinx.coroutines.launch

data class MyBookingsUiState(
    val isLoading: Boolean = true,
    val bookings: List<Booking> = emptyList(),
    val errorMessage: String? = null,
    /** The booking whose "Cancel" was tapped; a confirmation dialog is shown for it. */
    val bookingToCancel: Booking? = null,
    val message: String? = null
)

class MyBookingsViewModel(private val repository: BookingRepository) : ViewModel() {

    var uiState by mutableStateOf(MyBookingsUiState())
        private set

    init {
        loadBookings()
    }

    fun loadBookings() {
        uiState = uiState.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            repository.getMyBookings().fold(
                onSuccess = { uiState = uiState.copy(isLoading = false, bookings = it) },
                onFailure = { uiState = uiState.copy(isLoading = false, errorMessage = it.message) }
            )
        }
    }

    fun askToCancel(booking: Booking) {
        uiState = uiState.copy(bookingToCancel = booking, message = null)
    }

    fun dismissCancel() {
        uiState = uiState.copy(bookingToCancel = null)
    }

    fun confirmCancel() {
        val booking = uiState.bookingToCancel ?: return
        uiState = uiState.copy(bookingToCancel = null)
        viewModelScope.launch {
            val result = repository.cancel(booking.id)
            uiState = uiState.copy(
                message = result.fold(
                    onSuccess = { "Booking cancelled." },
                    onFailure = { it.message ?: "Could not cancel the booking." }
                )
            )
            loadBookings()
        }
    }
}
