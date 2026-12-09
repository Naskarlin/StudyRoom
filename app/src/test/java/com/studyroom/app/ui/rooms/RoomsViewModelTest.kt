package com.studyroom.app.ui.rooms

import com.studyroom.app.data.FakeRoomRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RoomsViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun rooms_areLoadedWhenCreated() {
        val viewModel = RoomsViewModel(FakeRoomRepository())
        assertEquals(RoomsUiState.Success(FakeRoomRepository.SAMPLE_ROOMS), viewModel.uiState)
    }

    @Test
    fun noRooms_showsEmptyState() {
        val viewModel = RoomsViewModel(FakeRoomRepository(rooms = emptyList()))
        assertEquals(RoomsUiState.Empty, viewModel.uiState)
    }

    @Test
    fun error_showsMessage_andRetryLoadsAgain() {
        val repository = FakeRoomRepository(failWith = "No internet connection.")
        val viewModel = RoomsViewModel(repository)
        assertEquals(RoomsUiState.Error("No internet connection."), viewModel.uiState)

        repository.failWith = null
        viewModel.loadRooms()
        assertEquals(RoomsUiState.Success(FakeRoomRepository.SAMPLE_ROOMS), viewModel.uiState)
        assertEquals(2, repository.getRoomsCalls)
    }
}
