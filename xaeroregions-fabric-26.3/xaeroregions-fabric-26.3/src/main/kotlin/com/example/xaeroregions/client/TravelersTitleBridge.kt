package com.example.xaeroregions.client

import com.example.xaeroregions.XaeroRegionsMod
import com.example.xaeroregions.common.region.Region
import net.minecraft.network.chat.Component
import net.fabricmc.loader.api.FabricLoader

object TravelersTitleBridge {
    private var renderer: Any? = null
    private var unavailable = false
    private var loggedFailure = false

    fun show(region: Region): Boolean {
        if (unavailable || !FabricLoader.getInstance().isModLoaded("travelerstitles")) return false
        return runCatching {
            val titleRenderer = renderer ?: resolveRenderer().also { renderer = it }
            val title = Component.literal(region.displayName())
            val subtitle = region.category?.takeIf { it.isNotBlank() }?.let(Component::literal)
            titleRenderer.javaClass.getMethod("setColor", String::class.java)
                .invoke(titleRenderer, rgbHex(region.argb))
            titleRenderer.javaClass.getMethod("displayTitle", Component::class.java, Component::class.java)
                .invoke(titleRenderer, title, subtitle)
            true
        }.getOrElse {
            unavailable = true
            if (!loggedFailure) {
                loggedFailure = true
                XaeroRegionsMod.LOGGER.warn("Traveler's Titles integration failed; using Xaero Regions fallback title overlay.", it)
            }
            false
        }
    }

    private fun resolveRenderer(): Any {
        val common = Class.forName("com.yungnickyoung.minecraft.travelerstitles.TravelersTitlesCommon")
        val manager = common.getField("titleManager").get(null)
        return manager.javaClass.getField("biomeTitleRenderer").get(manager)
    }

    private fun rgbHex(argb: Int): String = (argb and 0xFFFFFF).toUInt().toString(16).padStart(6, '0')
}
