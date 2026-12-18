package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AccidentForensicFrame
import com.example.data.model.AccidentPhysicsReconstructor
import com.example.data.model.AccidentScenarioPreset
import com.example.data.model.CameraPreset3D
import com.example.data.model.LiveDevicePoseState
import com.example.data.model.VehicleProfile
import com.example.data.sensor.LiveTelemetryState
import com.example.data.sensor.TelemetrySamplePoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.max

private const val LOCAL_FORENSIC_HOST = "ecotread.local"
private const val LOCAL_FORENSIC_SCENE_URL = "https://$LOCAL_FORENSIC_HOST/assets/forensics_3d/scene.html"

private fun resolveAssetMimeType(path: String): String = when {
    path.endsWith(".html") -> "text/html"
    path.endsWith(".js") -> "application/javascript"
    path.endsWith(".wasm") -> "application/wasm"
    path.endsWith(".glb") -> "model/gltf-binary"
    path.endsWith(".gltf") -> "model/gltf+json"
    else -> "application/octet-stream"
}

private fun serveLocalAssetResponse(context: Context, assetPath: String): WebResourceResponse? {
    if (assetPath.endsWith("favicon.ico")) {
        return WebResourceResponse("image/x-icon", null, 204, "No Content", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
    }
    val clean = assetPath.removePrefix("/assets/").trimStart('/')
    val mime = resolveAssetMimeType(clean)
    val encoding = if (mime.startsWith("text/") || mime == "application/javascript") "UTF-8" else null
    return runCatching {
        val stream = context.assets.open(clean)
        WebResourceResponse(
            mime,
            encoding,
            200,
            "OK",
            mapOf("Access-Control-Allow-Origin" to "*"),
            stream
        )
    }.onFailure {
        Log.e("EcoTreadWeb3D", "Failed to open asset: $clean", it)
    }.getOrNull()
}

private fun frameToJsCall(frame: AccidentForensicFrame): String = String.format(
    Locale.US,
    "window.updateForensicFrame && window.updateForensicFrame({idx:%d,vx:%.3f,vz:%.3f,yaw:%.2f,pitch:%.2f,roll:%.2f,speed:%.1f,ax:%.2f,ay:%.2f,az:%.2f,g:%.2f,px:%.3f,py:%.3f,pz:%.3f,ppitch:%.1f,pyaw:%.1f,proll:%.1f,detached:%b,braking:%b,impact:%b});",
    frame.index,
    frame.vehiclePosX,
    frame.vehiclePosZ,
    frame.vehicleYawDeg,
    frame.vehiclePitchDeg,
    frame.vehicleRollDeg,
    frame.speedKmh,
    frame.xMs2,
    frame.yMs2,
    frame.zMs2,
    frame.resultantG,
    frame.phoneLocalX,
    frame.phoneLocalY,
    frame.phoneLocalZ,
    frame.phonePitchDeg,
    frame.phoneYawDeg,
    frame.phoneRollDeg,
    frame.phoneDetached,
    frame.isBraking,
    frame.isImpactFrame
)

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Accident3DForensicScreen(
    liveTelemetry: LiveTelemetryState,
    blackBoxSnapshot: List<TelemetrySamplePoint>,
    vehicleProfile: VehicleProfile,
    initialPreset: AccidentScenarioPreset? = null,
    onSetLivePreviewActive: (Boolean) -> Unit = {},
    onAskAssistant: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedPreset by remember {
        mutableStateOf(initialPreset ?: AccidentScenarioPreset.FRONTAL_PANIC_BRAKE)
    }
    val isLiveMode = selectedPreset == AccidentScenarioPreset.LIVE_BLACK_BOX

    LaunchedEffect(initialPreset) {
        if (initialPreset != null) {
            selectedPreset = initialPreset
        }
    }

    LaunchedEffect(isLiveMode) {
        onSetLivePreviewActive(isLiveMode)
    }

    val latestLiveTelemetry by androidx.compose.runtime.rememberUpdatedState(liveTelemetry)

    var livePoseState by remember(isLiveMode) {
        mutableStateOf(
            LiveDevicePoseState(
                zeroYawDeg = latestLiveTelemetry.imuYawDeg.toFloat(),
                zeroPitchDeg = latestLiveTelemetry.imuPitchDeg.toFloat(),
                zeroRollDeg = latestLiveTelemetry.imuRollDeg.toFloat(),
                isZeroCalibrated = false,
                originLat = if (latestLiveTelemetry.hasGpsFix) latestLiveTelemetry.currentLat else null,
                originLng = if (latestLiveTelemetry.hasGpsFix) latestLiveTelemetry.currentLng else null
            )
        )
    }
    var liveCurrentFrame by remember(isLiveMode) {
        mutableStateOf(
            AccidentPhysicsReconstructor.stepLiveDevicePose(livePoseState, latestLiveTelemetry, 0.033f).second
        )
    }

    LaunchedEffect(isLiveMode) {
        if (!isLiveMode) return@LaunchedEffect
        while (isActive) {
            delay(33L)
            val (nextState, nextFrame) = AccidentPhysicsReconstructor.stepLiveDevicePose(
                prev = livePoseState,
                live = latestLiveTelemetry,
                dtSeconds = 0.033f
            )
            livePoseState = nextState
            liveCurrentFrame = nextFrame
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
    var webPageReady by remember { mutableStateOf(false) }

    val frames = simulation.frames
    val playbackFrame = frames.getOrElse(currentFrameIdx.coerceIn(0, frames.lastIndex)) {
        frames.first()
    }
    val currentFrame = if (isLiveMode) liveCurrentFrame else playbackFrame
    val peakFrame = frames.getOrElse(simulation.causeReport.peakImpactIndex.coerceIn(0, frames.lastIndex)) {
        frames.first()
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onSetLivePreviewActive(false)
            webViewRef?.apply {
                onPause()
                destroy()
            }
            webViewRef = null
        }
    }

    LaunchedEffect(webPageReady, selectedPreset, isLiveMode, peakFrame.vehiclePosX, peakFrame.vehiclePosZ) {
        if (!webPageReady) return@LaunchedEffect
        val js = String.format(
            Locale.US,
            "window.setScenarioObstacle && window.setScenarioObstacle('%s', %.3f, %.3f);",
            selectedPreset.name,
            peakFrame.vehiclePosX,
            peakFrame.vehiclePosZ
        )
        webViewRef?.evaluateJavascript(js, null)
    }

    LaunchedEffect(webPageReady, xRayCabin) {
        if (!webPageReady) return@LaunchedEffect
        webViewRef?.evaluateJavascript("window.setXRayCabin && window.setXRayCabin($xRayCabin);", null)
    }

    LaunchedEffect(webPageReady, currentFrame) {
        if (!webPageReady) return@LaunchedEffect
        webViewRef?.evaluateJavascript(frameToJsCall(currentFrame), null)
    }

    LaunchedEffect(isPlaying, slowMotion, simulation, isLiveMode) {
        if (isLiveMode) return@LaunchedEffect
        while (isPlaying && frames.isNotEmpty()) {
            delay(if (slowMotion) 90L else 36L)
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
                    Text(
                        text = "3D WebGL Crash & Phone Physics Simulator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "360° touch-orbitable 3D PBR vehicle & in-cabin smartphone driven by Gyro + 9-Axis IMU + Barometer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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

            // 2. Interactive Three.js WebGL 3D Physics Viewport
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF060C12)),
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
                                .height(360.dp)
                                .testTag("forensic_3d_viewport")
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        setBackgroundColor(android.graphics.Color.parseColor("#0D1B2A"))
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        setOnTouchListener { view, event ->
                                            when (event.actionMasked) {
                                                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                                    view.parent?.requestDisallowInterceptTouchEvent(true)
                                                }
                                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                                    view.parent?.requestDisallowInterceptTouchEvent(false)
                                                }
                                            }
                                            false
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                                                Log.i(
                                                    "EcoTreadWeb3D",
                                                    "[${cm.messageLevel()}] ${cm.message()} (line ${cm.lineNumber()})"
                                                )
                                                return true
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldInterceptRequest(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): WebResourceResponse? {
                                                val uri = request?.url ?: return null
                                                if (uri.host == LOCAL_FORENSIC_HOST) {
                                                    return serveLocalAssetResponse(ctx, uri.path ?: "")
                                                }
                                                return super.shouldInterceptRequest(view, request)
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?
                                            ) {
                                                Log.e(
                                                    "EcoTreadWeb3D",
                                                    "WebView error on ${request?.url}: ${error?.description}"
                                                )
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                Log.i("EcoTreadWeb3D", "3D Scene page finished: $url")
                                                webPageReady = true
                                            }
                                        }
                                        loadUrl(LOCAL_FORENSIC_SCENE_URL)
                                        onResume()
                                        webViewRef = this
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Non-overlapping Top HUD Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    color = Color(0xCC060D12),
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (currentFrame.isImpactFrame) Color(0xFFFF5252) else Color(0xFF2E8B6E)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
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
                                            color = if (currentFrame.isImpactFrame) Color(0xFFFF6B6B) else Color(0xFF7FFFD4),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "X%.1f Y%.1f Z%.1f",
                                                currentFrame.xMs2,
                                                currentFrame.yMs2,
                                                currentFrame.zMs2
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFBFD7EA),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (currentFrame.phoneDetached) {
                                                "PHONE: BREAKAWAY!"
                                            } else {
                                                "PHONE: LOCKED"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (currentFrame.phoneDetached) Color(0xFFFFB703) else Color(0xFF73E2A7),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    color = Color(0xCC060D12),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = if (isLiveMode) {
                                            String.format(
                                                Locale.US,
                                                "LIVE · P:%+.0f° R:%+.0f°",
                                                currentFrame.vehiclePitchDeg,
                                                currentFrame.vehicleRollDeg
                                            )
                                        } else {
                                            String.format(
                                                Locale.US,
                                                "t %+.2fs · F%02d/%02d",
                                                currentFrame.relativeSeconds,
                                                currentFrame.index + 1,
                                                frames.size
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLiveMode) Color(0xFF7FFFD4) else Color(0xFFE0F2FE),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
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

                        // Camera Presets + X-Ray Cabin Toggle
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
                                        if (webPageReady) {
                                            val js = String.format(
                                                Locale.US,
                                                "window.setCameraPreset && window.setCameraPreset(%.1f, %.1f, %.2f);",
                                                cam.yawDeg,
                                                cam.pitchDeg,
                                                cam.zoom
                                            )
                                            webViewRef?.evaluateJavascript(js, null)
                                        }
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

                        // Live Hand-Control Bar OR Replay Scrubber Controls
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isLiveMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Live Hand & Vehicle Control (${liveTelemetry.activeSensorsSummary})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "Yaw %.0f° · Pitch %+.0f° · Roll %+.0f° · ΔAlt %+.1fm",
                                                currentFrame.vehicleYawDeg,
                                                currentFrame.vehiclePitchDeg,
                                                currentFrame.vehicleRollDeg,
                                                liveTelemetry.elevationDeltaM
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = {
                                            val cur = latestLiveTelemetry
                                            livePoseState = LiveDevicePoseState(
                                                zeroYawDeg = cur.imuYawDeg.toFloat(),
                                                zeroPitchDeg = cur.imuPitchDeg.toFloat(),
                                                zeroRollDeg = cur.imuRollDeg.toFloat(),
                                                isZeroCalibrated = true,
                                                originLat = if (cur.hasGpsFix) cur.currentLat else null,
                                                originLng = if (cur.hasGpsFix) cur.currentLng else null
                                            )
                                            liveCurrentFrame = AccidentPhysicsReconstructor.stepLiveDevicePose(
                                                livePoseState,
                                                cur,
                                                0.033f
                                            ).second
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Recenter Pose", maxLines = 1)
                                    }
                                }
                            } else {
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
                                    text = if (isLiveMode) "Live Hand / Vehicle Sensor Feed" else "Forensic Cause Reconstruction",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                val displayedPeakG = if (isLiveMode) {
                                    max(livePoseState.peakLiveMagnitudeMs2 / 9.81f, currentFrame.resultantG)
                                } else {
                                    cause.peakGForce.toFloat()
                                }
                                Text(
                                    text = String.format(Locale.US, "Peak %.2f G", displayedPeakG),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isLiveMode) {
                                "Tilt, twist, or move your phone in hand to rotate/drive the 3D car & cabin phone in real time (zero preset playback)."
                            } else {
                                cause.primaryCause
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isLiveMode) {
                                ForensicBadgePill(
                                    String.format(Locale.US, "Speed %.1f km/h", currentFrame.speedKmh)
                                )
                                ForensicBadgePill(
                                    String.format(Locale.US, "Yaw %.0f°", currentFrame.vehicleYawDeg)
                                )
                                ForensicBadgePill(
                                    String.format(Locale.US, "Pitch %+.0f°", currentFrame.vehiclePitchDeg)
                                )
                                ForensicBadgePill(
                                    String.format(Locale.US, "Roll %+.0f°", currentFrame.vehicleRollDeg)
                                )
                                ForensicBadgePill(
                                    if (currentFrame.phoneDetached) "Mount Breakaway!" else "Mount Locked"
                                )
                            } else {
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
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        cause.evidenceBullets.forEach { bullet ->
                            Text(
                                text = "• $bullet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = "3D Models: Three.js Ferrari GLB (MIT) + Quaternius Phone GLB (CC0) · IMU: ${liveTelemetry.activeSensorsSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )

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
