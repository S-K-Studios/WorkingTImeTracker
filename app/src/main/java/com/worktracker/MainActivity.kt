package com.worktracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTimeFilled
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import com.worktracker.ui.theme.LocalIos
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
import com.worktracker.ui.HistoryScreen
import com.worktracker.ui.HomeScreen
import com.worktracker.ui.SettingsScreen
import com.worktracker.ui.theme.WorkTrackerTheme

class MainActivity : ComponentActivity() {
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

private sealed class Dest(
    val route: String, val label: String,
    val icon: ImageVector, val selectedIcon: ImageVector
) {
    data object Home : Dest("home", "Track", Icons.Outlined.AccessTime, Icons.Filled.AccessTimeFilled)
    data object History : Dest("history", "History", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth)
    data object Settings : Dest("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings)
}

@Composable
private fun AppRoot() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val tabs = listOf(Dest.Home, Dest.History, Dest.Settings)

    val onboarded by vm.onboarded.collectAsStateWithLifecycle()
    if (!onboarded) {
        com.worktracker.ui.OnboardingScreen(vm, onDone = {})
        return
    }

    // Ask for notification permission (Android 13+) and make sure reminders are scheduled.
    val context = androidx.compose.ui.platform.LocalContext.current
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        com.worktracker.notify.ReminderScheduler.apply(context, vm.reminders.value)
    }

    val ios = LocalIos.current
    Scaffold(
        containerColor = ios.groupedBackground,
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
        NavHost(
            navController = nav,
            startDestination = Dest.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Dest.Home.route) {
                HomeScreen(vm, onEdit = { day -> nav.navigate("edit/$day") })
            }
            composable(Dest.History.route) {
                HistoryScreen(vm, onEdit = { day -> nav.navigate("edit/$day") })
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
