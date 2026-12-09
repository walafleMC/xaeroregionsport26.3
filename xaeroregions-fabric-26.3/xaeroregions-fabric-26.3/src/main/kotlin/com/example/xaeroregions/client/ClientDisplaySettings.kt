package com.example.xaeroregions.client

import com.example.xaeroregions.XaeroRegionsMod
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import net.fabricmc.loader.api.FabricLoader

/** Per-client display preferences. They never affect server region visibility. */
object ClientDisplaySettings {
    private const val SHOW_REGION_NAMES = "showRegionNames"
    private const val SHOW_REGION_ICONS = "showRegionIcons"
    private const val DECLUTTER_MARKERS = "declutterMarkers"
    private const val MAX_RENDER_DISTANCE = "maxRenderDistanceBlocks"
    private const val MIN_MARKER_SIZE = "minRegionMarkerSizePixels"
    private var loaded = false
    private var showRegionNamesValue = true
    private var showRegionIconsValue = true
    private var declutterMarkersValue = true
    private var maxRenderDistanceValue = 8192
    private var minMarkerSizeValue = 10

    @Synchronized
    fun showRegionNames(): Boolean {
        ensureLoaded()
        return showRegionNamesValue
    }

    @Synchronized
    fun toggleRegionNames(): Boolean {
        ensureLoaded()
        showRegionNamesValue = !showRegionNamesValue
        save()
        return showRegionNamesValue
    }

    @Synchronized
    fun snapshot(): ClientDisplayOptions {
        ensureLoaded()
        return ClientDisplayOptions(
            showRegionNamesValue,
            showRegionIconsValue,
            declutterMarkersValue,
            maxRenderDistanceValue,
            minMarkerSizeValue,
        )
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val path = settingsPath()
        if (!Files.isRegularFile(path)) {
            save()
            return
        }
        runCatching {
            val properties = Properties()
            Files.newInputStream(path).use(properties::load)
            showRegionNamesValue = properties.getProperty(SHOW_REGION_NAMES)
                ?.toBooleanStrictOrNull()
                ?: true
            showRegionIconsValue = properties.getProperty(SHOW_REGION_ICONS)
                ?.toBooleanStrictOrNull()
                ?: true
            declutterMarkersValue = properties.getProperty(DECLUTTER_MARKERS)
                ?.toBooleanStrictOrNull()
                ?: true
            maxRenderDistanceValue = properties.getProperty(MAX_RENDER_DISTANCE)
                ?.toIntOrNull()?.coerceIn(0, 1_000_000)
                ?: 8192
            minMarkerSizeValue = properties.getProperty(MIN_MARKER_SIZE)
                ?.toIntOrNull()?.coerceIn(0, 128)
                ?: 10
            save()
        }.onFailure {
            XaeroRegionsMod.LOGGER.warn("Failed to load Xaero Regions client display settings; using defaults.", it)
        }
    }

    private fun save() {
        val path = settingsPath()
        runCatching {
            Files.createDirectories(path.parent)
            val properties = Properties().apply {
                setProperty(SHOW_REGION_NAMES, showRegionNamesValue.toString())
                setProperty(SHOW_REGION_ICONS, showRegionIconsValue.toString())
                setProperty(DECLUTTER_MARKERS, declutterMarkersValue.toString())
                setProperty(MAX_RENDER_DISTANCE, maxRenderDistanceValue.toString())
                setProperty(MIN_MARKER_SIZE, minMarkerSizeValue.toString())
            }
            Files.newOutputStream(path).use { properties.store(it, "Xaero Regions client display settings") }
        }.onFailure {
            XaeroRegionsMod.LOGGER.warn("Failed to save Xaero Regions client display settings.", it)
        }
    }

    private fun settingsPath(): Path = FabricLoader.getInstance().configDir
        .resolve("xaeroregions-client.properties")
}

data class ClientDisplayOptions(
    val showRegionNames: Boolean,
    val showRegionIcons: Boolean,
    val declutterMarkers: Boolean,
    /** Zero disables camera-distance culling. */
    val maxRenderDistanceBlocks: Int,
    val minRegionMarkerSizePixels: Int,
)
