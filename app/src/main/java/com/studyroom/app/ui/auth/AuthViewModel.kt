package com.studyroom.app.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyroom.app.data.AuthRepository
import kotlinx.coroutines.launch

/** What the Login and Register screens show besides the text fields. */
data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
)

/**
 * Validates the input, calls [AuthRepository] and keeps the screen state.
 * When login or registration succeeds, [AuthUiState.isSuccess] becomes true
 * and the screen navigates to Rooms.
 */
class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    var uiState by mutableStateOf(AuthUiState())
        private set

    fun login(email: String, password: String) {
        val error = AuthValidator.validateLogin(email, password)
        if (error != null) {
            uiState = AuthUiState(errorMessage = error)
            return
        }
        runAuthCall { repository.login(email.trim(), password) }
    }

    fun register(name: String, email: String, password: String, confirmPassword: String) {
        val error = AuthValidator.validateRegister(name, email, password, confirmPassword)
        if (error != null) {
            uiState = AuthUiState(errorMessage = error)
            return
        }
        runAuthCall { repository.register(name.trim(), email.trim(), password) }
    }

    private fun runAuthCall(call: suspend () -> Result<Unit>) {
        uiState = AuthUiState(isLoading = true)
        viewModelScope.launch {
            val result = call()
            uiState = result.fold(
                onSuccess = { AuthUiState(isSuccess = true) },
                onFailure = { AuthUiState(errorMessage = it.message) }
            )
        }
    }
}
