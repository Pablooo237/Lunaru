package com.lunaru.controlfinanciero.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lunaru.controlfinanciero.data.AdminCheckState
import com.lunaru.controlfinanciero.ui.components.LiquidBottomNav
import com.lunaru.controlfinanciero.ui.components.LiquidNavItem
import com.lunaru.controlfinanciero.ui.components.MasMenuSheet
import com.lunaru.controlfinanciero.ui.theme.AppTheme
import com.lunaru.controlfinanciero.viewmodel.LicenseState
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

@Composable
fun MainContainer(viewModel: SaaSViewModel) {
    val currentUserId by viewModel.currentUserId.collectAsState()
    val licenseState by viewModel.licenseState.collectAsState()
    val adminCheckState by viewModel.adminCheckState.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val activeNegocioId by viewModel.activeNegocioId.collectAsState()

    // Authentication Gate
    if (currentUserId == null) {
        LoginScreen(
            viewModel = viewModel,
            onLoginSuccess = {
                // Successfully authenticated callback
            }
        )
    } else when {
        // Resolving admins/{uid}: brief spinner so owners never see the selector.
        adminCheckState != AdminCheckState.DONE -> LicenseLoadingScreen("Verificando cuenta…")

        // Admin with no business chosen: business selector (no sign-out to switch).
        isAdmin && activeNegocioId == null -> AdminNegocioSelectorScreen(viewModel = viewModel)

        else -> {
            // Licensing Gate (fail-closed: unknown license state never unlocks the app)
            when (licenseState) {
                LicenseState.LOADING -> LicenseLoadingScreen()
                LicenseState.LOCKED -> LockScreen(viewModel = viewModel)
                LicenseState.ACTIVE -> SaaSAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LicenseLoadingScreen(text: String = "Verificando licencia…") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(modifier = Modifier.testTag("license_loading"))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = text,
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
    const val CAJA = "caja"
    const val CONFIG = "config"
    const val MAS = "mas"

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
    var showMoreMenu by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Caja y Opciones viven dentro de "Más" en la barra inferior del teléfono.
    val selectedNavRoute = when (currentRoute) {
        Routes.CAJA, Routes.CONFIG -> Routes.MAS
        else -> currentRoute
    }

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // En tablet / pantallas anchas usamos rail lateral para que Caja y
        // Opciones estén siempre visibles, sin esconderlas en "Más".
        val useNavigationRail = maxWidth >= 720.dp && maxHeight >= 500.dp

        LaunchedEffect(useNavigationRail) {
            if (useNavigationRail) showMoreMenu = false
        }

        if (useNavigationRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                AppNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = { route -> navigateTo(route) },
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CenteredAppContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    syncError = syncError,
                    onRetry = viewModel::retrySync,
                ) {
                    AppNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    LiquidBottomNav(
                        items = listOf(
                            LiquidNavItem(Routes.DASHBOARD, "Dashboard", Icons.Default.Home, "nav_tab_dashboard"),
                            LiquidNavItem(Routes.CITAS, "Citas", Icons.Default.CalendarMonth, "nav_tab_citas"),
                            LiquidNavItem(Routes.HISTORIAL, "Historial", Icons.Default.History, "nav_tab_historial"),
                            LiquidNavItem(Routes.MAS, "Más", Icons.Default.Menu, "nav_tab_more"),
                        ),
                        currentRoute = selectedNavRoute,
                        onNavigate = { route ->
                            if (route == Routes.MAS) {
                                showMoreMenu = true
                            } else {
                                navigateTo(route)
                            }
                        },
                    )
                },
            ) { innerPadding ->
                CenteredAppContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    syncError = syncError,
                    onRetry = viewModel::retrySync,
                ) {
                    AppNavHost(
                        navController = navController,
                        viewModel = viewModel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }

            MasMenuSheet(
                visible = showMoreMenu,
                currentRoute = currentRoute,
                cajaRoute = Routes.CAJA,
                opcionesRoute = Routes.CONFIG,
                onDismiss = { showMoreMenu = false },
                onNavigate = { route ->
                    showMoreMenu = false
                    navigateTo(route)
                },
            )
        }
    }
}

@Composable
private fun CenteredAppContent(
    modifier: Modifier,
    syncError: String?,
    onRetry: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 640.dp),
        ) {
            AnimatedVisibility(
                visible = syncError != null,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(140)),
            ) {
                SyncErrorBanner(
                    message = syncError ?: "",
                    onRetry = onRetry,
                )
            }
            content()
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    viewModel: SaaSViewModel,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.DASHBOARD,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(300, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 12 },
                ) +
                scaleIn(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialScale = 0.985f,
                )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(300, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 12 },
                ) +
                scaleIn(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialScale = 0.985f,
                )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180)) +
                slideOutVertically(
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    targetOffsetY = { -it / 16 },
                )
        },
    ) {
        composable(Routes.DASHBOARD) { DashboardScreen(viewModel = viewModel) }
        composable(Routes.CITAS) { CitasScreen(viewModel = viewModel) }
        composable(Routes.HISTORIAL) { HistorialScreen(viewModel = viewModel) }
        composable(Routes.CAJA) { CajaScreen(viewModel = viewModel) }
        composable(Routes.CONFIG) { ConfiguracionScreen(viewModel = viewModel) }
    }
}

@Composable
private fun AppNavigationRail(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Text(
                text = "Lunaru",
                style = AppTheme.typography.sectionTitle,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
            )
        },
    ) {
        AppRailItem(
            route = Routes.DASHBOARD,
            label = "Inicio",
            icon = Icons.Default.Home,
            currentRoute = currentRoute,
            onNavigate = onNavigate,
        )
        AppRailItem(
            route = Routes.CITAS,
            label = "Citas",
            icon = Icons.Default.CalendarMonth,
            currentRoute = currentRoute,
            onNavigate = onNavigate,
        )
        AppRailItem(
            route = Routes.HISTORIAL,
            label = "Historial",
            icon = Icons.Default.History,
            currentRoute = currentRoute,
            onNavigate = onNavigate,
        )
        AppRailItem(
            route = Routes.CAJA,
            label = "Caja",
            icon = Icons.Outlined.AccountBalanceWallet,
            currentRoute = currentRoute,
            onNavigate = onNavigate,
        )
        AppRailItem(
            route = Routes.CONFIG,
            label = "Opciones",
            icon = Icons.Default.Settings,
            currentRoute = currentRoute,
            onNavigate = onNavigate,
        )
    }
}

@Composable
private fun AppRailItem(
    route: String,
    label: String,
    icon: ImageVector,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationRailItem(
        selected = currentRoute == route,
        onClick = { onNavigate(route) },
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp),
            )
        },
        label = {
            Text(
                text = label,
                fontSize = 10.sp,
                maxLines = 1,
            )
        },
        alwaysShowLabel = true,
    )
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
