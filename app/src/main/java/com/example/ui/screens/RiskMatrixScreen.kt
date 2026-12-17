package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddRoad
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.HazardStatus
import com.example.data.model.MunicipalHazardRecord
import com.example.navigation.AppLinks
import com.example.ui.CloudFeedState
import com.example.ui.components.PriorityBadge
import com.example.ui.components.RiskDistributionChart

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiskMatrixScreen(
    hazardsState: CloudFeedState<List<MunicipalHazardRecord>>,
    initialPriorityFilter: String? = null,
    onViewOnLiveMap: (MunicipalHazardRecord) -> Unit,
    onAdvanceStatus: (MunicipalHazardRecord) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL", "P1", "P2", "P3", "P4")

    LaunchedEffect(initialPriorityFilter) {
        if (!initialPriorityFilter.isNullOrBlank() && initialPriorityFilter in filters) {
            selectedFilter = initialPriorityFilter
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (hazardsState) {
            CloudFeedState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is CloudFeedState.Error -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = hazardsState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            is CloudFeedState.Success -> {
                val allHazards = hazardsState.data
                val filtered = remember(allHazards, selectedFilter) {
                    if (selectedFilter == "ALL") allHazards
                    else allHazards.filter { it.riskPriority.contains(selectedFilter) }
                }

                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (allHazards.isNotEmpty()) {
                        item {
                            RiskDistributionChart(
                                hazards = allHazards,
                                selectedFilter = selectedFilter,
                                onSelectFilter = { selectedFilter = it }
                            )
                        }
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filters.forEach { tag ->
                                FilterChip(
                                    selected = selectedFilter == tag,
                                    onClick = { selectedFilter = tag },
                                    label = { Text(if (tag == "ALL") "All (${allHazards.size})" else tag) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("filter_chip_$tag")
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddRoad,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "No Municipal Tickets",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Detected potholes and severe braking hotspots appear here with P1–P4 SLAs.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { hazard ->
                            val status = HazardStatus.fromRaw(hazard.status)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                                        PriorityBadge(priority = hazard.riskPriority)
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = MaterialTheme.shapes.extraSmall
                                        ) {
                                            Text(
                                                text = status.label.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (status == HazardStatus.RESOLVED) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.secondary
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = hazard.locationLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = "${hazard.detectedDefectType} · +${String.format("%.1f", hazard.estimatedPm10SpikeMg)} mg PM10",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Text(
                                        text = String.format("GPS %.4f, %.4f · %s", hazard.lat, hazard.lng, hazard.corridor),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )

                                    Text(
                                        text = hazard.recommendedAuthorityAction,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onViewOnLiveMap(hazard) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("map_hazard_${hazard.id}")
                                        ) {
                                            Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Live Map")
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val httpsUrl = AppLinks.buildAppLinkUrl(
                                                    pathSegment = "hazard",
                                                    lat = hazard.lat,
                                                    lng = hazard.lng,
                                                    label = hazard.locationLabel,
                                                    hotspotId = hazard.hotspotId,
                                                    priority = hazard.riskPriority
                                                )
                                                val customUrl = AppLinks.buildCustomDeepLinkUrl(
                                                    pathSegment = "hazard",
                                                    lat = hazard.lat,
                                                    lng = hazard.lng,
                                                    label = hazard.locationLabel,
                                                    hotspotId = hazard.hotspotId
                                                )
                                                AppLinks.shareAppLink(
                                                    context = context,
                                                    title = "${hazard.riskPriority} · ${hazard.locationLabel}",
                                                    httpsUrl = httpsUrl,
                                                    customUrl = customUrl
                                                )
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("share_hazard_${hazard.id}")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Share Link")
                                        }

                                        if (status != HazardStatus.RESOLVED) {
                                            FilledTonalButton(
                                                onClick = { onAdvanceStatus(hazard) },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("advance_hazard_${hazard.id}")
                                            ) {
                                                Text(
                                                    if (status == HazardStatus.OPEN) "Mark Dispatched" else "Mark Resolved"
                                                )
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Resolved",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}
