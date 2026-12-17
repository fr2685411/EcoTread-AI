package com.example.navigation

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.cachemanager.CacheManager
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import java.io.File

data class OfflineCorridorBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double
)

enum class OsmMapStyle(
    val title: String,
    val subtitle: String
) {
    ADAPTIVE("Adaptive", "Matches HUD Theme"),
    STREET("OSM Street", "Standard Mapnik"),
    TOPO("OpenTopo", "Contours & Ghats"),
    NIGHT("Night Invert", "High-Contrast Dark")
}

object OsmMapHelper {

    @Volatile
    private var initialized = false

    /**
     * Initializes osmdroid using app-internal cache directories so no external
     * storage permissions or API keys are required.
     */
    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            val config = Configuration.getInstance()
            val osmBaseDir = File(appContext.cacheDir, "osmdroid").apply { mkdirs() }
            val osmTileCache = File(osmBaseDir, "tiles").apply { mkdirs() }
            config.osmdroidBasePath = osmBaseDir
            config.osmdroidTileCache = osmTileCache
            config.userAgentValue = appContext.packageName.ifBlank { "com.aistudio.ecotread" }
            val prefs = appContext.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
            config.load(appContext, prefs)
            // Keep userAgentValue and cache paths explicitly pinned after config.load.
            config.userAgentValue = appContext.packageName.ifBlank { "com.aistudio.ecotread" }
            config.osmdroidBasePath = osmBaseDir
            config.osmdroidTileCache = osmTileCache
            initialized = true
        }
    }

    fun tileSourceFor(style: OsmMapStyle): ITileSource = when (style) {
        OsmMapStyle.TOPO -> TileSourceFactory.OpenTopo
        OsmMapStyle.ADAPTIVE,
        OsmMapStyle.STREET,
        OsmMapStyle.NIGHT -> TileSourceFactory.MAPNIK
    }

    fun shouldInvertTiles(style: OsmMapStyle, isDarkTheme: Boolean): Boolean = when (style) {
        OsmMapStyle.ADAPTIVE -> isDarkTheme
        OsmMapStyle.NIGHT -> true
        OsmMapStyle.STREET,
        OsmMapStyle.TOPO -> false
    }

    fun createPinDrawable(
        context: Context,
        fillColorInt: Int,
        strokeColorInt: Int = Color.WHITE,
        sizeDp: Int = 18
    ): Drawable {
        val density = context.resources.displayMetrics.density
        val sizePx = (sizeDp * density).toInt().coerceAtLeast(20)
        val strokePx = (2.5f * density).toInt().coerceAtLeast(2)
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(sizePx, sizePx)
            setColor(fillColorInt)
            setStroke(strokePx, strokeColorInt)
        }
    }

    fun buildOfflineBounds(
        centerLat: Double,
        centerLng: Double,
        deltaDeg: Double = 0.025
    ): OfflineCorridorBounds {
        val safeLat = if (centerLat.isFinite()) centerLat.coerceIn(-85.0, 85.0) else 26.9124
        val safeLng = if (centerLng.isFinite()) centerLng.coerceIn(-179.0, 179.0) else 75.7873
        val d = deltaDeg.coerceIn(0.005, 0.25)
        return OfflineCorridorBounds(
            north = (safeLat + d).coerceAtMost(85.0),
            south = (safeLat - d).coerceAtLeast(-85.0),
            east = (safeLng + d).coerceAtMost(180.0),
            west = (safeLng - d).coerceAtLeast(-180.0)
        )
    }

    fun cacheCorridorTiles(
        context: Context,
        mapView: MapView,
        centerLat: Double,
        centerLng: Double,
        onStatus: (String) -> Unit
    ) {
        val bounds = buildOfflineBounds(centerLat, centerLng)
        val box = BoundingBox(bounds.north, bounds.east, bounds.south, bounds.west)
        runCatching {
            val cacheManager = CacheManager(mapView)
            cacheManager.downloadAreaAsync(
                context,
                box,
                12,
                15,
                object : CacheManager.CacheManagerCallback {
                    override fun onTaskComplete() {
                        onStatus("Offline street tiles cached for this corridor (Z12-Z15).")
                    }

                    override fun onTaskFailed(errors: Int) {
                        onStatus("Offline cache finished with $errors tile retry error(s).")
                    }

                    override fun updateProgress(progress: Int, currentZoomLevel: Int, zoomMin: Int, zoomMax: Int) = Unit
                    override fun downloadStarted() {
                        onStatus("Caching offline OSM tiles for nearby corridor...")
                    }

                    override fun setPossibleTilesInArea(total: Int) = Unit
                }
            )
        }.onFailure { err ->
            onStatus("Unable to start offline tile cache: ${err.localizedMessage ?: "error"}")
        }
    }
}
