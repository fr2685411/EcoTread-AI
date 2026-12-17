package com.example.navigation

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import java.io.File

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
}
