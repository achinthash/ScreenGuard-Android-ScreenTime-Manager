package com.achinthas.screencut


import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.material3.Surface
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

data class OnboardingPage(
    @DrawableRes val imageRes: Int? = null,
    val title: String,
    val description: String,
    val buttonText: String
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var usageAccessGranted by remember {
        mutableStateOf(PermissionUtils.isUsageStatsPermissionEnabled(context))
    }
    var batteryRestrictionGranted by remember {
        mutableStateOf(PermissionUtils.isBatteryUnrestrictedEnabled(context))
    }

    // Re-check permissions every time user came
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                usageAccessGranted = PermissionUtils.isUsageStatsPermissionEnabled(context)
                batteryRestrictionGranted = PermissionUtils.isBatteryUnrestrictedEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val pages = listOf(
        OnboardingPage(
            imageRes = R.drawable.splash_screen,
            title = "Welcome to ScreenCut",
            description = "Take control of your screen time, build healthier habits, and stay focused every day.",
            buttonText = "Get Started"
        ),
        OnboardingPage(
            imageRes = R.drawable.onboarding_usage,
            title = "Track Every Detail",
            description = "View daily timelines, detailed app summaries, and complete usage breakdowns all in one place.",
            buttonText = "Next"
        ),
        OnboardingPage(
            imageRes = R.drawable.onbording_limit,
            title = "Smart App Limits",
            description = "Block distractions with 4 flexible limit modes—plus built-in parents manage screen time safely.",
            buttonText = "Next"
        ),
        OnboardingPage(
            imageRes = R.drawable.onboarding_setup,
            title = "Quick Setup",
            description = "Grant these two permissions to run ScreenCut accurately.",
            buttonText = "Finish"
        )
    )

    var currentPage by remember { mutableIntStateOf(0) }
    val isSetupPage = currentPage == pages.lastIndex
    val allPermissionsGranted = usageAccessGranted && batteryRestrictionGranted
    val page = pages[currentPage]
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),

            horizontalAlignment = Alignment.CenterHorizontally,

            ) {
            // skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (!isSetupPage) {
                    TextButton(onClick = { currentPage = pages.lastIndex }) {
                        Text("Skip")
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }

            Spacer(Modifier.weight(1f))

          // image
            if ( !isSetupPage && page.imageRes != null) {
                Image(
                    painter = painterResource(id = page.imageRes),
                    contentDescription = page.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                )
                Spacer(Modifier.height(32.dp))
            }

            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))


            Text(
                text = page.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isSetupPage) {
                Spacer(Modifier.height(28.dp))

                PermissionCard(
                    title = "Usage Access",
                    subtitle = "Required to track how much time you spend on apps.",
                    isGranted = usageAccessGranted,
                    onClick = {
                        if (!usageAccessGranted) {
                            PermissionUtils.openUsageAccess(context)
                        }
                    }
                )

                Spacer(Modifier.height(12.dp))

                PermissionCard(
                    title = "Unrestricted Battery",
                    subtitle = "Keeps ScreenCut running reliably in the background.",
                    isGranted = batteryRestrictionGranted,
                    onClick = {
                        if (!batteryRestrictionGranted) {
                            PermissionUtils.openBatterySettings(context)
                        }
                    }
                )
            }

            Spacer(Modifier.weight(1f))

            // Page indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pages.forEachIndexed { index, _ ->
                    Box(
                        modifier = Modifier
                            .width(if (currentPage == index) 24.dp else 8.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (currentPage == index)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }

            Spacer(Modifier.height(24.dp))


            Button(
                onClick = {
                    if (!isSetupPage) {
                        currentPage++
                    } else {
                        onFinish()
                    }
                },
                enabled = if (isSetupPage) allPermissionsGranted else true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(page.buttonText)
            }
        }

    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !isGranted, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))

            if (isGranted) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = "Granted",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "Allow",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }


        }
    }
}