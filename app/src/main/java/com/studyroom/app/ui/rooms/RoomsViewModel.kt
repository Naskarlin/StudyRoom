package com.studyroom.app.ui.rooms

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyroom.app.data.Room
import com.studyroom.app.data.RoomRepository
import kotlinx.coroutines.launch

/** The four things the Rooms screen can show. */
sealed interface RoomsUiState {
    data object Loading : RoomsUiState
    data object Empty : RoomsUiState
    data class Error(val message: String) : RoomsUiState
    data class Success(val rooms: List<Room>) : RoomsUiState
}

/** Loads the rooms when created; [loadRooms] can be called again to retry. */
class RoomsViewModel(private val repository: RoomRepository) : ViewModel() {

    var uiState by mutableStateOf<RoomsUiState>(RoomsUiState.Loading)
        private set

    init {
        loadRooms()
    }

    fun loadRooms() {
        uiState = RoomsUiState.Loading
        viewModelScope.launch {
            uiState = repository.getRooms().fold(
                onSuccess = { rooms ->
                    if (rooms.isEmpty()) RoomsUiState.Empty else RoomsUiState.Success(rooms)
                },
                onFailure = { RoomsUiState.Error(it.message ?: "Could not load rooms.") }
            )
        }
    }
}
