package com.example.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccidentImpactAlert
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CrashSosAlertDialog(
    alert: AccidentImpactAlert,
    driverName: String,
    emergencyContactName: String,
    emergencyContactPhone: String,
    onOpen3DForensics: (() -> Unit)? = null,
    onDismissOk: () -> Unit,
    onSosDispatchedFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var secondsRemaining by remember(alert.alertId) {
        mutableIntStateOf(if (alert.impactMagnitudeMs2 > 0.0) 15 else 0)
    }
    var hasAutoDispatched by remember(alert.alertId) { mutableStateOf(false) }

    fun dispatchHelpNow() {
        hasAutoDispatched = true
        SosEmergencyDispatcher.launchEmergencySosMessage(
            context = context,
            alert = alert,
            driverName = driverName,
            emergencyPhone = emergencyContactPhone,
            onError = onSosDispatchedFeedback
        )
        onSosDispatchedFeedback(
            if (emergencyContactPhone.isNotBlank()) {
                "SOS GPS coordinates prepared for ${emergencyContactName.ifBlank { emergencyContactPhone }}."
            } else {
                "SOS GPS share sheet opened for quick emergency dispatch."
            }
        )
    }

    LaunchedEffect(alert.alertId) {
        if (secondsRemaining <= 0) return@LaunchedEffect
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining -= 1
        }
        if (!hasAutoDispatched) {
            dispatchHelpNow()
        }
    }

    AlertDialog(
        onDismissRequest = onDismissOk,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        icon = {
            Icon(
                imageVector = Icons.Filled.LocalHospital,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = if (alert.isSimulatedTest) "Crash Guard SOS Test" else "Emergency Impact Alert!",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (alert.impactMagnitudeMs2 > 0.0) {
                        String.format(
                            Locale.US,
                            "High G-force shock (%.1f G / %.1f m/s²) detected at %.0f km/h.",
                            alert.impactGForce,
                            alert.impactMagnitudeMs2,
                            alert.speedKmh
                        )
                    } else {
                        "Manual Emergency SOS triggered for quick rescue & location sharing."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "GPS: %.5f, %.5f", alert.lat, alert.lng),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Vehicle: ${alert.vehicleLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (emergencyContactPhone.isNotBlank()) {
                                "Contact: ${emergencyContactName.ifBlank { "Saved Contact" }} ($emergencyContactPhone)"
                            } else {
                                "Helpline: 112 (Save an emergency contact in Crash Guard)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (alert.impactMagnitudeMs2 > 0.0) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (secondsRemaining > 0) {
                                "Auto-sending GPS SOS in ${secondsRemaining}s..."
                            } else {
                                "Emergency SOS dispatch triggered."
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        LinearProgressIndicator(
                            progress = { (secondsRemaining / 15f).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            SosEmergencyDispatcher.launchEmergencyCall(
                                context = context,
                                phoneNumber = emergencyContactPhone
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sos_call_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (emergencyContactPhone.isNotBlank()) "Call" else "Call 112", maxLines = 1)
                    }
                    Button(
                        onClick = { dispatchHelpNow() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sos_send_now_button")
                    ) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Send SOS", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismissOk,
                modifier = Modifier.testTag("sos_im_ok_button")
            ) {
                Text("I'm OK · Cancel")
            }
        },
        dismissButton = if (onOpen3DForensics != null) {
            {
                TextButton(
                    onClick = {
                        onDismissOk()
                        onOpen3DForensics()
                    },
                    modifier = Modifier.testTag("sos_open_3d_replay")
                ) {
                    Text("3D Replay")
                }
            }
        } else null
    )
}
