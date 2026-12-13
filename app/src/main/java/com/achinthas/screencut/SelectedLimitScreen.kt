package com.achinthas.screencut


import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.widget.Button
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectedLimitScreen(
    limitId: Long,
    onBack: () -> Unit)
{

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val database = remember(context) { ApplicationDatabase.getDatabase(context) }
    val appLimitDao = remember(database) { database.appLimitDao() }

    var limitData by remember { mutableStateOf<AppLimitEntity?>(null) }
    var selectedLimitType by remember { mutableStateOf<LimitType?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    // block on schedule
    var scheduleSelectedDays by remember { mutableStateOf(setOf<String>()) }
    var scheduleIsAllDayEnabled by remember { mutableStateOf(false) }
    var scheduleSelectedStartTime by remember { mutableStateOf(LocalTime.of(8,30))}
    var scheduleSelectedEndTime by remember { mutableStateOf(LocalTime.of(20, 30)) }

    // block on usage limit
    var usageLimitSelectedDays by remember { mutableStateOf(setOf<String>()) }
    var usageLimitSelectedDuration by remember { mutableStateOf(DurationValue()) }

    // block on variable session // cooldown option
    var variableSessionSelectedDays by remember { mutableStateOf(setOf<String>()) }
    var variableSessionDuration by remember { mutableStateOf(DurationValue()) }
    var variableSessionCooldownDuration by remember { mutableStateOf(DurationValue()) }

    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(limitId) {
        isLoading = true
        val loaded = withContext(Dispatchers.IO) {
            appLimitDao.getSelectedLimit(limitId)
        }
        limitData = loaded
        selectedLimitType = loaded?.limitType

        if (loaded != null) {

            val rawStart = loaded.startTime ?: 0L
            val rawEnd = loaded.endTime ?: ALL_DAY_END_MS
            val isAllDay = rawStart == 0L && rawEnd == ALL_DAY_END_MS

            scheduleSelectedDays = decodeDayMaskToLabels(loaded.dayOfWeek)
            scheduleIsAllDayEnabled = isAllDay
            scheduleSelectedStartTime = if (isAllDay) LocalTime.MIDNIGHT else rawStart.toLocalTime()
            scheduleSelectedEndTime = if (isAllDay) LocalTime.of(23, 59) else rawEnd.toLocalTime()

            usageLimitSelectedDays = decodeDayMaskToLabels(loaded.dayOfWeek)
            usageLimitSelectedDuration = (loaded.dailyQuotaMs ?: 0L).toDurationValue()

            variableSessionSelectedDays = decodeDayMaskToLabels(loaded.dayOfWeek)
            variableSessionDuration = (loaded.maxUsageWindowMs ?: 0L).toDurationValue()
            variableSessionCooldownDuration = (loaded.cooldownDurationMs ?: 0L).toDurationValue()

        }
        isLoading = false
    }

    val isFormValid = when (selectedLimitType) {
        LimitType.BLOCK_PERMANENT  -> true

        LimitType.BLOCK_SCHEDULE ->
            scheduleSelectedDays.isNotEmpty() &&
                    (scheduleIsAllDayEnabled || scheduleSelectedStartTime != scheduleSelectedEndTime)

        LimitType.USAGE_LIMIT ->
            usageLimitSelectedDays.isNotEmpty() &&
                    usageLimitSelectedDuration.toMillis() > 0

        LimitType.VARIABLE_SESSION ->
            variableSessionSelectedDays.isNotEmpty() &&
                    variableSessionDuration.toMillis() > 0 &&
                    variableSessionCooldownDuration.toMillis() > 0

        null -> false
    }
    val packageName = limitData?.packageName.orEmpty()

    val appInfo = remember(packageName) {
        if (packageName.isBlank()) {
            "" to null
        } else {
            try {
                val pm = context.packageManager
                val info = pm.getApplicationInfo(packageName, 0)
                val name = pm.getApplicationLabel(info).toString()
                val icon = pm.getApplicationIcon(info)
                name to icon
            } catch (_: PackageManager.NameNotFoundException) {
                packageName to null
            }
        }
    }

    val appName = appInfo.first
    val appIcon = appInfo.second

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Edit Limit",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showDeleteDialog = true },
                        enabled = limitData != null
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        bottomBar = {
            BottomSaveCancelBar(
                onCancel = {
                    onBack()
                },
                onSave = {

                    val current = limitData ?: return@BottomSaveCancelBar
                    val type = selectedLimitType ?: return@BottomSaveCancelBar

                    scope.launch{
                        val updated = when (type) {
                            LimitType.BLOCK_PERMANENT -> AppLimitEntity(
                                id = current.id,
                                packageName = current.packageName,
                                limitType = type
                            )

                            LimitType.BLOCK_SCHEDULE -> AppLimitEntity(
                                id = current.id,
                                packageName = current.packageName,
                                limitType = type,
                                dayOfWeek = daysMask(scheduleSelectedDays),
                                startTime = if (scheduleIsAllDayEnabled) 0L
                                else scheduleSelectedStartTime.toMillis(),

                                endTime = if (scheduleIsAllDayEnabled) ALL_DAY_END_MS
                                else scheduleSelectedEndTime.toMillis(),
                            )

                            LimitType.USAGE_LIMIT -> AppLimitEntity(
                                id = current.id,
                                packageName = current.packageName,
                                limitType = type,
                                dayOfWeek = daysMask(usageLimitSelectedDays),
                                dailyQuotaMs = usageLimitSelectedDuration.toMillis()

                            )

                            LimitType.VARIABLE_SESSION -> AppLimitEntity(
                                id = current.id,
                                packageName = current.packageName,
                                limitType = type,
                                dayOfWeek = daysMask(usageLimitSelectedDays),
                                maxUsageWindowMs = variableSessionDuration.toMillis(),
                                cooldownDurationMs = variableSessionCooldownDuration.toMillis()
                            )
                        }

                        val existing = withContext(Dispatchers.IO) {
                            appLimitDao.findExistingLimit(current.packageName, type)
                        }

                        if (existing != null && existing.id != current.id) {
                            Toast.makeText(
                                context,
                                "You already have same usage limit",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@launch
                        }

                        withContext(Dispatchers.IO) { appLimitDao.updateLimit(updated) }
                        Toast.makeText(context, "Limit updated", Toast.LENGTH_SHORT).show()
                        onBack()

                    }
                },
                saveEnabled = isFormValid
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 8.dp)
                .verticalScroll(rememberScrollState()),

            ){

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,

                ) {

                AppLimitIcon(icon = appIcon)

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = appName,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Limit options",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UsageLimitOption.entries.forEach { option ->
                    val optionLimitType = option.toLimitType()
                    val isSelected = selectedLimitType == optionLimitType

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { selectedLimitType = optionLimitType }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = option.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )

                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedLimitType = optionLimitType }
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedLimitType) {
                LimitType.BLOCK_PERMANENT -> {
                    EditBlockOnPermanentView(appName = appName)
                }

                LimitType.BLOCK_SCHEDULE -> {
                    BlockOnScheduleView(
                        selectedDays = scheduleSelectedDays,
                        onToggleDay = { day ->
                            scheduleSelectedDays = if (day in scheduleSelectedDays) {
                                scheduleSelectedDays - day
                            } else {
                                scheduleSelectedDays + day
                            }
                        },
                        allDayEnabledChecked = scheduleIsAllDayEnabled,
                        onAllDayEnabledCheckedChange = { enabled ->
                            scheduleIsAllDayEnabled = enabled
                            if (enabled) {
                                scheduleSelectedStartTime = LocalTime.MIDNIGHT
                                scheduleSelectedEndTime = LocalTime.of(23, 59)
                            }
                        },
                        selectedStartTime = scheduleSelectedStartTime,
                        onStartTimeChange = { scheduleSelectedStartTime = it },
                        selectedEndTime = scheduleSelectedEndTime,
                        onEndTimeChange = { scheduleSelectedEndTime = it }
                    )
                }

                LimitType.USAGE_LIMIT -> {
                    BlockOnUsageLimitView(
                        selectedDays = usageLimitSelectedDays,
                        onToggleDay = { day ->
                            usageLimitSelectedDays = if (day in usageLimitSelectedDays) {
                                usageLimitSelectedDays - day
                            } else {
                                usageLimitSelectedDays + day
                            }
                        },
                        selectedDuration = usageLimitSelectedDuration,
                        onDurationChange = {usageLimitSelectedDuration = it}

                    )
                }

                LimitType.VARIABLE_SESSION -> {
                    BlockOnVariableSessionView(
                        selectedDays = variableSessionSelectedDays,
                        onToggleDay = { day ->
                            variableSessionSelectedDays = if (day in variableSessionSelectedDays) {
                                variableSessionSelectedDays - day
                            } else {
                                variableSessionSelectedDays + day
                            }
                        },
                        selectedDuration = variableSessionDuration,
                        onDurationChange = {variableSessionDuration = it},

                        selectedCooldown = variableSessionCooldownDuration,
                        onCooldownChange = { variableSessionCooldownDuration = it }


                    )
                }

                null -> {
                    Text(
                        text = "Select a limit type",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }


        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete limit?") },
            text = {
                Text("This will remove the limit for $appName. This can't be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        val id = limitData?.id ?: return@TextButton

                        scope.launch {
                            withContext(Dispatchers.IO) {
                                appLimitDao.deleteById(id)
                            }
                            Toast.makeText(context, "Limit deleted", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AppLimitIcon(
    icon: Drawable?
) {
    val bitmap = remember(icon) {
        icon?.toBitmap(width = 96, height = 96)?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "App icon",
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
            )
        }
    }
}

private fun UsageLimitOption.toLimitType(): LimitType =
    LimitType.valueOf(name)

fun Long.toDurationValue(): DurationValue {
    val totalSeconds = this / 1_000L
    return DurationValue(
        hours = (totalSeconds / 3_600L).toInt(),
        minutes = ((totalSeconds % 3_600L) / 60L).toInt(),
        seconds = (totalSeconds % 60L).toInt()
    )
}

@Composable
fun BottomSaveCancelBar(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveEnabled: Boolean
){

    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text(text = "Cancel",
                    style = MaterialTheme.typography.labelLarge)
            }

            Button(
                onClick = onSave,
                enabled = saveEnabled,
                shape = CircleShape,
                contentPadding = PaddingValues( horizontal = 28.dp, vertical = 12.dp),

                ){
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}