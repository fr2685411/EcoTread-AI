package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.JaipurDemoPreset
import com.example.data.model.MunicipalHazardRecord
import com.example.data.model.RoadSurfaceCondition
import com.example.data.model.TrafficLevel
import com.example.data.model.VehicleProfile
import com.example.data.model.WebRoadOverlayState
import com.example.data.sensor.LiveTelemetryState
import com.example.navigation.AppDeepLinkTarget
import com.example.navigation.AppLinks
import com.example.navigation.MapsKeyStatus
import com.example.navigation.MapsSetupHelper
import com.example.ui.AnalysisUiState
import com.example.ui.CloudFeedState
import com.example.ui.components.CORRIDOR_FOCUS_PRESETS
import com.example.ui.components.CorridorPickerSheet
import com.example.ui.components.DARK_MAP_STYLE_JSON
import com.example.ui.components.MapLayersSheet
import com.example.ui.components.MapsSetupSheet
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SpatialRadarFallbackCanvas
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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

@Composable
fun LiveMapScreen(
    liveTelemetry: LiveTelemetryState,
    hazardsState: CloudFeedState<List<MunicipalHazardRecord>>,
    webRoadOverlay: WebRoadOverlayState,
    vehicleProfile: VehicleProfile,
    analysisState: AnalysisUiState,
    focusedDeepLink: AppDeepLinkTarget?,
    onRefreshLiveLocation: (Boolean) -> Unit,
    onRefreshWebRoadOverlay: (Double, Double) -> Unit,
    onStartLiveTrip: (Boolean) -> Unit,
    onStopAndAnalyzeTrip: () -> Unit,
    onStatusFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val hazards = (hazardsState as? CloudFeedState.Success)?.data.orEmpty()
    val effectiveMapsKey = remember(context) {
        MapsSetupHelper.resolveEffectiveMapsApiKey(context, BuildConfig.MAPS_API_KEY)
    }
    val mapsKeyStatus = remember(effectiveMapsKey) {
        MapsSetupHelper.assessMapsApiKey(effectiveMapsKey)
    }
    val appSha1 = remember(context) { MapsSetupHelper.getSigningSha1Fingerprint(context) }

    var mapTilesLoaded by remember { mutableStateOf(false) }
    var mapAuthTimedOut by remember { mutableStateOf(false) }
    var forceTryGoogleMap by remember { mutableStateOf(false) }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showCorridorSheet by remember { mutableStateOf(false) }
    var showMapsSetupSheet by remember { mutableStateOf(false) }
    var isInspectorExpanded by remember { mutableStateOf(false) }

    val renderGoogleMap = mapsKeyStatus == MapsKeyStatus.VALID_FORMAT || forceTryGoogleMap

    LaunchedEffect(renderGoogleMap, mapTilesLoaded) {
        if (renderGoogleMap && !mapTilesLoaded) {
            delay(6500L)
            if (!mapTilesLoaded) {
                mapAuthTimedOut = true
            }
        }
    }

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
    var buildingsEnabled by remember { mutableStateOf(true) }
    var indoorEnabled by remember { mutableStateOf(true) }
    var is3dTiltEnabled by remember { mutableStateOf(false) }
    var showRoadConditions by remember { mutableStateOf(true) }
    var showSharpTurns by remember { mutableStateOf(true) }
    var showDemoOverlay by remember { mutableStateOf(false) }
    var selectedCorridorId by remember { mutableStateOf<String?>(null) }

    var focusCenterLat by remember { mutableDoubleStateOf(focusedDeepLink?.lat ?: liveTelemetry.currentLat) }
    var focusCenterLng by remember { mutableDoubleStateOf(focusedDeepLink?.lng ?: liveTelemetry.currentLng) }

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

    var initialWebScanDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!initialWebScanDone) {
            initialWebScanDone = true
            onRefreshWebRoadOverlay(focusCenterLat, focusCenterLng)
        }
    }

    suspend fun moveCameraSafely(
        lat: Double,
        lng: Double,
        zoom: Float,
        durationMs: Int = 550,
        tiltDegrees: Float = if (is3dTiltEnabled) 45f else 0f
    ) {
        val dest = LatLng(lat, lng)
        val targetPos = CameraPosition.Builder()
            .target(dest)
            .zoom(zoom)
            .tilt(tiltDegrees)
            .build()
        if (!renderGoogleMap) {
            cameraPositionState.position = targetPos
            return
        }
        try {
            MapsInitializer.initialize(context.applicationContext)
            cameraPositionState.animate(
                CameraUpdateFactory.newCameraPosition(targetPos),
                durationMs = durationMs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cameraPositionState.position = targetPos
        }
    }

    var centeredFirstLiveFix by remember { mutableStateOf(false) }
    LaunchedEffect(liveTelemetry.hasGpsFix) {
        if (liveTelemetry.hasGpsFix && !centeredFirstLiveFix && focusedDeepLink == null && !showDemoOverlay && selectedCorridorId == null) {
            centeredFirstLiveFix = true
            focusCenterLat = liveTelemetry.currentLat
            focusCenterLng = liveTelemetry.currentLng
            onRefreshWebRoadOverlay(liveTelemetry.currentLat, liveTelemetry.currentLng)
            moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 15.5f, durationMs = 500)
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
            moveCameraSafely(target.lat, target.lng, 16f, durationMs = 600)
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
    val darkMapStyle = remember(isDarkTheme, mapType) {
        if (isDarkTheme && mapType == MapType.NORMAL) {
            runCatching { MapStyleOptions(DARK_MAP_STYLE_JSON) }.getOrNull()
        } else {
            null
        }
    }
    val showMapDetails = isInspectorExpanded || selectedPin != null

    Box(modifier = Modifier.fillMaxSize()) {
        if (renderGoogleMap) {
            GoogleMap(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("google_live_map"),
                cameraPositionState = cameraPositionState,
                contentPadding = PaddingValues(
                    top = 114.dp,
                    bottom = if (showMapDetails) 232.dp else 138.dp,
                    start = 8.dp,
                    end = 8.dp
                ),
                properties = MapProperties(
                    isMyLocationEnabled = hasLocationPermission,
                    mapType = mapType,
                    mapStyleOptions = darkMapStyle,
                    isTrafficEnabled = trafficEnabled,
                    isBuildingEnabled = buildingsEnabled,
                    isIndoorEnabled = indoorEnabled
                ),
                uiSettings = MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = false,
                    compassEnabled = true,
                    indoorLevelPickerEnabled = indoorEnabled,
                    tiltGesturesEnabled = true,
                    rotationGesturesEnabled = true,
                    scrollGesturesEnabled = true,
                    zoomGesturesEnabled = true,
                    mapToolbarEnabled = false
                ),
                onMapLoaded = {
                    mapTilesLoaded = true
                    mapAuthTimedOut = false
                },
                onMapClick = { latLng ->
                    selectedPin = MapPinSelection(
                        title = "Pinned Road Spot",
                        subtitle = "Tap Navigate or Scan Road to inspect",
                        lat = latLng.latitude,
                        lng = latLng.longitude,
                        roadConditionBadge = webRoadOverlay.weatherGrip.gripCondition
                    )
                }
            ) {
                // Road Surface + Traffic Corridors
                webRoadOverlay.segments.forEach { seg ->
                    if (seg.points.size >= 2) {
                        val polyPoints = seg.points.map { LatLng(it.lat, it.lng) }
                        val mid = seg.points[seg.points.size / 2]

                        if (showRoadConditions) {
                            val surfaceColor = when (seg.surfaceCondition) {
                                RoadSurfaceCondition.SMOOTH_PAVED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                RoadSurfaceCondition.WORN_PATCHED -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f)
                                RoadSurfaceCondition.ROUGH_POTHOLED,
                                RoadSurfaceCondition.WATERLOGGED_SLICK,
                                RoadSurfaceCondition.STEEP_GHAT_GRADE -> MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
                            }
                            Polyline(
                                points = polyPoints,
                                color = surfaceColor,
                                width = 18f,
                                clickable = true,
                                onClick = {
                                    selectedPin = MapPinSelection(
                                        title = seg.roadName,
                                        subtitle = "${seg.surfaceMaterial} · ${seg.sourceTag}",
                                        lat = mid.lat,
                                        lng = mid.lng,
                                        trafficBadge = "${seg.trafficLevel.label} · ${seg.avgSpeedKmh} km/h",
                                        roadConditionBadge = seg.surfaceCondition.label,
                                        turnBadge = if (seg.hasSharpTurns) "Sharp Curves Present" else null
                                    )
                                }
                            )
                        }

                        if (trafficEnabled) {
                            val trafficColor = when (seg.trafficLevel) {
                                TrafficLevel.FREE_FLOW -> Color(0xFF10B981)
                                TrafficLevel.MODERATE -> Color(0xFFF59E0B)
                                TrafficLevel.HEAVY_CONGESTION -> Color(0xFFF97316)
                                TrafficLevel.GRIDLOCK -> Color(0xFFEF4444)
                            }
                            Polyline(
                                points = polyPoints,
                                color = trafficColor,
                                width = 8f,
                                clickable = true,
                                onClick = {
                                    selectedPin = MapPinSelection(
                                        title = seg.roadName,
                                        subtitle = "${seg.surfaceMaterial} · ${seg.sourceTag}",
                                        lat = mid.lat,
                                        lng = mid.lng,
                                        trafficBadge = "${seg.trafficLevel.label} · ${seg.avgSpeedKmh} km/h",
                                        roadConditionBadge = seg.surfaceCondition.label,
                                        turnBadge = if (seg.hasSharpTurns) "Sharp Curves Present" else null
                                    )
                                }
                            )
                        }
                    }
                }

                // Sharp Turn & Hairpin Markers
                if (showSharpTurns) {
                    webRoadOverlay.sharpTurns.forEach { turn ->
                        val turnPos = LatLng(turn.lat, turn.lng)
                        val hue = if (turn.angleDegrees >= 90) {
                            BitmapDescriptorFactory.HUE_ORANGE
                        } else {
                            BitmapDescriptorFactory.HUE_YELLOW
                        }
                        Marker(
                            state = remember(turn.id, turn.lat, turn.lng) { MarkerState(position = turnPos) },
                            title = "${turn.angleDegrees}° ${turn.turnType.label}: ${turn.title}",
                            snippet = "Safe ≤${turn.recommendedMaxSpeedKmh} km/h · ${turn.surfaceCondition.label}",
                            icon = BitmapDescriptorFactory.defaultMarker(hue),
                            onClick = {
                                selectedPin = MapPinSelection(
                                    title = turn.title,
                                    subtitle = turn.hazardNote,
                                    lat = turn.lat,
                                    lng = turn.lng,
                                    hotspotId = turn.id,
                                    trafficBadge = turn.trafficLevel.label,
                                    roadConditionBadge = turn.surfaceCondition.label,
                                    turnBadge = "${turn.angleDegrees}° ${turn.turnType.label} · ≤${turn.recommendedMaxSpeedKmh} km/h"
                                )
                                false
                            }
                        )
                    }
                }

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
                        title = "${evt.eventId} · Z:${String.format(Locale.US, "%.1f", evt.verticalZMs2)} m/s²",
                        snippet = evt.areaHint,
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN),
                        onClick = {
                            selectedPin = MapPinSelection(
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
                            false
                        }
                    )
                }

                // Municipal Risk Matrix Hazards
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
                            snippet = "${hazard.detectedDefectType} (+${String.format(Locale.US, "%.1f", hazard.estimatedPm10SpikeMg)} mg PM10)",
                            icon = BitmapDescriptorFactory.defaultMarker(hue),
                            onClick = {
                                selectedPin = MapPinSelection(
                                    title = hazard.locationLabel,
                                    subtitle = "${hazard.detectedDefectType} · +${String.format(Locale.US, "%.1f", hazard.estimatedPm10SpikeMg)} mg PM10",
                                    lat = hazard.lat,
                                    lng = hazard.lng,
                                    priorityBadge = hazard.riskPriority,
                                    hotspotId = hazard.hotspotId,
                                    roadConditionBadge = hazard.detectedDefectType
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

                // Deep-link Target Marker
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
                            snippet = String.format(
                                Locale.US,
                                "%.0f→%.0f km/h · Z:%.1f m/s²",
                                evt.speedBeforeKmh,
                                evt.speedAfterKmh,
                                evt.verticalZMs2
                            ),
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW),
                            onClick = {
                                selectedPin = MapPinSelection(
                                    title = evt.areaHint,
                                    subtitle = String.format(Locale.US, "Reference Corridor %s · Z:%.1f m/s²", evt.eventId, evt.verticalZMs2),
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
        } else {
            SpatialRadarFallbackCanvas(
                liveTelemetry = liveTelemetry,
                hazards = hazards,
                roadSegments = webRoadOverlay.segments,
                sharpTurns = webRoadOverlay.sharpTurns,
                showTrafficLayer = trafficEnabled,
                showRoadConditionLayer = showRoadConditions,
                showSharpTurnsLayer = showSharpTurns,
                demoEvents = demoPreset.telemetryEvents,
                showDemoOverlay = showDemoOverlay,
                focusCenterLat = focusCenterLat,
                focusCenterLng = focusCenterLng,
                focusedLat = focusedDeepLink?.lat,
                focusedLng = focusedDeepLink?.lng,
                focusedLabel = focusedDeepLink?.label,
                onSelectPin = { hit ->
                    selectedPin = MapPinSelection(
                        title = hit.title,
                        subtitle = hit.subtitle,
                        lat = hit.lat,
                        lng = hit.lng,
                        priorityBadge = hit.priorityBadge,
                        hotspotId = hit.hotspotId,
                        trafficBadge = hit.trafficBadge,
                        roadConditionBadge = hit.roadConditionBadge,
                        turnBadge = hit.turnBadge
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("spatial_radar_fallback_map")
            )
        }

        // Clean Google Maps-Style Top Search / Corridor Pill + 4 Concise Filter Chips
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
                                maxLines = 1,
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

                    if (mapsKeyStatus != MapsKeyStatus.VALID_FORMAT || mapAuthTimedOut) {
                        IconButton(
                            onClick = { showMapsSetupSheet = true },
                            modifier = Modifier.testTag("open_maps_setup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Google Maps setup required",
                                tint = MaterialTheme.colorScheme.error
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
            }
        }

        // Top-Right Floating Map Type & Layers Button (Google Maps Position)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shape = CircleShape,
            shadowElevation = 4.dp,
            border = BorderStroke(
                width = if (mapType != MapType.NORMAL) 1.5.dp else 1.dp,
                color = if (mapType != MapType.NORMAL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
                    contentDescription = "Map type and layers (${mapType.name})",
                    tint = if (mapType != MapType.NORMAL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                        scope.launch {
                            moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 16f)
                        }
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

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact Tappable Header Row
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
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeSelection.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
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

                    // Expandable Pin/Road Details + Share Links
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

                    // Clean Dual Primary Controls Row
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (liveTelemetry.isRecording) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .weight(1.35f)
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
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_external_gmaps_button")
                        ) {
                            Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Navigate", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (showLayersSheet) {
        MapLayersSheet(
            mapType = mapType,
            trafficEnabled = trafficEnabled,
            buildingsEnabled = buildingsEnabled,
            indoorEnabled = indoorEnabled,
            is3dTiltEnabled = is3dTiltEnabled,
            showRoadConditions = showRoadConditions,
            showSharpTurns = showSharpTurns,
            showDemoOverlay = showDemoOverlay,
            onSelectMapType = { selectedType ->
                mapType = selectedType
                if (mapsKeyStatus != MapsKeyStatus.VALID_FORMAT) {
                    onStatusFeedback("${selectedType.name} selected — add an 'AIza...' MAPS_API_KEY in Secrets to render Google tiles.")
                }
            },
            onToggleTraffic = { trafficEnabled = it },
            onToggleBuildings = { buildingsEnabled = it },
            onToggleIndoor = { indoorEnabled = it },
            onToggle3dTilt = { enabled ->
                is3dTiltEnabled = enabled
                scope.launch {
                    val cur = cameraPositionState.position
                    moveCameraSafely(
                        lat = cur.target.latitude,
                        lng = cur.target.longitude,
                        zoom = if (cur.zoom > 0f) cur.zoom else 15f,
                        tiltDegrees = if (enabled) 45f else 0f
                    )
                }
            },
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
                scope.launch {
                    moveCameraSafely(preset.lat, preset.lng, preset.zoom)
                }
            },
            onToggleDemoOverlay = { enabled ->
                showDemoOverlay = enabled
                if (enabled) {
                    val p = demoPreset.telemetryEvents.first()
                    focusCenterLat = p.lat
                    focusCenterLng = p.lng
                    scope.launch {
                        moveCameraSafely(p.lat, p.lng, 13.5f)
                    }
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
                scope.launch {
                    moveCameraSafely(hazard.lat, hazard.lng, 16f)
                }
            },
            onDismiss = { showCorridorSheet = false }
        )
    }

    if (showMapsSetupSheet) {
        MapsSetupSheet(
            mapsKeyStatus = mapsKeyStatus,
            effectiveMapsKey = effectiveMapsKey,
            packageName = context.packageName,
            appSha1 = appSha1,
            forceTryGoogleMap = forceTryGoogleMap,
            onCopySha1 = {
                clipboard.setText(AnnotatedString("${context.packageName} | SHA-1: $appSha1"))
                onStatusFeedback("Package name and SHA-1 copied.")
            },
            onOpenSdkLibrary = {
                MapsSetupHelper.openCloudConsoleUrl(context, MapsSetupHelper.MAPS_SDK_LIBRARY_URL)
            },
            onOpenCredentials = {
                MapsSetupHelper.openCloudConsoleUrl(context, MapsSetupHelper.MAPS_CREDENTIALS_URL)
            },
            onToggleForceGoogleMap = {
                forceTryGoogleMap = !forceTryGoogleMap
                mapAuthTimedOut = false
            },
            onDismiss = { showMapsSetupSheet = false }
        )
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
