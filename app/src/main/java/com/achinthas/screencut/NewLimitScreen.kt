package com.achinthas.screencut

import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material3.Button
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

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
    selectedApps: SnapshotStateList<InstalledApp>
    ) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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

    val database = ApplicationDatabase.getDatabase(context)
    val appLimitDao = database.appLimitDao()

    val hasValidLimitConfig = selectedApps.isNotEmpty() && when (selectedOption) {
        UsageLimitOption.BLOCK_PERMANENT -> true

        UsageLimitOption.BLOCK_SCHEDULE ->
            scheduleSelectedDays.isNotEmpty() &&
                    (scheduleIsAllDayEnabled || scheduleSelectedStartTime != scheduleSelectedEndTime)

        UsageLimitOption.USAGE_LIMIT ->
            usageLimitSelectedDays.isNotEmpty() &&
                    usageLimitSelectedDuration.toMillis() > 0

        UsageLimitOption.VARIABLE_SESSION ->
            variableSessionSelectedDays.isNotEmpty() &&
                    variableSessionDuration.toMillis() > 0 &&
                    variableSessionCooldownDuration.toMillis() > 0

        null -> false
    }


    var accessibilityGranted by remember { mutableStateOf(PermissionUtils.isAccessibilityServiceEnabled(context)) }
    var backgroundAutoStartGranted by remember { mutableStateOf(PermissionUtils.isAutostartConfirmed(context)) }

    val isFormValid = hasValidLimitConfig && accessibilityGranted && backgroundAutoStartGranted

    val scrollState = rememberScrollState()

    LaunchedEffect(hasValidLimitConfig, accessibilityGranted && backgroundAutoStartGranted) {
        if ((!accessibilityGranted || !backgroundAutoStartGranted) && hasValidLimitConfig) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    // Re-check permissions automatically when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityGranted = PermissionUtils.isAccessibilityServiceEnabled(context)
                backgroundAutoStartGranted = PermissionUtils.isAutostartConfirmed(context)

            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        },
        bottomBar = {
            Button(
                onClick = {

                    val option = selectedOption ?: return@Button
                    val apps = selectedApps.toList()

                    scope.launch{

                        val entities = apps.map { app ->

                            when (option) {

                                UsageLimitOption.BLOCK_PERMANENT -> AppLimitEntity(
                                    packageName = app.packageName,
                                    limitType = LimitType.BLOCK_PERMANENT,
                                   // dayOfWeek = 127 // optional
                                )

                                UsageLimitOption.BLOCK_SCHEDULE -> AppLimitEntity(
                                    packageName = app.packageName,

                                    limitType = LimitType.BLOCK_SCHEDULE,

                                    dayOfWeek = daysMask(scheduleSelectedDays),

                                    startTime = if (scheduleIsAllDayEnabled) 0L
                                    else scheduleSelectedStartTime.toMillis(),

                                    endTime = if (scheduleIsAllDayEnabled) ALL_DAY_END_MS
                                    else scheduleSelectedEndTime.toMillis(),

                                    )

                                UsageLimitOption.USAGE_LIMIT -> AppLimitEntity(
                                    packageName = app.packageName,

                                    limitType = LimitType.USAGE_LIMIT,

                                    dayOfWeek = daysMask(usageLimitSelectedDays),

                                    dailyQuotaMs = usageLimitSelectedDuration.toMillis()
                                )

                                UsageLimitOption.VARIABLE_SESSION -> AppLimitEntity(
                                    packageName = app.packageName,

                                    limitType = LimitType.VARIABLE_SESSION,

                                    dayOfWeek = daysMask(variableSessionSelectedDays),

                                    maxUsageWindowMs = variableSessionDuration.toMillis(),

                                    cooldownDurationMs = variableSessionCooldownDuration.toMillis()
                                )
                            }
                        }

                        withContext(Dispatchers.IO) {
                            appLimitDao.saveOrUpdateAppLimits(entities)
                        }

                        Toast.makeText(context, "Limit saved", Toast.LENGTH_SHORT).show()

                        selectedApps.clear()
                        onBackClick()
                    }
                },
                enabled = isFormValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(text = "Save")
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 8.dp)
                .verticalScroll(scrollState)
//                .verticalScroll(rememberScrollState()),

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
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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

                // permissions checker

                if ((!accessibilityGranted || !backgroundAutoStartGranted) && hasValidLimitConfig) {
                    LimitPermissionActionCard(
                        isAccessibilityEnabled = accessibilityGranted,
                        isBackgroundAutoStartEnabled = backgroundAutoStartGranted,
                        modifier = Modifier
                    )

            }
        }
    }
}

@Composable
private fun LimitPermissionActionCard(
    isAccessibilityEnabled : Boolean,
    isBackgroundAutoStartEnabled : Boolean,
    modifier: Modifier = Modifier
){

    val ctx = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {



        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.surfaceVariant
        )


        Text(
            text = "One last step!",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Grant the following permissions to save your limit.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {


                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Accessibility service",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text =  "Lets ScreenCut see which app is open so it can show the block screen at the right moment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isAccessibilityEnabled){
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )

                } else {
                    Button(
                        onClick = {
                            PermissionUtils.openAccessibility(ctx)
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }



            }

        }

        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Background auto start · Recommended",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text =  "Prevents your phone from closing ScreenCut in the background so your app limits keep working.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if(isBackgroundAutoStartEnabled){

                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )

                } else {
                    Button(
                        onClick = {
                            PermissionUtils.openAutoStart(ctx)
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

            }

        }
    }


}



fun DurationValue.toMillis(): Long {
    return (hours * 3_600_000L) + (minutes * 60_000L) + (seconds * 1_000L)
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