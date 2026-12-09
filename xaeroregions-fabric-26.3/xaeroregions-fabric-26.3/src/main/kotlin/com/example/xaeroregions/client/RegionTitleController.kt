package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionGeometry
import java.util.UUID
import net.minecraft.client.Minecraft

object RegionTitleController {
    private var currentRegionId: UUID? = null

    fun onClientTick() {
        RegionTitleOverlay.tick()
        val player = Minecraft.getInstance().player ?: run { currentRegionId = null; return }
        val level = player.level() ?: run { currentRegionId = null; return }
        val position = player.blockPosition()
        val point = BlockPoint(position.x, position.z)
        val dimension = ClientDimensionMatcher.normalize(level.dimension().identifier().toString())
        val region = ClientRegionStore.allInDimension(dimension)
            .asSequence()
            .filter { RegionGeometry.pointInPolygon(point, it.vertices) }
            .minWithOrNull(compareBy<Region> { boundsArea(it) }.thenBy { distanceTo(point, it.effectiveAnchor()) })
            ?: run { currentRegionId = null; return }
        if (currentRegionId == region.id) return
        currentRegionId = region.id
        if (!TravelersTitleBridge.show(region)) RegionTitleOverlay.show(region)
    }

    private fun boundsArea(region: Region): Long {
        val width = region.bounds.maxX.toLong() - region.bounds.minX.toLong() + 1L
        val height = region.bounds.maxZ.toLong() - region.bounds.minZ.toLong() + 1L
        return width * height
    }

    private fun distanceTo(a: BlockPoint, b: BlockPoint): Long {
        val dx = a.x.toLong() - b.x.toLong()
        val dz = a.z.toLong() - b.z.toLong()
        return dx * dx + dz * dz
    }
}
