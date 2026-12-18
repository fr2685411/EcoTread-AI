package com.example.ui.safety

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.AccidentImpactAlert
import java.util.Locale

/**
 * Formats and dispatches emergency SOS messages and emergency helpline dial intents.
 */
object SosEmergencyDispatcher {

    const val DEFAULT_EMERGENCY_HELPLINE = "112"

    fun buildSosMessage(
        alert: AccidentImpactAlert,
        driverName: String
    ): String {
        val mapsLink = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f", alert.lat, alert.lng)
        val prefix = if (alert.isSimulatedTest) "[TEST SOS ALERT]" else "[EMERGENCY SOS · ECOTREAD CRASH GUARD]"
        return buildString {
            append(prefix)
            append(" Possible vehicle impact detected for ")
            append(driverName.ifBlank { "Driver" })
            append(" (")
            append(alert.vehicleLabel)
            append("). ")
            append(String.format(Locale.US, "Impact: %.1f G (%.1f m/s²) at %.0f km/h. ", alert.impactGForce, alert.impactMagnitudeMs2, alert.speedKmh))
            append("Location: ")
            append(mapsLink)
            append(" — Please call or send assistance immediately.")
        }
    }

    fun launchEmergencyCall(
        context: Context,
        phoneNumber: String
    ): Boolean {
        val target = phoneNumber.trim().ifBlank { DEFAULT_EMERGENCY_HELPLINE }
        return runCatching {
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$target")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)
    }

    fun launchEmergencySosMessage(
        context: Context,
        alert: AccidentImpactAlert,
        driverName: String,
        emergencyPhone: String,
        onError: (String) -> Unit = {}
    ) {
        val body = buildSosMessage(alert, driverName)
        val cleanPhone = emergencyPhone.trim()
        val smsLaunched = if (cleanPhone.isNotBlank()) {
            runCatching {
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanPhone")).apply {
                    putExtra("sms_body", body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(smsIntent)
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (!smsLaunched) {
            runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "URGENT: EcoTread Crash Guard SOS")
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                context.startActivity(
                    Intent.createChooser(shareIntent, "Send Emergency SOS Location")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { err ->
                onError("Unable to open SOS share sheet: ${err.localizedMessage ?: "error"}")
            }
        }
    }
}
