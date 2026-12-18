package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.model.CumulativeWearSummary
import com.example.data.model.DriverHazardAdvisory
import com.example.data.model.EcoGamificationSummary
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.PowertrainType
import com.example.data.model.RouteSafetyAssessment
import com.example.data.model.RouteSafetyTier
import com.example.data.model.VehicleProfile
import com.example.data.sensor.DriveTrackingService
import com.example.data.sensor.LiveTelemetryState
import com.example.security.getDebugAppCheckSecret
import com.example.ui.AnalysisUiState
import com.example.ui.ServerSyncState
import com.example.ui.components.AxisTelemetryBar
import com.example.ui.components.LiveWaveformChart
import java.util.Locale

private enum class DriveModeTab(val label: String) {
    LIVE_DRIVE("Live Drive"),
    JAIPUR_DEMO("Jaipur Demo")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveHudScreen(
    liveTelemetry: LiveTelemetryState,
    vehicleProfile: VehicleProfile,
    cumulativeWear: CumulativeWearSummary = CumulativeWearSummary(),
    ecoSummary: EcoGamificationSummary = EcoGamificationSummary(),
    routeSafety: RouteSafetyAssessment? = null,
    approachingAdvisory: DriverHazardAdvisory? = null,
    crashGuardEnabled: Boolean = true,
    emergencyContactName: String = "",
    emergencyContactPhone: String = "",
    onToggleCrashGuard: (Boolean) -> Unit = {},
    onSaveEmergencyContact: (String, String) -> Unit = { _, _ -> },
    onTriggerSos: (Boolean) -> Unit = {},
    onOpen3DForensics: () -> Unit = {},
    analysisState: AnalysisUiState,
    serverSyncState: ServerSyncState = ServerSyncState.Syncing,
    onRetryCloudSync: () -> Unit = {},
    onOpenAccountSync: () -> Unit = {},
    onOpenVehicleConfig: () -> Unit,
    onStartLiveTrip: (Boolean) -> Unit,
    onStartWalkAndStopTest: () -> Unit = {},
    onPauseOrResumeTrip: (Boolean) -> Unit = {},
    onStopAndAnalyzeTrip: () -> Unit,
    onRunJaipurDemo: () -> Unit,
    onRetryAnalysis: () -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    var selectedDriveMode by remember { mutableStateOf(DriveModeTab.LIVE_DRIVE) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showDemoEventsPreview by remember { mutableStateOf(false) }
    var showWearDetails by remember { mutableStateOf(false) }
    var showQuickGuide by remember { mutableStateOf(false) }

    LaunchedEffect(liveTelemetry.isRecording) {
        if (liveTelemetry.isRecording) {
            selectedDriveMode = DriveModeTab.LIVE_DRIVE
            showDiagnostics = true
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onStartLiveTrip(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onStartWalkAndStopTest()
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    val isAnalyzing = analysisState is AnalysisUiState.Analyzing
    val livePulse by rememberInfiniteTransition(label = "HudPulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (liveTelemetry.isRecording) 600 else 1300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HudPulseAlpha"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Compact Sync Status Strip
            item {
                ServerSyncStatusCard(
                    state = serverSyncState,
                    pulseAlpha = livePulse,
                    onRetryCloudSync = onRetryCloudSync,
                    onOpenAccountSync = onOpenAccountSync
                )
            }

            // 2. Hero Interactive Drive & Demo Cockpit (Primary Workspace Above the Fold)
            item {
                val demoPreview = remember(vehicleProfile) { JaipurDemoPreset.create(vehicleProfile) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.5.dp,
                        if (liveTelemetry.isRecording) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.animateContentSize()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(114.dp)
                                .clip(MaterialTheme.shapes.medium)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hud_hero_1797504948461),
                                contentDescription = "Live telemetry HUD banner",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.36f)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .alpha(livePulse)
                                                .clip(CircleShape)
                                                .background(
                                                    if (liveTelemetry.isRecording) MaterialTheme.colorScheme.error
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                        )
                                        Text(
                                            text = when {
                                                liveTelemetry.isRecording && liveTelemetry.isPaused -> "DRIVE PAUSED"
                                                liveTelemetry.isRecording -> "LIVE RECORDING"
                                                else -> "TELEMETRY READY"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                liveTelemetry.isRecording && liveTelemetry.isPaused -> MaterialTheme.colorScheme.tertiary
                                                liveTelemetry.isRecording -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = String.format(Locale.US, "%.0f", liveTelemetry.speedKmh),
                                            style = MaterialTheme.typography.displayLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = " km/h",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.GpsFixed,
                                                contentDescription = null,
                                                tint = if (liveTelemetry.hasGpsFix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${liveTelemetry.capturedEvents.size} events",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Text(
                                            text = String.format(Locale.US, "%.2f km · %ds", liveTelemetry.distanceKm, liveTelemetry.elapsedSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Clear Mode Switcher: Live Drive vs Jaipur Demo
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            DriveModeTab.entries.forEachIndexed { idx, tab ->
                                SegmentedButton(
                                    selected = selectedDriveMode == tab,
                                    onClick = { if (!liveTelemetry.isRecording) selectedDriveMode = tab },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = DriveModeTab.entries.size),
                                    icon = {
                                        Icon(
                                            imageVector = if (tab == DriveModeTab.LIVE_DRIVE) Icons.Filled.Sensors else Icons.Filled.Science,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        if (selectedDriveMode == DriveModeTab.LIVE_DRIVE) {
                            Text(
                                text = when {
                                    liveTelemetry.isRecording && liveTelemetry.isPaused ->
                                        "Trip paused — sensor buffer preserved in foreground notification. Resume anytime or Stop & Analyze."
                                    liveTelemetry.isRecording ->
                                        "Recording in background-safe Foreground Service. You can lock the screen or switch to Maps."
                                    else ->
                                        "Record real driving telemetry with GPS & phone sensors, or test indoors using Walk & Stop."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (liveTelemetry.isRecording) {
                                    FilledTonalButton(
                                        onClick = { onPauseOrResumeTrip(hasLocationPermission()) },
                                        enabled = !isAnalyzing,
                                        modifier = Modifier
                                            .weight(0.42f)
                                            .height(52.dp)
                                            .testTag("pause_resume_trip_button")
                                    ) {
                                        Icon(
                                            imageVector = if (liveTelemetry.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (liveTelemetry.isPaused) "Resume" else "Pause",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (liveTelemetry.isRecording) {
                                            onStopAndAnalyzeTrip()
                                        } else if (hasLocationPermission() && hasNotificationPermission()) {
                                            onStartLiveTrip(true)
                                        } else {
                                            val perms = buildList {
                                                if (!hasLocationPermission()) {
                                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                                }
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
                                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                            }.toTypedArray()
                                            if (perms.isNotEmpty()) {
                                                locationPermissionLauncher.launch(perms)
                                            } else {
                                                onStartLiveTrip(hasLocationPermission())
                                            }
                                        }
                                    },
                                    enabled = !isAnalyzing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (liveTelemetry.isRecording) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(if (liveTelemetry.isRecording) 0.58f else 1f)
                                        .height(52.dp)
                                        .testTag("live_trip_button")
                                ) {
                                    Icon(
                                        imageVector = if (liveTelemetry.isRecording) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            if (liveTelemetry.isRecording) R.string.stop_analyze_trip else R.string.start_live_trip
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!liveTelemetry.isRecording) {
                                FilledTonalButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onStartWalkAndStopTest()
                                        }
                                    },
                                    enabled = !isAnalyzing,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("walk_and_stop_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Walk & Stop Indoor Test (3-Axis)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Text(
                                text = "Replay 4 calibrated Jaipur events (Tonk Road → JLN Marg · 8.4 km) through Gemini EN2-37 AI without driving.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = onRunJaipurDemo,
                                enabled = !liveTelemetry.isRecording && !isAnalyzing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("run_jaipur_demo_button")
                            ) {
                                Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.run_jaipur_demo),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            TextButton(
                                onClick = { showDemoEventsPreview = !showDemoEventsPreview },
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(if (showDemoEventsPreview) "Hide 4 Benchmark Events" else "Preview 4 Benchmark Events")
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (showDemoEventsPreview) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null
                                )
                            }

                            AnimatedVisibility(visible = showDemoEventsPreview) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    demoPreview.telemetryEvents.forEach { evt ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "${evt.eventId} · ${evt.areaHint}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = String.format(
                                                        Locale.US,
                                                        "%.0f→%.0f km/h · X:%+.1f Y:%+.1f Z:%.1f m/s²",
                                                        evt.speedBeforeKmh,
                                                        evt.speedAfterKmh,
                                                        evt.lateralXMs2,
                                                        evt.longitudinalYMs2,
                                                        evt.verticalZMs2
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Interactive Expandable 3-Axis Oscilloscope & Force Diagnostics
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { showDiagnostics = !showDiagnostics }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live 3-Axis Waveform & Forces",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Peak Z: %.1f · Brake Y: %.1f m/s² · Slope %+.1f%%",
                                        liveTelemetry.peakShockZMs2,
                                        liveTelemetry.peakBrakingYMs2,
                                        liveTelemetry.slopeGradePercent
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showDiagnostics) "Collapse diagnostics" else "Expand diagnostics",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = showDiagnostics,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                LiveWaveformChart(
                                    samples = liveTelemetry.waveformHistory,
                                    isLiveRecording = liveTelemetry.isRecording
                                )

                                AxisTelemetryBar(
                                    axisLabel = "X-Axis",
                                    axisMeaning = "Lateral Cornering",
                                    valueMs2 = liveTelemetry.lateralXMs2,
                                    highlightThresholdMs2 = 2.0
                                )
                                AxisTelemetryBar(
                                    axisLabel = "Y-Axis",
                                    axisMeaning = "Longitudinal Braking",
                                    valueMs2 = liveTelemetry.longitudinalYMs2,
                                    highlightThresholdMs2 = 2.5
                                )
                                AxisTelemetryBar(
                                    axisLabel = "Z-Axis",
                                    axisMeaning = "Vertical Road Jolt",
                                    valueMs2 = liveTelemetry.verticalZMs2,
                                    highlightThresholdMs2 = 3.5
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "Gyro Yaw %.0f°/s · Pitch %.0f° · Roll %.0f°",
                                                liveTelemetry.gyroYawDegS,
                                                liveTelemetry.imuPitchDeg,
                                                liveTelemetry.imuRollDeg
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "Barometer %+.1fm · Grade %+.1f%%",
                                                liveTelemetry.elevationDeltaM,
                                                liveTelemetry.slopeGradePercent
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                val batteryExempt = remember(liveTelemetry.isRecording) {
                                    DriveTrackingService.isIgnoringBatteryOptimizations(context)
                                }
                                if (!batteryExempt) {
                                    OutlinedButton(
                                        onClick = { DriveTrackingService.requestIgnoreBatteryOptimizations(context) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Keep Running in Background (Disable Battery Restriction)")
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Sensors: ${liveTelemetry.sensorSourceLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (liveTelemetry.filteredParkedShakesCount > 0) {
                                        Text(
                                            text = "Filtered ${liveTelemetry.filteredParkedShakesCount} parked shakes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Active Vehicle & Garage Selector Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.clickable(enabled = !liveTelemetry.isRecording && !isAnalyzing) {
                        onOpenVehicleConfig()
                    }
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        val isCompactWidth = maxWidth < 400.dp
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (isCompactWidth) {
                                VehicleHeaderIdentity(
                                    vehicleProfile = vehicleProfile,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FilledTonalButton(
                                    onClick = onOpenVehicleConfig,
                                    enabled = !liveTelemetry.isRecording && !isAnalyzing,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("configure_vehicle_button")
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Change Vehicle / Garage", maxLines = 1, softWrap = false)
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VehicleHeaderIdentity(
                                        vehicleProfile = vehicleProfile,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = onOpenVehicleConfig,
                                        enabled = !liveTelemetry.isRecording && !isAnalyzing,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("configure_vehicle_button")
                                    ) {
                                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Garage", maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HudSpecBadge("${vehicleProfile.estimatedMassKg} kg mass")
                                HudSpecBadge(vehicleProfile.powerLabel.substringBefore("@").trim())
                                HudSpecBadge("${vehicleProfile.torqueNm} Nm")
                            }
                        }
                    }
                }
            }

            // 4. Streaming / Error Analysis Status Card
            if (analysisState is AnalysisUiState.Analyzing) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Gemini EN2-37 Physics Engine",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = analysisState.statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            } else if (analysisState is AnalysisUiState.Error) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Analysis error",
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "AI Analysis Failed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            val isAppCheckError = analysisState.message.contains("app check", ignoreCase = true)
                            val clipboard = LocalClipboardManager.current
                            val debugToken = remember(isAppCheckError) {
                                if (isAppCheckError) getDebugAppCheckSecret(context) else null
                            }
                            var copiedDebugToken by remember(debugToken) { mutableStateOf(false) }

                            Text(
                                text = analysisState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (isAppCheckError) {
                                Text(
                                    text = if (BuildConfig.DEBUG) {
                                        "Debug builds require a registered App Check debug token. Launch via AI Studio or add this device's debug token in Firebase Console → App Check → Apps → Manage debug tokens."
                                    } else {
                                        "Verify Google Play Services, network connectivity, and reCAPTCHA / App Check registration for this signing key in Firebase Console."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onRetryAnalysis,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("retry_analysis_button")
                                ) {
                                    Text("Retry Analysis")
                                }
                                TextButton(
                                    onClick = onDismissError,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Dismiss")
                                }
                            }
                            if (debugToken != null) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(debugToken))
                                        copiedDebugToken = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("copy_appcheck_debug_token_button")
                                ) {
                                    Text(if (copiedDebugToken) "Debug Token Copied" else "Copy App Check Debug Token")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Approaching Road Hazard Advisory Banner
            approachingAdvisory?.let { advisory ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (advisory.isCritical) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (advisory.isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Approaching hazard warning",
                                    tint = if (advisory.isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.alpha(if (advisory.isCritical) livePulse else 1f)
                                )
                                Text(
                                    text = advisory.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (advisory.isCritical) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = advisory.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = if (advisory.isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = advisory.severityBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (advisory.isCritical) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Interactive Cumulative Component Wear Advisor
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (cumulativeWear.inspectionAlertActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (cumulativeWear.inspectionAlertActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .animateContentSize()
                        .clickable { showWearDetails = !showWearDetails }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tripUnit = if (cumulativeWear.loggedTripsCount == 1) "trip" else "trips"
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Build,
                                    contentDescription = null,
                                    tint = if (cumulativeWear.inspectionAlertActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Cumulative Pad & Tire Health",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%d %s · %.0f kJ",
                                        cumulativeWear.loggedTripsCount,
                                        tripUnit,
                                        cumulativeWear.totalDissipatedEnergyKj
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        CumulativeWearRow(
                            label = "Brake Pads",
                            percent = cumulativeWear.currentBrakeWearPercent,
                            addedPercent = cumulativeWear.addedBrakeWearPercent,
                            isAlert = cumulativeWear.currentBrakeWearPercent >= 75.0
                        )
                        CumulativeWearRow(
                            label = "Tire Tread Stress",
                            percent = cumulativeWear.currentTireWearPercent,
                            addedPercent = cumulativeWear.addedTireWearPercent,
                            isAlert = cumulativeWear.currentTireWearPercent >= 70.0
                        )

                        if (cumulativeWear.inspectionAlertActive) {
                            Text(
                                text = "Inspection threshold reached: book a checkup at a certified service center.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else if (showWearDetails) {
                            Text(
                                text = stringResource(R.string.safety_disclaimer),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 5b. Eco-Tread Score, Smooth Streak, Savings & Badges Card
            item {
                var showBadges by remember { mutableStateOf(false) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .animateContentSize()
                        .clickable { showBadges = !showBadges }
                        .testTag("eco_score_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Eco-Tread Score · ${ecoSummary.ecoTierLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${ecoSummary.smoothStreakCount}-trip smooth streak · Est. Rs ${ecoSummary.estimatedSavingsInr} wear saved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${ecoSummary.currentEcoScore}/100",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Pad life ~${String.format(Locale.US, "%,d", ecoSummary.estimatedPadLifeRemainingKm)} km",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Avg ${ecoSummary.averageEcoScore}/100 · Best ${ecoSummary.bestStreakCount} streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "${ecoSummary.unlockedBadges.size}/5 Badges",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = showBadges) {
                            if (ecoSummary.unlockedBadges.isEmpty()) {
                                Text(
                                    text = "Log a trip or run Jaipur Demo to unlock First Telemetry, Smooth 3-Streak, and Featherfoot Pro badges.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ecoSummary.unlockedBadges.forEach { badge ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                text = "${badge.title} (${badge.thresholdLabel})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5c. Route Safety Rating & Accident Crash Guard SOS Card
            item {
                var showSosConfig by remember { mutableStateOf(false) }
                var draftName by remember(emergencyContactName) { mutableStateOf(emergencyContactName) }
                var draftPhone by remember(emergencyContactPhone) { mutableStateOf(emergencyContactPhone) }
                val safety = routeSafety
                val isRiskyRoute = safety?.tier == RouteSafetyTier.DANGEROUS || safety?.tier == RouteSafetyTier.HAZARDOUS

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isRiskyRoute) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isRiskyRoute) MaterialTheme.colorScheme.error.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .animateContentSize()
                        .testTag("route_safety_crash_guard_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HealthAndSafety,
                                    contentDescription = null,
                                    tint = if (isRiskyRoute) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = safety?.let { "${it.tier.label} (${it.safetyScore}/100)" } ?: "Route Safety Monitor",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = safety?.tier?.driverAdvice ?: "Analyzes potholes, bumpers, turns & traffic.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (safety != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${safety.potholeCount} Potholes · ${safety.bumperCount} Bumpers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${safety.sharpTurnCount} Sharp Turns",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${safety.trafficOptimizationCount} Traffic Opt. Spots",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Accident Crash Guard & SOS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (crashGuardEnabled) {
                                        if (emergencyContactPhone.isNotBlank()) {
                                            "Armed · SOS Contact: ${emergencyContactName.ifBlank { emergencyContactPhone }}"
                                        } else {
                                            "Armed (auto-SOS on severe G-shock · helpline 112)"
                                        }
                                    } else {
                                        "Crash Guard paused · Manual SOS still active"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (crashGuardEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = crashGuardEnabled,
                                onCheckedChange = onToggleCrashGuard
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onTriggerSos(false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("manual_sos_button")
                            ) {
                                Icon(Icons.Filled.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SOS Help", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onTriggerSos(true) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("test_crash_sos_button")
                            ) {
                                Text("Test Impact", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showSosConfig = !showSosConfig },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(if (showSosConfig) "Hide Contact" else "SOS Contact", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onOpen3DForensics,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("open_3d_forensics_button")
                            ) {
                                Text("3D Crash Lab", maxLines = 1)
                            }
                        }

                        AnimatedVisibility(visible = showSosConfig) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = draftName,
                                    onValueChange = { draftName = it },
                                    label = { Text("Emergency Contact Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draftPhone,
                                    onValueChange = { draftPhone = it },
                                    label = { Text("Phone Number (e.g. +919876543210)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onSaveEmergencyContact(draftName, draftPhone)
                                        showSosConfig = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save Emergency Contact")
                                }
                            }
                        }
                    }
                }
            }

            // 6. Collapsible Easy-to-Understand Quick Guide
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .animateContentSize()
                        .clickable { showQuickGuide = !showQuickGuide }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "How EcoTread Works (3 Steps)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showQuickGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = showQuickGuide) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                QuickStepRow("1", "Pick your vehicle in Garage, then start Live Drive or run Jaipur Demo.")
                                QuickStepRow("2", "Gemini AI estimates brake/tire PM2.5 & PM10 plus component wear.")
                                QuickStepRow("3", "Explore OpenStreetMap hazards in Live Map, Trips, and Matrix tabs.")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStepRow(stepNumber: String, summary: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(20.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CumulativeWearRow(
    label: String,
    percent: Double,
    addedPercent: Double,
    isAlert: Boolean
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (percent / 100.0).toFloat().coerceIn(0.02f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "WearProgress"
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = String.format(Locale.US, "%.1f%% (+%.2f%% logged)", percent, addedPercent),
                style = MaterialTheme.typography.labelMedium,
                color = if (isAlert) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                softWrap = false
            )
        }
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = if (isAlert) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

@Composable
private fun ServerSyncStatusCard(
    state: ServerSyncState,
    pulseAlpha: Float,
    onRetryCloudSync: () -> Unit,
    onOpenAccountSync: () -> Unit
) {
    if (state is ServerSyncState.CloudSynced && state.pendingRetryCount == 0) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenAccountSync)
                .testTag("server_sync_status_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = if (state.profileSynced) {
                            "Cloud Synced · ${state.tripsCount} trip(s)"
                        } else {
                            "Cloud Connected · ${state.tripsCount} trip(s)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRetryCloudSync,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("retry_cloud_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Sync now with Firebase server",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        return
    }

    val containerColor = when (state) {
        is ServerSyncState.CloudError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
        is ServerSyncState.LocalGuestOnly -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
        is ServerSyncState.CloudSynced -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        is ServerSyncState.Syncing -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = when (state) {
        is ServerSyncState.CloudError -> MaterialTheme.colorScheme.error
        is ServerSyncState.LocalGuestOnly -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
        is ServerSyncState.CloudSynced -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        is ServerSyncState.Syncing -> MaterialTheme.colorScheme.outline
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("server_sync_status_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val isCompactWidth = maxWidth < 430.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        when (state) {
                            is ServerSyncState.Syncing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            is ServerSyncState.CloudSynced -> {
                                Icon(
                                    imageVector = Icons.Filled.CloudDone,
                                    contentDescription = "Cloud database connected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            is ServerSyncState.LocalGuestOnly -> {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = "Guest local-only mode",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            is ServerSyncState.CloudError -> {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Cloud database sync error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when (state) {
                                    is ServerSyncState.Syncing -> "Syncing with Firebase Server..."
                                    is ServerSyncState.CloudSynced -> "Cloud Sync Pending (${state.pendingRetryCount})"
                                    is ServerSyncState.LocalGuestOnly -> "Guest Mode (Local-Only)"
                                    is ServerSyncState.CloudError -> "Server Sync Attention Required"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state is ServerSyncState.CloudError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            val subtitle = when (state) {
                                is ServerSyncState.Syncing -> "Updating user profile, garage specs & trip history"
                                is ServerSyncState.CloudSynced -> "${state.pendingRetryCount} trip(s) queued for retry"
                                is ServerSyncState.LocalGuestOnly ->
                                    if (state.localTripsCount > 0) {
                                        "Not saved to server · ${state.localTripsCount} local trip(s) ready to migrate"
                                    } else {
                                        "Not saved to server · Sign in with Google to save trips & garage"
                                    }
                                is ServerSyncState.CloudError -> state.message
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state is ServerSyncState.CloudError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    if (!isCompactWidth) {
                        ServerSyncInlineAction(
                            state = state,
                            onRetryCloudSync = onRetryCloudSync,
                            onOpenAccountSync = onOpenAccountSync
                        )
                    }
                }

                if (isCompactWidth && (state is ServerSyncState.LocalGuestOnly || (state is ServerSyncState.CloudSynced && state.pendingRetryCount > 0))) {
                    ServerSyncInlineAction(
                        state = state,
                        onRetryCloudSync = onRetryCloudSync,
                        onOpenAccountSync = onOpenAccountSync,
                        fillWidth = true
                    )
                }

                if (state is ServerSyncState.CloudError) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onRetryCloudSync,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("retry_cloud_sync_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (state.pendingRetryCount > 0) "Retry Sync (${state.pendingRetryCount})"
                                else "Retry Sync"
                            )
                        }
                        TextButton(
                            onClick = onOpenAccountSync,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sync_account_button")
                        ) {
                            Text("Account")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerSyncInlineAction(
    state: ServerSyncState,
    onRetryCloudSync: () -> Unit,
    onOpenAccountSync: () -> Unit,
    fillWidth: Boolean = false
) {
    val widthModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier
    when (state) {
        is ServerSyncState.LocalGuestOnly -> {
            FilledTonalButton(
                onClick = onOpenAccountSync,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = widthModifier
                    .height(48.dp)
                    .testTag("guest_sign_in_sync_button")
            ) {
                Text("Sign In & Sync", maxLines = 1, softWrap = false)
            }
        }
        is ServerSyncState.CloudSynced -> {
            if (state.pendingRetryCount > 0) {
                FilledTonalButton(
                    onClick = onRetryCloudSync,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = widthModifier
                        .height(48.dp)
                        .testTag("retry_cloud_sync_button")
                ) {
                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry (${state.pendingRetryCount})", maxLines = 1, softWrap = false)
                }
            }
        }
        is ServerSyncState.CloudError -> Unit
        is ServerSyncState.Syncing -> Unit
    }
}

@Composable
private fun VehicleHeaderIdentity(
    vehicleProfile: VehicleProfile,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.small
        ) {
            Icon(
                imageVector = if (vehicleProfile.powertrain == PowertrainType.EV) {
                    Icons.Filled.Bolt
                } else {
                    Icons.Filled.DirectionsCar
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(8.dp)
                    .size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = vehicleProfile.vehicleClass,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${vehicleProfile.engineSpec} · ${vehicleProfile.powertrain.displayLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HudSpecBadge(label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            maxLines = 2
        )
    }
}
