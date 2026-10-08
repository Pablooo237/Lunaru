package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.viewmodel.LicenseState
import com.example.viewmodel.SaaSViewModel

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

@Composable
fun SaaSAppShell(viewModel: SaaSViewModel) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val navigationHistory = rememberSaveable(
        saver = listSaver(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) { mutableStateListOf(0) }
    val navigateToTab by viewModel.navigateToTab.collectAsState()
    val syncError by viewModel.syncError.collectAsState()

    LaunchedEffect(navigateToTab) {
        navigateToTab?.let { tab ->
            if (selectedTab != tab) {
                if (navigationHistory.contains(tab)) {
                    navigationHistory.remove(tab)
                }
                navigationHistory.add(tab)
                selectedTab = tab
            }
            viewModel.setNavigateToTab(null) // Consume the navigation
        }
    }

    BackHandler(enabled = selectedTab != 0 || navigationHistory.size > 1) {
        if (navigationHistory.size > 1) {
            navigationHistory.removeAt(navigationHistory.size - 1)
            selectedTab = navigationHistory.last()
        } else {
            selectedTab = 0
        }
    }

    fun navigateTo(tab: Int) {
        if (selectedTab != tab) {
            // Remove the tab if it already exists in history to bring it to the end (most recent)
            navigationHistory.remove(tab)
            navigationHistory.add(tab)
            selectedTab = tab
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
                    selected = selectedTab == 0,
                    onClick = { navigateTo(0) },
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
                    selected = selectedTab == 1,
                    onClick = { navigateTo(1) },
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
                    selected = selectedTab == 2,
                    onClick = { navigateTo(2) },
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
                    selected = selectedTab == 3,
                    onClick = { navigateTo(3) },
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
            // Render current screen with transition
            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> DashboardScreen(viewModel = viewModel)
                    1 -> CitasScreen(viewModel = viewModel)
                    2 -> HistorialScreen(viewModel = viewModel)
                    3 -> ConfiguracionScreen(viewModel = viewModel)
                }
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
