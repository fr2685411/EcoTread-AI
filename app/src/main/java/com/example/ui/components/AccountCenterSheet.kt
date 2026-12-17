package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.prefs.HudAccentTheme
import com.example.data.prefs.SavedAccountEntry
import com.example.data.prefs.ThemeMode
import com.example.navigation.AppLinks
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.sendPhoneOtp
import com.example.ui.auth.signOut
import com.example.ui.auth.verifyPhoneOtp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.EmeraldPrimary
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountCenterSheet(
    currentUser: FirebaseUser?,
    isGuestMode: Boolean,
    guestDisplayName: String,
    savedAccounts: List<SavedAccountEntry>,
    themeMode: ThemeMode,
    accentTheme: HudAccentTheme,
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
        "Local device session · Reports saved offline on device"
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
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Account Center & Theme",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close account center")
                }
            }

            // Active Account Summary
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isGuestMode && currentUser == null) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (isGuestMode && currentUser == null) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentUser == null) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentUser == null) {
                                Icon(
                                    imageVector = Icons.Filled.PersonOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary
                                )
                            } else {
                                Text(
                                    text = activeTitle.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeSub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasPhoneLinked) {
                                Text(
                                    text = "Verified mobile: ${currentUser?.phoneNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            color = if (currentUser == null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = if (currentUser == null) "GUEST" else "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentUser == null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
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
                                label = { Text("Guest Profile Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("guest_nickname_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    onUpdateGuestName(guestNameDraft)
                                    onStatusFeedback("Guest profile name updated.")
                                },
                                modifier = Modifier.height(50.dp)
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            if (localError != null) {
                Text(
                    text = localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Appearance & Theme Controls
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Text(
                            text = "Display Mode & HUD Accent",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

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
                                Text(mode.label)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HudAccentTheme.entries.forEach { accent ->
                            val swatchColor = when (accent) {
                                HudAccentTheme.EMERALD_HUD -> EmeraldPrimary
                                HudAccentTheme.CYAN_PULSE -> CyanTelemetry
                                HudAccentTheme.AMBER_SPORT -> AmberWarning
                                HudAccentTheme.COBALT_EV -> CobaltPrimary
                            }
                            FilterChip(
                                selected = accentTheme == accent,
                                onClick = { onSelectAccentTheme(accent) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                    )
                                },
                                label = { Text(accent.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("accent_chip_${accent.name.lowercase()}")
                            )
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
                            modifier = Modifier.fillMaxWidth(),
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
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            TextButton(
                                onClick = { showLinkPhoneFlow = !showLinkPhoneFlow },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (showLinkPhoneFlow) "Hide" else "Link")
                            }
                        }

                        if (showLinkPhoneFlow) {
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

            // Profiles & Saved Accounts Switcher
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Profiles & Saved Accounts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Dedicated Guest Profile Row when currently signed into a Cloud account
                if (currentUser != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isWorking) {
                                onDismiss()
                                signOut(credentialManager = credentialManager, scope = scope) {
                                    onSwitchToGuestMode()
                                }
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
                                        text = "Offline on-device profile · No cloud sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "Switch",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                savedAccounts.forEach { account ->
                    val isCurrent = currentUser != null && account.uid == currentUser.uid
                    Surface(
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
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
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${account.identifier} · ${account.providerLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Verified App Links & Deep-Link Controls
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
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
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
                                    val testIntent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(sampleCustomLink)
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
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test")
                        }
                    }
                }
            }

            // Account Switch & Sign Out / Exit Guest Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isWorking = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isWorking = false
                                onStatusFeedback("Signed in with Google.")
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
                        .weight(1f)
                        .height(48.dp)
                        .testTag("switch_google_account_button")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (currentUser == null) "Google Sync" else "Switch Google")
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
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("switch_mobile_account_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mobile OTP")
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    if (currentUser != null) {
                        signOut(credentialManager = credentialManager, scope = scope)
                    } else {
                        onExitGuestToSignIn()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("account_center_sign_out")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (currentUser == null) "Exit Guest Mode" else "Sign Out")
            }
        }
    }
}
