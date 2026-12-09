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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.studyroom.app.data.Booking
import com.studyroom.app.data.Room
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Room details plus the booking form. The same screen creates and edits a booking. */
@Composable
fun RoomDetailScreen(
    uiState: RoomDetailUiState,
    onDateClick: (LocalDate) -> Unit,
    onSlotClick: (Int) -> Unit,
    onStartHourChange: (Int) -> Unit,
    onEndHourChange: (Int) -> Unit,
    onPurposeChange: (String) -> Unit,
    onSaveClick: () -> Unit,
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
                if (uiState.isEditing) {
                    Text("Edit booking", style = MaterialTheme.typography.labelLarge)
                }
                RoomInfo(room)
                val errors = if (uiState.showErrors) uiState.errors else BookingFormErrors()

                Text("Date", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.dates) { date ->
                        FilterChip(
                            selected = date == uiState.selectedDate,
                            onClick = { onDateClick(date) },
                            label = { Text(dateLabel(date, uiState.today)) }
                        )
                    }
                }
                ErrorText(errors.date)

                Text("Availability (tap a free hour)", style = MaterialTheme.typography.titleMedium)
                if (uiState.isLoadingSlots) CircularProgressIndicator() else SlotGrid(uiState, onSlotClick)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HourDropdown(
                        label = "Start time",
                        selected = uiState.startHour,
                        options = Booking.OPENING_HOUR until Booking.CLOSING_HOUR,
                        onSelect = onStartHourChange,
                        error = errors.startHour,
                        modifier = Modifier.weight(1f)
                    )
                    HourDropdown(
                        label = "End time",
                        selected = uiState.endHour,
                        options = (Booking.OPENING_HOUR + 1)..Booking.CLOSING_HOUR,
                        onSelect = onEndHourChange,
                        error = errors.endHour,
                        modifier = Modifier.weight(1f)
                    )
                }
                ErrorText(errors.availability)

                OutlinedTextField(
                    value = uiState.purpose,
                    onValueChange = onPurposeChange,
                    label = { Text("Purpose") },
                    placeholder = { Text("e.g. Group study for Algorithms") },
                    isError = errors.purpose != null,
                    supportingText = {
                        Text(errors.purpose ?: "${uiState.purpose.trim().length}/${BookingFormValidator.PURPOSE_MAX}")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                uiState.message?.let {
                    Text(
                        text = it,
                        color = if (uiState.messageIsError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }

                Button(
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (uiState.isEditing) "Save changes" else "Request booking")
                }
                if (uiState.isSaving) CircularProgressIndicator()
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

@Composable
private fun ErrorText(message: String?) {
    if (message != null) {
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

/** 12 slots in rows of 3. Booked and past slots are greyed out and cannot be tapped. */
@Composable
private fun SlotGrid(uiState: RoomDetailUiState, onSlotClick: (Int) -> Unit) {
    val start = uiState.startHour
    val end = uiState.endHour
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        uiState.slots.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { slot ->
                    FilterChip(
                        selected = start != null && end != null && slot.slot in start until end,
                        onClick = { onSlotClick(slot.slot) },
                        enabled = slot.isFree,
                        label = {
                            Column {
                                Text(Booking.slotLabel(slot.slot))
                                val status = when {
                                    slot.isTaken -> "Booked"
                                    slot.isPast -> "Past"
                                    else -> "Free"
                                }
                                Text(status, style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HourDropdown(
    label: String,
    selected: Int?,
    options: IntRange,
    onSelect: (Int) -> Unit,
    error: String?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selected?.let { hourLabel(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { hour ->
                DropdownMenuItem(
                    text = { Text(hourLabel(hour)) },
                    onClick = {
                        onSelect(hour)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun hourLabel(hour: Int) = "%02d:00".format(hour)

private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

private fun dateLabel(date: LocalDate, today: LocalDate?): String = when (date) {
    today -> "Today"
    today?.plusDays(1) -> "Tomorrow"
    else -> date.format(DATE_FORMAT)
}
