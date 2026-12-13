package com.achinthas.screencut

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun BlockOnScheduleView(
    selectedDays: Set<String>,
    onToggleDay: (String) -> Unit,
    allDayEnabledChecked: Boolean,
    onAllDayEnabledCheckedChange: (Boolean) -> Unit,
    selectedStartTime: LocalTime,
    onStartTimeChange: (LocalTime) -> Unit,
    selectedEndTime: LocalTime,
    onEndTimeChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val daysOfWeek = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
    val isCustomTimeEditable = !allDayEnabledChecked && selectedDays.isNotEmpty()

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun handleTimeCardClick(onOpenPicker: () -> Unit) {
        when {
            selectedDays.isEmpty() -> showToast("Please select at least one day to schedule")
            allDayEnabledChecked -> showToast("Turn off All Day to set custom start and end times")
            else -> onOpenPicker()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Block On a Schedule",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 26.sp
            )

            Text(
                text = "Select days to activate this schedule",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daysOfWeek.forEach { day ->
                    val selected = day in selectedDays
                    val shape = RoundedCornerShape(14.dp)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(shape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = shape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onToggleDay(day) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.secondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "All Day",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Switch(
                    checked = allDayEnabledChecked,
                    onCheckedChange = { checked ->
                        if (checked && selectedDays.isEmpty()) {
                            showToast("Please select at least one day to enable All Day")
                        } else {
                            onAllDayEnabledCheckedChange(checked)
                            if (checked) {
                                showToast("All Day enabled: blocking applies for the entire day")
                            } else {
                                showToast("All Day disabled: custom start and end times active")
                            }
                        }
                    }
                )
            }

            val timeCardContentColor = if (!isCustomTimeEditable) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            val timeCardBorderColor = if (!isCustomTimeEditable) {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, timeCardBorderColor, RoundedCornerShape(14.dp))
                        .clickable {
                            handleTimeCardClick { showStartTimePicker = true }
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "Start Time",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = timeCardContentColor
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = selectedStartTime.format(timeFormatter),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = timeCardContentColor,
                        letterSpacing = 0.5.sp
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, timeCardBorderColor, RoundedCornerShape(14.dp))
                        .clickable {
                            handleTimeCardClick { showEndTimePicker = true }
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "End Time",
                        fontSize = 12.sp,
                        color = timeCardContentColor,
                        fontWeight = FontWeight.Normal
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = selectedEndTime.format(timeFormatter),
                        fontSize = 20.sp,
                        color = timeCardContentColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            if (showStartTimePicker) {
                TimePickerDialog(
                    title = "Start Time",
                    initialTime = selectedStartTime,
                    onDismiss = { showStartTimePicker = false },
                    onConfirm = { pickedTime ->
                        if (pickedTime.isBefore(selectedEndTime)) {
                            onStartTimeChange(pickedTime)
                            showStartTimePicker = false
                        } else {
                            showToast("Start time must be earlier than end time")
                        }
                    }
                )
            }

            if (showEndTimePicker) {
                TimePickerDialog(
                    title = "End Time",
                    initialTime = selectedEndTime,
                    onDismiss = { showEndTimePicker = false },
                    onConfirm = { pickedTime ->
                        if (pickedTime.isAfter(selectedStartTime)) {
                            onEndTimeChange(pickedTime)
                            showEndTimePicker = false
                        } else {
                            showToast("End time must be later than start time")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    title: String,
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }
            ) {
                Text(text = "OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    )
}