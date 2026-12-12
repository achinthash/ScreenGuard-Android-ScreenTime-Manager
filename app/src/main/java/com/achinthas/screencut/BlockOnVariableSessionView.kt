package com.achinthas.screencut

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BlockOnVariableSessionView(
    selectedDays: Set<String>,
    onToggleDay: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedDuration: DurationValue,
    onDurationChange: (DurationValue) -> Unit,
    selectedCooldown: DurationValue,
    onCooldownChange: (DurationValue) -> Unit
) {
    val context = LocalContext.current
    val daysOfWeek = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

    val hasSelectedDays = selectedDays.isNotEmpty()
    // duration
    val hasSessionLimit = selectedDuration.hours > 0 || selectedDuration.minutes > 0 || selectedDuration.seconds > 0
    val canEditDuration = hasSelectedDays
    val canEditCooldown = hasSelectedDays && hasSessionLimit

    val showToast: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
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
                text = "Block Variable Session",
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
                                if (selected) Modifier.border(
                                    1.dp, MaterialTheme.colorScheme.primary, shape
                                ) else Modifier
                            )
                            .clickable { onToggleDay(day) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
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

            Text(
                text = "How long you use the apps at a time?",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (canEditDuration) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            LockedWheelContainer(
                enabled = canEditDuration,
                blockedMessage = "Please select at least one day to set the session limit",
                onBlockedInteraction = showToast
            ) {

                key(canEditDuration) {
                    DurationWheelPicker(
                        selectedDuration = selectedDuration,
                        onDurationChange = onDurationChange
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.secondary
            )

            Text(
                text = "How long are they locked after a session?",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (canEditCooldown) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            LockedWheelContainer(
                enabled = canEditCooldown,
                blockedMessage = if (!hasSelectedDays) {
                    "Please select at least one day first"
                } else {
                    "Please set the session limit before setting cooldown"
                },
                onBlockedInteraction = showToast
            ) {
                key(canEditCooldown) {
                    DurationWheelPicker(
                        selectedDuration = selectedCooldown,
                        onDurationChange = onCooldownChange
                    )
                }
            }
        }
    }
}

@Composable
private fun LockedWheelContainer(
    enabled: Boolean,
    blockedMessage: String,
    onBlockedInteraction: (String) -> Unit,
    content: @Composable () -> Unit
) {

    val message by rememberUpdatedState(blockedMessage)
    val onBlocked by rememberUpdatedState(onBlockedInteraction)

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.38f)
        ) {
            content()
        }

        if (!enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onBlocked(message)

                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            )
        }
    }
}