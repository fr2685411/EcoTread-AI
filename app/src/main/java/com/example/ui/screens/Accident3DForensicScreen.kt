package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccidentForensicFrame
import com.example.data.model.AccidentPhysicsReconstructor
import com.example.data.model.AccidentScenarioPreset
import com.example.data.model.CameraPreset3D
import com.example.data.model.VehicleProfile
import com.example.data.sensor.LiveTelemetryState
import com.example.data.sensor.TelemetrySamplePoint
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class RenderQuad3D(
    val corners: List<Offset>,
    val depth: Float,
    val fillColor: Color,
    val strokeColor: Color? = null,
    val strokeWidth: Float = 1.5f
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Accident3DForensicScreen(
    liveTelemetry: LiveTelemetryState,
    blackBoxSnapshot: List<TelemetrySamplePoint>,
    vehicleProfile: VehicleProfile,
    initialPreset: AccidentScenarioPreset? = null,
    onAskAssistant: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedPreset by remember {
        mutableStateOf(initialPreset ?: AccidentScenarioPreset.FRONTAL_PANIC_BRAKE)
    }

    LaunchedEffect(initialPreset) {
        if (initialPreset != null) {
            selectedPreset = initialPreset
        }
    }

    val activeTrace = remember(blackBoxSnapshot, liveTelemetry.blackBoxHistory) {
        if (liveTelemetry.blackBoxHistory.size >= 8) {
            liveTelemetry.blackBoxHistory
        } else {
            blackBoxSnapshot
        }
    }

    val simulation = remember(selectedPreset, activeTrace, vehicleProfile.estimatedMassKg) {
        AccidentPhysicsReconstructor.buildSimulation(
            preset = selectedPreset,
            liveBlackBox = activeTrace,
            vehicleMassKg = vehicleProfile.estimatedMassKg
        )
    }

    var currentFrameIdx by remember(simulation) { mutableIntStateOf(0) }
    var isPlaying by remember(simulation) { mutableStateOf(true) }
    var slowMotion by remember { mutableStateOf(true) }
    var xRayCabin by remember { mutableStateOf(true) }
    var cameraYawDeg by remember { mutableFloatStateOf(CameraPreset3D.GTA_CHASE.yawDeg) }
    var cameraPitchDeg by remember { mutableFloatStateOf(CameraPreset3D.GTA_CHASE.pitchDeg) }
    var cameraZoom by remember { mutableFloatStateOf(CameraPreset3D.GTA_CHASE.zoom) }

    val frames = simulation.frames
    val currentFrame = frames.getOrElse(currentFrameIdx.coerceIn(0, frames.lastIndex)) {
        frames.first()
    }

    LaunchedEffect(isPlaying, slowMotion, simulation) {
        while (isPlaying && frames.isNotEmpty()) {
            delay(if (slowMotion) 95L else 38L)
            currentFrameIdx = (currentFrameIdx + 1) % frames.size
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Scenario Switcher Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "3D Crash Physics & Forensic Replay",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Drag 3D viewport to orbit 360° around car & cabin smartphone",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccidentScenarioPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = {
                                    selectedPreset = preset
                                    currentFrameIdx = 0
                                    isPlaying = true
                                },
                                label = { Text(preset.shortBadge, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("forensic_preset_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 2. Interactive GTA-Style 3D Physics Viewport
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF070E14)),
                    border = BorderStroke(
                        1.5.dp,
                        if (currentFrame.isImpactFrame) Color(0xFFFF4D4F) else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(310.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF07111A),
                                            Color(0xFF0E1D28),
                                            Color(0xFF101920)
                                        )
                                    )
                                )
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        cameraYawDeg = (cameraYawDeg + dragAmount.x * 0.45f) % 360f
                                        cameraPitchDeg = (cameraPitchDeg + dragAmount.y * 0.35f).coerceIn(8f, 82f)
                                    }
                                }
                                .testTag("forensic_3d_viewport")
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawGta3DScene(
                                    frame = currentFrame,
                                    allFrames = frames,
                                    preset = selectedPreset,
                                    cameraYawDeg = cameraYawDeg,
                                    cameraPitchDeg = cameraPitchDeg,
                                    cameraZoom = cameraZoom,
                                    xRayCabin = xRayCabin
                                )
                            }

                            // Top-Left GTA HUD Telemetry Readout
                            Surface(
                                color = Color(0xCC060D12),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(
                                    1.dp,
                                    if (currentFrame.isImpactFrame) Color(0xFFFF5252) else Color(0xFF2E8B6E)
                                ),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.0f km/h · %.2f G",
                                            currentFrame.speedKmh,
                                            currentFrame.resultantG
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (currentFrame.isImpactFrame) Color(0xFFFF6B6B) else Color(0xFF7FFFD4)
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "X:%+.1f Y:%+.1f Z:%+.1f m/s²",
                                            currentFrame.xMs2,
                                            currentFrame.yMs2,
                                            currentFrame.zMs2
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBFD7EA)
                                    )
                                    Text(
                                        text = if (currentFrame.phoneDetached) {
                                            "PHONE: MOUNT BREAKAWAY!"
                                        } else {
                                            "PHONE: LOCKED IN CABIN"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (currentFrame.phoneDetached) Color(0xFFFFB703) else Color(0xFF73E2A7)
                                    )
                                }
                            }

                            // Top-Right Relative Timestamp Pill
                            Surface(
                                color = Color(0xCC060D12),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "t %+.2fs · F%02d/%02d",
                                        currentFrame.relativeSeconds,
                                        currentFrame.index + 1,
                                        frames.size
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE0F2FE),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }

                            // Bottom-Left Impact / Brake Status Tag
                            if (currentFrame.isImpactFrame || currentFrame.isBraking) {
                                Surface(
                                    color = if (currentFrame.isImpactFrame) Color(0xFFE63946) else Color(0xFFD97706),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (currentFrame.isImpactFrame) "PEAK COLLISION SHOCK" else "BRAKE LIGHTS ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Camera Presets + X-Ray Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CameraPreset3D.entries.forEach { cam ->
                                FilledTonalButton(
                                    onClick = {
                                        cameraYawDeg = cam.yawDeg
                                        cameraPitchDeg = cam.pitchDeg
                                        cameraZoom = cam.zoom
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(cam.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("X-Ray Cabin", style = MaterialTheme.typography.labelSmall)
                                Switch(
                                    checked = xRayCabin,
                                    onCheckedChange = { xRayCabin = it }
                                )
                            }
                        }

                        // Scrubber + Play/Pause/SlowMo Controls
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Slider(
                                value = currentFrameIdx.toFloat(),
                                onValueChange = {
                                    isPlaying = false
                                    currentFrameIdx = it.toInt().coerceIn(0, (frames.size - 1).coerceAtLeast(0))
                                },
                                valueRange = 0f..(frames.size - 1).coerceAtLeast(1).toFloat(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = { isPlaying = !isPlaying },
                                        modifier = Modifier.testTag("forensic_play_pause_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play"
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            currentFrameIdx = 0
                                            isPlaying = true
                                        }
                                    ) {
                                        Icon(Icons.Filled.Replay, contentDescription = "Replay simulation")
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = slowMotion,
                                        onClick = { slowMotion = !slowMotion },
                                        leadingIcon = {
                                            Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text(if (slowMotion) "0.25x Slow-Mo" else "1x Speed") }
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            isPlaying = false
                                            currentFrameIdx = simulation.causeReport.peakImpactIndex
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Jump to Peak", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Forensic Root-Cause Investigation Card
            val cause = simulation.causeReport
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Forensic Cause Reconstruction",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Peak %.2f G", cause.peakGForce),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = cause.primaryCause,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ForensicBadgePill(cause.impactDirection)
                            ForensicBadgePill(
                                String.format(Locale.US, "%.0f→%.0f km/h", cause.preImpactSpeedKmh, cause.postImpactSpeedKmh)
                            )
                            ForensicBadgePill(
                                String.format(Locale.US, "Energy %.1f kJ", cause.estimatedImpactEnergyKj)
                            )
                            ForensicBadgePill(
                                if (cause.brakingAttemptedBeforeImpact) "Pre-Brake: YES" else "Pre-Brake: NONE"
                            )
                            ForensicBadgePill(
                                if (cause.phoneBreakawayDetected) "Phone Ejected" else "Mount Held"
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        cause.evidenceBullets.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val shareBody = buildString {
                                        appendLine("EcoTread AI — Forensic Crash Reconstruction")
                                        appendLine("Scenario: ${cause.scenarioTitle}")
                                        appendLine("Primary Cause: ${cause.primaryCause}")
                                        appendLine("Impact Direction: ${cause.impactDirection}")
                                        appendLine("Vehicle: ${vehicleProfile.vehicleClass} (${vehicleProfile.estimatedMassKg} kg)")
                                        cause.evidenceBullets.forEach { appendLine("- $it") }
                                    }
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "EcoTread Forensic Accident Report")
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Export Forensic Report")
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export Brief", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    onAskAssistant(
                                        "Analyze forensic reconstruction '${cause.scenarioTitle}': ${cause.primaryCause}, Peak ${cause.peakGForce} G, pre-braking=${cause.brakingAttemptedBeforeImpact}, phone breakaway=${cause.phoneBreakawayDetected}."
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Smartphone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ask AI", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForensicBadgePill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Custom 3D perspective software renderer creating an interactive GTA-style replay view
 * with depth-sorted road tiles, skid tracks, shaded car chassis, transparent cabin,
 * in-cabin rotating smartphone, and 3D collision force vector.
 */
private fun DrawScope.drawGta3DScene(
    frame: AccidentForensicFrame,
    allFrames: List<AccidentForensicFrame>,
    preset: AccidentScenarioPreset,
    cameraYawDeg: Float,
    cameraPitchDeg: Float,
    cameraZoom: Float,
    xRayCabin: Boolean
) {
    val focal = (size.minDimension * 1.45f) * cameraZoom
    val camDistance = 9.5f
    val followTarget = Vec3(frame.vehiclePosX, 0.85f, frame.vehiclePosZ)

    val camYawRad = cameraYawDeg * (PI.toFloat() / 180f)
    val camPitchRad = cameraPitchDeg * (PI.toFloat() / 180f)
    val cosCY = cos(camYawRad)
    val sinCY = sin(camYawRad)
    val cosCP = cos(camPitchRad)
    val sinCP = sin(camPitchRad)

    fun projectWorld(world: Vec3): Pair<Offset, Float>? {
        val rx = world.x - followTarget.x
        val ry = world.y - followTarget.y
        val rz = world.z - followTarget.z

        // Rotate around Y (orbit yaw)
        val x1 = rx * cosCY - rz * sinCY
        val z1 = rx * sinCY + rz * cosCY

        // Rotate around X (camera pitch down onto scene)
        val y2 = ry * cosCP - z1 * sinCP
        val z2 = ry * sinCP + z1 * cosCP

        val depth = z2 + camDistance
        if (depth <= 0.6f) return null
        val scale = focal / depth
        val sx = size.width * 0.5f + x1 * scale
        val sy = size.height * 0.54f - y2 * scale
        return Offset(sx, sy) to depth
    }

    fun localCarToWorld(local: Vec3): Vec3 {
        val pitchR = frame.vehiclePitchDeg * (PI.toFloat() / 180f)
        val rollR = frame.vehicleRollDeg * (PI.toFloat() / 180f)
        val yawR = frame.vehicleYawDeg * (PI.toFloat() / 180f)

        // Roll (around Z)
        val rx = local.x * cos(rollR) - local.y * sin(rollR)
        val ry = local.x * sin(rollR) + local.y * cos(rollR)
        val rz = local.z

        // Pitch (around X)
        val px = rx
        val py = ry * cos(pitchR) - rz * sin(pitchR)
        val pz = ry * sin(pitchR) + rz * cos(pitchR)

        // Yaw (around Y)
        val wx = px * cos(yawR) + pz * sin(yawR)
        val wy = py
        val wz = -px * sin(yawR) + pz * cos(yawR)

        return Vec3(wx + frame.vehiclePosX, wy, wz + frame.vehiclePosZ)
    }

    // 1. Draw Ground Road Surface Grid & Lanes
    val roadBaseZ = ((frame.vehiclePosZ / 4f).toInt() * 4f) - 20f
    for (seg in 0..10) {
        val z0 = roadBaseZ + seg * 4f
        val z1 = z0 + 4f
        val laneColor = if (seg % 2 == 0) Color(0xFF15222C) else Color(0xFF192834)
        val p0 = projectWorld(Vec3(-4.2f, 0f, z0))
        val p1 = projectWorld(Vec3(4.2f, 0f, z0))
        val p2 = projectWorld(Vec3(4.2f, 0f, z1))
        val p3 = projectWorld(Vec3(-4.2f, 0f, z1))
        if (p0 != null && p1 != null && p2 != null && p3 != null) {
            val roadPath = Path().apply {
                moveTo(p0.first.x, p0.first.y)
                lineTo(p1.first.x, p1.first.y)
                lineTo(p2.first.x, p2.first.y)
                lineTo(p3.first.x, p3.first.y)
                close()
            }
            drawPath(roadPath, color = laneColor)
            drawLine(Color(0xFF2EC4B6).copy(alpha = 0.35f), p0.first, p3.first, strokeWidth = 2.5f)
            drawLine(Color(0xFF2EC4B6).copy(alpha = 0.35f), p1.first, p2.first, strokeWidth = 2.5f)

            // Center dashed divider line
            val m0 = projectWorld(Vec3(0f, 0.01f, z0 + 0.6f))
            val m1 = projectWorld(Vec3(0f, 0.01f, z0 + 2.6f))
            if (m0 != null && m1 != null) {
                drawLine(Color(0xFFFFD166).copy(alpha = 0.7f), m0.first, m1.first, strokeWidth = 3f)
            }
        }
    }

    // 2. Scenario Road Obstacle / Pothole / Impact Marker near vehicle peak zone
    val peakFrame = allFrames.maxByOrNull { it.resultantG } ?: frame
    when (preset) {
        AccidentScenarioPreset.POTHOLE_BLOWOUT_SPIN -> {
            val c0 = projectWorld(Vec3(peakFrame.vehiclePosX - 0.9f, 0.03f, peakFrame.vehiclePosZ - 0.8f))
            val c1 = projectWorld(Vec3(peakFrame.vehiclePosX + 0.9f, 0.03f, peakFrame.vehiclePosZ - 0.8f))
            val c2 = projectWorld(Vec3(peakFrame.vehiclePosX + 0.9f, 0.03f, peakFrame.vehiclePosZ + 0.8f))
            val c3 = projectWorld(Vec3(peakFrame.vehiclePosX - 0.9f, 0.03f, peakFrame.vehiclePosZ + 0.8f))
            if (c0 != null && c1 != null && c2 != null && c3 != null) {
                val crater = Path().apply {
                    moveTo(c0.first.x, c0.first.y)
                    lineTo(c1.first.x, c1.first.y)
                    lineTo(c2.first.x, c2.first.y)
                    lineTo(c3.first.x, c3.first.y)
                    close()
                }
                drawPath(crater, color = Color(0x99FF5252))
                drawPath(crater, color = Color(0xFFFF5252), style = Stroke(width = 3f))
            }
        }
        AccidentScenarioPreset.FRONTAL_PANIC_BRAKE -> {
            // 3D Concrete Impact Barrier ahead of peak frame
            val bz = peakFrame.vehiclePosZ + 2.35f
            val quads = buildBoxQuads(
                min = Vec3(peakFrame.vehiclePosX - 2.2f, 0f, bz),
                max = Vec3(peakFrame.vehiclePosX + 2.2f, 1.05f, bz + 0.55f),
                fillColor = Color(0xBB3B4854),
                strokeColor = Color(0xFFFF6B6B),
                toWorld = { it },
                project = ::projectWorld
            )
            quads.sortedByDescending { it.depth }.forEach { drawQuad(it) }
        }
        AccidentScenarioPreset.SIDE_TBONE_INTERSECTION -> {
            // Crossroad intruder block approaching on right flank
            val cx = peakFrame.vehiclePosX + 2.5f
            val cz = peakFrame.vehiclePosZ
            val quads = buildBoxQuads(
                min = Vec3(cx - 1.2f, 0.1f, cz - 0.9f),
                max = Vec3(cx + 1.2f, 1.35f, cz + 0.9f),
                fillColor = Color(0x88FF5252),
                strokeColor = Color(0xFFFF8A80),
                toWorld = { it },
                project = ::projectWorld
            )
            quads.sortedByDescending { it.depth }.forEach { drawQuad(it) }
        }
        AccidentScenarioPreset.LIVE_BLACK_BOX -> Unit
    }

    // 3. Draw Tire Skid / Trajectory Ribbon behind vehicle
    val visibleFrames = allFrames.take((frame.index + 1).coerceAtLeast(1))
    for (i in 1 until visibleFrames.size) {
        val prev = visibleFrames[i - 1]
        val curr = visibleFrames[i]
        val skidColor = when {
            curr.isImpactFrame -> Color(0xFFFF4D4F)
            curr.isBraking || abs(curr.xMs2) >= 2.5f -> Color(0xFFFFB703).copy(alpha = 0.7f)
            else -> Color(0xFF4CC9F0).copy(alpha = 0.35f)
        }
        val aL = projectWorld(Vec3(prev.vehiclePosX - 0.72f, 0.02f, prev.vehiclePosZ))
        val bL = projectWorld(Vec3(curr.vehiclePosX - 0.72f, 0.02f, curr.vehiclePosZ))
        val aR = projectWorld(Vec3(prev.vehiclePosX + 0.72f, 0.02f, prev.vehiclePosZ))
        val bR = projectWorld(Vec3(curr.vehiclePosX + 0.72f, 0.02f, curr.vehiclePosZ))
        if (aL != null && bL != null) drawLine(skidColor, aL.first, bL.first, strokeWidth = 3f)
        if (aR != null && bR != null) drawLine(skidColor, aR.first, bR.first, strokeWidth = 3f)
    }

    // 4. Collect 3D Vehicle Parts (Chassis, 4 Wheels, Cabin, Smartphone, Lights) & Depth Sort
    val allQuads = mutableListOf<RenderQuad3D>()

    // 4 Wheels
    val wheelOffsets = listOf(
        Vec3(-0.92f, 0.34f, 1.32f),
        Vec3(0.92f, 0.34f, 1.32f),
        Vec3(-0.92f, 0.34f, -1.28f),
        Vec3(0.92f, 0.34f, -1.28f)
    )
    wheelOffsets.forEach { w ->
        allQuads += buildBoxQuads(
            min = Vec3(w.x - 0.14f, 0.02f, w.z - 0.32f),
            max = Vec3(w.x + 0.14f, 0.64f, w.z + 0.32f),
            fillColor = Color(0xFF141B22),
            strokeColor = Color(0xFF567085),
            toWorld = ::localCarToWorld,
            project = ::projectWorld
        )
    }

    // Lower Car Body Chassis
    val chassisAlpha = if (xRayCabin) 0.55f else 0.92f
    allQuads += buildBoxQuads(
        min = Vec3(-0.92f, 0.32f, -2.05f),
        max = Vec3(0.92f, 0.92f, 2.05f),
        fillColor = Color(0xFF1D4E42).copy(alpha = chassisAlpha),
        strokeColor = Color(0xFF5DF2B5),
        toWorld = ::localCarToWorld,
        project = ::projectWorld
    )

    // Upper Cabin Greenhouse (Transparent in X-Ray so mobile phone inside is visible!)
    val cabinAlpha = if (xRayCabin) 0.16f else 0.72f
    allQuads += buildBoxQuads(
        min = Vec3(-0.76f, 0.92f, -1.15f),
        max = Vec3(0.76f, 1.54f, 0.88f),
        fillColor = Color(0xFF38BDF8).copy(alpha = cabinAlpha),
        strokeColor = Color(0xFF7DD3FC).copy(alpha = 0.85f),
        toWorld = ::localCarToWorld,
        project = ::projectWorld
    )

    // Brake Lights / Headlights
    val tailColor = if (frame.isBraking || frame.isImpactFrame) Color(0xFFFF2E43) else Color(0xFF7F1D1D)
    allQuads += buildBoxQuads(
        min = Vec3(-0.82f, 0.62f, -2.08f),
        max = Vec3(-0.42f, 0.82f, -2.03f),
        fillColor = tailColor,
        strokeColor = Color(0xFFFF8A80),
        toWorld = ::localCarToWorld,
        project = ::projectWorld
    )
    allQuads += buildBoxQuads(
        min = Vec3(0.42f, 0.62f, -2.08f),
        max = Vec3(0.82f, 0.82f, -2.03f),
        fillColor = tailColor,
        strokeColor = Color(0xFFFF8A80),
        toWorld = ::localCarToWorld,
        project = ::projectWorld
    )

    // In-Cabin 3D Smartphone (rotates & flies free if frame.phoneDetached)
    fun phoneLocalToWorld(pLocal: Vec3): Vec3 {
        val pp = frame.phonePitchDeg * (PI.toFloat() / 180f)
        val pr = frame.phoneRollDeg * (PI.toFloat() / 180f)
        val py = frame.phoneYawDeg * (PI.toFloat() / 180f)

        val x1 = pLocal.x * cos(pr) - pLocal.y * sin(pr)
        val y1 = pLocal.x * sin(pr) + pLocal.y * cos(pr)
        val z1 = pLocal.z

        val x2 = x1
        val y2 = y1 * cos(pp) - z1 * sin(pp)
        val z2 = y1 * sin(pp) + z1 * cos(pp)

        val x3 = x2 * cos(py) + z2 * sin(py)
        val y3 = y2
        val z3 = -x2 * sin(py) + z2 * cos(py)

        return localCarToWorld(
            Vec3(
                frame.phoneLocalX + x3,
                frame.phoneLocalY + y3,
                frame.phoneLocalZ + z3
            )
        )
    }

    val phoneScreenColor = if (frame.phoneDetached || frame.isImpactFrame) {
        Color(0xFFFFB703)
    } else {
        Color(0xFF00F5D4)
    }
    allQuads += buildBoxQuads(
        min = Vec3(-0.08f, -0.14f, -0.025f),
        max = Vec3(0.08f, 0.14f, 0.025f),
        fillColor = phoneScreenColor,
        strokeColor = Color.White,
        strokeWidth = 2.4f,
        toWorld = ::phoneLocalToWorld,
        project = ::projectWorld
    )

    // Depth sort far -> near
    allQuads.sortedByDescending { it.depth }.forEach { drawQuad(it) }

    // Dashboard mount reference tether when phone detaches
    val dashMountPt = projectWorld(localCarToWorld(Vec3(0.08f, 0.82f, 0.48f)))
    val livePhonePt = projectWorld(localCarToWorld(Vec3(frame.phoneLocalX, frame.phoneLocalY, frame.phoneLocalZ)))
    if (frame.phoneDetached && dashMountPt != null && livePhonePt != null) {
        drawLine(
            color = Color(0xFFFFB703),
            start = dashMountPt.first,
            end = livePhonePt.first,
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
    }

    // 5. 3D Acceleration / Collision Force Vector Arrow from Vehicle Center
    val originPt = projectWorld(localCarToWorld(Vec3(0f, 1.05f, 0f)))
    val forceTipPt = projectWorld(
        localCarToWorld(
            Vec3(
                (frame.xMs2 * 0.14f).coerceIn(-3.0f, 3.0f),
                1.05f + (frame.zMs2 * 0.12f).coerceIn(-1.0f, 3.0f),
                (frame.yMs2 * 0.14f).coerceIn(-3.2f, 3.0f)
            )
        )
    )
    if (originPt != null && forceTipPt != null) {
        val vecColor = if (frame.resultantG >= 1.4f) Color(0xFFFF4D4F) else Color(0xFF38BDF8)
        drawLine(
            color = vecColor,
            start = originPt.first,
            end = forceTipPt.first,
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
        drawCircle(color = vecColor, radius = 6f, center = forceTipPt.first)
    }

    // 6. Impact Shockwave Halo
    if (frame.isImpactFrame && originPt != null) {
        drawCircle(
            color = Color(0x66FF4D4F),
            radius = 52f,
            center = originPt.first,
            style = Stroke(width = 4f)
        )
        drawCircle(
            color = Color(0x33FFB703),
            radius = 86f,
            center = originPt.first,
            style = Stroke(width = 2.5f)
        )
    }
}

private fun buildBoxQuads(
    min: Vec3,
    max: Vec3,
    fillColor: Color,
    strokeColor: Color?,
    strokeWidth: Float = 1.5f,
    toWorld: (Vec3) -> Vec3,
    project: (Vec3) -> Pair<Offset, Float>?
): List<RenderQuad3D> {
    val vertices = listOf(
        Vec3(min.x, min.y, min.z), // 0: L-B-Back
        Vec3(max.x, min.y, min.z), // 1: R-B-Back
        Vec3(max.x, max.y, min.z), // 2: R-T-Back
        Vec3(min.x, max.y, min.z), // 3: L-T-Back
        Vec3(min.x, min.y, max.z), // 4: L-B-Front
        Vec3(max.x, min.y, max.z), // 5: R-B-Front
        Vec3(max.x, max.y, max.z), // 6: R-T-Front
        Vec3(min.x, max.y, max.z)  // 7: L-T-Front
    ).map { project(toWorld(it)) }

    val faceIndices = listOf(
        listOf(3, 2, 6, 7) to 1.0f,  // Top
        listOf(0, 1, 5, 4) to 0.55f, // Bottom
        listOf(4, 5, 6, 7) to 0.90f, // Front
        listOf(1, 0, 3, 2) to 0.72f, // Back
        listOf(0, 4, 7, 3) to 0.80f, // Left
        listOf(5, 1, 2, 6) to 0.82f  // Right
    )

    return faceIndices.mapNotNull { (indices, shade) ->
        val pts = indices.map { vertices[it] ?: return@mapNotNull null }
        val avgDepth = pts.map { it.second }.average().toFloat()
        val shaded = Color(
            red = (fillColor.red * shade).coerceIn(0f, 1f),
            green = (fillColor.green * shade).coerceIn(0f, 1f),
            blue = (fillColor.blue * shade).coerceIn(0f, 1f),
            alpha = fillColor.alpha
        )
        RenderQuad3D(
            corners = pts.map { it.first },
            depth = avgDepth,
            fillColor = shaded,
            strokeColor = strokeColor,
            strokeWidth = strokeWidth
        )
    }
}

private fun DrawScope.drawQuad(quad: RenderQuad3D) {
    if (quad.corners.size < 3) return
    val path = Path().apply {
        moveTo(quad.corners[0].x, quad.corners[0].y)
        for (i in 1 until quad.corners.size) {
            lineTo(quad.corners[i].x, quad.corners[i].y)
        }
        close()
    }
    drawPath(path, color = quad.fillColor)
    quad.strokeColor?.let { stroke ->
        drawPath(path, color = stroke, style = Stroke(width = quad.strokeWidth))
    }
}
