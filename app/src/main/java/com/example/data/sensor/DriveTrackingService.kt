package com.example.data.sensor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Snapshot rendered inside the ongoing Foreground Service drive notification.
 */
data class DriveNotificationState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val isWalkAndStopMode: Boolean = false,
    val vehicleLabel: String = "EcoTread Vehicle",
    val speedKmh: Double = 0.0,
    val distanceKm: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val capturedEventsCount: Int = 0,
    val estimatedBrakeWearPercent: Double = 0.0,
    val estimatedTireWearPercent: Double = 0.0
)

/**
 * Commands dispatched from notification action buttons back to [com.example.ui.EcoTreadViewModel].
 */
sealed interface DriveServiceCommand {
    data object PauseResume : DriveServiceCommand
    data object StopAndAnalyze : DriveServiceCommand
}

/**
 * Lightweight shared bridge between UI/ViewModel and [DriveTrackingService].
 */
object DriveServiceBridge {
    private val _statusFlow = MutableStateFlow(DriveNotificationState())
    val statusFlow: StateFlow<DriveNotificationState> = _statusFlow.asStateFlow()

    private val _commands = MutableSharedFlow<DriveServiceCommand>(extraBufferCapacity = 8)
    val commands: SharedFlow<DriveServiceCommand> = _commands.asSharedFlow()

    fun updateStatus(state: DriveNotificationState) {
        _statusFlow.value = state
    }

    fun emitCommand(command: DriveServiceCommand) {
        _commands.tryEmit(command)
    }
}

/**
 * Abstraction over [DriveTrackingService] lifecycle so unit tests can use [NoOpDriveServiceController].
 */
interface DriveServiceController {
    fun syncState(state: DriveNotificationState)
    fun stop()
}

object NoOpDriveServiceController : DriveServiceController {
    override fun syncState(state: DriveNotificationState) {
        DriveServiceBridge.updateStatus(state)
    }

    override fun stop() {
        DriveServiceBridge.updateStatus(DriveNotificationState(isActive = false))
    }
}

class AndroidDriveServiceController(context: Context) : DriveServiceController {
    private val appContext = context.applicationContext
    private var serviceStarted = false

    override fun syncState(state: DriveNotificationState) {
        DriveServiceBridge.updateStatus(state)
        if (!state.isActive) {
            stop()
            return
        }
        if (!serviceStarted) {
            serviceStarted = true
            DriveTrackingService.startOrUpdate(appContext)
        }
    }

    override fun stop() {
        DriveServiceBridge.updateStatus(DriveNotificationState(isActive = false))
        if (serviceStarted) {
            serviceStarted = false
            DriveTrackingService.stopService(appContext)
        }
    }
}

/**
 * Pure formatting helpers for live notification title, body, and elapsed clock strings.
 */
object DriveNotificationFormatter {
    fun formatTitle(state: DriveNotificationState): String = when {
        state.isPaused -> "EcoTread Paused · ${state.vehicleLabel}"
        state.isWalkAndStopMode -> "Walk & Stop Test · ${state.vehicleLabel}"
        else -> "EcoTread Live · ${state.vehicleLabel}"
    }

    fun formatBody(state: DriveNotificationState): String {
        val elapsed = formatDuration(state.elapsedSeconds)
        return String.format(
            Locale.US,
            "%.0f km/h · %.2f km · %s · %d evt · Pad %.1f%%",
            state.speedKmh,
            state.distanceKm,
            elapsed,
            state.capturedEventsCount,
            state.estimatedBrakeWearPercent
        )
    }

    fun formatDuration(elapsedSeconds: Long): String {
        val clamped = elapsedSeconds.coerceAtLeast(0L)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

/**
 * Foreground service keeping 3-axis accelerometer and GPS location callbacks alive while backgrounded.
 */
class DriveTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var lastNotifyMs = 0L
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopForegroundCompat()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_RESUME -> {
                DriveServiceBridge.emitCommand(DriveServiceCommand.PauseResume)
                val updated = DriveServiceBridge.statusFlow.value.let {
                    if (it.isActive) it.copy(isPaused = !it.isPaused) else it
                }
                DriveServiceBridge.updateStatus(updated)
                if (updated.isPaused) releaseWakeLock() else acquireWakeLock()
                promoteOrUpdateNotification(updated, forceImmediate = true)
                return START_STICKY
            }
            ACTION_STOP_AND_ANALYZE -> {
                DriveServiceBridge.emitCommand(DriveServiceCommand.StopAndAnalyze)
                stopForegroundCompat()
                return START_NOT_STICKY
            }
            else -> {
                val snapshot = DriveServiceBridge.statusFlow.value
                if (!snapshot.isPaused) acquireWakeLock() else releaseWakeLock()
                promoteOrUpdateNotification(snapshot, forceImmediate = true)
                startObservingState()
                return START_STICKY
            }
        }
    }

    private fun startObservingState() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            DriveServiceBridge.statusFlow.collect { state ->
                if (!state.isActive) {
                    stopForegroundCompat()
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyMs >= 1000L) {
                        lastNotifyMs = now
                        postNotification(buildNotification(state))
                    }
                }
            }
        }
    }

    private fun promoteOrUpdateNotification(state: DriveNotificationState, forceImmediate: Boolean) {
        val notification = buildNotification(state)
        val hasLocation = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (hasLocation) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
            if (forceImmediate) {
                lastNotifyMs = System.currentTimeMillis()
            }
        } catch (_: SecurityException) {
            // Fallback gracefully if OEM revokes background foreground-location permission mid-call.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                }.onFailure { stopSelf() }
            } else {
                stopSelf()
            }
        }
    }

    private fun buildNotification(state: DriveNotificationState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeIntent = Intent(this, DriveTrackingService::class.java).apply {
            action = ACTION_PAUSE_RESUME
        }
        val pauseResumePendingIntent = PendingIntent.getService(
            this,
            101,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, DriveTrackingService::class.java).apply {
            action = ACTION_STOP_AND_ANALYZE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseLabel = if (state.isPaused) "Resume" else "Pause"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(DriveNotificationFormatter.formatTitle(state))
            .setContentText(DriveNotificationFormatter.formatBody(state))
            .setStyle(NotificationCompat.BigTextStyle().bigText(DriveNotificationFormatter.formatBody(state)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent)
            .addAction(0, pauseLabel, pauseResumePendingIntent)
            .addAction(0, "Stop & Analyze", stopPendingIntent)
            .build()
    }

    private fun postNotification(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val mgr = getSystemService(NotificationManager::class.java) ?: return
        mgr.notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live Drive Telemetry",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live EcoTread speed, distance, and pause/stop controls while recording."
                setShowBadge(false)
            }
            val mgr = getSystemService(NotificationManager::class.java)
            mgr?.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            val pm = getSystemService(PowerManager::class.java) ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EcoTread:LiveDriveWakeLock").apply {
                setReferenceCounted(false)
                acquire(6L * 60L * 60L * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun stopForegroundCompat() {
        releaseWakeLock()
        observerJob?.cancel()
        observerJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseWakeLock()
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            val pm = context.getSystemService(PowerManager::class.java) ?: return true
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }

        fun requestIgnoreBatteryOptimizations(context: Context) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
        const val CHANNEL_ID = "ecotread_live_drive"
        const val NOTIFICATION_ID = 2371
        const val ACTION_START_OR_UPDATE = "com.example.action.DRIVE_START_OR_UPDATE"
        const val ACTION_PAUSE_RESUME = "com.example.action.DRIVE_PAUSE_RESUME"
        const val ACTION_STOP_AND_ANALYZE = "com.example.action.DRIVE_STOP_AND_ANALYZE"
        const val ACTION_STOP_SERVICE = "com.example.action.DRIVE_STOP_SERVICE"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, DriveTrackingService::class.java).apply {
                action = ACTION_START_OR_UPDATE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, DriveTrackingService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            runCatching { context.startService(intent) }
        }
    }
}
