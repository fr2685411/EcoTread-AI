package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import java.util.Locale

data class EcoWidgetSnapshot(
    val vehicleLabel: String = "Tata Nexon Fearless",
    val ecoScore: Int = 75,
    val smoothStreak: Int = 0,
    val brakeWearPercent: Double = 42.0,
    val tireWearPercent: Double = 36.0,
    val savingsInr: Int = 0
)

interface WidgetSyncController {
    fun updateSnapshot(snapshot: EcoWidgetSnapshot)
}

object NoOpWidgetSyncController : WidgetSyncController {
    override fun updateSnapshot(snapshot: EcoWidgetSnapshot) = Unit
}

class AndroidWidgetSyncController(context: Context) : WidgetSyncController {
    private val appContext = context.applicationContext
    private var lastSnapshot: EcoWidgetSnapshot? = null

    override fun updateSnapshot(snapshot: EcoWidgetSnapshot) {
        if (snapshot == lastSnapshot) return
        lastSnapshot = snapshot
        EcoTreadWidgetProvider.saveAndUpdateAll(appContext, snapshot)
    }
}

/**
 * Home screen glanceable EcoTread HUD widget showing active vehicle, Eco-Score, streak & wear.
 */
class EcoTreadWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = loadSnapshot(context)
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId, snapshot)
        }
    }

    companion object {
        private const val PREFS_NAME = "ecotread_widget_prefs"
        private const val KEY_VEHICLE = "vehicle_label"
        private const val KEY_SCORE = "eco_score"
        private const val KEY_STREAK = "smooth_streak"
        private const val KEY_BRAKE = "brake_wear"
        private const val KEY_TIRE = "tire_wear"
        private const val KEY_SAVINGS = "savings_inr"

        fun formatWearLine(snapshot: EcoWidgetSnapshot): String = String.format(
            Locale.US,
            "Pad %.1f%% · Tire %.1f%% · %d-streak",
            snapshot.brakeWearPercent,
            snapshot.tireWearPercent,
            snapshot.smoothStreak
        )

        fun formatSavingsLine(snapshot: EcoWidgetSnapshot): String =
            if (snapshot.savingsInr > 0) {
                "Est. Rs ${snapshot.savingsInr} saved · Tap to open"
            } else {
                "Ready to log non-exhaust telemetry"
            }

        fun saveAndUpdateAll(context: Context, snapshot: EcoWidgetSnapshot) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_VEHICLE, snapshot.vehicleLabel)
                .putInt(KEY_SCORE, snapshot.ecoScore)
                .putInt(KEY_STREAK, snapshot.smoothStreak)
                .putFloat(KEY_BRAKE, snapshot.brakeWearPercent.toFloat())
                .putFloat(KEY_TIRE, snapshot.tireWearPercent.toFloat())
                .putInt(KEY_SAVINGS, snapshot.savingsInr)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, EcoTreadWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id ->
                updateWidget(context, manager, id, snapshot)
            }
        }

        private fun loadSnapshot(context: Context): EcoWidgetSnapshot {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return EcoWidgetSnapshot(
                vehicleLabel = prefs.getString(KEY_VEHICLE, "Tata Nexon Fearless") ?: "Tata Nexon Fearless",
                ecoScore = prefs.getInt(KEY_SCORE, 75),
                smoothStreak = prefs.getInt(KEY_STREAK, 0),
                brakeWearPercent = prefs.getFloat(KEY_BRAKE, 42.0f).toDouble(),
                tireWearPercent = prefs.getFloat(KEY_TIRE, 36.0f).toDouble(),
                savingsInr = prefs.getInt(KEY_SAVINGS, 0)
            )
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            snapshot: EcoWidgetSnapshot
        ) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.ecotread_widget).apply {
                setTextViewText(R.id.widget_score_pill, "Eco ${snapshot.ecoScore}/100")
                setTextViewText(R.id.widget_vehicle_label, snapshot.vehicleLabel)
                setTextViewText(R.id.widget_wear_label, formatWearLine(snapshot))
                setTextViewText(R.id.widget_savings_label, formatSavingsLine(snapshot))
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                setOnClickPendingIntent(R.id.widget_action_btn, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
