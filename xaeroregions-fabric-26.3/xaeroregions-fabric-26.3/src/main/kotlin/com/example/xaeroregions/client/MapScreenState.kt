package com.example.xaeroregions.client

import kotlin.math.floor
import net.minecraft.client.gui.screens.Screen

data class MapScreenState(
    val cameraX: Double,
    val cameraZ: Double,
    val scale: Double,
    val mouseBlockX: Int,
    val mouseBlockZ: Int,
    val guiScale: Double,
    val windowWidth: Int,
    val windowHeight: Int,
    val dimension: String,
) {
    fun worldToScreenX(screen: Screen, blockX: Double): Int =
        ((blockX - cameraX) * scale + windowWidth / 2.0).div(guiScale).toInt()

    fun worldToScreenY(screen: Screen, blockZ: Double): Int =
        ((blockZ - cameraZ) * scale + windowHeight / 2.0).div(guiScale).toInt()

    fun screenToChunkX(screenX: Int, screen: Screen): Int = floor(screenToBlockX(screenX.toDouble(), screen) / 16.0).toInt()
    fun screenToChunkZ(screenY: Int, screen: Screen): Int = floor(screenToBlockZ(screenY.toDouble(), screen) / 16.0).toInt()
    fun screenToBlockX(screenX: Double, screen: Screen): Int =
        floor((screenX * guiScale - windowWidth / 2.0) / scale + cameraX).toInt()

    fun screenToBlockZ(screenY: Double, screen: Screen): Int =
        floor((screenY * guiScale - windowHeight / 2.0) / scale + cameraZ).toInt()
}
