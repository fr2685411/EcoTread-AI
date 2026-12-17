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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.maps.android.compose.MapType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersSheet(
    mapType: MapType,
    trafficEnabled: Boolean,
    buildingsEnabled: Boolean,
    indoorEnabled: Boolean,
    is3dTiltEnabled: Boolean,
    showRoadConditions: Boolean,
    showSharpTurns: Boolean,
    showDemoOverlay: Boolean,
    onSelectMapType: (MapType) -> Unit,
    onToggleTraffic: (Boolean) -> Unit,
    onToggleBuildings: (Boolean) -> Unit,
    onToggleIndoor: (Boolean) -> Unit,
    onToggle3dTilt: (Boolean) -> Unit,
    onToggleRoadConditions: (Boolean) -> Unit,
    onToggleSharpTurns: (Boolean) -> Unit,
    onToggleDemoOverlay: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Google Maps Type & Layers",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Map Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MapTypeOptionCard(
                    title = "Default",
                    subtitle = "Street & Roads",
                    icon = Icons.Filled.Map,
                    selected = mapType == MapType.NORMAL,
                    onClick = { onSelectMapType(MapType.NORMAL) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_normal")
                )
                MapTypeOptionCard(
                    title = "Satellite",
                    subtitle = "Aerial Imagery",
                    icon = Icons.Filled.SatelliteAlt,
                    selected = mapType == MapType.SATELLITE,
                    onClick = { onSelectMapType(MapType.SATELLITE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_satellite")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MapTypeOptionCard(
                    title = "Hybrid",
                    subtitle = "Satellite + Labels",
                    icon = Icons.Filled.Layers,
                    selected = mapType == MapType.HYBRID,
                    onClick = { onSelectMapType(MapType.HYBRID) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_hybrid")
                )
                MapTypeOptionCard(
                    title = "Terrain",
                    subtitle = "Elevation & Ghats",
                    icon = Icons.Filled.Terrain,
                    selected = mapType == MapType.TERRAIN,
                    onClick = { onSelectMapType(MapType.TERRAIN) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_terrain")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Google Maps Details",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LayerToggleRow(
                icon = Icons.Filled.Traffic,
                title = "Live Google Traffic",
                subtitle = "Real-time congestion & corridor speed flow",
                checked = trafficEnabled,
                onCheckedChange = onToggleTraffic,
                testTag = "sheet_toggle_traffic"
            )
            LayerToggleRow(
                icon = Icons.Filled.Apartment,
                title = "3D Buildings",
                subtitle = "Extruded building footprints when zoomed in",
                checked = buildingsEnabled,
                onCheckedChange = onToggleBuildings,
                testTag = "sheet_toggle_buildings"
            )
            LayerToggleRow(
                icon = Icons.Filled.Domain,
                title = "Indoor Maps",
                subtitle = "Multi-level terminal & hub floor plans",
                checked = indoorEnabled,
                onCheckedChange = onToggleIndoor,
                testTag = "sheet_toggle_indoor"
            )
            LayerToggleRow(
                icon = Icons.Filled.DirectionsCar,
                title = "3D Drive Perspective",
                subtitle = "45° navigation camera tilt angle",
                checked = is3dTiltEnabled,
                onCheckedChange = onToggle3dTilt,
                testTag = "sheet_toggle_3d_tilt"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Road Intelligence Overlays",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LayerToggleRow(
                icon = Icons.Filled.Route,
                title = "Road Surface Condition",
                subtitle = "Smooth vs patched asphalt, potholes & grip",
                checked = showRoadConditions,
                onCheckedChange = onToggleRoadConditions,
                testTag = "sheet_toggle_road_surface"
            )
            LayerToggleRow(
                icon = Icons.Filled.TurnSharpRight,
                title = "Sharp Turn & Hairpin Alerts",
                subtitle = "Curve angle & safe braking advisory markers",
                checked = showSharpTurns,
                onCheckedChange = onToggleSharpTurns,
                testTag = "sheet_toggle_sharp_turns"
            )
            LayerToggleRow(
                icon = Icons.Filled.Science,
                title = "Jaipur Corridor Telemetry",
                subtitle = "Reference braking & vertical jolt replay path",
                checked = showDemoOverlay,
                onCheckedChange = onToggleDemoOverlay,
                testTag = "sheet_toggle_demo_overlay"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Map Color Legend",
                style = MaterialTheme.typography.labelLarge,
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendRow(
                        label = "Traffic Flow",
                        summary = "Green = Free flow · Amber = Moderate · Red = Heavy/Gridlock"
                    )
                    LegendRow(
                        label = "Road Surface",
                        summary = "Primary = Smooth · Secondary = Patched · Red = Potholes/Ghat"
                    )
                    LegendRow(
                        label = "Pins & Zones",
                        summary = "Red/Orange circles = P1/P2 defects · Amber pins = Sharp turns"
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun LegendRow(label: String, summary: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MapTypeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LayerToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
