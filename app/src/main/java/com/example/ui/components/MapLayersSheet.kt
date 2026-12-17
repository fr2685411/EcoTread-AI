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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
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
import com.example.navigation.OsmMapStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLayersSheet(
    mapStyle: OsmMapStyle,
    trafficEnabled: Boolean,
    showRoadConditions: Boolean,
    showSharpTurns: Boolean,
    showDemoOverlay: Boolean,
    onSelectMapStyle: (OsmMapStyle) -> Unit,
    onToggleTraffic: (Boolean) -> Unit,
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
                text = "OpenStreetMap Type & Layers",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Tile Style (OpenStreetMap)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MapTypeOptionCard(
                    title = OsmMapStyle.ADAPTIVE.title,
                    subtitle = OsmMapStyle.ADAPTIVE.subtitle,
                    icon = Icons.Filled.AutoAwesome,
                    selected = mapStyle == OsmMapStyle.ADAPTIVE,
                    onClick = { onSelectMapStyle(OsmMapStyle.ADAPTIVE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_adaptive")
                )
                MapTypeOptionCard(
                    title = OsmMapStyle.STREET.title,
                    subtitle = OsmMapStyle.STREET.subtitle,
                    icon = Icons.Filled.Map,
                    selected = mapStyle == OsmMapStyle.STREET,
                    onClick = { onSelectMapStyle(OsmMapStyle.STREET) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_street")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MapTypeOptionCard(
                    title = OsmMapStyle.TOPO.title,
                    subtitle = OsmMapStyle.TOPO.subtitle,
                    icon = Icons.Filled.Terrain,
                    selected = mapStyle == OsmMapStyle.TOPO,
                    onClick = { onSelectMapStyle(OsmMapStyle.TOPO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_topo")
                )
                MapTypeOptionCard(
                    title = OsmMapStyle.NIGHT.title,
                    subtitle = OsmMapStyle.NIGHT.subtitle,
                    icon = Icons.Filled.DarkMode,
                    selected = mapStyle == OsmMapStyle.NIGHT,
                    onClick = { onSelectMapStyle(OsmMapStyle.NIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("map_type_night")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Road Intelligence Overlays",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LayerToggleRow(
                icon = Icons.Filled.Traffic,
                title = "Live Traffic Flow Overlay",
                subtitle = "OSM corridor congestion & speed flow lines",
                checked = trafficEnabled,
                onCheckedChange = onToggleTraffic,
                testTag = "sheet_toggle_traffic"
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
