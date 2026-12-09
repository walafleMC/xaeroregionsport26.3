package com.example.xaeroregions.common.region

import java.util.UUID

class RegionIndex {
    private val byId = LinkedHashMap<UUID, Region>()

    fun replaceAll(regions: Collection<Region>) {
        byId.clear()
        regions.forEach(::upsert)
    }

    fun upsert(region: Region) {
        byId[region.id] = region
    }

    fun remove(id: UUID): Boolean = byId.remove(id) != null

    operator fun get(id: UUID): Region? = byId[id]
    fun all(): List<Region> = byId.values.toList()
    fun allInDimension(dimension: String): List<Region> = byId.values.filter { it.dimension == dimension }

    /**
     * Region counts are normally in the hundreds, while a zoomed-out map can contain millions of
     * chunks. Scanning immutable bounds is therefore considerably cheaper and does not allocate a
     * per-chunk index proportional to the physical size of a region.
     */
    fun regionsNearChunk(dimension: String, minChunkX: Int, minChunkZ: Int, maxChunkX: Int, maxChunkZ: Int): List<Region> =
        byId.values.filter { region ->
            region.dimension == dimension &&
                region.bounds.maxChunkX() >= minChunkX && region.bounds.minChunkX() <= maxChunkX &&
                region.bounds.maxChunkZ() >= minChunkZ && region.bounds.minChunkZ() <= maxChunkZ
        }
}
