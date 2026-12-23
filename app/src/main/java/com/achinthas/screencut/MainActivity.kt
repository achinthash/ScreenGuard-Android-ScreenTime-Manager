package com.achinthas.screencut

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.achinthas.screencut.ui.theme.ScreenCutTheme
import kotlinx.serialization.Serializable
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.achinthas.screencut.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun AppRoot(onboardingCompleted: Boolean?,
            themeMode: ThemeMode,
            onThemeChange: (ThemeMode) -> Unit,
            onOnboardingFinish: () -> Unit)
    {

        when (onboardingCompleted) {
            null -> {
                // Kept covered by splash screen
            }
            false -> {
                OnboardingScreen(onFinish = onOnboardingFinish)
            }
            true -> {
                MainScreen(
                    themeMode = themeMode,
                    onThemeChange = onThemeChange
                )
            }
        }
}
class MainActivity : ComponentActivity() {

    var isAppReady = false

    override fun onCreate(savedInstanceState: Bundle?) {

        // splash screen implements
        val splashScreen = installSplashScreen()

        splashScreen.setKeepOnScreenCondition{
            !isAppReady
        }

        super.onCreate(savedInstanceState)

        // work manager
        scheduleAppUsageWorker(this)

        setContent {

            val context = LocalContext.current
            val dataStore = remember { DataStoreManager(context.applicationContext) }
            val scope = rememberCoroutineScope()

            val themeMode by dataStore.themeMode.collectAsState(initial = null)
            val onboardingCompleted by dataStore.onboardingCompleted.collectAsState(initial = null)

            LaunchedEffect(onboardingCompleted, themeMode) {
                if (onboardingCompleted != null && themeMode != null) {
                    isAppReady = true
                }
            }
            val currentTheme = themeMode ?: ThemeMode.SYSTEM

            ScreenCutTheme(themeMode = currentTheme) {
                AppRoot(
                    onboardingCompleted = onboardingCompleted,
                    themeMode = currentTheme,
                    onThemeChange = { newMode ->
                        scope.launch { dataStore.setThemeMode(newMode) }
                    },
                    onOnboardingFinish = {
                        scope.launch { dataStore.completeOnboarding() }
                    }
                )
            }
        }
    }
}

// work manager schedule
fun scheduleAppUsageWorker(context: Context) {
    val constraints = Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .build()

    val usageWorkRequest = PeriodicWorkRequestBuilder<UsageWorker>(
        repeatInterval = 20,
        repeatIntervalTimeUnit = TimeUnit.MINUTES
    )
        .setConstraints(constraints)
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "AppUsageTrackingJob",
        ExistingPeriodicWorkPolicy.KEEP,
        usageWorkRequest
    )
}
@Serializable
data class AppDetailRoute(
    val packageName: String,
    val date: String
)

@Serializable
data class LimitDetailRoute(val limitId: Long)
@Composable
fun MainScreen(themeMode: ThemeMode, onThemeChange: (ThemeMode) -> Unit) {
    val navController = rememberNavController()
    val bottomNavItems = listOf(Screens.MyUsage, Screens.Limits, Screens.Settings)

    val selectedApps = remember { mutableStateListOf<InstalledApp>() }

    Scaffold(modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar() {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                bottomNavItems.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(imageVector = screen.icon, contentDescription = screen.label) },
                        label = {Text(screen.label)},
                        selected = currentDestination?.hierarchy?.any() {it.route == screen.route} == true,
                        onClick = {
                            navController.navigate(screen.route){
                                popUpTo(navController.graph.findStartDestination().id){
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }

                    )
                }

            }
        }    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screens.MyUsage.route,
            modifier = Modifier.padding(innerPadding)
        ) {

            //
            composable(Screens.MyUsage.route) {
                MyUsageScreen(
                    onAppClick = { packageName, selectedDate ->
                        navController.navigate(
                            AppDetailRoute(
                                packageName = packageName,
                                date = selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                            )
                        )
                    }
                )
            }

            composable(Screens.Limits.route) { LimitsScreen(
                onOpenNewLimitClick = {
                    navController.navigate("newLimit")
                },
                onLimitClick = { selectedLimit ->
                    navController.navigate(LimitDetailRoute(limitId = selectedLimit.id))
                }
            ) }
            composable(Screens.Settings.route) { SettingsScreen(themeMode, onThemeChange ) }

            //
            composable<AppDetailRoute> { backStackEntry ->
                val args: AppDetailRoute = backStackEntry.toRoute()
                SelectedAppDetailScreen(
                    packageName = args.packageName,
                    dateStr = args.date,
                    onBack = { navController.popBackStack() }
                )
            }

            //
            composable<LimitDetailRoute> { backStackEntry ->
                val route: LimitDetailRoute = backStackEntry.toRoute()
                SelectedLimitScreen(
                    limitId = route.limitId,
                    onBack = {navController.popBackStack()}
                )
            }

            //
            composable("newLimit") {
                NewLimitScreen(
                    onBackClick = {
                        navController.popBackStack()
                    },
                    onOpenAppSelector ={
                        navController.navigate("newLimitAppSelector")
                    },
                    selectedApps = selectedApps
                )
            }

            //
            composable("newLimitAppSelector") {
                NewLimitAppSelector(
                    onBackClick = {
                        navController.popBackStack()
                    },
                    selectedApps = selectedApps
                )
            }
        }

    }
}