package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.prefs.SavedAccountEntry
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private fun resolveWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

private const val TAG = "Auth"

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun buildSavedAccountEntry(user: FirebaseUser): SavedAccountEntry {
    val providers = user.providerData.map { it.providerId }
    val providerLabel = when {
        providers.contains("google.com") && providers.contains("phone") -> "Google + Mobile"
        providers.contains("phone") -> "Mobile OTP"
        else -> "Google"
    }
    val identifier = user.email?.takeIf { it.isNotBlank() }
        ?: user.phoneNumber?.takeIf { it.isNotBlank() }
        ?: user.uid.take(10)
    val displayName = user.displayName?.takeIf { it.isNotBlank() }
        ?: user.phoneNumber?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
        ?: "Driver"

    return SavedAccountEntry(
        uid = user.uid,
        displayName = displayName,
        identifier = identifier,
        providerLabel = providerLabel,
        lastUsedMs = System.currentTimeMillis()
    )
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Firebase is not configured in this local build (add app/google-services.json or continue in Guest Mode).")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found (add app/google-services.json)")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun sendPhoneOtp(
    context: Context,
    phoneNumberE164: String,
    scope: CoroutineScope,
    linkToCurrentUser: Boolean = false,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoSignedIn: () -> Unit,
    onError: (String) -> Unit
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onError("Firebase is not configured in this local build (add app/google-services.json or continue in Guest Mode).")
        return
    }
    val activity = context.findActivity() ?: run {
        onError("Unable to start mobile verification without an Activity context.")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                applyPhoneCredential(
                    credential = credential,
                    linkToCurrentUser = linkToCurrentUser,
                    onSuccess = onAutoSignedIn,
                    onError = onError
                )
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(TAG, "Phone OTP verification failed", e)
            val msg = when {
                e is FirebaseAuthInvalidCredentialsException ->
                    "Enter a valid mobile number in international format (e.g. +919876543210)."
                e.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ||
                    e.message?.contains("not enabled", ignoreCase = true) == true ->
                    "Phone OTP provider is not enabled in Firebase Authentication yet. Enable Phone Sign-In in the Firebase Console or use Google Sign-In."
                e.message?.contains("TOO_MANY_REQUESTS", ignoreCase = true) == true ->
                    "Too many OTP attempts from this device. Wait a moment or sign in with Google."
                else -> e.localizedMessage ?: "Failed to send SMS OTP. Try again or use Google Sign-In."
            }
            onError(msg)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumberE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)

    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }

    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

fun verifyPhoneOtp(
    verificationId: String,
    smsCode: String,
    scope: CoroutineScope,
    linkToCurrentUser: Boolean = false,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
    scope.launch {
        applyPhoneCredential(
            credential = credential,
            linkToCurrentUser = linkToCurrentUser,
            onSuccess = onSuccess,
            onError = onError
        )
    }
}

private suspend fun applyPhoneCredential(
    credential: PhoneAuthCredential,
    linkToCurrentUser: Boolean,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    try {
        val currentUser = Firebase.auth.currentUser
        if (linkToCurrentUser && currentUser != null) {
            currentUser.linkWithCredential(credential).await()
        } else {
            Firebase.auth.signInWithCredential(credential).await()
        }
        onSuccess()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "OTP verification failed", e)
        onError(
            when {
                e is FirebaseAuthInvalidCredentialsException -> "Invalid 6-digit OTP code. Please check and retry."
                e.message?.contains("CREDENTIAL_ALREADY_IN_USE", ignoreCase = true) == true ->
                    "This mobile number is already linked to another EcoTread AI account. Sign out and sign in with the mobile number instead."
                else -> e.localizedMessage ?: "OTP verification failed. Please retry."
            }
        )
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
