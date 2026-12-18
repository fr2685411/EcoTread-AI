package com.example.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object AppLinkConstants {
    const val DEV_HOST = "ais-dev-5xuccytomkxg6skdtitdcl-882841738449.asia-southeast1.run.app"
    const val SHARED_HOST = "ais-pre-5xuccytomkxg6skdtitdcl-882841738449.asia-southeast1.run.app"
    const val CUSTOM_SCHEME = "ecotread"
    const val CUSTOM_HOST = "open"

    const val ROUTE_HUD = "drive_hud"
    const val ROUTE_LIVE_MAP = "live_map"
    const val ROUTE_TRIPS = "trip_history"
    const val ROUTE_MATRIX = "risk_matrix"
    const val ROUTE_FORENSICS = "crash_forensics_3d"

    val ALLOWED_HOSTS = setOf(DEV_HOST, SHARED_HOST)
    val ALLOWED_FILTERS = setOf("ALL", "P1", "P2", "P3", "P4")
}

data class AppDeepLinkTarget(
    val route: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val label: String? = null,
    val priorityFilter: String? = null,
    val hotspotId: String? = null
)

object AppLinks {

    fun parseIntent(intent: Intent?): AppDeepLinkTarget? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        return parseUri(uri)
    }

    fun parseUri(uri: Uri): AppDeepLinkTarget? {
        return parseUrlString(uri.toString())
    }

    /**
     * Pure JVM URI parser so App Link validation can be verified both at runtime and in JVM unit tests
     * with strict scheme/host/coordinate/filter allowlisting.
     */
    fun parseUrlString(rawUrl: String?): AppDeepLinkTarget? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return null
        val host = parsed.host?.lowercase(Locale.US) ?: return null

        val isVerifiedHttps = scheme == "https" && host in AppLinkConstants.ALLOWED_HOSTS
        val isCustomDeepLink = scheme == AppLinkConstants.CUSTOM_SCHEME && host == AppLinkConstants.CUSTOM_HOST
        if (!isVerifiedHttps && !isCustomDeepLink) return null

        val queryParams = parseQueryParams(parsed.rawQuery)
        val path = (parsed.path ?: "").lowercase(Locale.US).trim('/')

        val parsedLat = queryParams["lat"]?.toDoubleOrNull()?.takeIf { !it.isNaN() && it in -90.0..90.0 }
        val parsedLng = queryParams["lng"]?.toDoubleOrNull()?.takeIf { !it.isNaN() && it in -180.0..180.0 }
        val hasValidPair = parsedLat != null && parsedLng != null

        val route = when {
            path.startsWith("map") -> AppLinkConstants.ROUTE_LIVE_MAP
            path.startsWith("trips") -> AppLinkConstants.ROUTE_TRIPS
            path.startsWith("matrix") || path.startsWith("hazard") -> {
                if (hasValidPair && path.startsWith("hazard")) {
                    AppLinkConstants.ROUTE_LIVE_MAP
                } else {
                    AppLinkConstants.ROUTE_MATRIX
                }
            }
            path.startsWith("forensic") || path.startsWith("crash") -> AppLinkConstants.ROUTE_FORENSICS
            path.startsWith("hud") -> AppLinkConstants.ROUTE_HUD
            else -> AppLinkConstants.ROUTE_LIVE_MAP
        }

        val rawFilter = queryParams["priority"]?.uppercase(Locale.US)
            ?.takeIf { it in AppLinkConstants.ALLOWED_FILTERS }
        val safeLabel = queryParams["label"]?.trim()?.take(100)?.takeIf { it.isNotBlank() }
        val safeHotspot = queryParams["hotspotId"]?.trim()?.take(40)?.takeIf { it.isNotBlank() }

        return AppDeepLinkTarget(
            route = route,
            lat = if (hasValidPair) parsedLat else null,
            lng = if (hasValidPair) parsedLng else null,
            label = safeLabel,
            priorityFilter = rawFilter,
            hotspotId = safeHotspot
        )
    }

    fun buildAppLinkUrl(
        pathSegment: String = "map",
        lat: Double? = null,
        lng: Double? = null,
        label: String? = null,
        hotspotId: String? = null,
        priority: String? = null
    ): String {
        return buildUrlString(
            scheme = "https",
            host = AppLinkConstants.SHARED_HOST,
            pathSegment = pathSegment,
            lat = lat,
            lng = lng,
            label = label,
            hotspotId = hotspotId,
            priority = priority
        )
    }

    fun buildCustomDeepLinkUrl(
        pathSegment: String = "map",
        lat: Double? = null,
        lng: Double? = null,
        label: String? = null,
        hotspotId: String? = null
    ): String {
        return buildUrlString(
            scheme = AppLinkConstants.CUSTOM_SCHEME,
            host = AppLinkConstants.CUSTOM_HOST,
            pathSegment = pathSegment,
            lat = lat,
            lng = lng,
            label = label,
            hotspotId = hotspotId,
            priority = null
        )
    }

    private fun buildUrlString(
        scheme: String,
        host: String,
        pathSegment: String,
        lat: Double?,
        lng: Double?,
        label: String?,
        hotspotId: String?,
        priority: String?
    ): String {
        val cleanSegment = pathSegment.trim('/').ifBlank { "map" }
        val params = mutableListOf<String>()
        if (lat != null && lng != null) {
            params += "lat=${String.format(Locale.US, "%.5f", lat)}"
            params += "lng=${String.format(Locale.US, "%.5f", lng)}"
        }
        if (!label.isNullOrBlank()) {
            params += "label=${encodeParam(label.take(80))}"
        }
        if (!hotspotId.isNullOrBlank()) {
            params += "hotspotId=${encodeParam(hotspotId.take(40))}"
        }
        if (!priority.isNullOrBlank()) {
            val upper = priority.uppercase(Locale.US)
            val clean = when {
                upper.contains("P1") -> "P1"
                upper.contains("P2") -> "P2"
                upper.contains("P3") -> "P3"
                upper.contains("P4") -> "P4"
                else -> "ALL"
            }
            params += "priority=$clean"
        }
        val querySuffix = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        return "$scheme://$host/$cleanSegment$querySuffix"
    }

    private fun encodeParam(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
            val decodedKey = runCatching {
                URLDecoder.decode(key, StandardCharsets.UTF_8.name())
            }.getOrDefault(key)
            val decodedVal = runCatching {
                URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
            }.getOrDefault(rawVal)
            if (decodedKey.isNotBlank()) {
                result[decodedKey] = decodedVal
            }
        }
        return result
    }

    fun shareAppLink(context: Context, title: String, httpsUrl: String, customUrl: String) {
        val shareText = "$title\n\nOpen in EcoTread AI:\n$httpsUrl\n\nDirect App URI:\n$customUrl"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share EcoTread AI Link"))
    }

    fun openExternalGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
        val latStr = String.format(Locale.US, "%.6f", lat)
        val lngStr = String.format(Locale.US, "%.6f", lng)
        val encodedLabel = Uri.encode(label)
        val geoUri = Uri.parse("geo:$latStr,$lngStr?q=$latStr,$lngStr($encodedLabel)")

        val gmapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        try {
            context.startActivity(gmapsIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to generic geo handler or Google Maps web search
        }

        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to Google Maps HTTPS URL
        }

        try {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latStr,$lngStr")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Unable to launch Google Maps on this device.", Toast.LENGTH_SHORT).show()
        }
    }
}
