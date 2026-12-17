package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.SavedAccountEntry
import com.example.data.prefs.ThemeMode
import com.example.navigation.AppLinks
import com.example.ui.ServerSyncState
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.sendPhoneOtp
import com.example.ui.auth.signOut
import com.example.ui.auth.verifyPhoneOtp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IndigoAccent
import com.example.ui.theme.RoseSportPrimary
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountCenterSheet(
    currentUser: FirebaseUser?,
    isGuestMode: Boolean,
    guestDisplayName: String,
    savedAccounts: List<SavedAccountEntry>,
    themeMode: ThemeMode,
    accentTheme: HudAccentTheme,
    serverSyncState: ServerSyncState? = null,
    activeVehicleLabel: String = "",
    onRetryCloudSync: () -> Unit = {},
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentTheme: (HudAccentTheme) -> Unit,
    onUpdateGuestName: (String) -> Unit,
    onSwitchToGuestMode: () -> Unit,
    onExitGuestToSignIn: () -> Unit,
    onRemoveSavedAccount: (String) -> Unit,
    onStatusFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showLinkPhoneFlow by remember { mutableStateOf(false) }
    var showAppLinksSection by remember { mutableStateOf(false) }
    var phoneDigits by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("+91") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var guestNameDraft by remember(guestDisplayName) { mutableStateOf(guestDisplayName) }
    var isWorking by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeTitle = if (currentUser == null) {
        guestDisplayName
    } else {
        currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@")
            ?: "Driver"
    }
    val activeSub = if (currentUser == null) {
        "Offline device session · Not synced to cloud"
    } else {
        currentUser.email?.takeIf { it.isNotBlank() }
            ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() }
            ?: "UID ${currentUser.uid.take(8)}"
    }
    val hasPhoneLinked = !currentUser?.phoneNumber.isNullOrBlank()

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Sheet Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Account & Theme Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Cloud sync profile, display modes & HUD colors",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_account_center_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close account center")
                }
            }

            // Hero Driver Identity & Cloud Status Card
            Surface(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(
                    1.dp,
                    if (currentUser == null) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = if (currentUser == null) {
                                    listOf(
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.surfaceContainer
                                    )
                                } else {
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surfaceContainer
                                    )
                                }
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentUser == null) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.primary
                                )
                                .border(
                                    2.dp,
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentUser == null) {
                                Icon(
                                    imageVector = Icons.Filled.PersonOutline,
                                    contentDescription = "Guest avatar",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Text(
                                    text = activeTitle.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = activeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (hasPhoneLinked) {
                                Text(
                                    text = "Verified mobile: ${currentUser.phoneNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val statusLabel = when {
                            currentUser == null -> "GUEST"
                            serverSyncState is ServerSyncState.CloudError -> "RETRY"
                            serverSyncState is ServerSyncState.Syncing -> "SYNCING"
                            else -> "CLOUD"
                        }
                        Surface(
                            color = when {
                                currentUser == null -> MaterialTheme.colorScheme.secondaryContainer
                                serverSyncState is ServerSyncState.CloudError -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    currentUser == null -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                    serverSyncState is ServerSyncState.CloudError -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                }
                            )
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    currentUser == null -> MaterialTheme.colorScheme.onSecondaryContainer
                                    serverSyncState is ServerSyncState.CloudError -> MaterialTheme.colorScheme.onErrorContainer
                                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Active Garage & Live Server Status Pills inside Hero
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeVehicleLabel.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DirectionsCar,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = activeVehicleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (serverSyncState != null) {
                            val syncText = when (serverSyncState) {
                                is ServerSyncState.CloudSynced -> "${serverSyncState.tripsCount} trips synced"
                                is ServerSyncState.LocalGuestOnly -> "${serverSyncState.localTripsCount} local trips"
                                is ServerSyncState.Syncing -> "Syncing..."
                                is ServerSyncState.CloudError -> "Sync paused"
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.clickable(enabled = currentUser != null) {
                                    onRetryCloudSync()
                                    onStatusFeedback("Syncing profile & trips with Firebase server...")
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = when (serverSyncState) {
                                            is ServerSyncState.CloudSynced -> Icons.Filled.CloudDone
                                            is ServerSyncState.LocalGuestOnly -> Icons.Filled.CloudOff
                                            is ServerSyncState.Syncing -> Icons.Filled.CloudSync
                                            is ServerSyncState.CloudError -> Icons.Outlined.WarningAmber
                                        },
                                        contentDescription = null,
                                        tint = when (serverSyncState) {
                                            is ServerSyncState.CloudSynced -> MaterialTheme.colorScheme.primary
                                            is ServerSyncState.CloudError -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = syncText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (currentUser == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = guestNameDraft,
                                onValueChange = { guestNameDraft = it.take(32) },
                                label = { Text("Guest Driver Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("guest_nickname_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    onUpdateGuestName(guestNameDraft)
                                    onStatusFeedback("Guest profile name updated.")
                                },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("save_guest_name_button")
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            if (localError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Account error",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Theme Studio Card (Display Mode + 2-Column Swatch Grid + Live Preview)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Theme Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${themeMode.label} · ${accentTheme.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = when (themeMode) {
                                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                                    ThemeMode.SYSTEM -> Icons.Filled.AutoAwesome
                                    else -> Icons.Filled.DarkMode
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = "Display Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = ThemeMode.entries.size
                                ),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }

                    Text(
                        text = "Cockpit Accent Palette",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Clean 2-column swatch cards (avoids FlowRow OEM compatibility issues)
                    val rows = remember { HudAccentTheme.entries.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { accent ->
                                    AccentThemeSwatchCard(
                                        accent = accent,
                                        selected = accentTheme == accent,
                                        onClick = { onSelectAccentTheme(accent) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("accent_chip_${accent.name.lowercase()}")
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Live Theme Preview Strip
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live HUD Preview",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (accentTheme == HudAccentTheme.MATERIAL_YOU && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                        "Wallpaper Dynamic active on Android 12+ (Eco fallback on this API)"
                                    } else {
                                        "Primary, secondary & surface tokens applied instantly"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "ECO 92",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "EV",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Profiles & Account Switcher
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Profiles & Saved Accounts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (currentUser != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = !isWorking) {
                                    onSwitchToGuestMode()
                                    onDismiss()
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                                .testTag("switch_to_guest_profile_row")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Column {
                                        Text(
                                            text = guestDisplayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Switch to offline device profile",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "Switch",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    if (savedAccounts.isEmpty()) {
                        Text(
                            text = "Sign in with Google below to save your account for one-tap switching and cloud sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    savedAccounts.forEach { account ->
                        val isCurrent = currentUser != null && account.uid == currentUser.uid
                        Surface(
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = !isCurrent && !isWorking) {
                                    if (account.providerLabel.contains("Mobile")) {
                                        onDismiss()
                                        if (currentUser != null) {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        } else {
                                            onExitGuestToSignIn()
                                        }
                                    } else {
                                        isWorking = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                isWorking = false
                                                onStatusFeedback("Switched account.")
                                                onDismiss()
                                            },
                                            onAuthError = { msg ->
                                                isWorking = false
                                                localError = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = { isWorking = false }
                                        )
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (account.providerLabel.contains("Mobile")) {
                                            Icons.Filled.PhoneAndroid
                                        } else {
                                            Icons.Filled.AccountCircle
                                        },
                                        contentDescription = null,
                                        tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = account.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${account.identifier} · ${account.providerLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Current account",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    IconButton(onClick = { onRemoveSavedAccount(account.uid) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove saved account",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Link Mobile Number Option (for signed-in accounts)
            if (currentUser != null && !hasPhoneLinked) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showLinkPhoneFlow = !showLinkPhoneFlow },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Link Mobile Number (OTP)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showLinkPhoneFlow) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showLinkPhoneFlow) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showLinkPhoneFlow) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (verificationId == null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = countryCode,
                                            onValueChange = { countryCode = it.filter { c -> c.isDigit() || c == '+' }.take(5) },
                                            label = { Text("Code") },
                                            singleLine = true,
                                            modifier = Modifier.width(84.dp)
                                        )
                                        OutlinedTextField(
                                            value = phoneDigits,
                                            onValueChange = { phoneDigits = it.filter(Char::isDigit).take(12) },
                                            label = { Text("Mobile Number") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val cc = countryCode.trim().let { if (it.startsWith("+")) it else "+$it" }
                                            val digits = phoneDigits.filter(Char::isDigit)
                                            if (digits.length < 8) {
                                                localError = "Enter a valid mobile number."
                                                return@Button
                                            }
                                            localError = null
                                            isWorking = true
                                            sendPhoneOtp(
                                                context = context,
                                                phoneNumberE164 = "$cc$digits",
                                                scope = scope,
                                                linkToCurrentUser = true,
                                                onCodeSent = { vId, _ ->
                                                    isWorking = false
                                                    verificationId = vId
                                                },
                                                onAutoSignedIn = {
                                                    isWorking = false
                                                    showLinkPhoneFlow = false
                                                    onStatusFeedback("Mobile number linked to your account.")
                                                },
                                                onError = { err ->
                                                    isWorking = false
                                                    localError = err
                                                }
                                            )
                                        },
                                        enabled = !isWorking && phoneDigits.length >= 8,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        if (isWorking) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Filled.Sms, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Send Linking OTP")
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = otpCode,
                                        onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                        label = { Text("Enter 6-Digit OTP") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            val vId = verificationId ?: return@Button
                                            isWorking = true
                                            verifyPhoneOtp(
                                                verificationId = vId,
                                                smsCode = otpCode,
                                                scope = scope,
                                                linkToCurrentUser = true,
                                                onSuccess = {
                                                    isWorking = false
                                                    verificationId = null
                                                    otpCode = ""
                                                    showLinkPhoneFlow = false
                                                    onStatusFeedback("Mobile number linked successfully.")
                                                },
                                                onError = { err ->
                                                    isWorking = false
                                                    localError = err
                                                }
                                            )
                                        },
                                        enabled = !isWorking && otpCode.length == 6,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text(if (isWorking) "Linking..." else "Verify & Link Mobile")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Verified Android App Links Section
            val sampleHttpsLink = remember {
                AppLinks.buildAppLinkUrl(pathSegment = "map", label = "EcoTread Live Map")
            }
            val sampleCustomLink = remember {
                AppLinks.buildCustomDeepLinkUrl(pathSegment = "map", label = "EcoTread Live Map")
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { showAppLinksSection = !showAppLinksSection }
                            .testTag("toggle_app_links_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Verified Android App Links",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (showAppLinksSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showAppLinksSection) "Hide app links" else "Show app links",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = showAppLinksSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = sampleHttpsLink,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Deep URI: $sampleCustomLink",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(sampleHttpsLink))
                                        onStatusFeedback("App Link copied to clipboard.")
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(
                                    onClick = {
                                        AppLinks.shareAppLink(
                                            context = context,
                                            title = "Open EcoTread AI Live Map",
                                            httpsUrl = sampleHttpsLink,
                                            customUrl = sampleCustomLink
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share")
                                }
                                OutlinedButton(
                                    onClick = {
                                        try {
                                            val testIntent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(sampleCustomLink)
                                            ).setPackage(context.packageName)
                                            context.startActivity(testIntent)
                                            onDismiss()
                                        } catch (_: Exception) {
                                            onStatusFeedback("Deep link intent failed.")
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("test_deep_link_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Test")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Primary Account Actions Footer
            Button(
                onClick = {
                    isWorking = true
                    localError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isWorking = false
                            onStatusFeedback("Signed in with Google & cloud sync enabled.")
                            onDismiss()
                        },
                        onAuthError = { err ->
                            isWorking = false
                            localError = err
                        },
                        scope = scope,
                        onAuthCancelled = { isWorking = false }
                    )
                },
                enabled = !isWorking,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("switch_google_account_button")
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connecting Google Account...")
                } else {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (currentUser == null) "Sign In with Google & Sync to Server" else "Switch Google Account")
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    if (currentUser != null) {
                        signOut(credentialManager = credentialManager, scope = scope)
                    } else {
                        onExitGuestToSignIn()
                    }
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("account_center_sign_out")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (currentUser == null) "Exit Guest Mode" else "Sign Out")
            }
        }
    }
}

@Composable
private fun AccentThemeSwatchCard(
    accent: HudAccentTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primarySwatch: Color
    val secondarySwatch: Color
    when (accent) {
        HudAccentTheme.EMERALD_HUD -> {
            primarySwatch = EmeraldPrimary
            secondarySwatch = AmberWarning
        }
        HudAccentTheme.CYAN_PULSE -> {
            primarySwatch = CyanTelemetry
            secondarySwatch = IndigoAccent
        }
        HudAccentTheme.AMBER_SPORT -> {
            primarySwatch = AmberWarning
            secondarySwatch = EmeraldPrimary
        }
        HudAccentTheme.COBALT_EV -> {
            primarySwatch = CobaltPrimary
            secondarySwatch = TealAccent
        }
        HudAccentTheme.VIOLET_TURBO -> {
            primarySwatch = VioletPrimary
            secondarySwatch = CyanTelemetry
        }
        HudAccentTheme.CRIMSON_GT -> {
            primarySwatch = RoseSportPrimary
            secondarySwatch = AmberWarning
        }
        HudAccentTheme.MATERIAL_YOU -> {
            primarySwatch = MaterialTheme.colorScheme.primary
            secondarySwatch = MaterialTheme.colorScheme.tertiary
        }
    }

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Dual-tone palette swatch pill
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(primarySwatch, secondarySwatch)
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = accent.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = accent.tagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
