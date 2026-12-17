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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.MapLayersSheet
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SpatialRadarFallbackCanvas
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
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

private data class CorridorFocusPreset(
    val id: String,
    val label: String,
    val lat: Double,
    val lng: Double,
    val zoom: Float,
    val trafficSummary: String,
    val roadSummary: String
)

private val CORRIDOR_FOCUS_PRESETS = listOf(
    CorridorFocusPreset(
        id = "nahargarh",
        label = "Nahargarh Hairpins",
        lat = 26.9409,
        lng = 75.8165,
        zoom = 15f,
        trafficSummary = "Moderate Hill Climb · 22 km/h",
        roadSummary = "Steep Ghat 1:10 · 132° Hairpin Bends"
    ),
    CorridorFocusPreset(
        id = "jaipur_hub",
        label = "Jaipur Tonk / NH-48",
        lat = 26.8780,
        lng = 75.7985,
        zoom = 13.5f,
        trafficSummary = "Heavy / Gridlock · 15–21 km/h",
        roadSummary = "Patched Asphalt + Bhankrota Blackspot"
    ),
    CorridorFocusPreset(
        id = "khandala",
        label = "Khandala Bor Ghat",
        lat = 18.7615,
        lng = 73.3724,
        zoom = 14.2f,
        trafficSummary = "Moderate Freight · 34 km/h",
        roadSummary = "118° Reverse Bend · Wet/Mist Risk"
    ),
    CorridorFocusPreset(
        id = "kalhatty",
        label = "Kalhatty 36-Bend",
        lat = 11.4840,
        lng = 76.6780,
        zoom = 14.2f,
        trafficSummary = "Controlled Hill Flow · 19 km/h",
        roadSummary = "Steep 1:8 Grade · 148° Hairpin #18"
    ),
    CorridorFocusPreset(
        id = "nandi",
        label = "Nandi Hills Loops",
        lat = 13.3735,
        lng = 77.6852,
        zoom = 14.5f,
        trafficSummary = "Heavy Queue · 20 km/h",
        roadSummary = "Paved Hairpins · Fog / Speed-Breakers"
    )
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
    var authBannerDismissed by remember { mutableStateOf(false) }
    var forceTryGoogleMap by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }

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

    // Initial live OSM road + sharp-turn + weather-grip scan around current center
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
    val activeSelection = selectedPin ?: MapPinSelection(
        title = if (liveTelemetry.hasGpsFix) "Live Vehicle Position" else "Live Road & Traffic HUD (${vehicleProfile.city})",
        subtitle = String.format(
            Locale.US,
            "%.1f km/h · %.2f km · %d turns · %s",
            liveTelemetry.speedKmh,
            liveTelemetry.distanceKm,
            webRoadOverlay.sharpTurns.size,
            webRoadOverlay.weatherGrip.gripCondition
        ),
        lat = focusCenterLat,
        lng = focusCenterLng,
        trafficBadge = "Live Traffic Active",
        roadConditionBadge = webRoadOverlay.weatherGrip.gripCondition
    )

    val demoPreset = remember(vehicleProfile) { JaipurDemoPreset.create(vehicleProfile) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (renderGoogleMap) {
            GoogleMap(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("google_live_map"),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = hasLocationPermission,
                    mapType = mapType,
                    isTrafficEnabled = trafficEnabled,
                    isBuildingEnabled = buildingsEnabled,
                    isIndoorEnabled = indoorEnabled
                ),
                uiSettings = MapUiSettings(
                    myLocationButtonEnabled = false,
                    zoomControlsEnabled = true,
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
                        title = "Pinned Road Coordinate",
                        subtitle = "Tap Scan Web, Share Link, or Turn-by-Turn",
                        lat = latLng.latitude,
                        lng = latLng.longitude,
                        roadConditionBadge = webRoadOverlay.weatherGrip.gripCondition
                    )
                }
            ) {
                // Web + OSM Dual-Layer Corridors: Outer Ribbon = Road Surface Condition, Inner Core = Traffic State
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

                // Sharp Turn & Hairpin Warning Markers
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
                            snippet = "Safe ≤${turn.recommendedMaxSpeedKmh} km/h · ${turn.surfaceCondition.label} · ${turn.trafficLevel.label}",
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

                // Deep-link target marker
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

        // Top Floating HUD Strip & Map Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val showSetupBanner = (mapsKeyStatus != MapsKeyStatus.VALID_FORMAT || mapAuthTimedOut) && !authBannerDismissed
            if (showSetupBanner) {
                val headline = when {
                    mapsKeyStatus == MapsKeyStatus.INVALID_TOKEN_FORMAT -> {
                        val prefix = effectiveMapsKey.trim().take(4)
                        "Google Cloud 'AIza...' Key Required (Found '$prefix...')"
                    }
                    mapsKeyStatus == MapsKeyStatus.MISSING_OR_PLACEHOLDER -> "Google Maps SDK Key Needed"
                    mapAuthTimedOut -> "Google Maps Tile Authorization Delayed"
                    else -> "Google Maps SDK Setup"
                }
                val guidance = when (mapsKeyStatus) {
                    MapsKeyStatus.INVALID_TOKEN_FORMAT ->
                        "Google Maps Android SDK requires an 'AIza...' key from Google Cloud project ${MapsSetupHelper.GOOGLE_CLOUD_PROJECT_ID}, not an 'AQ.' token. Add it under MAPS_API_KEY in AI Studio Secrets for Satellite, Street & Traffic tiles inside EcoTread."
                    MapsKeyStatus.MISSING_OR_PLACEHOLDER ->
                        "Add a Google Cloud 'AIza...' key with Maps SDK for Android enabled under MAPS_API_KEY in AI Studio Secrets for live Satellite & Street tiles."
                    MapsKeyStatus.VALID_FORMAT ->
                        "Enable 'Maps SDK for Android' in Google Cloud Console and authorize this app's SHA-1 if key restrictions are enabled."
                }
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = headline,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            IconButton(onClick = { authBannerDismissed = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss Maps authorization notice",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        Text(
                            text = guidance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString("${context.packageName} | SHA-1: $appSha1"))
                                    onStatusFeedback("Package name and SHA-1 copied.")
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_sha1_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy SHA-1")
                            }
                            TextButton(
                                onClick = {
                                    MapsSetupHelper.openCloudConsoleUrl(
                                        context,
                                        MapsSetupHelper.MAPS_SDK_LIBRARY_URL
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enable_maps_sdk_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enable Maps SDK")
                            }
                            TextButton(
                                onClick = {
                                    MapsSetupHelper.openCloudConsoleUrl(
                                        context,
                                        MapsSetupHelper.MAPS_CREDENTIALS_URL
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("get_aiza_key_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Get AIza Key")
                            }
                            if (mapsKeyStatus != MapsKeyStatus.VALID_FORMAT) {
                                TextButton(
                                    onClick = {
                                        forceTryGoogleMap = !forceTryGoogleMap
                                        mapAuthTimedOut = false
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("toggle_force_google_map")
                                ) {
                                    Text(if (forceTryGoogleMap) "Use Radar Fallback" else "Mount GoogleMap")
                                }
                            }
                        }
                    }
                }
            }

            // Primary Layer Toggles: GPS Live · Traffic · Road Surface · Sharp Turns · Scan Web · Map Type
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
                            selectedCorridorId = null
                            focusCenterLat = liveTelemetry.currentLat
                            focusCenterLng = liveTelemetry.currentLng
                            onRefreshWebRoadOverlay(liveTelemetry.currentLat, liveTelemetry.currentLng)
                            scope.launch {
                                moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 15.5f)
                            }
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            when {
                                !hasLocationPermission -> "Grant GPS"
                                liveTelemetry.hasGpsFix -> String.format(Locale.US, "GPS · %.0f km/h", liveTelemetry.speedKmh)
                                else -> "Locating..."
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
                    label = { Text("Road Surface") },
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
                    label = { Text("Sharp Turns (${webRoadOverlay.sharpTurns.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_sharp_turns_layer")
                )

                FilterChip(
                    selected = webRoadOverlay.isLoading,
                    onClick = {
                        onRefreshWebRoadOverlay(focusCenterLat, focusCenterLng)
                        onStatusFeedback("Fetching live OSM curves, road surface & weather grip...")
                    },
                    leadingIcon = {
                        if (webRoadOverlay.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    },
                    label = { Text(if (webRoadOverlay.isLoading) "Scanning..." else "Scan Web") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scan_web_road_button")
                )

                FilterChip(
                    selected = mapType != MapType.NORMAL || showLayersSheet,
                    onClick = { showLayersSheet = true },
                    leadingIcon = {
                        Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            when (mapType) {
                                MapType.SATELLITE -> "Satellite"
                                MapType.HYBRID -> "Hybrid"
                                MapType.TERRAIN -> "Terrain"
                                else -> "Layers"
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_map_layers_chip")
                )
            }

            // Secondary Strip: Web-Gathered Indian Corridor & Sharp Turn Presets + Jaipur Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CORRIDOR_FOCUS_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = selectedCorridorId == preset.id,
                        onClick = {
                            selectedCorridorId = preset.id
                            focusCenterLat = preset.lat
                            focusCenterLng = preset.lng
                            selectedPin = MapPinSelection(
                                title = preset.label,
                                subtitle = "Web Corridor & Ghat Profile",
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
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }

                FilterChip(
                    selected = showDemoOverlay,
                    onClick = {
                        showDemoOverlay = !showDemoOverlay
                        if (showDemoOverlay) {
                            val p = demoPreset.telemetryEvents.first()
                            focusCenterLat = p.lat
                            focusCenterLng = p.lng
                            scope.launch {
                                moveCameraSafely(p.lat, p.lng, 13.5f)
                            }
                        }
                    },
                    label = { Text("Jaipur Sensors") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.height(48.dp)
                )
            }

            // Live Web Weather Grip & Surface Telemetry Strip
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "%.0f°C · %s · %s · %s",
                        webRoadOverlay.weatherGrip.temperatureC,
                        webRoadOverlay.weatherGrip.gripCondition,
                        webRoadOverlay.weatherGrip.visibilityLabel,
                        webRoadOverlay.lastSyncedLabel
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
                onClick = { showLayersSheet = true },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("map_layers_fab")
            ) {
                Icon(Icons.Filled.Layers, contentDescription = "Open map types and layers")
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
                        focusCenterLat = liveTelemetry.currentLat
                        focusCenterLng = liveTelemetry.currentLng
                        onRefreshWebRoadOverlay(liveTelemetry.currentLat, liveTelemetry.currentLng)
                        scope.launch {
                            moveCameraSafely(liveTelemetry.currentLat, liveTelemetry.currentLng, 16f)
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                text = String.format(Locale.US, "Lat %.5f · Lng %.5f", activeSelection.lat, activeSelection.lng),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!activeSelection.priorityBadge.isNullOrBlank()) {
                            PriorityBadge(priority = activeSelection.priorityBadge)
                        }
                    }

                    // Dual Status Badges: Traffic State + Road Condition + Sharp Turn Advisory
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeSelection.trafficBadge?.let { badge ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Traffic: $badge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        activeSelection.roadConditionBadge?.let { badge ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Road: $badge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        activeSelection.turnBadge?.let { badge ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Turn: $badge",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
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
                            Text("Navigate")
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
}
