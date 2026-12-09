package com.example.xaeroregions.server

import com.example.xaeroregions.XaeroRegionsMod
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** Server-owner controls for region mutation permissions. */
object RegionServerConfig {
    private const val PERMISSION_LEVEL = "operatorPermissionLevel"
    private const val ALLOW_NON_OPERATOR_CREATION = "allowNonOperatorRegionCreation"
    private var loaded = false
    private var policyValue = RegionPermissionPolicy(permissionLevel = 2, allowNonOperatorRegionCreation = false)

    @Synchronized
    fun policy(): RegionPermissionPolicy {
        if (!loaded) load()
        return policyValue
    }

    private fun load() {
        loaded = true
        val path = FabricLoader.getInstance().configDir.resolve("xaeroregions-server.properties")
        if (!Files.isRegularFile(path)) {
            save(path)
            return
        }
        runCatching {
            val properties = Properties()
            Files.newInputStream(path).use(properties::load)
            policyValue = RegionPermissionPolicy(
                properties.getProperty(PERMISSION_LEVEL)?.toIntOrNull()?.coerceIn(0, 4) ?: 2,
                properties.getProperty(ALLOW_NON_OPERATOR_CREATION)?.toBooleanStrictOrNull() ?: false,
            )
            save(path)
        }.onFailure {
            XaeroRegionsMod.LOGGER.warn("Failed to load Xaero Regions server configuration; using defaults.", it)
        }
    }

    private fun save(path: Path) {
        runCatching {
            Files.createDirectories(path.parent)
            val properties = Properties().apply {
                setProperty(PERMISSION_LEVEL, policyValue.permissionLevel.toString())
                setProperty(ALLOW_NON_OPERATOR_CREATION, policyValue.allowNonOperatorRegionCreation.toString())
            }
            Files.newOutputStream(path).use { properties.store(it, "Xaero Regions server permissions") }
        }.onFailure {
            XaeroRegionsMod.LOGGER.warn("Failed to create Xaero Regions server configuration.", it)
        }
    }
}

data class RegionPermissionPolicy(
    val permissionLevel: Int,
    val allowNonOperatorRegionCreation: Boolean,
)
