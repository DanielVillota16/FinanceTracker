package doug.financetracker

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import doug.financetracker.service.notification.PendingBadge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import doug.financetracker.ui.navigation.Routes
import doug.financetracker.ui.screens.addtransaction.AddTransactionScreen
import doug.financetracker.ui.screens.pending.PendingScreen
import doug.financetracker.ui.screens.settings.SettingsScreen
import doug.financetracker.ui.screens.transactions.TransactionsScreen
import doug.financetracker.ui.theme.FinanceTrackerTheme

class MainActivity : ComponentActivity() {
    private val openPending = androidx.compose.runtime.mutableStateOf(false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openPending.value = intent.action == PendingBadge.ACTION
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openPending.value = savedInstanceState == null && intent.action == PendingBadge.ACTION
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            FinanceTrackerTheme {
                val icons by (application as FinanceTrackerApp).container.appSettings.icons
                    .collectAsStateWithLifecycle(emptyMap())
                androidx.compose.runtime.CompositionLocalProvider(
                    doug.financetracker.ui.components.LocalCategoryIcons provides icons
                ) {
                    FinanceTrackerRoot(openPending.value) { openPending.value = false }
                }
            }
        }
    }
}

private enum class TopDestination(
    @param:androidx.annotation.StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: String
) {
    TRANSACTIONS(R.string.nav_tab_home, Icons.Filled.Home, Routes.TRANSACTIONS),
    PENDING(R.string.nav_tab_pending, Icons.Filled.Inbox, Routes.PENDING),
    SETTINGS(R.string.nav_tab_settings, Icons.Filled.Settings, Routes.SETTINGS)
}

@Composable
fun FinanceTrackerRoot(openPending: Boolean = false, consumed: () -> Unit = {}) {
    val navController = rememberNavController()
    val homeList = rememberLazyListState()
    val pendingList = rememberLazyListState()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDestination = backStack?.destination
    val snackbar = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    val count by (context.applicationContext as FinanceTrackerApp).container.pendingCount
        .collectAsStateWithLifecycle(0)
    androidx.compose.runtime.LaunchedEffect(openPending) {
        if (openPending) {
            navController.navigate(Routes.PENDING) { launchSingleTop = true }
            consumed()
        }
    }

    // Best-effort backup sync on start. No-ops when unconfigured, signed out,
    // or offline — the app never depends on it.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        try {
            (context.applicationContext as? FinanceTrackerApp)?.container?.syncEngine?.syncNow()
        } catch (_: Throwable) {
        }
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopDestination.entries.forEach { dest ->
                val selected = currentDestination?.hierarchy?.any {
                    it.route?.substringBefore("?") == dest.route.substringBefore("?")
                } == true
                item(
                    icon = {
                        BadgedBox(badge = {
                            if (dest == TopDestination.PENDING && count > 0) {
                                Badge { Text(count.toString()) }
                            }
                        }) {
                            Icon(dest.icon, contentDescription = stringResource(dest.labelRes))
                        }
                    },
                    label = { Text(stringResource(dest.labelRes)) },
                    selected = selected,
                    onClick = tabClick@{
                        if (dest == TopDestination.TRANSACTIONS) homeList.requestScrollToItem(0)
                        if (selected) {
                            if (dest == TopDestination.PENDING) pendingList.requestScrollToItem(0)
                            return@tabClick
                        }
                        navController.navigate(dest.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbar) }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.TRANSACTIONS,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Routes.TRANSACTIONS) {
                    TransactionsScreen(
                        listState = homeList,
                        onVoice = { navController.navigate(Routes.VOICE) { launchSingleTop = true } },
                        onAdd = {
                            navController.navigate(Routes.addTransaction()) { launchSingleTop = true }
                        },
                        onEdit = { id -> navController.navigate(Routes.addTransaction(id)) }
                    )
                }
                composable(Routes.VOICE) {
                    AddTransactionScreen(editId = null, pendingId = null, voice = true) {
                        navController.popBackStack(Routes.TRANSACTIONS, inclusive = false)
                    }
                }
                composable(Routes.PENDING) {
                    PendingScreen(
                        listState = pendingList,
                        onEdit = { pendingId ->
                            navController.navigate(Routes.pendingEdit(pendingId))
                        },
                        snackbar = snackbar
                    )
                }
                composable(
                    route = Routes.ADD_TRANSACTION,
                    arguments = listOf(
                        navArgument("editId") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("pendingId") { type = NavType.LongType; defaultValue = -1L }
                    )
                ) { entry ->
                    val editId = entry.arguments?.getLong("editId")?.takeIf { it >= 0 }
                    val pendingId = entry.arguments?.getLong("pendingId")?.takeIf { it >= 0 }
                    AddTransactionScreen(
                        editId = editId,
                        pendingId = pendingId,
                        onDone = {
                            navController.popBackStack(
                                Routes.TRANSACTIONS,
                                inclusive = false,
                                saveState = false
                            )
                        }
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onOpenPending = { navController.navigate(Routes.PENDING) },
                        onResetDone = {
                            navController.popBackStack(
                                Routes.TRANSACTIONS,
                                inclusive = false,
                                saveState = false
                            )
                        }
                    )
                }
            }
        }
    }
}
