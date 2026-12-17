package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Speed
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.En237AiEngine
import com.example.data.firebase.TripRepository
import com.example.data.model.IndianVehicleCatalog
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppPreferencesStore
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode
import com.example.data.sensor.LiveTelemetryCollector
import com.example.security.configureAppCheck
import com.example.ui.EcoTreadViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.buildSavedAccountEntry
import com.example.ui.components.AccountCenterSheet
import com.example.ui.components.TripReportModalSheet
import com.example.ui.components.VehicleGarageSheet
import com.example.ui.screens.DriveHudScreen
import com.example.ui.screens.RiskMatrixScreen
import com.example.ui.screens.TripHistoryScreen
import com.example.ui.theme.EcoTreadTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_DRIVE_HUD = "drive_hud"
private const val ROUTE_TRIP_HISTORY = "trip_history"
private const val ROUTE_RISK_MATRIX = "risk_matrix"

private data class HudDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val HUD_DESTINATIONS = listOf(
    HudDestination(
        route = ROUTE_DRIVE_HUD,
        labelRes = R.string.tab_drive,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_drive_hud"
    ),
    HudDestination(
        route = ROUTE_TRIP_HISTORY,
        labelRes = R.string.tab_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_trip_history"
    ),
    HudDestination(
        route = ROUTE_RISK_MATRIX,
        labelRes = R.string.tab_matrix,
        selectedIcon = Icons.Filled.ReportProblem,
        unselectedIcon = Icons.Outlined.ReportProblem,
        testTag = "nav_risk_matrix"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        setContent {
            EcoTreadRoot()
        }
    }
}

@Composable
fun EcoTreadRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { AppPreferencesStore(context) }
    val prefsState by prefsStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = AppPreferencesState()
    )

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    LaunchedEffect(user?.uid, user?.displayName, user?.email, user?.phoneNumber) {
        if (user != null) {
            prefsStore.upsertSavedAccount(buildSavedAccountEntry(user))
        }
    }

    EcoTreadTheme(
        themeMode = prefsState.themeMode,
        accentTheme = prefsState.accentTheme
    ) {
        if (user == null) {
            AuthScreen(
                themeMode = prefsState.themeMode,
                savedAccounts = prefsState.savedAccounts,
                onToggleThemeMode = {
                    val next = if (prefsState.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
                    scope.launch { prefsStore.setThemeMode(next) }
                },
                onAuthSuccess = { /* AuthStateListener updates currentUser automatically */ }
            )
        } else {
            key(user.uid) {
                MainHudScaffold(
                    currentUser = user,
                    prefsState = prefsState,
                    onSelectThemeMode = { mode ->
                        scope.launch { prefsStore.setThemeMode(mode) }
                    },
                    onSelectAccentTheme = { accent ->
                        scope.launch { prefsStore.setAccentTheme(accent) }
                    },
                    onSaveSelectedVehicleId = { vehicleId ->
                        scope.launch { prefsStore.setSelectedVehicleId(vehicleId) }
                    },
                    onRemoveSavedAccount = { uid ->
                        scope.launch { prefsStore.removeSavedAccount(uid) }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHudScaffold(
    currentUser: FirebaseUser,
    prefsState: AppPreferencesState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentTheme: (HudAccentTheme) -> Unit,
    onSaveSelectedVehicleId: (String) -> Unit,
    onRemoveSavedAccount: (String) -> Unit
) {
    val currentUserId = currentUser.uid
    val viewModel: EcoTreadViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                EcoTreadViewModel(
                    repository = TripRepository(db),
                    aiEngine = En237AiEngine(),
                    telemetryCollector = LiveTelemetryCollector(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val hazardsState by viewModel.hazardsState.collectAsStateWithLifecycle()
    val liveTelemetry by viewModel.liveTelemetry.collectAsStateWithLifecycle()
    val vehicleProfile by viewModel.vehicleProfile.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val selectedReport by viewModel.selectedReport.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    LaunchedEffect(prefsState.selectedVehicleId) {
        if (vehicleProfile.vehicleId != prefsState.selectedVehicleId) {
            val spec = IndianVehicleCatalog.findById(prefsState.selectedVehicleId)
            viewModel.updateVehicleProfile(
                spec.toVehicleProfile(
                    passengerCargoKg = vehicleProfile.passengerCargoKg,
                    city = vehicleProfile.city,
                    corridor = vehicleProfile.corridor,
                    priorBrakeWearPercent = vehicleProfile.previousCumulativeBrakeWearPercent
                )
            )
        }
    }

    var showVehicleConfig by remember { mutableStateOf(false) }
    var showAccountCenter by remember { mutableStateOf(false) }
    var localSnackbar by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    LaunchedEffect(localSnackbar) {
        val msg = localSnackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        localSnackbar = null
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DRIVE_HUD

    val userDisplayName = currentUser.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() }
        ?: currentUser.email?.substringBefore("@")
        ?: "Driver"

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val next = if (prefsState.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
                                onSelectThemeMode(next)
                            },
                            modifier = Modifier.testTag("quick_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (prefsState.themeMode == ThemeMode.LIGHT) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                                contentDescription = "Toggle dark or light theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .heightIn(min = 48.dp)
                                .clickable { showAccountCenter = true }
                                .testTag("account_center_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = userDisplayName.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = userDisplayName.take(12),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HUD_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HUD_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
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

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DRIVE_HUD
                    ) {
                        composable(ROUTE_DRIVE_HUD) {
                            DriveHudScreen(
                                liveTelemetry = liveTelemetry,
                                vehicleProfile = vehicleProfile,
                                analysisState = analysisState,
                                onOpenVehicleConfig = { showVehicleConfig = true },
                                onStartLiveTrip = { hasLocation -> viewModel.startLiveRecording(hasLocation) },
                                onStopAndAnalyzeTrip = { viewModel.stopAndAnalyzeLiveTrip() },
                                onRunJaipurDemo = { viewModel.runJaipurDemo() },
                                onRetryAnalysis = { viewModel.retryLastAnalysis() },
                                onDismissError = { viewModel.dismissAnalysisError() }
                            )
                        }
                        composable(ROUTE_TRIP_HISTORY) {
                            TripHistoryScreen(
                                tripsState = tripsState,
                                hazardsState = hazardsState,
                                onOpenTrip = { trip, hazards ->
                                    viewModel.openSavedTripReport(trip, hazards)
                                },
                                onDeleteTrip = { tripId -> viewModel.deleteTrip(tripId) },
                                onQuickRunDemo = {
                                    navigateTo(ROUTE_DRIVE_HUD)
                                    viewModel.runJaipurDemo()
                                }
                            )
                        }
                        composable(ROUTE_RISK_MATRIX) {
                            RiskMatrixScreen(
                                hazardsState = hazardsState,
                                onAdvanceStatus = { hazard -> viewModel.advanceHazardStatus(hazard) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVehicleConfig) {
        VehicleGarageSheet(
            currentProfile = vehicleProfile,
            onDismiss = { showVehicleConfig = false },
            onSave = { updated ->
                viewModel.updateVehicleProfile(updated)
                onSaveSelectedVehicleId(updated.vehicleId)
                showVehicleConfig = false
            }
        )
    }

    if (showAccountCenter) {
        AccountCenterSheet(
            currentUser = currentUser,
            savedAccounts = prefsState.savedAccounts,
            themeMode = prefsState.themeMode,
            accentTheme = prefsState.accentTheme,
            onSelectThemeMode = onSelectThemeMode,
            onSelectAccentTheme = onSelectAccentTheme,
            onRemoveSavedAccount = onRemoveSavedAccount,
            onStatusFeedback = { msg -> localSnackbar = msg },
            onDismiss = { showAccountCenter = false }
        )
    }

    selectedReport?.let { reportData ->
        TripReportModalSheet(
            data = reportData,
            onDismiss = { viewModel.closeReportModal() }
        )
    }
}
