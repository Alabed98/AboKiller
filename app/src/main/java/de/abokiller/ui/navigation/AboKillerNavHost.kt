package de.abokiller.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.abokiller.R
import de.abokiller.ui.dashboard.DashboardScreen
import de.abokiller.ui.detail.SubscriptionDetailScreen
import de.abokiller.ui.editor.SubscriptionEditorScreen
import de.abokiller.ui.settings.SettingsScreen
import de.abokiller.ui.subscriptions.SubscriptionListScreen
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private data class TopLevelDestination(
    val routePattern: String,
    val navigateRoute: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        routePattern = AboKillerRoutes.DASHBOARD,
        navigateRoute = AboKillerRoutes.DASHBOARD,
        labelRes = R.string.nav_dashboard,
        icon = Icons.Outlined.Dashboard,
    ),
    TopLevelDestination(
        routePattern = AboKillerRoutes.SUBSCRIPTIONS,
        navigateRoute = AboKillerRoutes.subscriptions(SubscriptionTab.ACTIVE),
        labelRes = R.string.nav_subscriptions,
        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
    ),
    TopLevelDestination(
        routePattern = AboKillerRoutes.SETTINGS,
        navigateRoute = AboKillerRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        icon = Icons.Outlined.Settings,
    ),
)

/**
 * Zentrale Navigations-Shell mit adaptiver NavigationBar / NavigationRail,
 * gemeinsamem SnackbarHost inkl. Undo und Deep-Link-Handling aus Benachrichtigungen.
 */
@Composable
fun AboKillerNavHost(
    hasAnySubscriptions: Boolean,
    pendingDeepLinkSubscriptionId: StateFlow<Long?>,
    onConsumeDeepLink: () -> Unit,
    pendingSystemMessage: String? = null,
    onConsumeSystemMessage: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 600

    val pendingSubscriptionId by pendingDeepLinkSubscriptionId.collectAsStateWithLifecycle()

    LaunchedEffect(pendingSystemMessage) {
        val message = pendingSystemMessage ?: return@LaunchedEffect
        onConsumeSystemMessage()
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Long,
        )
    }

    // Synthetischer Back-Stack [Dashboard -> Detail(id)] für Notification-Deep-Links
    LaunchedEffect(pendingSubscriptionId) {
        val targetId = pendingSubscriptionId ?: return@LaunchedEffect
        onConsumeDeepLink()
        navController.navigate(AboKillerRoutes.DASHBOARD) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
        navController.navigate(AboKillerRoutes.detail(targetId)) {
            launchSingleTop = true
        }
    }

    val isTopLevelRoute = currentRoute == AboKillerRoutes.DASHBOARD ||
        currentRoute == AboKillerRoutes.SUBSCRIPTIONS ||
        currentRoute == AboKillerRoutes.SETTINGS

    val showFab = (currentRoute == AboKillerRoutes.DASHBOARD && hasAnySubscriptions) ||
        currentRoute == AboKillerRoutes.SUBSCRIPTIONS

    val showSnackbar: (String, String?, (suspend () -> Unit)?) -> Unit = { message, actionLabel, onAction ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onAction?.invoke()
            }
        }
    }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route != AboKillerRoutes.SUBSCRIPTIONS
        }
    }

    val navigateToSubscriptionsTab: (SubscriptionTab) -> Unit = { tab ->
        navController.navigate(AboKillerRoutes.subscriptions(tab)) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
        }
    }

    Row(modifier = modifier.fillMaxSize()) {
        if (useNavigationRail && isTopLevelRoute) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                TopLevelDestinations.forEach { destination ->
                    val selected = currentRoute == destination.routePattern
                    NavigationRailItem(
                        selected = selected,
                        onClick = { navigateToTopLevel(destination.navigateRoute) },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                            )
                        },
                        label = { Text(text = stringResource(destination.labelRes)) },
                    )
                }
            }
        }

        Scaffold(
            modifier = Modifier.weight(1f),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && isTopLevelRoute) {
                    NavigationBar {
                        TopLevelDestinations.forEach { destination ->
                            val selected = currentRoute == destination.routePattern
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination.navigateRoute) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(text = stringResource(destination.labelRes)) },
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (showFab) {
                    ExtendedFloatingActionButton(
                        onClick = { navController.navigate(AboKillerRoutes.editor()) },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                            )
                        },
                        text = { Text(text = stringResource(R.string.action_add_subscription)) },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = AboKillerRoutes.DASHBOARD,
                ) {
                    composable(route = AboKillerRoutes.DASHBOARD) {
                        DashboardScreen(
                            onOpenSubscription = { id ->
                                navController.navigate(AboKillerRoutes.detail(id))
                            },
                            onAddSubscription = {
                                navController.navigate(AboKillerRoutes.editor())
                            },
                            onOpenSubscriptionsTab = { tab ->
                                navigateToSubscriptionsTab(tab)
                            },
                        )
                    }

                    composable(
                        route = AboKillerRoutes.SUBSCRIPTIONS,
                        arguments = listOf(
                            navArgument(AboKillerRoutes.ARG_TAB) {
                                type = NavType.StringType
                                defaultValue = SubscriptionTab.ACTIVE.routeValue
                            },
                        ),
                    ) { backStackEntry ->
                        val tab = SubscriptionTab.fromRouteValue(
                            backStackEntry.arguments?.getString(AboKillerRoutes.ARG_TAB),
                        )
                        SubscriptionListScreen(
                            initialTab = tab,
                            onOpenSubscription = { id ->
                                navController.navigate(AboKillerRoutes.detail(id))
                            },
                            onAddSubscription = {
                                navController.navigate(AboKillerRoutes.editor())
                            },
                        )
                    }

                    composable(
                        route = AboKillerRoutes.DETAIL,
                        arguments = listOf(
                            navArgument(AboKillerRoutes.ARG_SUBSCRIPTION_ID) {
                                type = NavType.LongType
                            },
                        ),
                    ) {
                        SubscriptionDetailScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onNavigateToDashboard = {
                                navController.navigate(AboKillerRoutes.DASHBOARD) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            },
                            onEditSubscription = { id ->
                                navController.navigate(AboKillerRoutes.editor(id))
                            },
                            onShowSnackbar = showSnackbar,
                        )
                    }

                    composable(
                        route = AboKillerRoutes.EDITOR,
                        arguments = listOf(
                            navArgument(AboKillerRoutes.ARG_SUBSCRIPTION_ID) {
                                type = NavType.LongType
                                defaultValue = AboKillerRoutes.NO_SUBSCRIPTION_ID
                            },
                        ),
                    ) {
                        SubscriptionEditorScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onSaved = { message ->
                                navController.popBackStack()
                                showSnackbar(message, null, null)
                            },
                        )
                    }

                    composable(route = AboKillerRoutes.SETTINGS) {
                        SettingsScreen(
                            onShowSnackbar = { message -> showSnackbar(message, null, null) },
                        )
                    }
                }
            }
        }
    }
}
