package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MunicipalHazardRecord
import com.example.navigation.MapsKeyStatus
import com.example.navigation.MapsSetupHelper

data class CorridorFocusPreset(
    val id: String,
    val label: String,
    val lat: Double,
    val lng: Double,
    val zoom: Float,
    val trafficSummary: String,
    val roadSummary: String
)

val CORRIDOR_FOCUS_PRESETS = listOf(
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

const val DARK_MAP_STYLE_JSON = """
[
  {"elementType":"geometry","stylers":[{"color":"#161d26"}]},
  {"elementType":"labels.text.fill","stylers":[{"color":"#94a3b8"}]},
  {"elementType":"labels.text.stroke","stylers":[{"color":"#0b1016"}]},
  {"featureType":"administrative.locality","elementType":"labels.text.fill","stylers":[{"color":"#e2e8f0"}]},
  {"featureType":"poi","elementType":"labels.text.fill","stylers":[{"color":"#64748b"}]},
  {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#11241f"}]},
  {"featureType":"road","elementType":"geometry","stylers":[{"color":"#243040"}]},
  {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#111720"}]},
  {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#334155"}]},
  {"featureType":"road.highway","elementType":"geometry.stroke","stylers":[{"color":"#1e293b"}]},
  {"featureType":"transit","elementType":"geometry","stylers":[{"color":"#1e293b"}]},
  {"featureType":"water","elementType":"geometry","stylers":[{"color":"#0a1929"}]}
]
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorridorPickerSheet(
    selectedCorridorId: String?,
    showDemoOverlay: Boolean,
    hazards: List<MunicipalHazardRecord>,
    onSelectCorridor: (CorridorFocusPreset) -> Unit,
    onToggleDemoOverlay: (Boolean) -> Unit,
    onSelectHazard: (MunicipalHazardRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeHazards = hazards.filter { it.lat != 0.0 || it.lng != 0.0 }.take(5)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Corridors & Road Hotspots",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Jump directly to calibrated Indian ghat/highway corridors or logged municipal hazards.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { onToggleDemoOverlay(!showDemoOverlay) }
                    .testTag("sheet_corridor_demo_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = if (showDemoOverlay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jaipur Reference Telemetry Path",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Overlay sample braking & jolt markers across Jaipur",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showDemoOverlay,
                        onCheckedChange = onToggleDemoOverlay
                    )
                }
            }

            Text(
                text = "Famous Driving Corridors",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CORRIDOR_FOCUS_PRESETS.forEach { preset ->
                val isSelected = selectedCorridorId == preset.id
                Surface(
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clickable {
                            onSelectCorridor(preset)
                            onDismiss()
                        }
                        .testTag("corridor_option_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Route,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${preset.trafficSummary} · ${preset.roadSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (activeHazards.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Logged Road Hazards (${activeHazards.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                activeHazards.forEach { hazard ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable {
                                onSelectHazard(hazard)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hazard.locationLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${hazard.detectedDefectType} · ${hazard.jurisdictionAgency}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PriorityBadge(priority = hazard.riskPriority)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapsSetupSheet(
    mapsKeyStatus: MapsKeyStatus,
    effectiveMapsKey: String,
    packageName: String,
    appSha1: String,
    forceTryGoogleMap: Boolean,
    onCopySha1: () -> Unit,
    onOpenSdkLibrary: () -> Unit,
    onOpenCredentials: () -> Unit,
    onToggleForceGoogleMap: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val headline = when (mapsKeyStatus) {
        MapsKeyStatus.INVALID_TOKEN_FORMAT -> {
            val prefix = effectiveMapsKey.trim().take(4)
            "Google Cloud 'AIza...' Key Required (Found '$prefix...')"
        }
        MapsKeyStatus.MISSING_OR_PLACEHOLDER -> "Google Maps SDK Key Needed"
        MapsKeyStatus.VALID_FORMAT -> "Google Maps Tile Authorization Check"
    }
    val guidance = when (mapsKeyStatus) {
        MapsKeyStatus.INVALID_TOKEN_FORMAT ->
            "Google Maps Android SDK requires an 'AIza...' key from Google Cloud project ${MapsSetupHelper.GOOGLE_CLOUD_PROJECT_ID}. Add it under MAPS_API_KEY in AI Studio Secrets for Satellite, Street & Traffic tiles inside EcoTread."
        MapsKeyStatus.MISSING_OR_PLACEHOLDER ->
            "Add a Google Cloud 'AIza...' key with Maps SDK for Android enabled under MAPS_API_KEY in AI Studio Secrets for live Google Maps tiles."
        MapsKeyStatus.VALID_FORMAT ->
            "Make sure 'Maps SDK for Android' is enabled in Google Cloud Console and authorize this app's SHA-1 if key restrictions are enabled."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = guidance,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Package: $packageName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SHA-1: $appSha1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = onCopySha1,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("copy_sha1_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy Package & SHA-1")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSdkLibrary,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("enable_maps_sdk_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enable SDK")
                }
                OutlinedButton(
                    onClick = onOpenCredentials,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("get_aiza_key_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Get Key")
                }
            }

            if (mapsKeyStatus != MapsKeyStatus.VALID_FORMAT) {
                OutlinedButton(
                    onClick = {
                        onToggleForceGoogleMap()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("toggle_force_google_map")
                ) {
                    Text(if (forceTryGoogleMap) "Use Offline Radar Canvas" else "Try Mounting Google Map Anyway")
                }
            }
        }
    }
}
