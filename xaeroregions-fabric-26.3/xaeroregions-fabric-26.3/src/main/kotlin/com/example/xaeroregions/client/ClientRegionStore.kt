package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionIndex
import java.util.UUID

object ClientRegionStore {
    private val index = RegionIndex()
    var canCreateRegions: Boolean = false
        private set
    var canManageAllRegions: Boolean = false
        private set

    fun replaceAll(regions: Collection<Region>) = index.replaceAll(regions)
    fun upsert(region: Region) = index.upsert(region)
    fun remove(id: UUID) {
        index.remove(id)
    }
    fun setPermission(canCreate: Boolean, canManageAll: Boolean) {
        canCreateRegions = canCreate
        canManageAllRegions = canManageAll
    }
    fun canManage(region: Region, playerId: UUID?): Boolean =
        canManageAllRegions || canCreateRegions && playerId != null && region.createdBy == playerId
    fun all(): List<Region> = index.all()
    fun allInDimension(dimension: String): List<Region> =
        index.all().filter { ClientDimensionMatcher.matches(it.dimension, dimension) }

    fun visibleCandidates(
        dimension: String,
        minChunkX: Int,
        minChunkZ: Int,
        maxChunkX: Int,
        maxChunkZ: Int,
    ): List<Region> = index.all().filter { region ->
        ClientDimensionMatcher.matches(region.dimension, dimension) &&
            region.bounds.maxChunkX() >= minChunkX && region.bounds.minChunkX() <= maxChunkX &&
            region.bounds.maxChunkZ() >= minChunkZ && region.bounds.minChunkZ() <= maxChunkZ
    }
}
