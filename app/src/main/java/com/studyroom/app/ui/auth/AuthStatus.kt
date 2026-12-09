package com.studyroom.app.ui.auth

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign

/** Shows a spinner while waiting for Firebase, or the error message in red. */
@Composable
fun AuthStatus(uiState: AuthUiState) {
    if (uiState.isLoading) {
        CircularProgressIndicator()
    }
    uiState.errorMessage?.let { message ->
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
    }
}
