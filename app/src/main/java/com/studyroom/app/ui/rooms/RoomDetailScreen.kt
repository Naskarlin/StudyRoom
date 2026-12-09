package com.studyroom.app.ui.rooms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.studyroom.app.data.Booking
import com.studyroom.app.data.Room
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RoomDetailScreen(
    uiState: RoomDetailUiState,
    onDateClick: (LocalDate) -> Unit,
    onSlotClick: (Int) -> Unit,
    onBookClick: () -> Unit,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = onBackClick) { Text("Back") }

        val room = uiState.room
        when {
            uiState.isLoadingRoom -> CircularProgressIndicator()

            room == null -> {
                Text(
                    text = uiState.roomError ?: "Could not load this room.",
                    color = MaterialTheme.colorScheme.error
                )
                Button(onClick = onRetryClick) { Text("Try again") }
            }

            else -> {
                RoomInfo(room)
                Text("Choose a date", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.dates) { date ->
                        FilterChip(
                            selected = date == uiState.selectedDate,
                            onClick = { onDateClick(date) },
                            label = { Text(dateLabel(date, uiState.dates.first())) }
                        )
                    }
                }

                Text("Choose a time", style = MaterialTheme.typography.titleMedium)
                if (uiState.isLoadingSlots) {
                    CircularProgressIndicator()
                } else {
                    SlotGrid(uiState, onSlotClick)
                }

                uiState.message?.let {
                    Text(
                        text = it,
                        color = if (uiState.messageIsError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = onBookClick,
                    enabled = uiState.selectedSlot != null && !uiState.isBooking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        uiState.selectedSlot?.let { "Book ${Booking.slotLabel(it)}" }
                            ?: "Select a free slot"
                    )
                }
                if (uiState.isBooking) CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun RoomInfo(room: Room) {
    Text(room.name, style = MaterialTheme.typography.headlineMedium)
    Text(room.building, style = MaterialTheme.typography.bodyLarge)
    Text("Capacity: ${room.capacity}", style = MaterialTheme.typography.bodyMedium)
    Text(
        text = "Equipment: " + room.equipment.ifEmpty { listOf("none") }.joinToString(", "),
        style = MaterialTheme.typography.bodyMedium
    )
}

/** 12 slots in rows of 3. Booked and past slots are greyed out and cannot be tapped. */
@Composable
private fun SlotGrid(uiState: RoomDetailUiState, onSlotClick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        uiState.slots.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { slot ->
                    FilterChip(
                        selected = slot.slot == uiState.selectedSlot,
                        onClick = { onSlotClick(slot.slot) },
                        enabled = slot.isFree,
                        label = {
                            Column {
                                Text(Booking.slotLabel(slot.slot))
                                when {
                                    slot.isTaken -> Text("Booked", style = MaterialTheme.typography.labelSmall)
                                    slot.isPast -> Text("Past", style = MaterialTheme.typography.labelSmall)
                                    else -> Text("Free", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

private fun dateLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> date.format(DATE_FORMAT)
}
