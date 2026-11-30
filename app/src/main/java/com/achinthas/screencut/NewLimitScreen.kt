package com.achinthas.screencut

import android.widget.Toast
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime

enum class UsageLimitOption(val title: String) {
    BLOCK_PERMANENT("Block Permanent"),
    BLOCK_SCHEDULE("Block on a schedule"),
    USAGE_LIMIT("Set a Usage Limit"),
    VARIABLE_SESSION("Enable variable session limit")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewLimitScreen(
    onBackClick : () -> Unit,
    onOpenAppSelector: () -> Unit = {},
    selectedApps: MutableList<InstalledApp>
    ) {

    val context = LocalContext.current

    var selectedOption by remember { mutableStateOf<UsageLimitOption?>(null) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "New Limit",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick  ={
                        onBackClick()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 8.dp)
                .verticalScroll(rememberScrollState()),

            ) {

            SelectedAppsCard(onOpenAppSelector, selectedApps)

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Select limit option",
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant,)
                            .clickable {
                                if (selectedApps.isNotEmpty()) {
                                    selectedOption = option
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Please select at least one app first",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = option.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )

                        RadioButton(
                            selected = selectedOption == option,
                            onClick = { if (selectedApps.isNotEmpty()) {
                                selectedOption = option
                            } else {
                                Toast.makeText(
                                    context,
                                    "Please select at least one app first",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } })
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedOption) {
                UsageLimitOption.BLOCK_PERMANENT -> BlockOnPermanentView(
                    selectedApps = selectedApps
                )

                UsageLimitOption.BLOCK_SCHEDULE -> BlockOnScheduleView(

                    selectedDays = scheduleSelectedDays,
                    onToggleDay = { day ->
                        scheduleSelectedDays = if (day in scheduleSelectedDays) {
                            scheduleSelectedDays - day
                        } else {
                            scheduleSelectedDays + day
                        }
                    },

                    allDayEnabledChecked = scheduleIsAllDayEnabled,
                    onAllDayEnabledCheckedChange = {scheduleIsAllDayEnabled = it},

                    selectedStartTime = scheduleSelectedStartTime,
                    onStartTimeChange = { pickedTime -> scheduleSelectedStartTime = pickedTime },

                    selectedEndTime = scheduleSelectedEndTime,
                    onEndTimeChange = { pickedTime -> scheduleSelectedEndTime = pickedTime}
                )

                UsageLimitOption.USAGE_LIMIT -> BlockOnUsageLimitView(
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

                UsageLimitOption.VARIABLE_SESSION-> BlockOnVariableSessionView(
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

                null -> {
                    NullableOptionView(
                         hasApps = selectedApps.isNotEmpty(),
                     )
                }

            }
        }
    }
}

@Composable
private fun NullableOptionView(hasApps: Boolean) {
    val header = if (hasApps) "Choose a limit option" else "Select apps to get started"
    val description = if (hasApps) {
        "Pick one of the options above to decide how your selected apps are limited."
    } else {
        "Tap \"Select app for limit\" above and choose the apps you want to control. Then pick a limit option."
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = header,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 26.sp
            )
            Text(
                text = description,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SelectedAppsCard(
    onOpenAppSelector: () -> Unit,
    selectedPackages: List<InstalledApp>
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpenAppSelector)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        if( selectedPackages.isNotEmpty() ){
            Text(
                text = "Selected apps",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        } else {
            Text(
                text = "Select app for limit",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            if( selectedPackages.isNotEmpty() ){

                selectedPackages.take(4).forEach {  app ->
                    AppIcons(app = app)

                }
                if (selectedPackages.size > 4) {
                    Text(text = "+${selectedPackages.size - 4}")
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "View selected apps",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}


@Composable
fun AppIcons(
    app: InstalledApp,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(app.packageName, app.icon) {
        app.icon.toBitmap(width = 96, height = 96).asImageBitmap()
    }

    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = app.name,
            modifier = Modifier.fillMaxSize()
        )
    }
}