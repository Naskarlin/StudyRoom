package com.studyroom.app.ui.mybookings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

data class MyBookingsUiState(
    val isLoading: Boolean = true,
    val bookings: List<Booking> = emptyList(),
    val errorMessage: String? = null,
    /** The booking whose "Cancel" was tapped; a confirmation dialog is shown for it. */
    val bookingToCancel: Booking? = null,
    val message: String? = null,
    /** E1: the text typed in the search field. */
    val searchQuery: String = "",
    /** E7: the date used for "upcoming" (injected so tests do not depend on the real clock). */
    val today: LocalDate = LocalDate.now()
) {
    /** E1: the bookings that match the search (all of them when the search is empty). */
    val visibleBookings: List<Booking> get() = BookingSearch.filter(bookings, searchQuery)

    /** E3: empty list, no search results, or the bookings to show. */
    val listContent: BookingListContent get() = bookingListContent(bookings, searchQuery)

    /** E7: statistics over all of the user's bookings (not only the search results). */
    val stats: BookingStats get() = BookingStats.calculate(bookings, today)
}

class MyBookingsViewModel(
    private val repository: BookingRepository,
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    var uiState by mutableStateOf(MyBookingsUiState(today = today()))
        private set

    private var listenJob: Job? = null

    init {
        loadBookings()
    }

    /** Starts (or restarts, for "Try again") listening to the user's bookings. */
    fun loadBookings() {
        listenJob?.cancel()
        uiState = uiState.copy(isLoading = true, errorMessage = null)
        listenJob = viewModelScope.launch {
            repository.observeMyBookings().collect { result ->
                uiState = result.fold(
                    onSuccess = { uiState.copy(isLoading = false, bookings = it, errorMessage = null, today = today()) },
                    onFailure = { uiState.copy(isLoading = false, errorMessage = it.message) }
                )
            }
        }
    }

    fun setSearchQuery(query: String) {
        uiState = uiState.copy(searchQuery = query)
    }

    fun clearSearch() {
        uiState = uiState.copy(searchQuery = "")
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
                    onSuccess = { "Booking deleted." },
                    onFailure = { it.message ?: "Could not delete the booking." }
                )
            )
            // No reload needed: the live list removes the booking by itself.
        }
    }
}
