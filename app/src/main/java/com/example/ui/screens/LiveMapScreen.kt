package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.QuickHazardPreset
import com.example.data.model.RoadSurfaceCondition
import com.example.data.model.RouteSafetyAssessment
import com.example.data.model.TrafficLevel
import com.example.data.model.VehicleProfile
import com.example.data.model.WebRoadOverlayState
import com.example.data.sensor.LiveTelemetryState
import com.example.navigation.AppDeepLinkTarget
import com.example.navigation.AppLinks
import com.example.navigation.OsmMapHelper
import com.example.navigation.OsmMapStyle
import com.example.ui.AnalysisUiState
import com.example.ui.CloudFeedState
import com.example.ui.components.CORRIDOR_FOCUS_PRESETS
import com.example.ui.components.CorridorPickerSheet
import com.example.ui.components.MapLayersSheet
import com.example.ui.components.PriorityBadge
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.util.Locale

private data class MapPinSelection(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lng: Double,
    val priorityBadge: String? = null,
    val hotspotId: String? = null,
    val trafficBadge: String? = null,
    val roadConditionBadge: String? = null,
    val turnBadge: String? = null
)

private data class OsmThemeColors(
    val primaryArgb: Int,
    val secondaryArgb: Int,
    val tertiaryArgb: Int,
    val errorArgb: Int
)

@Composable
fun LiveMapScreen(
    liveTelemetry: LiveTelemetryState,
    hazardsState: CloudFeedState<List<MunicipalHazardRecord>>,
    webRoadOverlay: WebRoadOverlayState,
    routeSafety: RouteSafetyAssessment? = null,
    vehicleProfile: VehicleProfile,
    analysisState: AnalysisUiState,
    focusedDeepLink: AppDeepLinkTarget?,
    onRefreshLiveLocation: (Boolean) -> Unit,
    onRefreshWebRoadOverlay: (Double, Double) -> Unit,
    onStartLiveTrip: (Boolean) -> Unit,
    onStopAndAnalyzeTrip: () -> Unit,
    onReportQuickHazard: (Double, Double, String, QuickHazardPreset) -> Unit = { _, _, _, _ -> },
    onStatusFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current

    val hazards = (hazardsState as? CloudFeedState.Success)?.data.orEmpty()

    var showLayersSheet by remember { mutableStateOf(false) }
    var showCorridorSheet by remember { mutableStateOf(false) }
    var isInspectorExpanded by remember { mutableStateOf(false) }

    fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
    var mapStyle by remember { mutableStateOf(OsmMapStyle.ADAPTIVE) }
    var trafficEnabled by remember { mutableStateOf(true) }
    var showRoadConditions by remember { mutableStateOf(true) }
    var showSharpTurns by remember { mutableStateOf(true) }
    var showDemoOverlay by remember { mutableStateOf(false) }
    var selectedCorridorId by remember { mutableStateOf<String?>(null) }
    var courseUpEnabled by remember { mutableStateOf(false) }
    var showQuickReportTray by remember { mutableStateOf(false) }

    var focusCenterLat by remember { mutableDoubleStateOf(focusedDeepLink?.lat ?: liveTelemetry.currentLat) }
    var focusCenterLng by remember { mutableDoubleStateOf(focusedDeepLink?.lng ?: liveTelemetry.currentLng) }

    val initialLat = focusedDeepLink?.lat ?: liveTelemetry.currentLat
    val initialLng = focusedDeepLink?.lng ?: liveTelemetry.currentLng
    val initialZoom = if (focusedDeepLink?.lat != null) 16.0 else 14.0

    val mapView = remember(context) {
        OsmMapHelper.ensureInitialized(context)
        MapView(context).apply {
            setTileSource(OsmMapHelper.tileSourceFor(OsmMapStyle.ADAPTIVE))
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            controller.setZoom(initialZoom)
            controller.setCenter(GeoPoint(initialLat, initialLng))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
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

    var initialWebScanDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!initialWebScanDone) {
            initialWebScanDone = true
            onRefreshWebRoadOverlay(focusCenterLat, focusCenterLng)
        }
    }

    fun moveCameraSafely(
        lat: Double,
        lng: Double,
        zoom: Float
    ) {
        mapView.controller.animateTo(GeoPoint(lat, lng), zoom.toDouble(), 550L)
    }

    var centeredFirstLiveFix by remember { mutableStateOf(false) }
    LaunchedEffect(liveTelemetry.hasGpsFix) {
        if (liveTelemetry.hasGpsFix && !centeredFirstLiveFix && focusedDeepLink == null && !showDemoOverlay && selectedCorridorId == null) {
            centeredFirstLiveFix = true
            focusCenterLat = liveTelemetry.currentLat
            focusCenterLng = liveTelemetry.currentLng
            onRefreshWebRoadOverlay(liveTelemetry.currentLat, liveTelemetry.currentLng)
            moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 15.5f)
        }
    }

    LaunchedEffect(focusedDeepLink) {
        val target = focusedDeepLink ?: return@LaunchedEffect
        if (target.lat != null && target.lng != null) {
            focusCenterLat = target.lat
            focusCenterLng = target.lng
            selectedPin = MapPinSelection(
                title = target.label ?: "Linked Hotspot",
                subtitle = target.hotspotId?.let { "App Link · $it" } ?: "Deep-linked coordinate",
                lat = target.lat,
                lng = target.lng,
                priorityBadge = target.priorityFilter,
                hotspotId = target.hotspotId
            )
            onRefreshWebRoadOverlay(target.lat, target.lng)
            moveCameraSafely(target.lat, target.lng, 16f)
        }
    }

    val isAnalyzing = analysisState is AnalysisUiState.Analyzing
    val activeCorridor = remember(selectedCorridorId) {
        CORRIDOR_FOCUS_PRESETS.firstOrNull { it.id == selectedCorridorId }
    }
    val activeSelection = selectedPin ?: MapPinSelection(
        title = activeCorridor?.label
            ?: if (liveTelemetry.hasGpsFix) "Live Vehicle Position" else "${vehicleProfile.city} Live Map",
        subtitle = String.format(
            Locale.US,
            "%.0f km/h · %.2f km · %s",
            liveTelemetry.speedKmh,
            liveTelemetry.distanceKm,
            webRoadOverlay.weatherGrip.gripCondition
        ),
        lat = focusCenterLat,
        lng = focusCenterLng,
        trafficBadge = activeCorridor?.trafficSummary ?: if (trafficEnabled) "Live Traffic Active" else "Traffic Hidden",
        roadConditionBadge = activeCorridor?.roadSummary ?: webRoadOverlay.weatherGrip.gripCondition
    )

    val demoPreset = remember(vehicleProfile) { JaipurDemoPreset.create(vehicleProfile) }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val osmColors = OsmThemeColors(
        primaryArgb = MaterialTheme.colorScheme.primary.toArgb(),
        secondaryArgb = MaterialTheme.colorScheme.secondary.toArgb(),
        tertiaryArgb = MaterialTheme.colorScheme.tertiary.toArgb(),
        errorArgb = MaterialTheme.colorScheme.error.toArgb()
    )
    val latestWeatherGrip by rememberUpdatedState(webRoadOverlay.weatherGrip.gripCondition)
    val showMapDetails = isInspectorExpanded || selectedPin != null

    LaunchedEffect(
        courseUpEnabled,
        liveTelemetry.isRecording,
        liveTelemetry.hasGpsFix,
        liveTelemetry.currentLat,
        liveTelemetry.currentLng,
        liveTelemetry.bearingDeg
    ) {
        if (courseUpEnabled && liveTelemetry.hasGpsFix) {
            focusCenterLat = liveTelemetry.currentLat
            focusCenterLng = liveTelemetry.currentLng
            mapView.controller.animateTo(GeoPoint(liveTelemetry.currentLat, liveTelemetry.currentLng))
            if (liveTelemetry.speedKmh >= 4.0) {
                mapView.mapOrientation = -liveTelemetry.bearingDeg
            }
        } else if (!courseUpEnabled && mapView.mapOrientation != 0f) {
            mapView.mapOrientation = 0f
            mapView.invalidate()
        }
    }

    LaunchedEffect(mapStyle, isDarkTheme) {
        val targetSource = OsmMapHelper.tileSourceFor(mapStyle)
        if (mapView.tileProvider.tileSource.name() != targetSource.name()) {
            mapView.setTileSource(targetSource)
        }
        val invert = OsmMapHelper.shouldInvertTiles(mapStyle, isDarkTheme)
        mapView.overlayManager.tilesOverlay.setColorFilter(
            if (invert) TilesOverlay.INVERT_COLORS else null
        )
        mapView.invalidate()
    }

    LaunchedEffect(
        mapView,
        webRoadOverlay,
        liveTelemetry,
        hazards,
        vehicleProfile,
        focusedDeepLink,
        trafficEnabled,
        showRoadConditions,
        showSharpTurns,
        showDemoOverlay,
        demoPreset,
        osmColors
    ) {
        syncOsmMapOverlays(
            context = context,
            mapView = mapView,
            liveTelemetry = liveTelemetry,
            hazards = hazards,
            webRoadOverlay = webRoadOverlay,
            vehicleProfile = vehicleProfile,
            focusedDeepLink = focusedDeepLink,
            demoPreset = demoPreset,
            trafficEnabled = trafficEnabled,
            showRoadConditions = showRoadConditions,
            showSharpTurns = showSharpTurns,
            showDemoOverlay = showDemoOverlay,
            colors = osmColors,
            onMapTap = { lat, lng ->
                selectedPin = MapPinSelection(
                    title = "Pinned Road Spot",
                    subtitle = "Tap Navigate or Scan Road to inspect",
                    lat = lat,
                    lng = lng,
                    roadConditionBadge = latestWeatherGrip
                )
            },
            onSelectPin = { pin -> selectedPin = pin }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("osm_live_map")
        )

        // Clean Top Search / Corridor Pill + Quick Layer Filter Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = CircleShape,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .clickable { showCorridorSheet = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("corridor_search_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Explore corridors and hazards",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeCorridor?.label
                                    ?: if (liveTelemetry.hasGpsFix) "Live GPS · ${vehicleProfile.city}"
                                    else "Explore Corridors & Hazards",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.0f°C · %s · %d turns",
                                    webRoadOverlay.weatherGrip.temperatureC,
                                    webRoadOverlay.weatherGrip.gripCondition,
                                    webRoadOverlay.sharpTurns.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onRefreshWebRoadOverlay(focusCenterLat, focusCenterLng)
                            onStatusFeedback("Refreshing road curves, surface & weather grip...")
                        },
                        modifier = Modifier.testTag("scan_web_road_button")
                    ) {
                        if (webRoadOverlay.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Scan road conditions",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Concise Single-Row Quick Layer Filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_traffic_layer")
                )

                FilterChip(
                    selected = showRoadConditions,
                    onClick = { showRoadConditions = !showRoadConditions },
                    leadingIcon = {
                        Icon(Icons.Filled.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Surface") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_road_surface_layer")
                )

                FilterChip(
                    selected = showSharpTurns,
                    onClick = { showSharpTurns = !showSharpTurns },
                    leadingIcon = {
                        Icon(Icons.Filled.TurnSharpRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Turns (${webRoadOverlay.sharpTurns.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_sharp_turns_layer")
                )

                FilterChip(
                    selected = selectedCorridorId != null || showDemoOverlay,
                    onClick = { showCorridorSheet = true },
                    label = { Text(activeCorridor?.label ?: "Corridors") },
                    trailingIcon = {
                        Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_corridors_chip")
                )

                FilterChip(
                    selected = false,
                    onClick = {
                        val center = mapView.mapCenter
                        OsmMapHelper.cacheCorridorTiles(
                            context = context,
                            mapView = mapView,
                            centerLat = center.latitude,
                            centerLng = center.longitude,
                            onStatus = onStatusFeedback
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Save Offline") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("cache_offline_tiles_chip")
                )
            }
        }

        // Top-Right Floating Map Type & Layers Button
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = CircleShape,
            shadowElevation = 4.dp,
            border = BorderStroke(
                width = if (mapStyle != OsmMapStyle.ADAPTIVE) 1.5.dp else 1.dp,
                color = if (mapStyle != OsmMapStyle.ADAPTIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 128.dp, end = 12.dp)
                .testTag("map_layers_fab")
        ) {
            IconButton(
                onClick = { showLayersSheet = true },
                modifier = Modifier.testTag("open_map_layers_chip")
            ) {
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = "Map style and layers (${mapStyle.title})",
                    tint = if (mapStyle != OsmMapStyle.ADAPTIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Bottom Floating GPS Recenter FAB + Compact Collapsible Inspector Card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            AnimatedVisibility(visible = showQuickReportTray) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "1-Tap Hazard Report at Current Pin",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickHazardPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        showQuickReportTray = false
                                        val reportLat = if (liveTelemetry.hasGpsFix) liveTelemetry.currentLat else mapView.mapCenter.latitude
                                        val reportLng = if (liveTelemetry.hasGpsFix) liveTelemetry.currentLng else mapView.mapCenter.longitude
                                        onReportQuickHazard(reportLat, reportLng, vehicleProfile.corridor, preset)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(preset.shortLabel) },
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("quick_report_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingActionButton(
                    onClick = { showQuickReportTray = !showQuickReportTray },
                    containerColor = if (showQuickReportTray) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (showQuickReportTray) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.testTag("quick_hazard_report_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReportProblem,
                        contentDescription = "Quick report road hazard"
                    )
                }

                FloatingActionButton(
                    onClick = {
                        val next = !courseUpEnabled
                        courseUpEnabled = next
                        onStatusFeedback(if (next) "Course-Up heading rotation enabled." else "North-Up map orientation restored.")
                    },
                    containerColor = if (courseUpEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    contentColor = if (courseUpEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("course_up_map_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Explore,
                        contentDescription = "Toggle Course-Up heading follow"
                    )
                }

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
                            selectedCorridorId = null
                            selectedPin = null
                            isInspectorExpanded = false
                            focusCenterLat = liveTelemetry.currentLat
                            focusCenterLng = liveTelemetry.currentLng
                            onRefreshWebRoadOverlay(liveTelemetry.currentLat, liveTelemetry.currentLng)
                            moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 16f)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = if (hasLocationPermission && liveTelemetry.hasGpsFix) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("recenter_map_fab")
                ) {
                    Icon(
                        imageVector = if (hasLocationPermission && liveTelemetry.hasGpsFix) {
                            Icons.Filled.MyLocation
                        } else {
                            Icons.Filled.GpsFixed
                        },
                        contentDescription = "Recenter on live GPS location"
                    )
                }
            }

            val mapPulse by rememberInfiniteTransition(label = "MapPulse").animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(if (liveTelemetry.isRecording) 600 else 1300),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "MapPulseAlpha"
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { isInspectorExpanded = !isInspectorExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .alpha(if (liveTelemetry.isRecording || liveTelemetry.hasGpsFix) mapPulse else 1f)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            liveTelemetry.isRecording -> MaterialTheme.colorScheme.error
                                            selectedPin != null -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeSelection.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeSelection.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (!activeSelection.priorityBadge.isNullOrBlank()) {
                            PriorityBadge(priority = activeSelection.priorityBadge)
                        }

                        if (selectedPin != null) {
                            IconButton(
                                onClick = {
                                    selectedPin = null
                                    isInspectorExpanded = false
                                },
                                modifier = Modifier.testTag("clear_map_pin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear selected pin",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { isInspectorExpanded = !isInspectorExpanded },
                                modifier = Modifier.testTag("toggle_map_details_button")
                            ) {
                                Icon(
                                    imageVector = if (isInspectorExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isInspectorExpanded) "Hide map details" else "Show map details",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showMapDetails) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeSelection.trafficBadge?.let { badge ->
                                    MapDetailBadge(
                                        text = badge,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                activeSelection.roadConditionBadge?.let { badge ->
                                    MapDetailBadge(
                                        text = badge,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                activeSelection.turnBadge?.let { badge ->
                                    MapDetailBadge(
                                        text = badge,
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                routeSafety?.let { safety ->
                                    MapDetailBadge(
                                        text = "${safety.tier.label} (${safety.safetyScore}/100)",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (safety.trafficOptimizationCount > 0) {
                                        MapDetailBadge(
                                            text = "${safety.trafficOptimizationCount} Traffic Opt. Spot(s)",
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                            routeSafety?.optimizationSpots?.firstOrNull()?.let { optSpot ->
                                Text(
                                    text = "Traffic Opt. (${optSpot.agency}): ${optSpot.locationLabel} — ${optSpot.recommendedTrafficFix}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.4f, %.4f", activeSelection.lat, activeSelection.lng),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                            onStatusFeedback("Location link copied.")
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("copy_app_link_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Link", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (liveTelemetry.isRecording) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("map_live_trip_button")
                        ) {
                            Icon(
                                imageVector = if (liveTelemetry.isRecording) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (liveTelemetry.isRecording) "Stop & Analyze" else "Record Route",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                AppLinks.openExternalGoogleMaps(
                                    context = context,
                                    lat = activeSelection.lat,
                                    lng = activeSelection.lng,
                                    label = activeSelection.title
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_external_gmaps_button")
                        ) {
                            Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Navigate", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    if (showLayersSheet) {
        MapLayersSheet(
            mapStyle = mapStyle,
            trafficEnabled = trafficEnabled,
            showRoadConditions = showRoadConditions,
            showSharpTurns = showSharpTurns,
            showDemoOverlay = showDemoOverlay,
            onSelectMapStyle = { selectedStyle ->
                mapStyle = selectedStyle
            },
            onToggleTraffic = { trafficEnabled = it },
            onToggleRoadConditions = { showRoadConditions = it },
            onToggleSharpTurns = { showSharpTurns = it },
            onToggleDemoOverlay = { showDemoOverlay = it },
            onDismiss = { showLayersSheet = false }
        )
    }

    if (showCorridorSheet) {
        CorridorPickerSheet(
            selectedCorridorId = selectedCorridorId,
            showDemoOverlay = showDemoOverlay,
            hazards = hazards,
            onSelectCorridor = { preset ->
                selectedCorridorId = preset.id
                focusCenterLat = preset.lat
                focusCenterLng = preset.lng
                selectedPin = MapPinSelection(
                    title = preset.label,
                    subtitle = "Calibrated Corridor Profile",
                    lat = preset.lat,
                    lng = preset.lng,
                    trafficBadge = preset.trafficSummary,
                    roadConditionBadge = preset.roadSummary,
                    turnBadge = if (preset.roadSummary.contains("Hairpin") || preset.roadSummary.contains("Bend")) {
                        "Sharp Turn Blackspot"
                    } else null
                )
                onRefreshWebRoadOverlay(preset.lat, preset.lng)
                moveCameraSafely(preset.lat, preset.lng, preset.zoom)
            },
            onToggleDemoOverlay = { enabled ->
                showDemoOverlay = enabled
                if (enabled) {
                    val p = demoPreset.telemetryEvents.first()
                    focusCenterLat = p.lat
                    focusCenterLng = p.lng
                    moveCameraSafely(p.lat, p.lng, 13.5f)
                }
            },
            onSelectHazard = { hazard ->
                selectedCorridorId = null
                focusCenterLat = hazard.lat
                focusCenterLng = hazard.lng
                selectedPin = MapPinSelection(
                    title = hazard.locationLabel,
                    subtitle = "${hazard.detectedDefectType} · ${hazard.jurisdictionAgency}",
                    lat = hazard.lat,
                    lng = hazard.lng,
                    priorityBadge = hazard.riskPriority,
                    hotspotId = hazard.hotspotId,
                    roadConditionBadge = hazard.detectedDefectType
                )
                onRefreshWebRoadOverlay(hazard.lat, hazard.lng)
                moveCameraSafely(hazard.lat, hazard.lng, 16f)
            },
            onDismiss = { showCorridorSheet = false }
        )
    }
}

private fun syncOsmMapOverlays(
    context: Context,
    mapView: MapView,
    liveTelemetry: LiveTelemetryState,
    hazards: List<MunicipalHazardRecord>,
    webRoadOverlay: WebRoadOverlayState,
    routeSafety: RouteSafetyAssessment? = null,
    vehicleProfile: VehicleProfile,
    focusedDeepLink: AppDeepLinkTarget?,
    demoPreset: com.example.data.model.TripTelemetryPayload,
    trafficEnabled: Boolean,
    showRoadConditions: Boolean,
    showSharpTurns: Boolean,
    showDemoOverlay: Boolean,
    colors: OsmThemeColors,
    onMapTap: (Double, Double) -> Unit,
    onSelectPin: (MapPinSelection) -> Unit
) {
    val overlays = mapView.overlays
    overlays.clear()

    // Base tap receiver added first so markers and polylines above it intercept clicks first.
    overlays.add(
        MapEventsOverlay(
            object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    onMapTap(p.latitude, p.longitude)
                    return true
                }

                override fun longPressHelper(p: GeoPoint): Boolean = false
            }
        )
    )

    // Road Surface + Traffic Corridors
    webRoadOverlay.segments.forEach { seg ->
        if (seg.points.size >= 2) {
            val polyPoints = seg.points.map { GeoPoint(it.lat, it.lng) }
            val mid = seg.points[seg.points.size / 2]
            val selection = MapPinSelection(
                title = seg.roadName,
                subtitle = "${seg.surfaceMaterial} · ${seg.sourceTag}",
                lat = mid.lat,
                lng = mid.lng,
                trafficBadge = "${seg.trafficLevel.label} · ${seg.avgSpeedKmh} km/h",
                roadConditionBadge = seg.surfaceCondition.label,
                turnBadge = if (seg.hasSharpTurns) "Sharp Curves Present" else null
            )

            if (showRoadConditions) {
                val surfaceColor = when (seg.surfaceCondition) {
                    RoadSurfaceCondition.SMOOTH_PAVED -> Color(colors.primaryArgb).copy(alpha = 0.65f).toArgb()
                    RoadSurfaceCondition.WORN_PATCHED -> Color(colors.secondaryArgb).copy(alpha = 0.72f).toArgb()
                    RoadSurfaceCondition.ROUGH_POTHOLED,
                    RoadSurfaceCondition.WATERLOGGED_SLICK,
                    RoadSurfaceCondition.STEEP_GHAT_GRADE -> Color(colors.errorArgb).copy(alpha = 0.72f).toArgb()
                }
                overlays.add(
                    buildClickablePolyline(
                        mapView = mapView,
                        points = polyPoints,
                        colorInt = surfaceColor,
                        strokeWidth = 16f
                    ) {
                        onSelectPin(selection)
                    }
                )
            }

            if (trafficEnabled) {
                val trafficColor = when (seg.trafficLevel) {
                    TrafficLevel.FREE_FLOW -> 0xFF10B981.toInt()
                    TrafficLevel.MODERATE -> 0xFFF59E0B.toInt()
                    TrafficLevel.HEAVY_CONGESTION -> 0xFFF97316.toInt()
                    TrafficLevel.GRIDLOCK -> 0xFFEF4444.toInt()
                }
                overlays.add(
                    buildClickablePolyline(
                        mapView = mapView,
                        points = polyPoints,
                        colorInt = trafficColor,
                        strokeWidth = 8f
                    ) {
                        onSelectPin(selection)
                    }
                )
            }
        }
    }

    // Live Vehicle Route Polyline
    if (liveTelemetry.routeTrack.size >= 2) {
        overlays.add(
            buildClickablePolyline(
                mapView = mapView,
                points = liveTelemetry.routeTrack.map { GeoPoint(it.lat, it.lng) },
                colorInt = colors.primaryArgb,
                strokeWidth = 10f
            ) {}
        )
    }

    // Optional Jaipur Reference Corridor Polyline + Markers
    if (showDemoOverlay) {
        overlays.add(
            buildClickablePolyline(
                mapView = mapView,
                points = demoPreset.telemetryEvents.map { GeoPoint(it.lat, it.lng) },
                colorInt = colors.secondaryArgb,
                strokeWidth = 7f
            ) {}
        )
        demoPreset.telemetryEvents.forEach { evt ->
            overlays.add(
                buildPinMarker(
                    context = context,
                    mapView = mapView,
                    position = GeoPoint(evt.lat, evt.lng),
                    title = "Demo ${evt.eventId}: ${evt.areaHint}",
                    snippet = String.format(
                        Locale.US,
                        "%.0f→%.0f km/h · Z:%.1f m/s²",
                        evt.speedBeforeKmh,
                        evt.speedAfterKmh,
                        evt.verticalZMs2
                    ),
                    colorInt = 0xFFEAB308.toInt()
                ) {
                    onSelectPin(
                        MapPinSelection(
                            title = evt.areaHint,
                            subtitle = String.format(Locale.US, "Reference Corridor %s · Z:%.1f m/s²", evt.eventId, evt.verticalZMs2),
                            lat = evt.lat,
                            lng = evt.lng,
                            hotspotId = evt.eventId
                        )
                    )
                }
            )
        }
    }

    // Municipal Risk Matrix Hazard Zones + Markers
    hazards.forEach { hazard ->
        if (hazard.lat != 0.0 || hazard.lng != 0.0) {
            val pos = GeoPoint(hazard.lat, hazard.lng)
            val isP1 = hazard.riskPriority.contains("P1")
            val zoneColorInt = if (isP1) colors.errorArgb else colors.secondaryArgb
            val circle = Polygon(mapView).apply {
                points = Polygon.pointsAsCircle(pos, if (isP1) 110.0 else 75.0)
                fillPaint.color = Color(zoneColorInt).copy(alpha = if (isP1) 0.16f else 0.14f).toArgb()
                outlinePaint.color = zoneColorInt
                outlinePaint.strokeWidth = 3f
            }
            overlays.add(circle)

            val pinColor = when {
                isP1 -> 0xFFEF4444.toInt()
                hazard.riskPriority.contains("P2") -> 0xFFF97316.toInt()
                hazard.riskPriority.contains("P3") -> 0xFF0EA5E9.toInt()
                else -> 0xFF10B981.toInt()
            }
            overlays.add(
                buildPinMarker(
                    context = context,
                    mapView = mapView,
                    position = pos,
                    title = "${hazard.hotspotId}: ${hazard.locationLabel}",
                    snippet = "${hazard.detectedDefectType} (+${String.format(Locale.US, "%.1f", hazard.estimatedPm10SpikeMg)} mg PM10)",
                    colorInt = pinColor
                ) {
                    onSelectPin(
                        MapPinSelection(
                            title = hazard.locationLabel,
                            subtitle = "${hazard.detectedDefectType} · +${String.format(Locale.US, "%.1f", hazard.estimatedPm10SpikeMg)} mg PM10",
                            lat = hazard.lat,
                            lng = hazard.lng,
                            priorityBadge = hazard.riskPriority,
                            hotspotId = hazard.hotspotId,
                            roadConditionBadge = hazard.detectedDefectType
                        )
                    )
                }
            )
        }
    }

    // Sharp Turn & Hairpin Markers
    if (showSharpTurns) {
        webRoadOverlay.sharpTurns.forEach { turn ->
            val pinColor = if (turn.angleDegrees >= 90) 0xFFF97316.toInt() else 0xFFEAB308.toInt()
            overlays.add(
                buildPinMarker(
                    context = context,
                    mapView = mapView,
                    position = GeoPoint(turn.lat, turn.lng),
                    title = "${turn.angleDegrees}° ${turn.turnType.label}: ${turn.title}",
                    snippet = "Safe ≤${turn.recommendedMaxSpeedKmh} km/h · ${turn.surfaceCondition.label}",
                    colorInt = pinColor
                ) {
                    onSelectPin(
                        MapPinSelection(
                            title = turn.title,
                            subtitle = turn.hazardNote,
                            lat = turn.lat,
                            lng = turn.lng,
                            hotspotId = turn.id,
                            trafficBadge = turn.trafficLevel.label,
                            roadConditionBadge = turn.surfaceCondition.label,
                            turnBadge = "${turn.angleDegrees}° ${turn.turnType.label} · ≤${turn.recommendedMaxSpeedKmh} km/h"
                        )
                    )
                }
            )
        }
    }

    // Live Sensor Captured Events
    liveTelemetry.capturedEvents.forEach { evt ->
        overlays.add(
            buildPinMarker(
                context = context,
                mapView = mapView,
                position = GeoPoint(evt.lat, evt.lng),
                title = "${evt.eventId} · Z:${String.format(Locale.US, "%.1f", evt.verticalZMs2)} m/s²",
                snippet = evt.areaHint,
                colorInt = 0xFF06B6D4.toInt()
            ) {
                onSelectPin(
                    MapPinSelection(
                        title = evt.areaHint,
                        subtitle = String.format(
                            Locale.US,
                            "Live Event %s · Y:%+.1f Z:%.1f m/s²",
                            evt.eventId,
                            evt.longitudinalYMs2,
                            evt.verticalZMs2
                        ),
                        lat = evt.lat,
                        lng = evt.lng,
                        hotspotId = evt.eventId
                    )
                )
            }
        )
    }

    // Deep-link Target Marker
    if (focusedDeepLink?.lat != null && focusedDeepLink.lng != null) {
        overlays.add(
            buildPinMarker(
                context = context,
                mapView = mapView,
                position = GeoPoint(focusedDeepLink.lat, focusedDeepLink.lng),
                title = focusedDeepLink.label ?: "App Link Location",
                snippet = focusedDeepLink.hotspotId ?: "Opened via EcoTread App Link",
                colorInt = colors.tertiaryArgb
            ) {
                onSelectPin(
                    MapPinSelection(
                        title = focusedDeepLink.label ?: "Linked Hotspot",
                        subtitle = focusedDeepLink.hotspotId?.let { "App Link · $it" } ?: "Deep-linked coordinate",
                        lat = focusedDeepLink.lat,
                        lng = focusedDeepLink.lng,
                        priorityBadge = focusedDeepLink.priorityFilter,
                        hotspotId = focusedDeepLink.hotspotId
                    )
                )
            }
        )
    }

    // Active Vehicle Marker
    overlays.add(
        buildPinMarker(
            context = context,
            mapView = mapView,
            position = GeoPoint(liveTelemetry.currentLat, liveTelemetry.currentLng),
            title = if (liveTelemetry.hasGpsFix) vehicleProfile.vehicleClass else "${vehicleProfile.vehicleClass} (Standby)",
            snippet = String.format(
                Locale.US,
                "%.0f km/h · %.2f km · %s",
                liveTelemetry.speedKmh,
                liveTelemetry.distanceKm,
                vehicleProfile.powertrain.displayLabel
            ),
            colorInt = if (liveTelemetry.isRecording) colors.errorArgb else colors.primaryArgb,
            sizeDp = 22
        ) {
            onSelectPin(
                MapPinSelection(
                    title = vehicleProfile.vehicleClass,
                    subtitle = String.format(
                        Locale.US,
                        "%.0f km/h · %.2f km · %s",
                        liveTelemetry.speedKmh,
                        liveTelemetry.distanceKm,
                        vehicleProfile.powertrain.displayLabel
                    ),
                    lat = liveTelemetry.currentLat,
                    lng = liveTelemetry.currentLng,
                    roadConditionBadge = webRoadOverlay.weatherGrip.gripCondition
                )
            )
        }
    )

    mapView.invalidate()
}

private fun buildClickablePolyline(
    mapView: MapView,
    points: List<GeoPoint>,
    colorInt: Int,
    strokeWidth: Float,
    onClick: () -> Unit
): Polyline = Polyline(mapView).apply {
    setPoints(points)
    outlinePaint.color = colorInt
    outlinePaint.strokeWidth = strokeWidth
    outlinePaint.strokeCap = Paint.Cap.ROUND
    setOnClickListener { _, _, _ ->
        onClick()
        true
    }
}

private fun buildPinMarker(
    context: Context,
    mapView: MapView,
    position: GeoPoint,
    title: String,
    snippet: String,
    colorInt: Int,
    sizeDp: Int = 18,
    onClick: () -> Unit
): Marker = Marker(mapView).apply {
    this.position = position
    this.title = title
    this.snippet = snippet
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    icon = OsmMapHelper.createPinDrawable(
        context = context,
        fillColorInt = colorInt,
        strokeColorInt = AndroidColor.WHITE,
        sizeDp = sizeDp
    )
    setOnMarkerClickListener { marker, _ ->
        onClick()
        marker.showInfoWindow()
        true
    }
}

@Composable
private fun MapDetailBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
