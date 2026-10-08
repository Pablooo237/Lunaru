package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lunaru.controlfinanciero.viewmodel.LicenseState
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

@Composable
fun MainContainer(viewModel: SaaSViewModel) {
    val currentUserId by viewModel.currentUserId.collectAsState()
    val licenseState by viewModel.licenseState.collectAsState()

    // Authentication Gate
    if (currentUserId == null) {
        LoginScreen(
            viewModel = viewModel,
            onLoginSuccess = {
                // Successfully authenticated callback
            }
        )
    } else {
        // Licensing Gate (fail-closed: unknown license state never unlocks the app)
        when (licenseState) {
            LicenseState.LOADING -> LicenseLoadingScreen()
            LicenseState.LOCKED -> LockScreen(viewModel = viewModel)
            LicenseState.ACTIVE -> SaaSAppShell(viewModel = viewModel)
        }
    }
}

@Composable
private fun LicenseLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.testTag("license_loading"))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Verificando licencia…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private object Routes {
    const val DASHBOARD = "dashboard"
    const val CITAS = "citas"
    const val HISTORIAL = "historial"
    const val CONFIG = "config"

    fun fromTabIndex(index: Int): String = when (index) {
        1 -> CITAS
        2 -> HISTORIAL
        3 -> CONFIG
        else -> DASHBOARD
    }
}

@Composable
fun SaaSAppShell(viewModel: SaaSViewModel) {
    val navController = rememberNavController()
    val navigateToTab by viewModel.navigateToTab.collectAsState()
    val syncError by viewModel.syncError.collectAsState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(navigateToTab) {
        navigateToTab?.let { tab ->
            val route = Routes.fromTabIndex(tab)
            if (currentRoute != route) {
                navController.navigate(route) {
                    launchSingleTop = true
                    popUpTo(Routes.DASHBOARD) { saveState = true }
                    restoreState = true
                }
            }
            viewModel.setNavigateToTab(null) // Consume the navigation
        }
    }

    fun navigateTo(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                launchSingleTop = true
                popUpTo(Routes.DASHBOARD) { saveState = true }
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("saas_bottom_nav")
            ) {
                NavigationBarItem(
                    selected = currentRoute == Routes.DASHBOARD,
                    onClick = { navigateTo(Routes.DASHBOARD) },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_tab_dashboard")
                )
                NavigationBarItem(
                    selected = currentRoute == Routes.CITAS,
                    onClick = { navigateTo(Routes.CITAS) },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = "Citas") },
                    label = { Text("Citas") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_tab_citas")
                )
                NavigationBarItem(
                    selected = currentRoute == Routes.HISTORIAL,
                    onClick = { navigateTo(Routes.HISTORIAL) },
                    icon = { Icon(Icons.Default.History, contentDescription = "Historial") },
                    label = { Text("Historial") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_tab_historial")
                )
                NavigationBarItem(
                    selected = currentRoute == Routes.CONFIG,
                    onClick = { navigateTo(Routes.CONFIG) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Gestión") },
                    label = { Text("Gestión") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag("nav_tab_gestion")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (syncError != null) {
                SyncErrorBanner(
                    message = syncError ?: "",
                    onRetry = { viewModel.retrySync() },
                )
            }
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.DASHBOARD) { DashboardScreen(viewModel = viewModel) }
                composable(Routes.CITAS) { CitasScreen(viewModel = viewModel) }
                composable(Routes.HISTORIAL) { HistorialScreen(viewModel = viewModel) }
                composable(Routes.CONFIG) { ConfiguracionScreen(viewModel = viewModel) }
            }
        }
    }
}

@Composable
private fun SyncErrorBanner(message: String, onRetry: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("Reintentar", fontWeight = FontWeight.Bold)
            }
        }
    }
}
