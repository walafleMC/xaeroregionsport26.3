package com.example.xaeroregions.common.region

data class RegionBounds(val minX: Int, val minZ: Int, val maxX: Int, val maxZ: Int) {
    init {
        require(minX <= maxX) { "minX must be <= maxX" }
        require(minZ <= maxZ) { "minZ must be <= maxZ" }
    }

    fun minChunkX(): Int = BlockPoint.floorDiv16(minX)
    fun maxChunkX(): Int = BlockPoint.floorDiv16(maxX)
    fun minChunkZ(): Int = BlockPoint.floorDiv16(minZ)
    fun maxChunkZ(): Int = BlockPoint.floorDiv16(maxZ)

    fun intersectsChunk(chunkX: Int, chunkZ: Int): Boolean =
        maxX >= chunkX * 16 && minX <= chunkX * 16 + 15 &&
            maxZ >= chunkZ * 16 && minZ <= chunkZ * 16 + 15
}
