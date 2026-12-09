package com.studyroom.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.studyroom.app.data.AuthRepository
import com.studyroom.app.data.BookingRepository
import com.studyroom.app.data.RoomRepository
import com.studyroom.app.ui.auth.AuthViewModel
import com.studyroom.app.ui.auth.LoginScreen
import com.studyroom.app.ui.auth.RegisterScreen
import com.studyroom.app.ui.mybookings.MyBookingsScreen
import com.studyroom.app.ui.mybookings.MyBookingsViewModel
import com.studyroom.app.ui.rooms.RoomDetailScreen
import com.studyroom.app.ui.rooms.RoomDetailViewModel
import com.studyroom.app.ui.rooms.RoomsScreen
import com.studyroom.app.ui.rooms.RoomsViewModel

/**
 * Connects the 5 screens of the app.
 *
 * Flow: Login <-> Register -> Rooms -> Room Detail, and Rooms -> My Bookings.
 * If a user is already logged in (Firebase remembers them), the app starts on Rooms.
 */
@Composable
fun AppNavGraph(
    authRepository: AuthRepository,
    roomRepository: RoomRepository,
    bookingRepository: BookingRepository,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    // Decided once when the app starts.
    val startDestination = remember {
        if (authRepository.currentUserId != null) Routes.ROOMS else Routes.LOGIN
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Routes.LOGIN) {
            val authViewModel: AuthViewModel = viewModel { AuthViewModel(authRepository) }
            val uiState = authViewModel.uiState
            LaunchedEffect(uiState.isSuccess) {
                if (uiState.isSuccess) navController.navigateToRooms()
            }
            LoginScreen(
                uiState = uiState,
                onLoginClick = authViewModel::login,
                onCreateAccountClick = {
                    navController.navigate(Routes.REGISTER) { launchSingleTop = true }
                }
            )
        }

        composable(Routes.REGISTER) {
            val authViewModel: AuthViewModel = viewModel { AuthViewModel(authRepository) }
            val uiState = authViewModel.uiState
            LaunchedEffect(uiState.isSuccess) {
                if (uiState.isSuccess) navController.navigateToRooms()
            }
            RegisterScreen(
                uiState = uiState,
                onRegisterClick = authViewModel::register,
                onBackToLoginClick = { navController.popBackStack() }
            )
        }

        composable(Routes.ROOMS) {
            val roomsViewModel: RoomsViewModel = viewModel { RoomsViewModel(roomRepository) }
            RoomsScreen(
                uiState = roomsViewModel.uiState,
                onRoomClick = { roomId ->
                    navController.navigate(Routes.roomDetail(roomId)) { launchSingleTop = true }
                },
                onRetryClick = roomsViewModel::loadRooms,
                onMyBookingsClick = {
                    navController.navigate(Routes.MY_BOOKINGS) { launchSingleTop = true }
                },
                onLogoutClick = {
                    authRepository.logout()
                    navController.navigate(Routes.LOGIN) {
                        // Remove Rooms from the back stack, so Back on Login closes the app.
                        popUpTo(Routes.ROOMS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Routes.ROOM_DETAIL,
            arguments = listOf(
                navArgument(Routes.BOOKING_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val roomId = backStackEntry.arguments?.getString(Routes.ROOM_ID_ARG).orEmpty()
            val bookingId = backStackEntry.arguments?.getString(Routes.BOOKING_ID_ARG)
            val detailViewModel: RoomDetailViewModel = viewModel {
                RoomDetailViewModel(roomId, roomRepository, bookingRepository, editBookingId = bookingId)
            }
            val uiState = detailViewModel.uiState
            LaunchedEffect(uiState.editSaved) {
                // After saving an edit, go back to My Bookings, where the new status shows.
                if (uiState.editSaved) navController.popBackStack()
            }
            RoomDetailScreen(
                uiState = uiState,
                onDateClick = detailViewModel::selectDate,
                onSlotClick = detailViewModel::selectSlot,
                onStartHourChange = detailViewModel::setStartHour,
                onEndHourChange = detailViewModel::setEndHour,
                onPurposeChange = detailViewModel::setPurpose,
                onSaveClick = detailViewModel::save,
                onRetryClick = detailViewModel::loadRoom,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Routes.MY_BOOKINGS) {
            val myBookingsViewModel: MyBookingsViewModel = viewModel {
                MyBookingsViewModel(bookingRepository)
            }
            MyBookingsScreen(
                uiState = myBookingsViewModel.uiState,
                onEditClick = { booking ->
                    navController.navigate(Routes.editBooking(booking.roomId, booking.id))
                },
                onCancelClick = myBookingsViewModel::askToCancel,
                onConfirmCancel = myBookingsViewModel::confirmCancel,
                onDismissCancel = myBookingsViewModel::dismissCancel,
                onRetryClick = myBookingsViewModel::loadBookings,
                onBackClick = { navController.popBackStack() },
                onSearchChange = myBookingsViewModel::setSearchQuery,
                onClearSearch = myBookingsViewModel::clearSearch
            )
        }
    }
}

/**
 * Opens Rooms and removes Login and Register from the back stack,
 * so pressing Back on Rooms closes the app instead of returning to Login.
 */
private fun NavHostController.navigateToRooms() {
    navigate(Routes.ROOMS) {
        popUpTo(Routes.LOGIN) { inclusive = true }
        launchSingleTop = true
    }
}
