package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ThemeMode
import com.example.ui.NetShieldViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DnsDirectoryScreen
import com.example.ui.screens.FiltersSettingsScreen
import com.example.ui.screens.LiveLogsScreen
import com.example.ui.theme.LocalShieldColors
import com.example.ui.theme.NetShieldTheme
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_DNS = "dns_list"
const val ROUTE_LOGS = "live_logs"
const val ROUTE_FILTERS = "filters"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navDestinations = listOf(
    NavDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        route = ROUTE_DNS,
        labelRes = R.string.nav_dns,
        selectedIcon = Icons.Rounded.Dns,
        unselectedIcon = Icons.Outlined.Dns,
        testTag = "nav_dns"
    ),
    NavDestination(
        route = ROUTE_LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.AutoMirrored.Rounded.ListAlt,
        unselectedIcon = Icons.AutoMirrored.Outlined.ListAlt,
        testTag = "nav_logs"
    ),
    NavDestination(
        route = ROUTE_FILTERS,
        labelRes = R.string.nav_rules,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_filters"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: NetShieldViewModel = viewModel()
            val prefs by viewModel.preferencesFlow.collectAsStateWithLifecycle()

            NetShieldTheme(themeMode = prefs.themeMode) {
                NetShieldRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetShieldRoot(viewModel: NetShieldViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val dnsState by viewModel.dnsDirectoryState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val rulesState by viewModel.rulesState.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Proceed with VPN start regardless of notification denial
        viewModel.startVpn()
    }

    fun startVpnAfterConsent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.startVpn()
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpnAfterConsent()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("VPN permission is required for network-wide DNS filtering.")
            }
        }
    }

    fun requestVpnStart() {
        val prepareIntent = viewModel.prepareVpnIntent()
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            startVpnAfterConsent()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val shieldColors = LocalShieldColors.current

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = shieldColors.emeraldActive,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (dashboardState.vpnState.isVpnRunning) {
                                    shieldColors.emeraldContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (dashboardState.vpnState.isVpnRunning) {
                                                    if (dashboardState.prefs.isAdFilteringEnabled) shieldColors.emeraldActive
                                                    else shieldColors.amberPaused
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                    )
                                    Text(
                                        text = when {
                                            dashboardState.vpnState.isVpnRunning && dashboardState.prefs.isAdFilteringEnabled -> "ON"
                                            dashboardState.vpnState.isVpnRunning -> "DNS"
                                            else -> "OFF"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dashboardState.vpnState.isVpnRunning) {
                                            shieldColors.emeraldActive
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        val themeIcon = when (dashboardState.prefs.themeMode) {
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                        }
                        IconButton(
                            onClick = { viewModel.cycleThemeMode() },
                            modifier = Modifier.testTag("topbar_theme_toggle")
                        ) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = stringResource(R.string.cd_toggle_theme)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        navDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            state = dashboardState,
                            onToggleVpn = { enable ->
                                if (enable) requestVpnStart() else viewModel.stopVpn()
                            },
                            onToggleAdFiltering = { enabled ->
                                viewModel.toggleAdFiltering(enabled)
                            },
                            onSelectChartRange = { viewModel.selectChartRange(it) },
                            onOpenDnsList = { navigateToTab(ROUTE_DNS) },
                            onOpenLogs = { navigateToTab(ROUTE_LOGS) }
                        )
                    }

                    composable(ROUTE_DNS) {
                        DnsDirectoryScreen(
                            state = dnsState,
                            isVpnRunning = dashboardState.vpnState.isVpnRunning,
                            onSelectCategory = { viewModel.selectDnsCategory(it) },
                            onSearchChange = { viewModel.updateDnsSearch(it) },
                            onSelectAndConnect = { providerId ->
                                viewModel.selectDnsProvider(providerId)
                                if (!dashboardState.vpnState.isVpnRunning) {
                                    requestVpnStart()
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Switched upstream DNS blocker")
                                    }
                                }
                            },
                            onTestLatencies = { viewModel.testAllLatencies() },
                            onAddCustomDns = { name, primary, secondary, doh, tagline ->
                                viewModel.addCustomDns(name, primary, secondary, doh, tagline)
                            },
                            onDeleteCustomDns = { viewModel.deleteCustomDns(it) }
                        )
                    }

                    composable(ROUTE_LOGS) {
                        LiveLogsScreen(
                            state = logsState,
                            onSetFilterMode = { viewModel.setLogFilter(it) },
                            onSearchChange = { viewModel.updateLogSearch(it) },
                            onProbeDomain = { viewModel.probeDomain(it) },
                            onToggleDomainRule = { domain, blockIt ->
                                viewModel.addCustomRule(domain, blockIt)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (blockIt) "Added $domain to blocklist"
                                        else "Allowlisted $domain"
                                    )
                                }
                            }
                        )
                    }

                    composable(ROUTE_FILTERS) {
                        FiltersSettingsScreen(
                            state = rulesState,
                            onSetThemeMode = { viewModel.setThemeMode(it) },
                            onSetUseDoh = { viewModel.setUseDoh(it) },
                            onSetBlockResponseMode = { viewModel.setBlockResponseMode(it) },
                            onToggleFilterList = { id, enabled ->
                                viewModel.toggleFilterList(id, enabled)
                            },
                            onSyncLists = { viewModel.syncFilterLists() },
                            onAddCustomRule = { domain, isBlock ->
                                viewModel.addCustomRule(domain, isBlock)
                            },
                            onDeleteCustomRule = { viewModel.deleteCustomRule(it) },
                            onClearLogs = {
                                viewModel.clearLogsAndStats()
                                scope.launch {
                                    snackbarHostState.showSnackbar("Cleared DNS logs and telemetry counters")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
