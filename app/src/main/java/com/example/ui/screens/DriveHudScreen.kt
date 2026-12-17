package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.model.CumulativeWearSummary
import com.example.data.model.DriverHazardAdvisory
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.PowertrainType
import com.example.data.model.VehicleProfile
import com.example.data.sensor.LiveTelemetryState
import com.example.security.getDebugAppCheckSecret
import com.example.ui.AnalysisUiState
import com.example.ui.ServerSyncState
import com.example.ui.components.AxisTelemetryBar
import com.example.ui.components.LiveWaveformChart
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveHudScreen(
    liveTelemetry: LiveTelemetryState,
    vehicleProfile: VehicleProfile,
    cumulativeWear: CumulativeWearSummary = CumulativeWearSummary(),
    approachingAdvisory: DriverHazardAdvisory? = null,
    analysisState: AnalysisUiState,
    serverSyncState: ServerSyncState = ServerSyncState.Syncing,
    onRetryCloudSync: () -> Unit = {},
    onOpenAccountSync: () -> Unit = {},
    onOpenVehicleConfig: () -> Unit,
    onStartLiveTrip: (Boolean) -> Unit,
    onStartWalkAndStopTest: () -> Unit = {},
    onStopAndAnalyzeTrip: () -> Unit,
    onRunJaipurDemo: () -> Unit,
    onRetryAnalysis: () -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    var showDemoEventsPreview by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onStartLiveTrip(granted)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    val isAnalyzing = analysisState is AnalysisUiState.Analyzing

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Firebase Database & Server Sync Status Card
            item {
                ServerSyncStatusCard(
                    state = serverSyncState,
                    onRetryCloudSync = onRetryCloudSync,
                    onOpenAccountSync = onOpenAccountSync
                )
            }

            // Active Indian Vehicle & Garage Selector Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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

            // Approaching Road Hazard Advisory Banner (Live GPS vs Hazards & Sharp Turns)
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
                                    tint = if (advisory.isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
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

            // Predictive Cumulative Component Wear Advisor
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
                        if (cumulativeWear.inspectionAlertActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                    )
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                softWrap = false
                            )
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
                        }
                    }
                }
            }

            // Streaming / Error Analysis Status Card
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

            // Live Sensor HUD Cockpit Card with Interactive Waveform Oscilloscope
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        if (liveTelemetry.isRecording) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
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
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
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
                                    Text(
                                        text = if (liveTelemetry.isRecording) "LIVE TELEMETRY ACTIVE" else "LIVE SENSOR COCKPIT",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (liveTelemetry.isRecording) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = String.format("%.0f", liveTelemetry.speedKmh),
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
                                            text = String.format("%.2f km · %ds", liveTelemetry.distanceKm, liveTelemetry.elapsedSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Source: ${liveTelemetry.sensorSourceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (liveTelemetry.filteredParkedShakesCount > 0) {
                                    "Filtered ${liveTelemetry.filteredParkedShakesCount} parked shakes"
                                } else {
                                    String.format(Locale.US, "Peak Z: %.1f · Brake Y: %.1f", liveTelemetry.peakShockZMs2, liveTelemetry.peakBrakingYMs2)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Button(
                            onClick = {
                                if (liveTelemetry.isRecording) {
                                    onStopAndAnalyzeTrip()
                                } else if (hasLocationPermission()) {
                                    onStartLiveTrip(true)
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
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
                                .fillMaxWidth()
                                .height(54.dp)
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
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (!liveTelemetry.isRecording) {
                            FilledTonalButton(
                                onClick = onStartWalkAndStopTest,
                                enabled = !isAnalyzing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("walk_and_stop_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Walk & Stop Venue Test Mode (Indoor 3-Axis)")
                            }
                        }
                    }
                }
            }

            // One-Tap Jaipur Demo Benchmark Card
            item {
                val demoPreview = remember(vehicleProfile) { JaipurDemoPreset.create(vehicleProfile) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Jaipur Commute Benchmark (EN2-37)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tonk Road → JLN Marg via Malviya Nagar · 8.4 km · ${vehicleProfile.vehicleClass}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        TextButton(
                            onClick = { showDemoEventsPreview = !showDemoEventsPreview },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(if (showDemoEventsPreview) "Hide Telemetry Events" else "Inspect 4 Benchmark Events")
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

                        OutlinedButton(
                            onClick = onRunJaipurDemo,
                            enabled = !liveTelemetry.isRecording && !isAnalyzing,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("run_jaipur_demo_button")
                        ) {
                            Text(
                                text = stringResource(R.string.run_jaipur_demo),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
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
            progress = { (percent / 100.0).toFloat().coerceIn(0.02f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = if (isAlert) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

@Composable
private fun ServerSyncStatusCard(
    state: ServerSyncState,
    onRetryCloudSync: () -> Unit,
    onOpenAccountSync: () -> Unit
) {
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
                                    is ServerSyncState.CloudSynced ->
                                        if (state.profileSynced) {
                                            "Cloud Connected · Profile & ${state.tripsCount} trip(s) saved"
                                        } else {
                                            "Cloud Connected · ${state.tripsCount} trip(s) loaded"
                                        }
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
                                is ServerSyncState.CloudSynced ->
                                    if (state.pendingRetryCount > 0) {
                                        "${state.pendingRetryCount} trip(s) queued for retry"
                                    } else {
                                        "Profile, garage & telemetry automatically synced"
                                    }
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
                    } else if (state is ServerSyncState.CloudSynced && state.pendingRetryCount == 0) {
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
            } else {
                IconButton(
                    onClick = onRetryCloudSync,
                    modifier = Modifier.testTag("retry_cloud_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Sync now with Firebase server",
                        tint = MaterialTheme.colorScheme.primary
                    )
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
