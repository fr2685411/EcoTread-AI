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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.data.model.FreeDriveControlInput
import com.example.data.model.FreeDriveState
import com.example.data.model.LiveDevicePoseState
import com.example.data.model.VehicleProfile
import com.example.data.sensor.LiveTelemetryState
import com.example.data.sensor.TelemetrySamplePoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.ByteArrayInputStream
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
        return WebResourceResponse("image/x-icon", null, 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))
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
    isFullscreen: Boolean = false,
    onToggleFullscreen: (Boolean) -> Unit = {},
    onSetLivePreviewActive: (Boolean) -> Unit = {},
    onAskAssistant: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedPreset by remember {
        mutableStateOf(initialPreset ?: AccidentScenarioPreset.FREE_DRIVE)
    }
    val isLiveMode = selectedPreset == AccidentScenarioPreset.LIVE_BLACK_BOX
    val isFreeDriveMode = selectedPreset == AccidentScenarioPreset.FREE_DRIVE

    BackHandler(enabled = isFullscreen) {
        onToggleFullscreen(false)
    }

    LaunchedEffect(initialPreset) {
        if (initialPreset != null) {
            selectedPreset = initialPreset
        }
    }

    LaunchedEffect(isLiveMode) {
        onSetLivePreviewActive(isLiveMode)
    }

    val latestLiveTelemetry by rememberUpdatedState(liveTelemetry)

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

    // Interactive Free Test Drive State + Holdable Controls
    var freeDriveState by remember(isFreeDriveMode) { mutableStateOf(FreeDriveState()) }
    var freeDriveFrame by remember(isFreeDriveMode) {
        mutableStateOf(
            AccidentPhysicsReconstructor.stepFreeDrive(FreeDriveState(), FreeDriveControlInput(), 0.033f).second
        )
    }
    var freeCruiseSpeedKmh by remember(isFreeDriveMode) { mutableFloatStateOf(0f) }

    val leftSteerInteraction = remember { MutableInteractionSource() }
    val rightSteerInteraction = remember { MutableInteractionSource() }
    val gasInteraction = remember { MutableInteractionSource() }
    val brakeInteraction = remember { MutableInteractionSource() }
    val revInteraction = remember { MutableInteractionSource() }

    val isLeftSteerPressed by leftSteerInteraction.collectIsPressedAsState()
    val isRightSteerPressed by rightSteerInteraction.collectIsPressedAsState()
    val isGasPressed by gasInteraction.collectIsPressedAsState()
    val isBrakePressed by brakeInteraction.collectIsPressedAsState()
    val isRevPressed by revInteraction.collectIsPressedAsState()

    val steerState by rememberUpdatedState(
        (if (isLeftSteerPressed) -1f else 0f) + (if (isRightSteerPressed) 1f else 0f)
    )
    val gasState by rememberUpdatedState(if (isGasPressed) 1f else 0f)
    val brakeState by rememberUpdatedState(if (isBrakePressed) 1f else 0f)
    val revState by rememberUpdatedState(if (isRevPressed) 1f else 0f)
    val cruiseState by rememberUpdatedState(freeCruiseSpeedKmh)

    LaunchedEffect(isFreeDriveMode) {
        if (!isFreeDriveMode) return@LaunchedEffect
        while (isActive) {
            delay(33L)
            val input = FreeDriveControlInput(
                throttle = gasState,
                brake = brakeState,
                reverse = revState,
                steerInput = steerState,
                targetCruiseKmh = if (cruiseState > 1f) cruiseState else null
            )
            val (nextSt, nextFr) = AccidentPhysicsReconstructor.stepFreeDrive(
                prev = freeDriveState,
                input = input,
                dtSeconds = 0.033f
            )
            freeDriveState = nextSt
            freeDriveFrame = nextFr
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
    val currentFrame = when {
        isLiveMode -> liveCurrentFrame
        isFreeDriveMode -> freeDriveFrame
        else -> playbackFrame
    }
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

    LaunchedEffect(webPageReady, selectedPreset, peakFrame.vehiclePosX, peakFrame.vehiclePosZ) {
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

    LaunchedEffect(isPlaying, slowMotion, simulation, isLiveMode, isFreeDriveMode) {
        if (isLiveMode || isFreeDriveMode) return@LaunchedEffect
        while (isPlaying && frames.isNotEmpty()) {
            delay(if (slowMotion) 90L else 36L)
            currentFrameIdx = (currentFrameIdx + 1) % frames.size
        }
    }

    // Keep single live WebView across portrait card <-> fullscreen landscape transitions
    val sharedWebGlSurface = remember {
        movableContentOf {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.parseColor("#132638"))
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
        }
    }

    val resetFreeDrive: () -> Unit = {
        freeCruiseSpeedKmh = 0f
        val st = FreeDriveState()
        freeDriveState = st
        freeDriveFrame = AccidentPhysicsReconstructor.stepFreeDrive(st, FreeDriveControlInput(), 0.033f).second
    }

    val recenterLivePose: () -> Unit = {
        val cur = latestLiveTelemetry
        livePoseState = LiveDevicePoseState(
            zeroYawDeg = cur.imuYawDeg.toFloat(),
            zeroPitchDeg = cur.imuPitchDeg.toFloat(),
            zeroRollDeg = cur.imuRollDeg.toFloat(),
            isZeroCalibrated = true,
            originLat = if (cur.hasGpsFix) cur.currentLat else null,
            originLng = if (cur.hasGpsFix) cur.currentLng else null
        )
        liveCurrentFrame = AccidentPhysicsReconstructor.stepLiveDevicePose(livePoseState, cur, 0.033f).second
    }

    val applyCameraPreset: (CameraPreset3D) -> Unit = { cam ->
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
    }

    if (isFullscreen) {
        // True Edge-to-Edge Fullscreen Landscape Mode with ALL controls overlaid
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A141E))
                .testTag("forensic_fullscreen_container")
        ) {
            sharedWebGlSurface()

            // Top Floating Cockpit Bar: Telemetry HUD + Presets + Camera + X-Ray + Exit
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Telemetry Pill
                    Surface(
                        color = Color(0xCC060D12),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (currentFrame.isImpactFrame) Color(0xFFFF5252) else Color(0xFF2E8B6E)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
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
                                    "X%.1f Y%.1f Z%.1f",
                                    currentFrame.xMs2,
                                    currentFrame.yMs2,
                                    currentFrame.zMs2
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBFD7EA)
                            )
                            Text(
                                text = if (currentFrame.phoneDetached) "PHONE: BREAKAWAY!" else "PHONE: LOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (currentFrame.phoneDetached) Color(0xFFFFB703) else Color(0xFF73E2A7)
                            )
                        }
                    }

                    // Camera + X-Ray Pills (scrollable middle strip so Exit stays pinned on right)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CameraPreset3D.entries.forEach { cam ->
                            Surface(
                                onClick = { applyCameraPreset(cam) },
                                color = Color(0xCC0D1B2A),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, Color(0xFF335C7D))
                            ) {
                                Text(
                                    text = cam.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2F1FF),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = { xRayCabin = !xRayCabin },
                            color = if (xRayCabin) Color(0xCC115E4B) else Color(0xCC0D1B2A),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, if (xRayCabin) Color(0xFF4ADE80) else Color(0xFF475569))
                        ) {
                            Text(
                                text = if (xRayCabin) "X-Ray ON" else "X-Ray OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Always-visible Exit Fullscreen Pill
                    Surface(
                        onClick = { onToggleFullscreen(false) },
                        color = Color(0xDDB91C1C),
                        shape = CircleShape,
                        modifier = Modifier.testTag("forensic_exit_fullscreen_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.FullscreenExit,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Exit", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }

                // Scenario Selector Chips Strip
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccidentScenarioPreset.entries.forEach { preset ->
                        val selected = selectedPreset == preset
                        Surface(
                            onClick = {
                                selectedPreset = preset
                                currentFrameIdx = 0
                                isPlaying = true
                            },
                            color = if (selected) Color(0xE6DC2626) else Color(0xB309131C),
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color(0xFFFF8A8A) else Color(0xFF334155)
                            )
                        ) {
                            Text(
                                text = preset.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Floating Control Deck
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                when {
                    isFreeDriveMode -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            // Bottom-Left: Steering Wheel Buttons + Hazard Badge
                            Surface(
                                color = Color(0xBF060D12),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, Color(0xFF2E8B6E))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${freeDriveState.hazardAlertLabel} · Steer ${String.format(Locale.US, "%+.0f°", currentFrame.vehicleYawDeg)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF7FFFD4)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = {},
                                            interactionSource = leftSteerInteraction,
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Steer Left")
                                            Text("LEFT", fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = {},
                                            interactionSource = rightSteerInteraction,
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("RIGHT", fontWeight = FontWeight.Bold)
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Steer Right")
                                        }
                                        FilledTonalButton(
                                            onClick = resetFreeDrive,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Replay, contentDescription = "Reset Car", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            // Bottom-Right: Cruise Speed Slider + Rev / Brake / Gas Pedals
                            Surface(
                                color = Color(0xBF060D12),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, Color(0xFF335C7D))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 320.dp)
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Target Speed: ${freeCruiseSpeedKmh.toInt()} km/h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFE0F2FE)
                                        )
                                        if (freeCruiseSpeedKmh > 1f) {
                                            Text(
                                                text = "Cruise ON",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF4ADE80)
                                            )
                                        }
                                    }
                                    Slider(
                                        value = freeCruiseSpeedKmh,
                                        onValueChange = { freeCruiseSpeedKmh = it },
                                        valueRange = 0f..110f,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(26.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(
                                            onClick = { freeCruiseSpeedKmh = 0f },
                                            interactionSource = revInteraction,
                                            modifier = Modifier.height(46.dp)
                                        ) {
                                            Text("REV", fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { freeCruiseSpeedKmh = 0f },
                                            interactionSource = brakeInteraction,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                            modifier = Modifier.height(46.dp)
                                        ) {
                                            Text("BRAKE", fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = {},
                                            interactionSource = gasInteraction,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                            modifier = Modifier.height(46.dp)
                                        ) {
                                            Text("GAS", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    isLiveMode -> {
                        Surface(
                            color = Color(0xCC060D12),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, Color(0xFF2E8B6E)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "LIVE IMU (%s) · Yaw %.0f° · Pitch %+.0f° · Roll %+.0f° · ΔAlt %+.1fm",
                                        liveTelemetry.activeSensorsSummary,
                                        currentFrame.vehicleYawDeg,
                                        currentFrame.vehiclePitchDeg,
                                        currentFrame.vehicleRollDeg,
                                        liveTelemetry.elevationDeltaM
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBFD7EA),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Button(
                                    onClick = recenterLivePose,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Recenter Pose")
                                }
                            }
                        }
                    }

                    else -> {
                        Surface(
                            color = Color(0xCC060D12),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, Color(0xFF335C7D)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(onClick = { isPlaying = !isPlaying }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Play or pause",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    currentFrameIdx = 0
                                    isPlaying = true
                                }) {
                                    Icon(Icons.Filled.Replay, contentDescription = "Replay", tint = Color.White)
                                }
                                Slider(
                                    value = currentFrameIdx.toFloat(),
                                    onValueChange = {
                                        isPlaying = false
                                        currentFrameIdx = it.toInt().coerceIn(0, (frames.size - 1).coerceAtLeast(0))
                                    },
                                    valueRange = 0f..(frames.size - 1).coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = slowMotion,
                                    onClick = { slowMotion = !slowMotion },
                                    label = { Text(if (slowMotion) "0.25x" else "1x") }
                                )
                                OutlinedButton(
                                    onClick = {
                                        isPlaying = false
                                        currentFrameIdx = simulation.causeReport.peakImpactIndex
                                    },
                                    modifier = Modifier.height(34.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) {
                                    Text("Peak", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // Standard Portrait Mode Scrollable Lab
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3D WebGL Crash & Free Drive Lab",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "360° orbitable 3D city circuit, Free Drive pedals, live handheld IMU & crash forensics.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onToggleFullscreen(true) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("forensic_fullscreen_button")
                        ) {
                            Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Landscape", maxLines = 1)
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
                                .height(340.dp)
                                .testTag("forensic_3d_viewport")
                        ) {
                            sharedWebGlSurface()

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

                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        color = Color(0xCC060D12),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = when {
                                                isLiveMode -> String.format(
                                                    Locale.US,
                                                    "LIVE · P:%+.0f° R:%+.0f°",
                                                    currentFrame.vehiclePitchDeg,
                                                    currentFrame.vehicleRollDeg
                                                )
                                                isFreeDriveMode -> String.format(
                                                    Locale.US,
                                                    "HDG %.0f° · %s",
                                                    currentFrame.vehicleYawDeg,
                                                    if (freeDriveState.speedMs < -0.1f) "REV" else "DRV"
                                                )
                                                else -> String.format(
                                                    Locale.US,
                                                    "t %+.2fs · F%02d/%02d",
                                                    currentFrame.relativeSeconds,
                                                    currentFrame.index + 1,
                                                    frames.size
                                                )
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isLiveMode || isFreeDriveMode) Color(0xFF7FFFD4) else Color(0xFFE0F2FE),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = { onToggleFullscreen(true) },
                                        color = Color(0xCC0D1B2A),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, Color(0xFF38BDF8))
                                    ) {
                                        Icon(
                                            Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen landscape",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(18.dp)
                                        )
                                    }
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
                                    onClick = { applyCameraPreset(cam) },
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

                        // Mode-Specific Control Deck (Free Drive / Live IMU / Crash Replay)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                isFreeDriveMode -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Cruise Speed: ${freeCruiseSpeedKmh.toInt()} km/h (${freeDriveState.hazardAlertLabel})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        OutlinedButton(
                                            onClick = resetFreeDrive,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Reset Car", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Slider(
                                        value = freeCruiseSpeedKmh,
                                        onValueChange = { freeCruiseSpeedKmh = it },
                                        valueRange = 0f..110f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilledTonalButton(
                                            onClick = {},
                                            interactionSource = leftSteerInteraction,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("free_drive_left")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                                            Text("Steer", maxLines = 1)
                                        }
                                        FilledTonalButton(
                                            onClick = {},
                                            interactionSource = rightSteerInteraction,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("free_drive_right")
                                        ) {
                                            Text("Steer", maxLines = 1)
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                                        }
                                        FilledTonalButton(
                                            onClick = { freeCruiseSpeedKmh = 0f },
                                            interactionSource = revInteraction,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("REV", fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { freeCruiseSpeedKmh = 0f },
                                            interactionSource = brakeInteraction,
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("BRAKE", maxLines = 1)
                                        }
                                        Button(
                                            onClick = {},
                                            interactionSource = gasInteraction,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("free_drive_gas")
                                        ) {
                                            Text("GAS", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }

                                isLiveMode -> {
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
                                            onClick = recenterLivePose,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(38.dp)
                                        ) {
                                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Recenter Pose", maxLines = 1)
                                        }
                                    }
                                }

                                else -> {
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
                                    text = when {
                                        isFreeDriveMode -> "Free Drive Proving-Ground Telemetry"
                                        isLiveMode -> "Live Hand / Vehicle Sensor Feed"
                                        else -> "Forensic Cause Reconstruction"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                val displayedPeakG = when {
                                    isFreeDriveMode -> max(freeDriveState.peakGForce, currentFrame.resultantG)
                                    isLiveMode -> max(livePoseState.peakLiveMagnitudeMs2 / 9.81f, currentFrame.resultantG)
                                    else -> cause.peakGForce.toFloat()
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
                            text = when {
                                isFreeDriveMode -> "Drive over the Speed Breaker (Z+4.5), 4-Way Intersection (Z+15), and Pothole Crater (Z+25.4) or test Landscape Cockpit mode."
                                isLiveMode -> "Tilt, twist, or move your phone in hand to rotate/drive the 3D car & cabin phone in real time (zero preset playback)."
                                else -> cause.primaryCause
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isLiveMode || isFreeDriveMode) {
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
