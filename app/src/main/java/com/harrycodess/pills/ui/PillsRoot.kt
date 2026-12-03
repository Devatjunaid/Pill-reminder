package com.harrycodess.pills.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.harrycodess.pills.PillsApp
import com.harrycodess.pills.ads.BannerAd
import com.harrycodess.pills.ads.Interstitials
import com.harrycodess.pills.ui.cabinet.CabinetScreen
import com.harrycodess.pills.ui.edit.EditMedicationScreen
import com.harrycodess.pills.ui.insights.InsightsScreen
import com.harrycodess.pills.ui.settings.SettingsScreen
import com.harrycodess.pills.ui.today.TodayScreen
import kotlinx.coroutines.launch

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TODAY("today", "Today", Icons.Outlined.CalendarToday),
    CABINET("cabinet", "Cabinet", Icons.Outlined.Inventory2),
    INSIGHTS("insights", "Insights", Icons.Outlined.Insights),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings),
}

private const val EDIT_ROUTE = "edit?id={id}"
private fun editRoute(id: Long?) = if (id == null) "edit" else "edit?id=$id"

@Composable
fun PillsRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val onTab = Tab.entries.any { it.route == route }

    AskForNotificationsOnce()

    Scaffold(
        bottomBar = {
            Column {
                // Always composed, so the AdView survives a trip to the add/edit screen instead of
                // being destroyed and re-requested. It is hidden and paused there, away from the
                // Save button, so it can't be tapped by accident.
                BannerAd(visible = onTab)
                if (onTab) BottomBar(current = route, nav = nav)
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.TODAY.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Tab.TODAY.route) {
                TodayScreen(onAdd = { nav.navigate(editRoute(null)) }, onEdit = { nav.navigate(editRoute(it)) })
            }
            composable(Tab.CABINET.route) {
                CabinetScreen(onAdd = { nav.navigate(editRoute(null)) }, onEdit = { nav.navigate(editRoute(it)) })
            }
            composable(Tab.INSIGHTS.route) { InsightsScreen() }
            composable(Tab.SETTINGS.route) { SettingsScreen() }
            composable(
                EDIT_ROUTE,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) { entry ->
                val id = entry.arguments?.getLong("id")?.takeIf { it > 0 }
                val context = LocalContext.current
                EditMedicationScreen(
                    medicationId = id,
                    onBack = { nav.popBackStack() },
                    onSaved = {
                        nav.popBackStack()
                        // A natural break: the user just finished a task.
                        context.findActivity()?.let { Interstitials.showIfReady(it) }
                    },
                    onDeleted = { nav.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun BottomBar(current: String?, nav: NavHostController) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = current == tab.route,
                onClick = {
                    nav.navigate(tab.route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}

/** On Android 13+ asks for the notification permission the first time the app opens. */
@Composable
private fun AskForNotificationsOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val app = LocalContext.current.applicationContext as PillsApp
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val settings = app.settingsStore.current()
        if (!settings.askedNotificationPermission) {
            scope.launch { app.settingsStore.update { it.copy(askedNotificationPermission = true) } }
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
