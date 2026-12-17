package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.IndianVehicleCatalog
import com.example.data.model.IndianVehicleSpec
import com.example.data.model.PowertrainType
import com.example.data.model.VehicleProfile
import com.example.data.model.VehicleSegment
import com.example.ui.CustomVehicleLookupState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleGarageSheet(
    currentProfile: VehicleProfile,
    customVehicles: List<IndianVehicleSpec> = emptyList(),
    lookupState: CustomVehicleLookupState = CustomVehicleLookupState.Idle,
    onLookupCustomVehicle: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (VehicleProfile) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var customLookupInput by remember { mutableStateOf("") }
    var selectedSegment by remember { mutableStateOf(VehicleSegment.ALL) }
    var selectedBrand by remember { mutableStateOf("All") }

    val allCatalog = remember(customVehicles) {
        (customVehicles + IndianVehicleCatalog.vehicles).distinctBy { it.id }
    }

    var selectedSpec by remember(currentProfile, allCatalog) {
        mutableStateOf(
            allCatalog.firstOrNull { it.id == currentProfile.vehicleId }
                ?: if (currentProfile.vehicleId.startsWith("custom_")) {
                    IndianVehicleSpec(
                        id = currentProfile.vehicleId,
                        brand = currentProfile.vehicleClass.substringBefore(" "),
                        model = currentProfile.vehicleClass.substringAfter(" ", currentProfile.vehicleClass),
                        variant = "Web Verified",
                        segment = VehicleSegment.SEDAN,
                        powertrain = currentProfile.powertrain,
                        kerbWeightKg = currentProfile.kerbWeightKg,
                        engineOrBatterySpec = currentProfile.engineSpec,
                        powerOutput = currentProfile.powerLabel,
                        torqueNm = currentProfile.torqueNm,
                        tireSpec = "Standard Radial",
                        regenNote = "Search-grounded custom specification",
                        regenEfficiencyFactor = currentProfile.regenBrakingFactor,
                        tireWearMultiplier = currentProfile.tireWearMultiplier,
                        isCustomGrounded = true
                    )
                } else {
                    IndianVehicleCatalog.findById(currentProfile.vehicleId)
                }
        )
    }

    var passengerCargoKg by remember(currentProfile) {
        mutableIntStateOf(currentProfile.passengerCargoKg)
    }
    var city by remember(currentProfile) { mutableStateOf(currentProfile.city) }
    var corridor by remember(currentProfile) { mutableStateOf(currentProfile.corridor) }
    var priorWearText by remember(currentProfile) {
        mutableStateOf(currentProfile.previousCumulativeBrakeWearPercent.toString())
    }

    LaunchedEffect(lookupState) {
        if (lookupState is CustomVehicleLookupState.Success) {
            selectedSpec = lookupState.spec
            passengerCargoKg = when (lookupState.spec.segment) {
                VehicleSegment.TWO_WHEELER -> 75
                VehicleSegment.E_RICKSHAW -> 180
                else -> 120
            }
        }
    }

    val filteredVehicles = remember(searchQuery, selectedSegment, selectedBrand, allCatalog) {
        val q = searchQuery.trim().lowercase()
        allCatalog.filter { v ->
            val segMatch = selectedSegment == VehicleSegment.ALL || v.segment == selectedSegment
            val brandMatch = selectedBrand == "All" || v.brand == selectedBrand
            val queryMatch = q.isEmpty() ||
                v.brand.lowercase().contains(q) ||
                v.model.lowercase().contains(q) ||
                v.variant.lowercase().contains(q) ||
                v.engineOrBatterySpec.lowercase().contains(q) ||
                v.powertrain.displayLabel.lowercase().contains(q)
            segMatch && brandMatch && queryMatch
        }
    }

    val effectiveCargo = when (selectedSpec.segment) {
        VehicleSegment.TWO_WHEELER -> passengerCargoKg.coerceIn(50, 160)
        VehicleSegment.E_RICKSHAW -> passengerCargoKg.coerceIn(60, 400)
        else -> passengerCargoKg.coerceIn(0, 500)
    }
    val totalMassKg = selectedSpec.kerbWeightKg + effectiveCargo

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Smart Indian Vehicle Garage",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${allCatalog.size} models (EVs, Hybrids, 2Ws, E-Rickshaws) · Kerb mass, regen & tire load",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close vehicle garage")
                    }
                }
            }

            // Active Selected Vehicle Highlight Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedSpec.brand} ${selectedSpec.model} · ${selectedSpec.variant}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = MaterialTheme.shapes.extraSmall
                            ) {
                                Text(
                                    text = "$totalMassKg kg total",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${selectedSpec.engineOrBatterySpec} · ${selectedSpec.powerOutput} · ${selectedSpec.torqueNm} Nm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Regen Cut: ${(selectedSpec.regenEfficiencyFactor * 100).roundToInt()}% · Tire Stress: ${String.format("%.2f×", selectedSpec.tireWearMultiplier)} · Tires: ${selectedSpec.tireSpec}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = selectedSpec.regenNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Custom Vehicle Lookup (Google Search Grounding)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Unlisted Model? Search-Grounded Spec Lookup",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customLookupInput,
                                onValueChange = { customLookupInput = it.take(60) },
                                label = { Text("e.g. Mahindra XEV 9e / Activa / BYD Seal") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_vehicle_lookup_input")
                            )
                            FilledTonalButton(
                                onClick = { onLookupCustomVehicle(customLookupInput) },
                                enabled = lookupState !is CustomVehicleLookupState.Loading && customLookupInput.trim().length >= 2,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("custom_vehicle_lookup_button")
                            ) {
                                if (lookupState is CustomVehicleLookupState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Search")
                                }
                            }
                        }
                        when (lookupState) {
                            is CustomVehicleLookupState.Error -> {
                                Text(
                                    text = lookupState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is CustomVehicleLookupState.Success -> {
                                Text(
                                    text = "Loaded ${lookupState.spec.brand} ${lookupState.spec.model} (${lookupState.spec.kerbWeightKg} kg kerb) via Google Search.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            // Search & Segment / Brand Filters
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(40) },
                    label = { Text("Filter Garage: E-Rickshaw, Activa, Nexon, EV...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VehicleSegment.entries.forEach { seg ->
                        FilterChip(
                            selected = selectedSegment == seg,
                            onClick = { selectedSegment = seg },
                            label = { Text(seg.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IndianVehicleCatalog.brands.forEach { brand ->
                        FilterChip(
                            selected = selectedBrand == brand,
                            onClick = { selectedBrand = brand },
                            label = { Text(brand) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Filtered Vehicle Cards
            items(filteredVehicles, key = { it.id }) { spec ->
                val isSelected = spec.id == selectedSpec.id
                VehicleSpecCard(
                    spec = spec,
                    selected = isSelected,
                    onClick = {
                        selectedSpec = spec
                        passengerCargoKg = when (spec.segment) {
                            VehicleSegment.TWO_WHEELER -> 75
                            VehicleSegment.E_RICKSHAW -> 180
                            else -> if (passengerCargoKg < 60) 120 else passengerCargoKg
                        }
                    }
                )
            }

            // Load, Corridor & Prior Wear Calibration
            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Passenger & Cargo Load",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "+$effectiveCargo kg (Kerb ${selectedSpec.kerbWeightKg} kg → $totalMassKg kg)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = effectiveCargo.toFloat(),
                        onValueChange = { passengerCargoKg = it.roundToInt() },
                        valueRange = when (selectedSpec.segment) {
                            VehicleSegment.TWO_WHEELER -> 50f..160f
                            VehicleSegment.E_RICKSHAW -> 60f..400f
                            else -> 0f..500f
                        }
                    )

                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(80) },
                        label = { Text("City / Region") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = corridor,
                            onValueChange = { corridor = it.take(140) },
                            label = { Text("Corridor Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1.6f)
                        )
                        OutlinedTextField(
                            value = priorWearText,
                            onValueChange = { input ->
                                priorWearText = input.filter { it.isDigit() || it == '.' }.take(5)
                            },
                            label = { Text("Prior Wear %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            val wear = (priorWearText.toDoubleOrNull() ?: 42.0).coerceIn(0.0, 99.0)
                            onSave(
                                selectedSpec.toVehicleProfile(
                                    passengerCargoKg = effectiveCargo,
                                    city = city.trim().ifBlank { "Jaipur, Rajasthan" },
                                    corridor = corridor.trim().ifBlank { "Live Urban Corridor" },
                                    priorBrakeWearPercent = wear,
                                    priorTireWearPercent = currentProfile.previousCumulativeTireWearPercent
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_vehicle_config_button")
                    ) {
                        Text("Apply ${selectedSpec.model} Calibration")
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun VehicleSpecCard(
    spec: IndianVehicleSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("vehicle_card_${spec.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (spec.powertrain == PowertrainType.EV) Icons.Filled.Bolt else Icons.Filled.DirectionsCar,
                        contentDescription = null,
                        tint = if (spec.powertrain == PowertrainType.EV) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "${spec.brand} ${spec.model}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${spec.variant} · ${spec.powertrain.displayLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected vehicle",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecMiniTag("Kerb ${spec.kerbWeightKg} kg")
                SpecMiniTag(spec.powerOutput.substringBefore("@").trim())
                SpecMiniTag("${spec.torqueNm} Nm")
            }

            Text(
                text = spec.engineOrBatterySpec,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SpecMiniTag(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
