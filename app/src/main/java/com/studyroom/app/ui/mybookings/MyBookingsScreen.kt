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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studyroom.app.data.Booking
import com.studyroom.app.data.BookingStatus

@Composable
fun MyBookingsScreen(
    uiState: MyBookingsUiState,
    onEditClick: (Booking) -> Unit,
    onCancelClick: (Booking) -> Unit,
    onConfirmCancel: () -> Unit,
    onDismissCancel: () -> Unit,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSearchChange: (String) -> Unit = {},
    onClearSearch: () -> Unit = {}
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

        // E7: statistics header (calculated in BookingStats)
        if (!uiState.isLoading && uiState.errorMessage == null) {
            StatsHeader(uiState.stats)
        }

        // E1: search by room name, purpose or date. The filtering itself is in BookingSearch.
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Search bookings") },
            placeholder = { Text("Room, purpose or date") },
            singleLine = true,
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.semantics { contentDescription = "Clear search" }
                    ) { Text("✕") }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Search bookings" }
        )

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

                else -> when (val content = uiState.listContent) {
                    BookingListContent.Empty -> MessageBlock(
                        title = BookingListContent.EMPTY_TITLE,
                        hint = BookingListContent.EMPTY_HINT
                    )

                    is BookingListContent.NoResults -> MessageBlock(
                        title = BookingListContent.noResultsMessage(content.query),
                        hint = BookingListContent.NO_RESULTS_HINT
                    ) {
                        OutlinedButton(onClick = onClearSearch) { Text("Show all bookings") }
                    }

                    is BookingListContent.Results -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(content.bookings, key = { it.id }) { booking ->
                            BookingCard(
                                booking = booking,
                                onEditClick = { onEditClick(booking) },
                                onDeleteClick = { onCancelClick(booking) }
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.bookingToCancel?.let { booking ->
        AlertDialog(
            onDismissRequest = onDismissCancel,
            title = { Text("Delete booking?") },
            text = { Text(deleteQuestion(booking)) },
            confirmButton = { TextButton(onClick = onConfirmCancel) { Text("Delete") } },
            dismissButton = { TextButton(onClick = onDismissCancel) { Text("Keep") } }
        )
    }
}

/** E7: one small card per statistic. */
@Composable
private fun StatsHeader(stats: BookingStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatCard("Upcoming", stats.upcoming, Modifier.weight(1f))
        StatCard("Pending", stats.pending, Modifier.weight(1f))
        StatCard("Rejected", stats.rejected, Modifier.weight(1f))
        StatCard("Hours ahead", stats.upcomingHours, Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value" }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

/** E3: a centred title, a hint and an optional action (used for the empty and no-results states). */
@Composable
private fun MessageBlock(title: String, hint: String, action: @Composable () -> Unit = {}) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(hint, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        action()
    }
}

/** The confirmation names exactly which booking will be deleted. */
fun deleteQuestion(booking: Booking): String =
    "Delete your booking of ${booking.roomName} on ${booking.date}, ${booking.timeLabel}" +
        (if (booking.purpose.isNotBlank()) " (\"${booking.purpose}\")" else "") +
        "? This cannot be undone."

@Composable
private fun BookingCard(booking: Booking, onEditClick: () -> Unit, onDeleteClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(booking.roomName, style = MaterialTheme.typography.titleMedium)
            Text("${booking.date}, ${booking.timeLabel}")
            if (booking.purpose.isNotBlank()) {
                Text(booking.purpose, style = MaterialTheme.typography.bodySmall)
            }
            StatusText(booking)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEditClick) { Text("Edit") }
                TextButton(onClick = onDeleteClick) { Text("Delete") }
            }
        }
    }
}

/** "Pending – waiting for the server", "Confirmed" or "Rejected: <reason>". */
@Composable
private fun StatusText(booking: Booking) {
    val (text, color) = when (booking.status) {
        BookingStatus.PENDING -> "Pending – waiting for the server" to MaterialTheme.colorScheme.onSurfaceVariant
        BookingStatus.CONFIRMED -> "Confirmed" to MaterialTheme.colorScheme.primary
        BookingStatus.REJECTED ->
            ("Rejected" + (booking.decisionReason?.let { ": $it" } ?: "")) to MaterialTheme.colorScheme.error
    }
    Text(text = text, color = color, style = MaterialTheme.typography.bodySmall)
}
