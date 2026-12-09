package com.example.xaeroregions.client

import com.example.xaeroregions.XaeroRegionsMod
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

object XaeroMapAccess {
    private const val GUI_MAP_CLASS = "xaero.map.gui.GuiMap"

    fun isMapScreen(screen: Screen): Boolean = screen.javaClass.name == GUI_MAP_CLASS

    fun state(
        screen: Screen,
        mouseScreenX: Double = screen.width / 2.0,
        mouseScreenY: Double = screen.height / 2.0,
    ): MapScreenState? {
        if (!isMapScreen(screen)) return null
        return runCatching {
            val cameraX = readDouble(screen, "cameraX")
            val cameraZ = readDouble(screen, "cameraZ")
            val directScale = readDouble(screen, "scale")
            val scale = directScale.takeIf { it > 0.0 } ?: readStaticDouble(screen.javaClass, "destScale")
            val mouseX = readInt(screen, "mouseBlockPosX")
            val mouseZ = readInt(screen, "mouseBlockPosZ")
            val window = Minecraft.getInstance().window
            val processor = invokeNoArgs(screen, "getMapProcessor")
            val dimension = ClientDimensionMatcher.currentLevelDimension() ?: ClientDimensionMatcher.normalize(
                invokeNoArgs(processor, "getCurrentDimension") as? String
                    ?: invokeNoArgs(processor, "getCurrentDimId") as? String,
            )
            MapScreenState(
                cameraX,
                cameraZ,
                scale.coerceAtLeast(0.001),
                mouseX,
                mouseZ,
                window.guiScale.toDouble().coerceAtLeast(1.0),
                window.width,
                window.height,
                dimension,
            )
        }.getOrElse {
            XaeroRegionsMod.LOGGER.debug("Xaero map state unavailable: ${it.message}")
            null
        }
    }

    private fun readInt(target: Any, name: String): Int = target.javaClass.getDeclaredField(name).apply { isAccessible = true }.getInt(target)
    private fun readDouble(target: Any, name: String): Double = target.javaClass.getDeclaredField(name).apply { isAccessible = true }.getDouble(target)
    private fun readStaticDouble(type: Class<*>, name: String): Double = type.getDeclaredField(name).apply { isAccessible = true }.getDouble(null)
    private fun invokeNoArgs(target: Any?, name: String): Any? = target?.javaClass?.getMethod(name)?.invoke(target)
}
