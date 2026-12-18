package com.smartappmanager

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartappmanager.ui.SmartAppViewModel
import com.smartappmanager.ui.applications.AllApplicationsScreen
import com.smartappmanager.ui.applications.AppDetailsScreen
import com.smartappmanager.ui.applications.AppPermissionsScreen
import com.smartappmanager.ui.dashboard.DashboardScreen
import com.smartappmanager.ui.debloater.DebloaterScreen
import com.smartappmanager.ui.hidden.HiddenDisabledScreen
import com.smartappmanager.ui.hidden.RecoveryManagerScreen
import com.smartappmanager.ui.monitoring.ActivityMonitorScreen
import com.smartappmanager.ui.settings.AdbManagementScreen
import com.smartappmanager.ui.settings.PermissionOnboardingScreen
import com.smartappmanager.ui.settings.RootManagementScreen
import com.smartappmanager.ui.settings.SettingsScreen
import com.smartappmanager.ui.theme.PaperglowColors
import com.smartappmanager.ui.theme.SmartAppManagerTheme
import dagger.hilt.android.AndroidEntryPoint

sealed class ScreenRoute(val route: String, val label: String) {
    data object Dashboard : ScreenRoute("dashboard", "Home")
    data object Monitor : ScreenRoute("monitor", "Activity")
    data object Applications : ScreenRoute("applications", "Apps")
    data object Debloater : ScreenRoute("debloater", "Debloat")
    data object Hidden : ScreenRoute("hidden", "Hidden")
    data object Settings : ScreenRoute("settings", "Settings")
    data object Recovery : ScreenRoute("recovery", "Recovery Manager")
    data object AdbManagement : ScreenRoute("adb_management", "ADB Management")
    data object RootManagement : ScreenRoute("root_management", "Root Management")
    data object MonitoringPermissions : ScreenRoute("monitoring_permissions", "Monitoring Permissions")
    data object AppDetails : ScreenRoute("app_details/{packageName}", "Application Details") {
        fun build(packageName: String) = "app_details/$packageName"
    }
    data object AppPermissions : ScreenRoute("app_permissions/{packageName}", "Application Permissions") {
        fun build(packageName: String) = "app_permissions/$packageName"
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val viewModel: SmartAppViewModel = hiltViewModel()
            val theme by viewModel.themePreference.collectAsStateWithLifecycle()
            val onboardingDone by viewModel.isOnboardingCompleted.collectAsStateWithLifecycle()
            val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
            val operationDialog by viewModel.operationDialog.collectAsStateWithLifecycle()
            val pendingUninstall by viewModel.pendingUninstall.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }

            val uninstallLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK || result.resultCode == Activity.RESULT_CANCELED) {
                    viewModel.onUninstallActivityResult()
                }
            }

            LaunchedEffect(pendingUninstall) {
                val prompt = pendingUninstall ?: return@LaunchedEffect
                uninstallLauncher.launch(viewModel.buildUninstallIntent(prompt.packageName))
            }

            LaunchedEffect(statusBanner) {
                val msg = statusBanner ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                viewModel.dismissBanner()
            }

            SmartAppManagerTheme(themePreference = theme) {
                if (!onboardingDone) {
                    PermissionOnboardingScreen(
                        viewModel = viewModel,
                        onOpenUsageAccess = { startActivity(viewModel.openUsageAccessSettings()) }
                    )
                } else {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route
                    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

                    val navItems = listOf(
                        ScreenRoute.Dashboard to Icons.Outlined.Home,
                        ScreenRoute.Monitor to Icons.Outlined.BarChart,
                        ScreenRoute.Applications to Icons.Outlined.GridView,
                        ScreenRoute.Debloater to Icons.Outlined.CleaningServices,
                        ScreenRoute.Hidden to Icons.Outlined.VisibilityOff,
                        ScreenRoute.Settings to Icons.Outlined.Settings
                    )
                    val topLevelRoutes = navItems.map { it.first.route }.toSet()

                    val navigateTopLevel: (String) -> Unit = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!isWideScreen && currentRoute in topLevelRoutes) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    navItems.forEach { (dest, icon) ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(dest.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = dest.label,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            label = {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = dest.label,
                                                        fontSize = 10.sp,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip
                                                    )
                                                    if (selected) {
                                                        Box(
                                                            modifier = Modifier
                                                                .padding(top = 2.dp)
                                                                .width(18.dp)
                                                                .height(2.5.dp)
                                                                .clip(RoundedCornerShape(2.dp))
                                                                .background(MaterialTheme.colorScheme.primary)
                                                        )
                                                    }
                                                }
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                indicatorColor = Color.Transparent
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isWideScreen && currentRoute in topLevelRoutes) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    navItems.forEach { (dest, icon) ->
                                        val selected = currentRoute == dest.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(dest.route) },
                                            icon = { Icon(icon, contentDescription = dest.label) },
                                            label = {
                                                Text(
                                                    text = dest.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                            )
                                        )
                                    }
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = ScreenRoute.Dashboard.route,
                                modifier = Modifier.weight(1f)
                            ) {
                                composable(ScreenRoute.Dashboard.route) {
                                    DashboardScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { navigateTopLevel(ScreenRoute.Settings.route) },
                                        onViewAllActivity = { navigateTopLevel(ScreenRoute.Monitor.route) },
                                        onViewAllApps = { navigateTopLevel(ScreenRoute.Applications.route) },
                                        onViewNeedsReview = { navigateTopLevel(ScreenRoute.Monitor.route) },
                                        onOpenAppDetails = { pkg -> navController.navigate(ScreenRoute.AppDetails.build(pkg)) }
                                    )
                                }
                                composable(ScreenRoute.Monitor.route) {
                                    ActivityMonitorScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { navigateTopLevel(ScreenRoute.Settings.route) },
                                        onOpenAppDetails = { pkg -> navController.navigate(ScreenRoute.AppDetails.build(pkg)) }
                                    )
                                }
                                composable(ScreenRoute.Applications.route) {
                                    AllApplicationsScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { navigateTopLevel(ScreenRoute.Settings.route) },
                                        onOpenAppDetails = { pkg -> navController.navigate(ScreenRoute.AppDetails.build(pkg)) }
                                    )
                                }
                                composable(ScreenRoute.Debloater.route) {
                                    DebloaterScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { navigateTopLevel(ScreenRoute.Settings.route) },
                                        onOpenAppDetails = { pkg -> navController.navigate(ScreenRoute.AppDetails.build(pkg)) },
                                        onOpenHiddenAndDisabled = { navigateTopLevel(ScreenRoute.Hidden.route) }
                                    )
                                }
                                composable(ScreenRoute.Hidden.route) {
                                    HiddenDisabledScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { navigateTopLevel(ScreenRoute.Settings.route) },
                                        onOpenRecoveryManager = { navController.navigate(ScreenRoute.Recovery.route) },
                                        onOpenAppDetails = { pkg -> navController.navigate(ScreenRoute.AppDetails.build(pkg)) }
                                    )
                                }
                                composable(ScreenRoute.Settings.route) {
                                    SettingsScreen(
                                        viewModel = viewModel,
                                        onOpenUsageAccess = { startActivity(viewModel.openUsageAccessSettings()) },
                                        onOpenAdbManagement = { navController.navigate(ScreenRoute.AdbManagement.route) },
                                        onOpenRootManagement = { navController.navigate(ScreenRoute.RootManagement.route) },
                                        onOpenRecoveryManager = { navController.navigate(ScreenRoute.Recovery.route) },
                                        onOpenHiddenDisabled = { navigateTopLevel(ScreenRoute.Hidden.route) },
                                        onOpenMonitoringPermissions = { navController.navigate(ScreenRoute.MonitoringPermissions.route) }
                                    )
                                }
                                composable(ScreenRoute.Recovery.route) {
                                    RecoveryManagerScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(ScreenRoute.AdbManagement.route) {
                                    AdbManagementScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(ScreenRoute.RootManagement.route) {
                                    RootManagementScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                                composable(ScreenRoute.MonitoringPermissions.route) {
                                    PermissionOnboardingScreen(
                                        viewModel = viewModel,
                                        onOpenUsageAccess = { startActivity(viewModel.openUsageAccessSettings()) },
                                        onContinueDone = { navController.popBackStack() }
                                    )
                                }
                                composable(
                                    route = ScreenRoute.AppDetails.route,
                                    arguments = listOf(navArgument("packageName") { type = NavType.StringType })
                                ) { entry ->
                                    val pkg = entry.arguments?.getString("packageName") ?: ""
                                    AppDetailsScreen(
                                        packageName = pkg,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenPermissions = { navController.navigate(ScreenRoute.AppPermissions.build(it)) }
                                    )
                                }
                                composable(
                                    route = ScreenRoute.AppPermissions.route,
                                    arguments = listOf(navArgument("packageName") { type = NavType.StringType })
                                ) { entry ->
                                    val pkg = entry.arguments?.getString("packageName") ?: ""
                                    AppPermissionsScreen(
                                        packageName = pkg,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }
                }

                operationDialog?.let { outcome ->
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissOperationDialog() },
                        containerColor = MaterialTheme.colorScheme.surface,
                        title = {
                            Text(
                                text = outcome.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (outcome.success) PaperglowColors.EmeraldSafe else MaterialTheme.colorScheme.error
                            )
                        },
                        text = {
                            Text(outcome.message, style = MaterialTheme.typography.bodyMedium)
                        },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.dismissOperationDialog() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("OK")
                            }
                        }
                    )
                }
            }
        }
    }
}
