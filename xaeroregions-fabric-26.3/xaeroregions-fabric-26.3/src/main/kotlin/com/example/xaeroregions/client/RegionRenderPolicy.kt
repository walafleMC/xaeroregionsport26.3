package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.RegionBounds
import kotlin.math.max
import kotlin.math.min
import kotlin.math.floor

internal object RegionRenderPolicy {
    private const val DETAILED_FOG_MIN_CHUNK_PIXELS = 8.0

    fun useDetailedFog(scale: Double, guiScale: Double): Boolean =
        16.0 * scale / guiScale.coerceAtLeast(0.0001) >= DETAILED_FOG_MIN_CHUNK_PIXELS

    fun intersectsCameraDistance(bounds: RegionBounds, cameraX: Double, cameraZ: Double, distance: Int): Boolean =
        distance <= 0 ||
            bounds.maxX >= cameraX - distance && bounds.minX <= cameraX + distance &&
            bounds.maxZ >= cameraZ - distance && bounds.minZ <= cameraZ + distance

    fun markerLargeEnough(projectedWidth: Int, projectedHeight: Int, minimumSize: Int): Boolean =
        minimumSize <= 0 || max(projectedWidth, projectedHeight) >= minimumSize

    fun clampChunkBoundsToDistance(
        minChunkX: Int,
        minChunkZ: Int,
        maxChunkX: Int,
        maxChunkZ: Int,
        cameraX: Double,
        cameraZ: Double,
        distance: Int,
    ): ChunkBounds {
        if (distance <= 0) return ChunkBounds(minChunkX, minChunkZ, maxChunkX, maxChunkZ)
        val distanceMinChunkX = floor((cameraX - distance) / 16.0).toInt()
        val distanceMinChunkZ = floor((cameraZ - distance) / 16.0).toInt()
        val distanceMaxChunkX = floor((cameraX + distance) / 16.0).toInt()
        val distanceMaxChunkZ = floor((cameraZ + distance) / 16.0).toInt()
        return ChunkBounds(
            max(minChunkX, distanceMinChunkX),
            max(minChunkZ, distanceMinChunkZ),
            min(maxChunkX, distanceMaxChunkX),
            min(maxChunkZ, distanceMaxChunkZ),
        )
    }
}

internal data class ChunkBounds(val minX: Int, val minZ: Int, val maxX: Int, val maxZ: Int) {
    fun isEmpty(): Boolean = minX > maxX || minZ > maxZ
}
