package com.studyroom.app.ui.mybookings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.studyroom.app.data.Booking

@Composable
fun MyBookingsScreen(
    uiState: MyBookingsUiState,
    onCancelClick: (Booking) -> Unit,
    onConfirmCancel: () -> Unit,
    onDismissCancel: () -> Unit,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBackClick) { Text("Back") }
        Text("My Bookings", style = MaterialTheme.typography.headlineMedium)
        uiState.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator()

                uiState.errorMessage != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(uiState.errorMessage, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetryClick) { Text("Try again") }
                }

                uiState.bookings.isEmpty() -> Text("You have no bookings")

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.bookings, key = { it.id }) { booking ->
                        BookingCard(booking, onCancelClick = { onCancelClick(booking) })
                    }
                }
            }
        }
    }

    uiState.bookingToCancel?.let { booking ->
        AlertDialog(
            onDismissRequest = onDismissCancel,
            title = { Text("Cancel booking?") },
            text = { Text("${booking.roomName}, ${booking.date}, ${Booking.slotLabel(booking.slot)}") },
            confirmButton = { TextButton(onClick = onConfirmCancel) { Text("Yes, cancel") } },
            dismissButton = { TextButton(onClick = onDismissCancel) { Text("Keep") } }
        )
    }
}

@Composable
private fun BookingCard(booking: Booking, onCancelClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(booking.roomName, style = MaterialTheme.typography.titleMedium)
                Text("${booking.date}, ${Booking.slotLabel(booking.slot)}")
            }
            TextButton(onClick = onCancelClick) { Text("Cancel") }
        }
    }
}
