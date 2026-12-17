package com.example.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import java.security.MessageDigest
import java.util.Locale

enum class MapsKeyStatus {
    VALID_FORMAT,
    INVALID_TOKEN_FORMAT,
    MISSING_OR_PLACEHOLDER
}

object MapsSetupHelper {
    const val GOOGLE_CLOUD_PROJECT_ID = "gen-lang-client-0258289238"
    const val MAPS_SDK_LIBRARY_URL =
        "https://console.cloud.google.com/apis/library/maps-android-backend.googleapis.com?project=$GOOGLE_CLOUD_PROJECT_ID"
    const val MAPS_CREDENTIALS_URL =
        "https://console.cloud.google.com/apis/credentials?project=$GOOGLE_CLOUD_PROJECT_ID"

    fun getManifestMapsApiKey(context: Context): String {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    context.packageName,
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(
                    context.packageName,
                    PackageManager.GET_META_DATA
                )
            }
            appInfo.metaData?.getString("com.google.android.geo.API_KEY")?.trim().orEmpty()
        }.getOrDefault("")
    }

    fun resolveEffectiveMapsApiKey(context: Context, buildConfigKey: String?): String {
        val manifestKey = getManifestMapsApiKey(context)
        val buildKey = buildConfigKey?.trim().orEmpty()
        return when {
            assessMapsApiKey(manifestKey) == MapsKeyStatus.VALID_FORMAT -> manifestKey
            assessMapsApiKey(buildKey) == MapsKeyStatus.VALID_FORMAT -> buildKey
            manifestKey.isNotBlank() && manifestKey != "YOUR_GOOGLE_MAPS_API_KEY" -> manifestKey
            else -> buildKey
        }
    }

    fun assessMapsApiKey(rawKey: String?): MapsKeyStatus {
        val trimmed = rawKey?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed == "YOUR_GOOGLE_MAPS_API_KEY") {
            return MapsKeyStatus.MISSING_OR_PLACEHOLDER
        }
        val isStandardGoogleCloudKey = trimmed.startsWith("AIza") &&
            trimmed.length >= 30 &&
            trimmed.none { it.isWhitespace() }
        return if (isStandardGoogleCloudKey) {
            MapsKeyStatus.VALID_FORMAT
        } else {
            MapsKeyStatus.INVALID_TOKEN_FORMAT
        }
    }

    fun getSigningSha1Fingerprint(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val packageName = context.packageName
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkgInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signers = pkgInfo.signingInfo?.apkContentsSigners
                    ?: pkgInfo.signingInfo?.signingCertificateHistory
                signers?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val pkgInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) {
                "Unavailable"
            } else {
                val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
                digest.joinToString(":") { byte ->
                    String.format(Locale.US, "%02X", byte)
                }
            }
        }.getOrDefault("Unavailable")
    }

    fun openCloudConsoleUrl(context: Context, url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser found to open Google Cloud Console.", Toast.LENGTH_SHORT).show()
        }
    }
}
