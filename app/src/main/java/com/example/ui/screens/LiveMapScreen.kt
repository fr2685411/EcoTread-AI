package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.VehicleProfile
import com.example.data.sensor.LiveTelemetryState
import com.example.navigation.AppDeepLinkTarget
import com.example.navigation.AppLinks
import com.example.ui.AnalysisUiState
import com.example.ui.CloudFeedState
import com.example.ui.components.PriorityBadge
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

private data class MapPinSelection(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double,
    val priorityBadge: String? = null,
    val hotspotId: String? = null
)

@Composable
fun LiveMapScreen(
    liveTelemetry: LiveTelemetryState,
    hazardsState: CloudFeedState<List<MunicipalHazardRecord>>,
    vehicleProfile: VehicleProfile,
    analysisState: AnalysisUiState,
    focusedDeepLink: AppDeepLinkTarget?,
    onRefreshLiveLocation: (Boolean) -> Unit,
    onStartLiveTrip: (Boolean) -> Unit,
    onStopAndAnalyzeTrip: () -> Unit,
    onStatusFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val hazards = (hazardsState as? CloudFeedState.Success)?.data.orEmpty()
    val hasMapsApiKey = BuildConfig.MAPS_API_KEY.isNotBlank() &&
        BuildConfig.MAPS_API_KEY != "YOUR_GOOGLE_MAPS_API_KEY"

    fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var trafficEnabled by remember { mutableStateOf(true) }
    var showDemoOverlay by remember { mutableStateOf(false) }

    val initialLatLng = remember(focusedDeepLink, liveTelemetry.currentLat, liveTelemetry.currentLng) {
        if (focusedDeepLink?.lat != null && focusedDeepLink.lng != null) {
            LatLng(focusedDeepLink.lat, focusedDeepLink.lng)
        } else {
            LatLng(liveTelemetry.currentLat, liveTelemetry.currentLng)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialLatLng, if (focusedDeepLink?.lat != null) 16f else 14f)
    }

    var selectedPin by remember {
        mutableStateOf<MapPinSelection?>(
            if (focusedDeepLink?.lat != null && focusedDeepLink.lng != null) {
                MapPinSelection(
                    title = focusedDeepLink.label ?: "Linked Hotspot Location",
                    subtitle = focusedDeepLink.hotspotId?.let { "App Link · $it" } ?: "Opened via App Link",
                    lat = focusedDeepLink.lat,
                    lng = focusedDeepLink.lng,
                    priorityBadge = focusedDeepLink.priorityFilter,
                    hotspotId = focusedDeepLink.hotspotId
                )
            } else {
                null
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            onRefreshLiveLocation(true)
        } else {
            onStatusFeedback("Location permission denied; grant GPS access to track live position.")
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            onRefreshLiveLocation(true)
        }
    }

    var centeredFirstLiveFix by remember { mutableStateOf(false) }
    LaunchedEffect(liveTelemetry.hasGpsFix) {
        if (liveTelemetry.hasGpsFix && !centeredFirstLiveFix && focusedDeepLink == null && !showDemoOverlay) {
            centeredFirstLiveFix = true
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(liveTelemetry.currentLat, liveTelemetry.currentLng),
                    15.5f
                ),
                durationMs = 500
            )
        }
    }

    LaunchedEffect(focusedDeepLink) {
        val target = focusedDeepLink ?: return@LaunchedEffect
        if (target.lat != null && target.lng != null) {
            val dest = LatLng(target.lat, target.lng)
            selectedPin = MapPinSelection(
                title = target.label ?: "Linked Hotspot",
                subtitle = target.hotspotId?.let { "App Link · $it" } ?: "Deep-linked coordinate",
                lat = target.lat,
                lng = target.lng,
                priorityBadge = target.priorityFilter,
                hotspotId = target.hotspotId
            )
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(dest, 16f),
                durationMs = 600
            )
        }
    }

    val isAnalyzing = analysisState is AnalysisUiState.Analyzing
    val activeSelection = selectedPin ?: MapPinSelection(
        title = if (liveTelemetry.hasGpsFix) "Live Vehicle Position" else "GPS Standby (${vehicleProfile.city})",
        subtitle = String.format(
            "%.1f km/h · %.2f km tracked · %d event(s)",
            liveTelemetry.speedKmh,
            liveTelemetry.distanceKm,
            liveTelemetry.capturedEvents.size
        ),
        lat = liveTelemetry.currentLat,
        lng = liveTelemetry.currentLng
    )

    val demoPreset = remember(vehicleProfile) { JaipurDemoPreset.create(vehicleProfile) }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .testTag("google_live_map"),
            cameraPositionState = cameraPositionState,
            properties = MapProperties(
                isMyLocationEnabled = hasLocationPermission,
                mapType = mapType,
                isTrafficEnabled = trafficEnabled
            ),
            uiSettings = MapUiSettings(
                myLocationButtonEnabled = false,
                zoomControlsEnabled = false,
                compassEnabled = true,
                mapToolbarEnabled = false
            ),
            onMapClick = { latLng ->
                selectedPin = MapPinSelection(
                    title = "Pinned Road Coordinate",
                    subtitle = "Tap Share Link or Open Maps to inspect",
                    lat = latLng.latitude,
                    lng = latLng.longitude
                )
            }
        ) {
            // Live Vehicle Route Polyline
            if (liveTelemetry.routeTrack.size >= 2) {
                Polyline(
                    points = liveTelemetry.routeTrack.map { LatLng(it.lat, it.lng) },
                    color = MaterialTheme.colorScheme.primary,
                    width = 10f
                )
            }

            // Live Sensor Captured Events
            liveTelemetry.capturedEvents.forEach { evt ->
                val evtPos = LatLng(evt.lat, evt.lng)
                Marker(
                    state = remember(evt.eventId, evt.lat, evt.lng) { MarkerState(position = evtPos) },
                    title = "${evt.eventId} · Z:${String.format("%.1f", evt.verticalZMs2)} m/s²",
                    snippet = evt.areaHint,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN),
                    onClick = {
                        selectedPin = MapPinSelection(
                            title = evt.areaHint,
                            subtitle = String.format(
                                "Live Event %s · Y:%+.1f Z:%.1f m/s²",
                                evt.eventId,
                                evt.longitudinalYMs2,
                                evt.verticalZMs2
                            ),
                            lat = evt.lat,
                            lng = evt.lng,
                            hotspotId = evt.eventId
                        )
                        false
                    }
                )
            }

            // Municipal Risk Matrix Hazards (Cloud or Local Guest)
            hazards.forEach { hazard ->
                if (hazard.lat != 0.0 || hazard.lng != 0.0) {
                    val pos = LatLng(hazard.lat, hazard.lng)
                    val hue = when {
                        hazard.riskPriority.contains("P1") -> BitmapDescriptorFactory.HUE_RED
                        hazard.riskPriority.contains("P2") -> BitmapDescriptorFactory.HUE_ORANGE
                        hazard.riskPriority.contains("P3") -> BitmapDescriptorFactory.HUE_AZURE
                        else -> BitmapDescriptorFactory.HUE_GREEN
                    }
                    Marker(
                        state = remember(hazard.id, hazard.lat, hazard.lng) { MarkerState(position = pos) },
                        title = "${hazard.hotspotId}: ${hazard.locationLabel}",
                        snippet = "${hazard.detectedDefectType} (+${String.format("%.1f", hazard.estimatedPm10SpikeMg)} mg PM10)",
                        icon = BitmapDescriptorFactory.defaultMarker(hue),
                        onClick = {
                            selectedPin = MapPinSelection(
                                title = hazard.locationLabel,
                                subtitle = "${hazard.detectedDefectType} · +${String.format("%.1f", hazard.estimatedPm10SpikeMg)} mg PM10",
                                lat = hazard.lat,
                                lng = hazard.lng,
                                priorityBadge = hazard.riskPriority,
                                hotspotId = hazard.hotspotId
                            )
                            false
                        }
                    )
                    Circle(
                        center = pos,
                        radius = if (hazard.riskPriority.contains("P1")) 110.0 else 75.0,
                        fillColor = if (hazard.riskPriority.contains("P1")) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                        },
                        strokeColor = if (hazard.riskPriority.contains("P1")) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        strokeWidth = 3f
                    )
                }
            }

            // Deep-link target marker if no saved hazard sits there
            if (focusedDeepLink?.lat != null && focusedDeepLink.lng != null) {
                val linkPos = LatLng(focusedDeepLink.lat, focusedDeepLink.lng)
                Marker(
                    state = remember(linkPos) { MarkerState(position = linkPos) },
                    title = focusedDeepLink.label ?: "App Link Location",
                    snippet = focusedDeepLink.hotspotId ?: "Opened via EcoTread App Link",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET)
                )
            }

            // Optional Jaipur Reference Corridor Overlay
            if (showDemoOverlay) {
                val demoLatLngs = demoPreset.telemetryEvents.map { LatLng(it.lat, it.lng) }
                Polyline(
                    points = demoLatLngs,
                    color = MaterialTheme.colorScheme.secondary,
                    width = 7f
                )
                demoPreset.telemetryEvents.forEach { evt ->
                    val p = LatLng(evt.lat, evt.lng)
                    Marker(
                        state = remember(evt.eventId) { MarkerState(position = p) },
                        title = "Demo ${evt.eventId}: ${evt.areaHint}",
                        snippet = String.format("%.0f→%.0f km/h · Z:%.1f m/s²", evt.speedBeforeKmh, evt.speedAfterKmh, evt.verticalZMs2),
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW),
                        onClick = {
                            selectedPin = MapPinSelection(
                                title = evt.areaHint,
                                subtitle = String.format("Reference Corridor %s · Z:%.1f m/s²", evt.eventId, evt.verticalZMs2),
                                lat = evt.lat,
                                lng = evt.lng,
                                hotspotId = evt.eventId
                            )
                            false
                        }
                    )
                }
            }
        }

        // Top Floating HUD Strip & Map Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!hasMapsApiKey) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Google Maps API key needed",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Set MAPS_API_KEY in AI Studio Secrets panel to render live Google Map tiles.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = hasLocationPermission && liveTelemetry.hasGpsFix,
                    onClick = {
                        if (!hasLocationPermission) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            onRefreshLiveLocation(true)
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(
                                        LatLng(liveTelemetry.currentLat, liveTelemetry.currentLng),
                                        15.5f
                                    )
                                )
                            }
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            when {
                                !hasLocationPermission -> "Grant Live GPS"
                                liveTelemetry.hasGpsFix -> String.format("GPS Live · %.0f km/h", liveTelemetry.speedKmh)
                                else -> "Locating GPS..."
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.height(48.dp)
                )

                FilterChip(
                    selected = mapType != MapType.NORMAL,
                    onClick = {
                        mapType = when (mapType) {
                            MapType.NORMAL -> MapType.HYBRID
                            MapType.HYBRID -> MapType.TERRAIN
                            else -> MapType.NORMAL
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            when (mapType) {
                                MapType.HYBRID -> "Satellite"
                                MapType.TERRAIN -> "Terrain"
                                else -> "Street"
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.height(48.dp)
                )

                FilterChip(
                    selected = trafficEnabled,
                    onClick = { trafficEnabled = !trafficEnabled },
                    leadingIcon = {
                        Icon(Icons.Filled.Traffic, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Traffic") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.height(48.dp)
                )

                FilterChip(
                    selected = showDemoOverlay,
                    onClick = {
                        showDemoOverlay = !showDemoOverlay
                        if (showDemoOverlay) {
                            val p = demoPreset.telemetryEvents.first()
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(LatLng(p.lat, p.lng), 13.5f)
                                )
                            }
                        }
                    },
                    label = { Text("Jaipur Overlay") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        // Bottom Card + Recenter FAB + Live Tracking Control
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            FloatingActionButton(
                onClick = {
                    if (!hasLocationPermission) {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        onRefreshLiveLocation(true)
                        selectedPin = null
                        scope.launch {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(liveTelemetry.currentLat, liveTelemetry.currentLng),
                                    16f
                                )
                            )
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("recenter_map_fab")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Recenter on live GPS location")
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSelection.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeSelection.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format("Lat %.5f · Lng %.5f", activeSelection.lat, activeSelection.lng),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!activeSelection.priorityBadge.isNullOrBlank()) {
                            PriorityBadge(priority = activeSelection.priorityBadge)
                        }
                    }

                    val httpsAppLink = AppLinks.buildAppLinkUrl(
                        pathSegment = "map",
                        lat = activeSelection.lat,
                        lng = activeSelection.lng,
                        label = activeSelection.title,
                        hotspotId = activeSelection.hotspotId,
                        priority = activeSelection.priorityBadge
                    )
                    val customUriLink = AppLinks.buildCustomDeepLinkUrl(
                        pathSegment = "map",
                        lat = activeSelection.lat,
                        lng = activeSelection.lng,
                        label = activeSelection.title,
                        hotspotId = activeSelection.hotspotId
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppLinks.openExternalGoogleMaps(
                                    context = context,
                                    lat = activeSelection.lat,
                                    lng = activeSelection.lng,
                                    label = activeSelection.title
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_external_gmaps_button")
                        ) {
                            Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Maps")
                        }

                        OutlinedButton(
                            onClick = {
                                AppLinks.shareAppLink(
                                    context = context,
                                    title = "EcoTread AI · ${activeSelection.title}",
                                    httpsUrl = httpsAppLink,
                                    customUrl = customUriLink
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_app_link_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(httpsAppLink))
                                onStatusFeedback("App Link copied to clipboard.")
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_app_link_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy App Link", modifier = Modifier.size(16.dp))
                        }
                    }

                    Button(
                        onClick = {
                            if (liveTelemetry.isRecording) {
                                onStopAndAnalyzeTrip()
                            } else if (hasLocationPermission) {
                                onStartLiveTrip(true)
                            } else {
                                permissionLauncher.launch(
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
                            .height(50.dp)
                            .testTag("map_live_trip_button")
                    ) {
                        Icon(
                            imageVector = if (liveTelemetry.isRecording) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (liveTelemetry.isRecording) "Stop & Analyze Live Route" else "Record Live GPS Track"
                        )
                    }
                }
            }
        }
    }
}
