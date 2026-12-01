package com.worktracker

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTimeFilled
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.worktracker.ui.AppViewModel
import com.worktracker.ui.DeleteDataScreen
import com.worktracker.ui.EditDayScreen
import com.worktracker.ui.GuidanceScreen
import com.worktracker.ui.HistoryScreen
import com.worktracker.ui.HomeScreen
import com.worktracker.ui.PrimaryButton
import com.worktracker.ui.SettingsScreen
import com.worktracker.ui.theme.LocalIos
import com.worktracker.ui.theme.WorkTrackerTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WorkTrackerTheme {
                AppRoot()
            }
        }
    }
}

/** Shows an "Undo" snackbar; call from anywhere below [AppRoot] via [LocalSnackbar]. */
val LocalSnackbar = compositionLocalOf<(message: String, onUndo: () -> Unit) -> Unit> { { _, _ -> } }

private sealed class Dest(
    val route: String, val label: String,
    val icon: ImageVector, val selectedIcon: ImageVector
) {
    data object Home : Dest("home", "Track", Icons.Outlined.AccessTime, Icons.Filled.AccessTimeFilled)
    data object History : Dest("history", "History", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth)
    data object Guide : Dest("guide", "Guide", Icons.Outlined.Info, Icons.Filled.Info)
    data object Settings : Dest("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings)
}

@Composable
private fun AppRoot() {
    val vm: AppViewModel = viewModel()
    val tabs = listOf(Dest.Home, Dest.History, Dest.Guide, Dest.Settings)

    val onboarded by vm.onboarded.collectAsStateWithLifecycle()
    if (!onboarded) {
        com.worktracker.ui.OnboardingScreen(vm, onDone = {})
        return
    }

    // Created only after setup: wiping all data drops this composition path, so a fresh NavController
    // (back on Home) is used after re-running setup and no stale route such as "delete-data" survives.
    val nav = rememberNavController()

    // App lock: re-locks every time the app is backgrounded, if the user turned it on.
    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    var unlocked by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) unlocked = false
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
        onDispose { ProcessLifecycleOwner.get().lifecycle.removeObserver(observer) }
    }
    val activity = LocalContext.current as? FragmentActivity
    if (appLockEnabled && !unlocked && activity != null) {
        LockScreen(activity, onUnlocked = { unlocked = true })
        return
    }

    // Ask for notification permission (Android 13+) and make sure reminders are scheduled.
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Guarded: a failing permission request or WorkManager call must never crash a cold launch.
        com.worktracker.util.PermissionRequests.requestIfNeeded(
            sdkInt = android.os.Build.VERSION.SDK_INT,
            isGranted = {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            },
            // MainActivity is a FragmentActivity, whose permission request codes must fit in 16 bits; the
            // Activity Result launcher always generates larger ones (it threw and logged on every fresh start).
            launch = {
                activity?.let {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        it, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                        com.worktracker.util.PermissionRequests.NOTIFICATION_REQUEST_CODE
                    )
                }
            },
            fallback = {
                activity?.let {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        it, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                        com.worktracker.util.PermissionRequests.NOTIFICATION_REQUEST_CODE
                    )
                }
            },
            onError = { com.worktracker.diag.CrashLogger.get()?.record(it, fatal = false, screen = "launch/permission") }
        )
        try {
            com.worktracker.notify.ReminderScheduler.apply(context, vm.reminders.value)
        } catch (t: Throwable) {
            com.worktracker.diag.CrashLogger.get()?.record(t, fatal = false, screen = "launch/reminders")
        }
    }

    val ios = LocalIos.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showUndo: (String, () -> Unit) -> Unit = { message, onUndo ->
        scope.launch {
            // An action snackbar defaults to Indefinite, which would sit over the content on every tab; keep it brief.
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(message, actionLabel = "Undo", duration = androidx.compose.material3.SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    CompositionLocalProvider(LocalSnackbar provides showUndo) {
        Scaffold(
            containerColor = ios.groupedBackground,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        containerColor = ios.card, contentColor = ios.label,
                        actionColor = ios.blue, snackbarData = data
                    )
                }
            },
            bottomBar = {
                val backStack by nav.currentBackStackEntryAsState()
                val current = backStack?.destination
                Column {
                    HorizontalDivider(thickness = 0.5.dp, color = ios.separator)
                    NavigationBar(containerColor = ios.card, tonalElevation = 0.dp) {
                        tabs.forEach { dest ->
                            val selected = current?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(dest.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = dest.label,
                                        modifier = Modifier.size(26.dp)
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ios.blue,
                                    selectedTextColor = ios.blue,
                                    unselectedIconColor = ios.secondaryLabel,
                                    unselectedTextColor = ios.secondaryLabel,
                                    indicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            val routeNow by nav.currentBackStackEntryAsState()
            androidx.compose.runtime.LaunchedEffect(routeNow?.destination?.route) {
                com.worktracker.diag.CrashLogger.currentScreen = routeNow?.destination?.route ?: "home"
            }
            Column(Modifier.padding(padding)) {
            com.worktracker.ui.CrashRecoveryBanner()
            NavHost(
                navController = nav,
                startDestination = Dest.Home.route,
                modifier = Modifier.weight(1f),
                // Snappy, calm transitions: a short fade with a slight rise; back/pop mirrors it.
                enterTransition = {
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) +
                        androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(240)) { it / 24 }
                },
                exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) },
                popExitTransition = {
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) +
                        androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(200)) { it / 24 }
                }
            ) {
                composable(Dest.Home.route) {
                    HomeScreen(vm, onEdit = { day -> nav.navigate("edit/$day") }, onOpenPaySettings = {
                        nav.navigate(Dest.Settings.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }
                composable(Dest.History.route) {
                    HistoryScreen(vm, onEdit = { day -> nav.navigate("edit/$day") })
                }
                composable(Dest.Guide.route) {
                    GuidanceScreen(vm)
                }
                composable(Dest.Settings.route) {
                    SettingsScreen(vm, onDeleteAllData = { nav.navigate("delete-data") })
                }
                composable("delete-data") {
                    DeleteDataScreen(vm, onDone = { nav.popBackStack() })
                }
                composable("edit/{day}") { entry ->
                    val day = entry.arguments?.getString("day")?.toLongOrNull()
                    if (day != null) EditDayScreen(vm, epochDay = day, onDone = { nav.popBackStack() })
                }
            }
            }
        }
    }
}

@Composable
private fun LockScreen(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val ios = LocalIos.current
    var error by remember { mutableStateOf<String?>(null) }

    fun prompt() {
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = BiometricManager.from(activity).canAuthenticate(allowed)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // No usable screen lock configured on this device — don't lock the user out of
            // their own data over a setting the device can't actually enforce.
            onUnlocked()
            return
        }
        error = null
        val executor = androidx.core.content.ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onUnlocked()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                error = errString.toString()
            }
        }
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock WorkTimeTracker")
            .setAllowedAuthenticators(allowed)
            .build()
        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }

    androidx.compose.runtime.LaunchedEffect(Unit) { prompt() }

    Column(
        Modifier.fillMaxSize().background(ios.groupedBackground).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = ios.secondaryLabel, modifier = Modifier.size(48.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.padding(6.dp))
        Text("WorkTimeTracker is locked", style = MaterialTheme.typography.titleMedium, color = ios.label)
        if (error != null) {
            androidx.compose.foundation.layout.Spacer(Modifier.padding(4.dp))
            Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = ios.secondaryLabel)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(12.dp))
        PrimaryButton("Unlock", onClick = ::prompt, modifier = Modifier.width(200.dp))
    }
}
