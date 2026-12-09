package com.example.xaeroregions.common.region

fun interface ChunkVisibility {
    fun isExplored(dimension: String, chunkX: Int, chunkZ: Int): Boolean
}

class FadeTracker(private val durationMs: Long = 1500L) {
    private val firstVisibleAt = HashMap<ChunkKey, Long>()

    fun alpha(key: ChunkKey, visible: Boolean, nowMs: Long): Float {
        if (!visible) {
            firstVisibleAt.remove(key)
            return 0.0f
        }
        val first = firstVisibleAt.getOrPut(key) { nowMs }
        return if (durationMs <= 0L) 1.0f else ((nowMs - first).toFloat() / durationMs).coerceIn(0.0f, 1.0f)
    }

    fun clear() = firstVisibleAt.clear()
}

object FogClipper {
    private const val MAX_CACHED_REGION_CHUNKS = 65_536L

    fun visibleChunks(
        region: Region,
        visibility: ChunkVisibility,
        minChunkX: Int,
        minChunkZ: Int,
        maxChunkX: Int,
        maxChunkZ: Int,
    ): Set<ChunkKey> = regionChunksWithin(region, minChunkX, minChunkZ, maxChunkX, maxChunkZ).asSequence()
        .filter { (cx, cz) -> cx in minChunkX..maxChunkX && cz in minChunkZ..maxChunkZ }
        .filter { (cx, cz) -> visibility.isExplored(region.dimension, cx, cz) }
        .mapTo(LinkedHashSet()) { (cx, cz) -> ChunkKey(region.dimension, cx, cz) }

    fun visibleSpans(region: Region, visibility: ChunkVisibility): Map<ChunkKey, List<BlockSpan>> =
        visibleSpans(region, visibility, null, null, null, null)

    fun visibleSpans(
        region: Region,
        visibility: ChunkVisibility,
        minChunkX: Int?,
        minChunkZ: Int?,
        maxChunkX: Int?,
        maxChunkZ: Int?
    ): Map<ChunkKey, List<BlockSpan>> {
        val result = LinkedHashMap<ChunkKey, List<BlockSpan>>()
        val chunks = if (minChunkX != null && minChunkZ != null && maxChunkX != null && maxChunkZ != null) {
            regionChunksWithin(region, minChunkX, minChunkZ, maxChunkX, maxChunkZ)
        } else region.coveredChunks
        for ((cx, cz) in chunks) {
            if (minChunkX != null && cx < minChunkX || maxChunkX != null && cx > maxChunkX ||
                minChunkZ != null && cz < minChunkZ || maxChunkZ != null && cz > maxChunkZ ||
                !visibility.isExplored(region.dimension, cx, cz)
            ) continue
            val spans = RegionGeometry.scanlineSpansForChunk(region, cx, cz)
            if (spans.isNotEmpty()) result[ChunkKey(region.dimension, cx, cz)] = spans
        }
        return result
    }

    fun anchorVisibleOrFallback(region: Region, visibility: ChunkVisibility): BlockPoint? {
        val anchor = region.effectiveAnchor()
        if (visibility.isExplored(region.dimension, anchor.chunkX(), anchor.chunkZ())) return anchor
        val candidates = ArrayList<BlockPoint>()
        candidates += region.vertices
        val fallbackChunks = if (region.estimatedCoveredChunkArea <= MAX_CACHED_REGION_CHUNKS) region.coveredChunks else region.boundaryChunks
        for ((cx, cz) in fallbackChunks) {
            if (visibility.isExplored(region.dimension, cx, cz)) candidates += BlockPoint(cx * 16 + 8, cz * 16 + 8)
        }
        return candidates.filter { visibility.isExplored(region.dimension, it.chunkX(), it.chunkZ()) }
            .minByOrNull { squaredDistance(anchor, it) }
    }

    fun fullyExplored(region: Region, visibility: ChunkVisibility): Boolean =
        region.coveredChunks.all { (cx, cz) -> visibility.isExplored(region.dimension, cx, cz) }

    private fun regionChunksWithin(
        region: Region,
        minChunkX: Int,
        minChunkZ: Int,
        maxChunkX: Int,
        maxChunkZ: Int,
    ): Set<Pair<Int, Int>> = if (region.estimatedCoveredChunkArea <= MAX_CACHED_REGION_CHUNKS) {
        region.coveredChunks.filterTo(LinkedHashSet()) { (cx, cz) ->
            cx in minChunkX..maxChunkX && cz in minChunkZ..maxChunkZ
        }
    } else {
        RegionGeometry.chunksForRegionWithin(region, minChunkX, minChunkZ, maxChunkX, maxChunkZ)
    }

    private fun squaredDistance(a: BlockPoint, b: BlockPoint): Long {
        val dx = a.x.toLong() - b.x
        val dz = a.z.toLong() - b.z
        return dx * dx + dz * dz
    }
}
