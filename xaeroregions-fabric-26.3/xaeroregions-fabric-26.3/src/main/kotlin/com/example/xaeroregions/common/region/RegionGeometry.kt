package com.example.xaeroregions.common.region

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object RegionGeometry {
    fun bounds(vertices: List<BlockPoint>): RegionBounds {
        require(vertices.isNotEmpty()) { "vertices cannot be empty" }
        var minX = vertices.first().x
        var maxX = minX
        var minZ = vertices.first().z
        var maxZ = minZ
        for (point in vertices.drop(1)) {
            minX = min(minX, point.x)
            maxX = max(maxX, point.x)
            minZ = min(minZ, point.z)
            maxZ = max(maxZ, point.z)
        }
        return RegionBounds(minX, minZ, maxX, maxZ)
    }

    fun centroid(vertices: List<BlockPoint>): BlockPoint {
        require(vertices.isNotEmpty()) { "vertices cannot be empty" }
        val sx = vertices.sumOf { it.x.toLong() }
        val sz = vertices.sumOf { it.z.toLong() }
        return BlockPoint((sx.toDouble() / vertices.size).roundToInt(), (sz.toDouble() / vertices.size).roundToInt())
    }

    fun pointInPolygon(point: BlockPoint, vertices: List<BlockPoint>): Boolean {
        var inside = false
        var j = vertices.lastIndex
        val px = point.x + 0.5
        val pz = point.z + 0.5
        for (i in vertices.indices) {
            val vi = vertices[i]
            val vj = vertices[j]
            if ((vi.z > pz) != (vj.z > pz) &&
                px < (vj.x - vi.x) * (pz - vi.z) / (vj.z - vi.z) + vi.x
            ) inside = !inside
            j = i
        }
        return inside
    }

    fun chunksForBounds(bounds: RegionBounds): Sequence<Pair<Int, Int>> = sequence {
        for (cz in bounds.minChunkZ()..bounds.maxChunkZ()) {
            for (cx in bounds.minChunkX()..bounds.maxChunkX()) yield(cx to cz)
        }
    }

    fun chunksForRegion(region: Region): Set<Pair<Int, Int>> = chunksForRegionWithin(
        region,
        region.bounds.minChunkX(),
        region.bounds.minChunkZ(),
        region.bounds.maxChunkX(),
        region.bounds.maxChunkZ(),
    )

    /**
     * Chunk-row scan conversion is O(rows * vertices + output) instead of testing every chunk
     * against every polygon edge. Boundary chunks are added separately so thin polygon tips and
     * edges that do not cross the row sample remain visible.
     */
    fun chunksForRegionWithin(
        region: Region,
        requestedMinChunkX: Int,
        requestedMinChunkZ: Int,
        requestedMaxChunkX: Int,
        requestedMaxChunkZ: Int,
    ): Set<Pair<Int, Int>> {
        val minChunkX = max(region.bounds.minChunkX(), requestedMinChunkX)
        val minChunkZ = max(region.bounds.minChunkZ(), requestedMinChunkZ)
        val maxChunkX = min(region.bounds.maxChunkX(), requestedMaxChunkX)
        val maxChunkZ = min(region.bounds.maxChunkZ(), requestedMaxChunkZ)
        if (minChunkX > maxChunkX || minChunkZ > maxChunkZ) return emptySet()
        val result = LinkedHashSet<Pair<Int, Int>>()
        region.boundaryChunks.asSequence()
            .filter { (cx, cz) -> cx in minChunkX..maxChunkX && cz in minChunkZ..maxChunkZ }
            .forEach(result::add)
        for (chunkZ in minChunkZ..maxChunkZ) {
            val rowTop = max(region.bounds.minZ.toDouble(), chunkZ * 16.0)
            val rowBottom = min(region.bounds.maxZ.toDouble(), chunkZ * 16.0 + 15.999)
            if (rowTop > rowBottom) continue
            val samples = doubleArrayOf(rowTop + 0.001, (rowTop + rowBottom) * 0.5, rowBottom)
            for (scanZ in samples) addScanlineChunks(region.vertices, scanZ, chunkZ, minChunkX, maxChunkX, result)
        }
        return result
    }

    fun edgeChunks(vertices: List<BlockPoint>, stepBlocks: Int = 8): Set<Pair<Int, Int>> {
        val result = LinkedHashSet<Pair<Int, Int>>()
        val step = max(1, stepBlocks)
        forEachEdge(vertices) { a, b ->
            val dx = b.x - a.x
            val dz = b.z - a.z
            val samples = max(abs(dx), abs(dz)) / step + 1
            for (sample in 0..samples) {
                val t = if (samples == 0) 0.0 else sample.toDouble() / samples
                val x = (a.x + dx * t).roundToInt()
                val z = (a.z + dz * t).roundToInt()
                result += Math.floorDiv(x, 16) to Math.floorDiv(z, 16)
            }
        }
        return result
    }

    private fun addScanlineChunks(
        vertices: List<BlockPoint>,
        scanZ: Double,
        chunkZ: Int,
        minChunkX: Int,
        maxChunkX: Int,
        output: MutableSet<Pair<Int, Int>>,
    ) {
        val intersections = ArrayList<Double>()
        forEachEdge(vertices) { a, b ->
            if ((a.z <= scanZ && b.z > scanZ) || (b.z <= scanZ && a.z > scanZ)) {
                val t = (scanZ - a.z) / (b.z - a.z)
                intersections += a.x + t * (b.x - a.x)
            }
        }
        intersections.sort()
        var index = 0
        while (index + 1 < intersections.size) {
            val startBlock = ceil(intersections[index]).toInt()
            val endBlock = floor(intersections[index + 1]).toInt()
            if (startBlock <= endBlock) {
                val startChunk = max(minChunkX, Math.floorDiv(startBlock, 16))
                val endChunk = min(maxChunkX, Math.floorDiv(endBlock, 16))
                for (chunkX in startChunk..endChunk) output += chunkX to chunkZ
            }
            index += 2
        }
    }

    fun polygonIntersectsChunk(vertices: List<BlockPoint>, chunkX: Int, chunkZ: Int): Boolean {
        val left = chunkX * 16
        val right = left + 15
        val top = chunkZ * 16
        val bottom = top + 15
        if (vertices.any { it.x in left..right && it.z in top..bottom }) return true
        val corners = listOf(BlockPoint(left, top), BlockPoint(right, top), BlockPoint(right, bottom), BlockPoint(left, bottom))
        if (corners.any { pointInPolygon(it, vertices) }) return true
        forEachEdge(vertices) { a, b ->
            if (segmentIntersectsRect(a, b, left.toDouble(), top.toDouble(), (right + 1).toDouble(), (bottom + 1).toDouble())) return true
        }
        return false
    }

    fun scanlineSpansForChunk(region: Region, chunkX: Int, chunkZ: Int): List<BlockSpan> {
        if (!region.bounds.intersectsChunk(chunkX, chunkZ) || !polygonIntersectsChunk(region.vertices, chunkX, chunkZ)) return emptyList()
        val minZ = max(region.bounds.minZ, chunkZ * 16)
        val maxZ = min(region.bounds.maxZ, chunkZ * 16 + 15)
        val minX = chunkX * 16
        val maxX = chunkX * 16 + 15
        val spans = ArrayList<BlockSpan>(16)
        for (z in minZ..maxZ) {
            val scanZ = z + 0.5
            val xs = ArrayList<Double>()
            forEachEdge(region.vertices) { a, b ->
                if ((a.z <= scanZ && b.z > scanZ) || (b.z <= scanZ && a.z > scanZ)) {
                    val t = (scanZ - a.z) / (b.z - a.z)
                    xs += a.x + t * (b.x - a.x)
                }
            }
            xs.sort()
            var i = 0
            while (i + 1 < xs.size) {
                val start = max(minX, ceil(xs[i]).toInt())
                val end = min(maxX, floor(xs[i + 1]).toInt())
                if (start <= end) spans += BlockSpan(z, start, end)
                i += 2
            }
        }
        return spans
    }

    fun sampledEdgePoints(vertices: List<BlockPoint>, stepBlocks: Int = 1): List<BlockPoint> {
        val step = max(1, stepBlocks)
        val result = ArrayList<BlockPoint>()
        forEachEdge(vertices) { a, b ->
            val dx = b.x - a.x
            val dz = b.z - a.z
            val count = max(abs(dx), abs(dz)) / step + 1
            for (i in 0..count) {
                val t = if (count == 0) 0.0 else i.toDouble() / count
                result += BlockPoint((a.x + dx * t).roundToInt(), (a.z + dz * t).roundToInt())
            }
        }
        return result
    }

    private inline fun forEachEdge(vertices: List<BlockPoint>, action: (BlockPoint, BlockPoint) -> Unit) {
        for (i in vertices.indices) action(vertices[i], vertices[(i + 1) % vertices.size])
    }

    private fun segmentIntersectsRect(a: BlockPoint, b: BlockPoint, left: Double, top: Double, right: Double, bottom: Double): Boolean {
        if (a.x.toDouble() in left..right && a.z.toDouble() in top..bottom) return true
        if (b.x.toDouble() in left..right && b.z.toDouble() in top..bottom) return true
        return linesIntersect(a.x.toDouble(), a.z.toDouble(), b.x.toDouble(), b.z.toDouble(), left, top, right, top) ||
            linesIntersect(a.x.toDouble(), a.z.toDouble(), b.x.toDouble(), b.z.toDouble(), right, top, right, bottom) ||
            linesIntersect(a.x.toDouble(), a.z.toDouble(), b.x.toDouble(), b.z.toDouble(), right, bottom, left, bottom) ||
            linesIntersect(a.x.toDouble(), a.z.toDouble(), b.x.toDouble(), b.z.toDouble(), left, bottom, left, top)
    }

    private fun linesIntersect(ax: Double, az: Double, bx: Double, bz: Double, cx: Double, cz: Double, dx: Double, dz: Double): Boolean {
        fun orient(px: Double, pz: Double, qx: Double, qz: Double, rx: Double, rz: Double) =
            (qx - px) * (rz - pz) - (qz - pz) * (rx - px)
        val o1 = orient(ax, az, bx, bz, cx, cz)
        val o2 = orient(ax, az, bx, bz, dx, dz)
        val o3 = orient(cx, cz, dx, dz, ax, az)
        val o4 = orient(cx, cz, dx, dz, bx, bz)
        return o1 * o2 <= 0.0 && o3 * o4 <= 0.0
    }
}
