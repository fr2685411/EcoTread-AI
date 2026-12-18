package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ViewInAr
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.data.model.AccidentScenarioPreset
import com.example.data.model.AssistantActionId
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.AppPreferencesStore
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.ThemeMode
import com.example.data.sensor.AndroidDriveServiceController
import com.example.data.sensor.TelemetryRuntimeHolder
import com.example.navigation.AppDeepLinkTarget
import com.example.navigation.AppLinkConstants
import com.example.navigation.AppLinks
import com.example.security.configureAppCheck
import com.example.ui.EcoTreadViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.buildSavedAccountEntry
import com.example.ui.components.AccountCenterSheet
import com.example.ui.components.AppOpeningSplash
import com.example.ui.components.EcoTreadAssistantSheet
import com.example.ui.components.TripReportModalSheet
import com.example.ui.components.VehicleGarageSheet
import com.example.ui.safety.CrashSosAlertDialog
import com.example.ui.screens.Accident3DForensicScreen
import com.example.ui.screens.DriveHudScreen
import com.example.ui.screens.LiveMapScreen
import com.example.ui.screens.RiskMatrixScreen
import com.example.ui.screens.TripHistoryScreen
import com.example.ui.theme.EcoTreadTheme
import com.example.ui.voice.VoiceCoachCueFormatter
import com.example.ui.voice.VoiceCoachManager
import com.example.widget.AndroidWidgetSyncController
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private data class HudDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val HUD_DESTINATIONS = listOf(
    HudDestination(
        route = AppLinkConstants.ROUTE_HUD,
        labelRes = R.string.tab_drive,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_drive_hud"
    ),
    HudDestination(
        route = AppLinkConstants.ROUTE_LIVE_MAP,
        labelRes = R.string.tab_map,
        selectedIcon = Icons.Filled.Map,
        unselectedIcon = Icons.Outlined.Map,
        testTag = "nav_live_map"
    ),
    HudDestination(
        route = AppLinkConstants.ROUTE_TRIPS,
        labelRes = R.string.tab_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_trip_history"
    ),
    HudDestination(
        route = AppLinkConstants.ROUTE_MATRIX,
        labelRes = R.string.tab_matrix,
        selectedIcon = Icons.Filled.ReportProblem,
        unselectedIcon = Icons.Outlined.ReportProblem,
        testTag = "nav_risk_matrix"
    ),
    HudDestination(
        route = AppLinkConstants.ROUTE_FORENSICS,
        labelRes = R.string.tab_forensics,
        selectedIcon = Icons.Filled.ViewInAr,
        unselectedIcon = Icons.Outlined.ViewInAr,
        testTag = "nav_forensics_3d"
    )
)

class MainActivity : ComponentActivity() {

    private val incomingDeepLinkFlow = MutableStateFlow<AppDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        incomingDeepLinkFlow.value = AppLinks.parseIntent(intent)

        setContent {
            val pendingDeepLink by incomingDeepLinkFlow.collectAsStateWithLifecycle()
            EcoTreadRoot(
                pendingDeepLink = pendingDeepLink,
                onDeepLinkHandled = { incomingDeepLinkFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        AppLinks.parseIntent(intent)?.let { target ->
            incomingDeepLinkFlow.value = target
        }
    }
}

@Composable
fun EcoTreadRoot(
    pendingDeepLink: AppDeepLinkTarget? = null,
    onDeepLinkHandled: () -> Unit = {},
    auth: FirebaseAuth? = null
) {
    val context = LocalContext.current
    val resolvedAuth = remember(auth, context) {
        auth ?: if (FirebaseApp.getApps(context).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else {
            null
        }
    }
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { AppPreferencesStore(context) }
    val prefsState by prefsStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = AppPreferencesState()
    )

    val currentUser by (resolvedAuth?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf(null))
        .collectAsStateWithLifecycle(initialValue = resolvedAuth?.currentUser)
    val user = currentUser

    LaunchedEffect(user?.uid, user?.displayName, user?.email, user?.phoneNumber) {
        if (user != null) {
            prefsStore.setGuestMode(false)
            prefsStore.upsertSavedAccount(buildSavedAccountEntry(user))
        }
    }

    EcoTreadTheme(
        themeMode = prefsState.themeMode,
        accentTheme = prefsState.accentTheme
    ) {
        var showOpeningSplash by rememberSaveable { mutableStateOf(true) }
        Box(modifier = Modifier.fillMaxSize()) {
            if (user == null && !prefsState.isGuestMode) {
                AuthScreen(
                    themeMode = prefsState.themeMode,
                    accentTheme = prefsState.accentTheme,
                    savedAccounts = prefsState.savedAccounts,
                    onToggleThemeMode = {
                        val modes = ThemeMode.entries
                        val next = modes[(modes.indexOf(prefsState.themeMode) + 1) % modes.size]
                        scope.launch { prefsStore.setThemeMode(next) }
                    },
                    onSelectAccentTheme = { accent ->
                        scope.launch { prefsStore.setAccentTheme(accent) }
                    },
                    onContinueAsGuest = {
                        scope.launch { prefsStore.setGuestMode(true) }
                    },
                    onAuthSuccess = { /* AuthStateListener updates currentUser automatically */ }
                )
            } else {
                val sessionKey = user?.uid ?: "guest_local"
                key(sessionKey) {
                    MainHudScaffold(
                        currentUser = user,
                        prefsStore = prefsStore,
                        prefsState = prefsState,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkHandled = onDeepLinkHandled,
                        onSelectThemeMode = { mode ->
                            scope.launch { prefsStore.setThemeMode(mode) }
                        },
                        onSelectAccentTheme = { accent ->
                            scope.launch { prefsStore.setAccentTheme(accent) }
                        },
                        onSaveSelectedVehicleId = { vehicleId ->
                            scope.launch { prefsStore.setSelectedVehicleId(vehicleId) }
                        },
                        onUpdateGuestName = { newName ->
                            scope.launch { prefsStore.setGuestDisplayName(newName) }
                        },
                        onSwitchToGuestMode = {
                            scope.launch { prefsStore.setGuestMode(true) }
                        },
                        onExitGuestToSignIn = {
                            scope.launch { prefsStore.setGuestMode(false) }
                        },
                        onRemoveSavedAccount = { uid ->
                            scope.launch { prefsStore.removeSavedAccount(uid) }
                        },
                        onToggleVoiceCoach = {
                            val next = !prefsState.voiceCoachEnabled
                            scope.launch { prefsStore.setVoiceCoachEnabled(next) }
                        }
                    )
                }
            }

            AppOpeningSplash(
                visible = showOpeningSplash,
                onFinished = { showOpeningSplash = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHudScaffold(
    currentUser: FirebaseUser?,
    prefsStore: AppPreferencesStore,
    prefsState: AppPreferencesState,
    pendingDeepLink: AppDeepLinkTarget?,
    onDeepLinkHandled: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentTheme: (HudAccentTheme) -> Unit,
    onSaveSelectedVehicleId: (String) -> Unit,
    onUpdateGuestName: (String) -> Unit,
    onSwitchToGuestMode: () -> Unit,
    onExitGuestToSignIn: () -> Unit,
    onRemoveSavedAccount: (String) -> Unit,
    onToggleVoiceCoach: () -> Unit = {}
) {
    val isGuestMode = currentUser == null
    val sessionUid = currentUser?.uid ?: "guest_local"
    val userDisplayName = if (currentUser == null) {
        prefsState.guestDisplayName
    } else {
        currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")
            ?: "Driver"
    }

    val viewModel: EcoTreadViewModel = viewModel(
        key = sessionUid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val hasFirebase = FirebaseApp.getApps(app).isNotEmpty()
                val repository = if (hasFirebase) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    TripRepository(FirebaseFirestore.getInstance(databaseId))
                } else {
                    TripRepository(db = null, auth = null)
                }
                EcoTreadViewModel(
                    repository = repository,
                    aiEngine = En237AiEngine(),
                    telemetryCollector = TelemetryRuntimeHolder.get(app),
                    prefsStore = prefsStore,
                    currentUserId = sessionUid,
                    isGuestMode = isGuestMode,
                    accountDisplayName = userDisplayName,
                    accountEmail = currentUser?.email,
                    accountPhoneNumber = currentUser?.phoneNumber,
                    initialVehicleId = prefsState.selectedVehicleId,
                    initialThemeMode = prefsState.themeMode,
                    initialAccentTheme = prefsState.accentTheme,
                    driveServiceController = AndroidDriveServiceController(app),
                    widgetSyncController = AndroidWidgetSyncController(app)
                )
            }
        }
    )

    val tripsState by viewModel.tripsState.collectAsStateWithLifecycle()
    val hazardsState by viewModel.hazardsState.collectAsStateWithLifecycle()
    val serverSyncState by viewModel.serverSyncState.collectAsStateWithLifecycle()
    val liveTelemetry by viewModel.liveTelemetry.collectAsStateWithLifecycle()
    val vehicleProfile by viewModel.vehicleProfile.collectAsStateWithLifecycle()
    val customVehicles by viewModel.customVehicles.collectAsStateWithLifecycle()
    val customLookupState by viewModel.customLookupState.collectAsStateWithLifecycle()
    val cumulativeWear by viewModel.cumulativeWearState.collectAsStateWithLifecycle()
    val ecoSummary by viewModel.ecoSummaryState.collectAsStateWithLifecycle()
    val liveRouteSafety by viewModel.liveRouteSafetyState.collectAsStateWithLifecycle()
    val activeAccidentAlert by viewModel.activeAccidentAlert.collectAsStateWithLifecycle()
    val capturedBlackBoxTrace by viewModel.capturedBlackBoxTrace.collectAsStateWithLifecycle()
    val approachingAdvisory by viewModel.approachingHazardAdvisory.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val selectedReport by viewModel.selectedReport.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val webRoadOverlay by viewModel.webRoadOverlay.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val assistantLoading by viewModel.assistantLoading.collectAsStateWithLifecycle()

    LaunchedEffect(
        userDisplayName,
        currentUser?.email,
        currentUser?.phoneNumber,
        prefsState.themeMode,
        prefsState.accentTheme
    ) {
        viewModel.updateAccountAndThemeMetadata(
            displayName = userDisplayName,
            email = currentUser?.email,
            phoneNumber = currentUser?.phoneNumber,
            themeMode = prefsState.themeMode,
            accentTheme = prefsState.accentTheme
        )
    }

    var showVehicleConfig by remember { mutableStateOf(false) }
    var showAccountCenter by remember { mutableStateOf(false) }
    var showAssistantSheet by remember { mutableStateOf(false) }
    var localSnackbar by remember { mutableStateOf<String?>(null) }
    var focusedMapTarget by remember { mutableStateOf<AppDeepLinkTarget?>(null) }
    var initialMatrixFilter by remember { mutableStateOf<String?>(null) }
    var initialForensicPreset by remember { mutableStateOf<AccidentScenarioPreset?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scaffoldScope = rememberCoroutineScope()
    val voiceContext = LocalContext.current
    val voiceCoach = remember(voiceContext) { VoiceCoachManager(voiceContext) }
    var lastSpokenAlertMs by remember { mutableLongStateOf(0L) }
    var lastSpokenAdvisoryTitle by remember { mutableStateOf<String?>(null) }
    var lastSpokenAssistantMsgId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(voiceCoach) {
        onDispose { voiceCoach.shutdown() }
    }

    DisposableEffect(isGuestMode, voiceContext) {
        if (isGuestMode) {
            onDispose {}
        } else {
            val cm = voiceContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    viewModel.retryCloudSync()
                }
            }
            val registered = runCatching {
                cm?.registerDefaultNetworkCallback(callback)
                true
            }.getOrDefault(false)
            onDispose {
                if (registered) {
                    runCatching { cm?.unregisterNetworkCallback(callback) }
                }
            }
        }
    }

    LaunchedEffect(
        prefsState.crashGuardEnabled
    ) {
        viewModel.updateCrashGuardEnabled(prefsState.crashGuardEnabled)
    }

    LaunchedEffect(prefsState.voiceCoachEnabled, activeAccidentAlert?.alertId) {
        val alert = activeAccidentAlert ?: return@LaunchedEffect
        if (prefsState.voiceCoachEnabled) {
            voiceCoach.speak(
                "Severe impact detected! Tap I am OK within fifteen seconds or emergency help will be dispatched.",
                flushQueue = true
            )
        }
    }

    LaunchedEffect(
        prefsState.voiceCoachEnabled,
        liveTelemetry.isRecording,
        liveTelemetry.isPaused,
        liveTelemetry.longitudinalYMs2,
        liveTelemetry.verticalZMs2
    ) {
        if (!prefsState.voiceCoachEnabled || !liveTelemetry.isRecording || liveTelemetry.isPaused) return@LaunchedEffect
        val spikeMsg = VoiceCoachCueFormatter.formatLiveSpikeSpeech(
            brakingYMs2 = liveTelemetry.longitudinalYMs2,
            shockZMs2 = liveTelemetry.verticalZMs2
        ) ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - lastSpokenAlertMs >= 16_000L) {
            lastSpokenAlertMs = now
            voiceCoach.speak(spikeMsg, flushQueue = true)
        }
    }

    LaunchedEffect(prefsState.voiceCoachEnabled, liveTelemetry.isRecording, approachingAdvisory?.title) {
        val adv = approachingAdvisory ?: return@LaunchedEffect
        if (!prefsState.voiceCoachEnabled || !liveTelemetry.isRecording || liveTelemetry.isPaused) return@LaunchedEffect
        if (adv.title == lastSpokenAdvisoryTitle) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - lastSpokenAlertMs >= 14_000L) {
            lastSpokenAlertMs = now
            lastSpokenAdvisoryTitle = adv.title
            voiceCoach.speak(VoiceCoachCueFormatter.formatAdvisorySpeech(adv), flushQueue = false)
        }
    }

    LaunchedEffect(prefsState.voiceCoachEnabled, assistantMessages.lastOrNull()?.id) {
        if (!prefsState.voiceCoachEnabled) return@LaunchedEffect
        val latest = assistantMessages.lastOrNull() ?: return@LaunchedEffect
        if (!latest.isUser && latest.id != "welcome_assistant" && latest.id != lastSpokenAssistantMsgId) {
            lastSpokenAssistantMsgId = latest.id
            voiceCoach.speak(latest.text, flushQueue = true)
        }
    }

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
    val currentRoute = navBackStackEntry?.destination?.route ?: AppLinkConstants.ROUTE_HUD
    var isForensicFullscreen by rememberSaveable { mutableStateOf(false) }
    val activeFullscreen = isForensicFullscreen && currentRoute == AppLinkConstants.ROUTE_FORENSICS

    LaunchedEffect(currentRoute) {
        if (currentRoute != AppLinkConstants.ROUTE_FORENSICS && isForensicFullscreen) {
            isForensicFullscreen = false
        }
    }

    val hostContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(activeFullscreen) {
        val activity = hostContext.findActivityOrNull() ?: return@LaunchedEffect
        val insets = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        insets.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (activeFullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insets.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insets.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val activity = hostContext.findActivityOrNull()
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val insets = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                insets.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(pendingDeepLink) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        if (target.route == AppLinkConstants.ROUTE_LIVE_MAP) {
            focusedMapTarget = target
        }
        if (!target.priorityFilter.isNullOrBlank()) {
            initialMatrixFilter = target.priorityFilter
        }
        navigateTo(target.route)
        localSnackbar = target.label?.let { "Opened App Link: $it" } ?: "Opened App Link"
        onDeepLinkHandled()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (activeFullscreen) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!activeFullscreen) {
                    TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showAssistantSheet = true },
                            modifier = Modifier.testTag("open_ai_assistant_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Open EcoTread AI Guide",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                val modes = ThemeMode.entries
                                val next = modes[(modes.indexOf(prefsState.themeMode) + 1) % modes.size]
                                onSelectThemeMode(next)
                                localSnackbar = "Display mode: ${next.label}"
                            },
                            modifier = Modifier.testTag("quick_theme_toggle")
                        ) {
                            val modeIcon = when (prefsState.themeMode) {
                                ThemeMode.DARK -> Icons.Filled.DarkMode
                                ThemeMode.AMOLED -> Icons.Filled.Contrast
                                ThemeMode.LIGHT -> Icons.Filled.LightMode
                                ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                            }
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = "Cycle display mode (${prefsState.themeMode.label})",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { showAccountCenter = true },
                            modifier = Modifier.testTag("quick_theme_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = "Open Theme Studio & Account Center (${prefsState.accentTheme.label})",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Surface(
                            color = if (isGuestMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (isGuestMode) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .heightIn(min = 48.dp)
                                .clickable { showAccountCenter = true }
                                .testTag("account_center_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isGuestMode) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isGuestMode) {
                                        Icon(
                                            imageVector = Icons.Filled.PersonOutline,
                                            contentDescription = "Guest profile",
                                            tint = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text(
                                            text = userDisplayName.take(1).uppercase(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Text(
                                    text = if (isGuestMode) "Guest" else userDisplayName.take(9),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isGuestMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                    )
                }
            },
            bottomBar = {
                if (!useRail && !activeFullscreen) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HUD_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val showLiveDot = dest.route == AppLinkConstants.ROUTE_HUD && liveTelemetry.isRecording
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    NavDestinationIcon(
                                        selected = selected,
                                        selectedIcon = dest.selectedIcon,
                                        unselectedIcon = dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                        showLiveDot = showLiveDot
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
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
                    .then(if (activeFullscreen) Modifier else Modifier.padding(innerPadding))
            ) {
                if (useRail && !activeFullscreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HUD_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val showLiveDot = dest.route == AppLinkConstants.ROUTE_HUD && liveTelemetry.isRecording
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    NavDestinationIcon(
                                        selected = selected,
                                        selectedIcon = dest.selectedIcon,
                                        unselectedIcon = dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                        showLiveDot = showLiveDot
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppLinkConstants.ROUTE_HUD,
                        enterTransition = {
                            fadeIn(animationSpec = tween(220)) + slideInVertically(
                                initialOffsetY = { it / 22 },
                                animationSpec = tween(240)
                            )
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(160))
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(220))
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(160))
                        }
                    ) {
                        composable(AppLinkConstants.ROUTE_HUD) {
                            DriveHudScreen(
                                liveTelemetry = liveTelemetry,
                                vehicleProfile = vehicleProfile,
                                cumulativeWear = cumulativeWear,
                                ecoSummary = ecoSummary,
                                routeSafety = liveRouteSafety,
                                approachingAdvisory = approachingAdvisory,
                                crashGuardEnabled = prefsState.crashGuardEnabled,
                                emergencyContactName = prefsState.emergencyContactName,
                                emergencyContactPhone = prefsState.emergencyContactPhone,
                                onToggleCrashGuard = { enabled ->
                                    scaffoldScope.launch { prefsStore.setCrashGuardEnabled(enabled) }
                                },
                                onSaveEmergencyContact = { name, phone ->
                                    scaffoldScope.launch {
                                        prefsStore.setEmergencyContact(name, phone)
                                        localSnackbar = if (phone.isBlank()) "Emergency contact cleared (fallback 112)." else "Emergency SOS contact saved."
                                    }
                                },
                                onTriggerSos = { simulated ->
                                    viewModel.triggerManualSos(simulated = simulated)
                                },
                                onOpen3DForensics = {
                                    initialForensicPreset = if (liveTelemetry.blackBoxHistory.size >= 8 || capturedBlackBoxTrace.size >= 8) {
                                        AccidentScenarioPreset.LIVE_BLACK_BOX
                                    } else {
                                        AccidentScenarioPreset.FRONTAL_PANIC_BRAKE
                                    }
                                    navigateTo(AppLinkConstants.ROUTE_FORENSICS)
                                },
                                analysisState = analysisState,
                                serverSyncState = serverSyncState,
                                onRetryCloudSync = { viewModel.retryCloudSync() },
                                onOpenAccountSync = { showAccountCenter = true },
                                onOpenVehicleConfig = { showVehicleConfig = true },
                                onStartLiveTrip = { hasLocation -> viewModel.startLiveRecording(hasLocation, walkAndStopMode = false) },
                                onStartWalkAndStopTest = { viewModel.startLiveRecording(hasLocationPermission = false, walkAndStopMode = true) },
                                onPauseOrResumeTrip = { hasLocation -> viewModel.pauseOrResumeLiveRecording(hasLocation) },
                                onStopAndAnalyzeTrip = { viewModel.stopAndAnalyzeLiveTrip() },
                                onRunJaipurDemo = { viewModel.runJaipurDemo() },
                                onRetryAnalysis = { viewModel.retryLastAnalysis() },
                                onDismissError = { viewModel.dismissAnalysisError() }
                            )
                        }
                        composable(AppLinkConstants.ROUTE_LIVE_MAP) {
                            LiveMapScreen(
                                liveTelemetry = liveTelemetry,
                                hazardsState = hazardsState,
                                webRoadOverlay = webRoadOverlay,
                                routeSafety = liveRouteSafety,
                                vehicleProfile = vehicleProfile,
                                analysisState = analysisState,
                                focusedDeepLink = focusedMapTarget,
                                onRefreshLiveLocation = { granted -> viewModel.refreshLiveLocation(granted) },
                                onRefreshWebRoadOverlay = { lat, lng -> viewModel.refreshWebRoadOverlay(lat, lng) },
                                onStartLiveTrip = { granted -> viewModel.startLiveRecording(granted) },
                                onStopAndAnalyzeTrip = { viewModel.stopAndAnalyzeLiveTrip() },
                                onReportQuickHazard = { lat, lng, corridor, preset ->
                                    viewModel.reportQuickHazard(lat, lng, corridor, preset)
                                },
                                onStatusFeedback = { msg -> localSnackbar = msg }
                            )
                        }
                        composable(AppLinkConstants.ROUTE_TRIPS) {
                            TripHistoryScreen(
                                tripsState = tripsState,
                                hazardsState = hazardsState,
                                ecoSummary = ecoSummary,
                                onOpenTrip = { trip, hazards ->
                                    viewModel.openSavedTripReport(trip, hazards)
                                },
                                onDeleteTrip = { tripId -> viewModel.deleteTrip(tripId) },
                                onQuickRunDemo = {
                                    navigateTo(AppLinkConstants.ROUTE_HUD)
                                    viewModel.runJaipurDemo()
                                },
                                onRetrySync = { viewModel.retryCloudSync() }
                            )
                        }
                        composable(AppLinkConstants.ROUTE_MATRIX) {
                            RiskMatrixScreen(
                                hazardsState = hazardsState,
                                initialPriorityFilter = initialMatrixFilter,
                                onViewOnLiveMap = { hazard ->
                                    focusedMapTarget = AppDeepLinkTarget(
                                        route = AppLinkConstants.ROUTE_LIVE_MAP,
                                        lat = hazard.lat,
                                        lng = hazard.lng,
                                        label = hazard.locationLabel,
                                        priorityFilter = hazard.riskPriority,
                                        hotspotId = hazard.hotspotId
                                    )
                                    navigateTo(AppLinkConstants.ROUTE_LIVE_MAP)
                                },
                                onAdvanceStatus = { hazard -> viewModel.advanceHazardStatus(hazard) },
                                onAskAssistant = { prompt ->
                                    showAssistantSheet = true
                                    viewModel.sendAssistantQuery(prompt, currentRoute)
                                },
                                onRetrySync = { viewModel.retryCloudSync() }
                            )
                        }
                        composable(AppLinkConstants.ROUTE_FORENSICS) {
                            val forensicCtx = androidx.compose.ui.platform.LocalContext.current
                            Accident3DForensicScreen(
                                liveTelemetry = liveTelemetry,
                                blackBoxSnapshot = capturedBlackBoxTrace,
                                vehicleProfile = vehicleProfile,
                                initialPreset = initialForensicPreset,
                                isFullscreen = activeFullscreen,
                                onToggleFullscreen = { nextFs -> isForensicFullscreen = nextFs },
                                onSetLivePreviewActive = { enabled ->
                                    val hasLoc = androidx.core.content.ContextCompat.checkSelfPermission(
                                        forensicCtx,
                                        android.Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    viewModel.setForensicLivePreview(enabled, hasLoc)
                                },
                                onAskAssistant = { prompt ->
                                    isForensicFullscreen = false
                                    showAssistantSheet = true
                                    viewModel.sendAssistantQuery(prompt, currentRoute)
                                }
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
            customVehicles = customVehicles,
            lookupState = customLookupState,
            onLookupCustomVehicle = { query -> viewModel.lookupCustomVehicle(query) },
            onDismiss = {
                viewModel.clearCustomLookupState()
                showVehicleConfig = false
            },
            onSave = { updated ->
                viewModel.updateVehicleProfile(updated)
                onSaveSelectedVehicleId(updated.vehicleId)
                viewModel.clearCustomLookupState()
                showVehicleConfig = false
            }
        )
    }

    if (showAccountCenter) {
        AccountCenterSheet(
            currentUser = currentUser,
            isGuestMode = isGuestMode,
            guestDisplayName = prefsState.guestDisplayName,
            savedAccounts = prefsState.savedAccounts,
            themeMode = prefsState.themeMode,
            accentTheme = prefsState.accentTheme,
            serverSyncState = serverSyncState,
            activeVehicleLabel = vehicleProfile.vehicleClass,
            onRetryCloudSync = { viewModel.retryCloudSync() },
            onSelectThemeMode = onSelectThemeMode,
            onSelectAccentTheme = onSelectAccentTheme,
            onUpdateGuestName = onUpdateGuestName,
            onSwitchToGuestMode = onSwitchToGuestMode,
            onExitGuestToSignIn = onExitGuestToSignIn,
            onRemoveSavedAccount = onRemoveSavedAccount,
            onStatusFeedback = { msg -> localSnackbar = msg },
            onDismiss = { showAccountCenter = false }
        )
    }

    selectedReport?.let { reportData ->
        TripReportModalSheet(
            data = reportData,
            onOpenTicketOnMap = { ticket ->
                viewModel.closeReportModal()
                focusedMapTarget = AppDeepLinkTarget(
                    route = AppLinkConstants.ROUTE_LIVE_MAP,
                    lat = ticket.lat,
                    lng = ticket.lng,
                    label = ticket.locationLabel,
                    priorityFilter = ticket.riskPriority,
                    hotspotId = ticket.hotspotId
                )
                navigateTo(AppLinkConstants.ROUTE_LIVE_MAP)
            },
            onAskAssistant = { prompt ->
                viewModel.closeReportModal()
                showAssistantSheet = true
                viewModel.sendAssistantQuery(prompt, currentRoute)
            },
            onDismiss = { viewModel.closeReportModal() }
        )
    }

    if (showAssistantSheet) {
        val routeLabel = when (currentRoute) {
            AppLinkConstants.ROUTE_HUD -> "Drive HUD"
            AppLinkConstants.ROUTE_LIVE_MAP -> "Live Map"
            AppLinkConstants.ROUTE_TRIPS -> "Trips"
            AppLinkConstants.ROUTE_MATRIX -> "Risk Matrix"
            else -> "EcoTread"
        }
        EcoTreadAssistantSheet(
            messages = assistantMessages,
            isLoading = assistantLoading,
            vehicleProfile = vehicleProfile,
            currentRouteLabel = routeLabel,
            voiceCoachEnabled = prefsState.voiceCoachEnabled,
            onToggleVoiceCoach = {
                val turningOff = prefsState.voiceCoachEnabled
                if (turningOff) voiceCoach.stopSpeaking()
                onToggleVoiceCoach()
                localSnackbar = if (turningOff) "Voice Coach muted." else "Voice Coach enabled for alerts & AI replies."
            },
            onVoiceStatusFeedback = { msg -> localSnackbar = msg },
            onSendMessage = { question ->
                viewModel.sendAssistantQuery(question, currentRoute)
            },
            onExecuteAction = { action ->
                showAssistantSheet = false
                when (action) {
                    AssistantActionId.OPEN_DRIVE_HUD -> navigateTo(AppLinkConstants.ROUTE_HUD)
                    AssistantActionId.OPEN_LIVE_MAP -> navigateTo(AppLinkConstants.ROUTE_LIVE_MAP)
                    AssistantActionId.OPEN_TRIPS -> navigateTo(AppLinkConstants.ROUTE_TRIPS)
                    AssistantActionId.OPEN_MATRIX -> navigateTo(AppLinkConstants.ROUTE_MATRIX)
                    AssistantActionId.OPEN_GARAGE -> showVehicleConfig = true
                    AssistantActionId.RUN_JAIPUR_DEMO -> {
                        navigateTo(AppLinkConstants.ROUTE_HUD)
                        viewModel.runJaipurDemo()
                    }
                    AssistantActionId.OPEN_ACCOUNT_SYNC -> showAccountCenter = true
                }
            },
            onClearChat = { viewModel.clearAssistantChat() },
            onDismiss = { showAssistantSheet = false }
        )
    }

    activeAccidentAlert?.let { alert ->
        CrashSosAlertDialog(
            alert = alert,
            driverName = userDisplayName,
            emergencyContactName = prefsState.emergencyContactName,
            emergencyContactPhone = prefsState.emergencyContactPhone,
            onOpen3DForensics = {
                initialForensicPreset = if (liveTelemetry.blackBoxHistory.size >= 8 || capturedBlackBoxTrace.size >= 8) {
                    AccidentScenarioPreset.LIVE_BLACK_BOX
                } else {
                    AccidentScenarioPreset.FRONTAL_PANIC_BRAKE
                }
                navigateTo(AppLinkConstants.ROUTE_FORENSICS)
            },
            onDismissOk = {
                viewModel.dismissAccidentAlert()
                localSnackbar = "Emergency alert cancelled."
            },
            onSosDispatchedFeedback = { msg -> localSnackbar = msg }
        )
    }
}

@Composable
private fun NavDestinationIcon(
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    contentDescription: String,
    showLiveDot: Boolean
) {
    Box(contentAlignment = Alignment.TopEnd) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = contentDescription
        )
        if (showLiveDot) {
            val pulse by rememberInfiniteTransition(label = "LiveNavPulse").animateFloat(
                initialValue = 0.4f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(650),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "LiveNavAlpha"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )
        }
    }
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}
