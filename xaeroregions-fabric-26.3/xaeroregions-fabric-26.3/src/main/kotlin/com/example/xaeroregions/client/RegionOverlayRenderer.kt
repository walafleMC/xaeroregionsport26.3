package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.ChunkKey
import com.example.xaeroregions.common.region.FadeTracker
import com.example.xaeroregions.common.region.FogClipper
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import java.util.LinkedHashMap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

object RegionOverlayRenderer {
    private val fadeTracker = FadeTracker(1500L)
    private val triangulationCache = LinkedHashMap<java.util.UUID, CachedTriangulation>(64, 0.75f, true)
    private const val MAX_FULL_REGION_CHUNK_CACHE = 65_536L
    private const val OUT_LEFT = 1
    private const val OUT_RIGHT = 2
    private const val OUT_TOP = 4
    private const val OUT_BOTTOM = 8

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, state: MapScreenState, partialTick: Float) {
        val options = ClientDisplaySettings.snapshot()
        val chunkBounds = RegionRenderPolicy.clampChunkBoundsToDistance(
            state.screenToChunkX(0, screen) - 2,
            state.screenToChunkZ(0, screen) - 2,
            state.screenToChunkX(screen.width, screen) + 2,
            state.screenToChunkZ(screen.height, screen) + 2,
            state.cameraX,
            state.cameraZ,
            options.maxRenderDistanceBlocks,
        )
        if (chunkBounds.isEmpty()) {
            RegionToolController.renderSelectionPreview(screen, graphics, state)
            return
        }
        val now = System.currentTimeMillis()
        val detailedFog = RegionRenderPolicy.useDetailedFog(state.scale, state.guiScale)
        val regions = ClientRegionStore.visibleCandidates(
            state.dimension,
            chunkBounds.minX,
            chunkBounds.minZ,
            chunkBounds.maxX,
            chunkBounds.maxZ,
        ).filter {
            RegionRenderPolicy.intersectsCameraDistance(it.bounds, state.cameraX, state.cameraZ, options.maxRenderDistanceBlocks) &&
                intersectsScreenWorldBounds(screen, state, it)
        }
        val triangleBatch = TriangleBatch()
        val renderedRegions = ArrayList<Region>(regions.size)
        for (region in regions) {
            if (drawRegionFill(screen, state, region, now, chunkBounds, detailedFog, triangleBatch)) renderedRegions += region
        }
        triangleBatch.draw(graphics)
        renderedRegions.forEach { drawRegionInlineBorder(screen, graphics, state, it, detailedFog) }
        val markerLayout = MarkerCollisionIndex(options.declutterMarkers)
        renderedRegions.sortedByDescending { projectedArea(screen, state, it) }
            .forEach { drawIconAndLabel(screen, graphics, state, it, options, markerLayout, detailedFog) }
        drawPointMarkers(screen, graphics, state, options, markerLayout)
        RegionToolController.renderSelectionPreview(screen, graphics, state)
    }

    private fun drawRegionFill(
        screen: Screen,
        state: MapScreenState,
        region: Region,
        now: Long,
        chunkBounds: ChunkBounds,
        detailedFog: Boolean,
        triangleBatch: TriangleBatch,
    ): Boolean {
        if (!detailedFog) return drawCoarseRegionFill(screen, state, region, now, triangleBatch)
        val visibleChunks = FogClipper.visibleChunks(
            region,
            XaeroFogVisibility,
            chunkBounds.minX,
            chunkBounds.minZ,
            chunkBounds.maxX,
            chunkBounds.maxZ,
        )
        return visibleChunks.isNotEmpty() && drawVisibleChunkFill(screen, state, region, visibleChunks, now, triangleBatch)
    }

    private fun drawCoarseRegionFill(
        screen: Screen,
        state: MapScreenState,
        region: Region,
        now: Long,
        triangleBatch: TriangleBatch,
    ): Boolean {
        if (!coarseRegionExplored(region)) return false
        val triangles = fullRegionTriangles(screen, state, region)
        if (triangles.isEmpty()) return false
        val baseAlpha = region.argb ushr 24 and 0xFF
        val anchor = region.effectiveAnchor()
        val fade = fadeTracker.alpha(ChunkKey(region.dimension, anchor.chunkX(), anchor.chunkZ()), true, now)
        triangleBatch.add(triangles, withAlpha(region.argb, (baseAlpha * region.opacity * fade).toInt()))
        return true
    }

    private fun coarseRegionExplored(region: Region): Boolean {
        val anchor = region.effectiveAnchor()
        if (XaeroFogVisibility.isExplored(region.dimension, anchor.chunkX(), anchor.chunkZ())) return true
        val step = max(1, region.vertices.size / 24)
        for (index in region.vertices.indices step step) {
            val point = region.vertices[index]
            if (XaeroFogVisibility.isExplored(region.dimension, point.chunkX(), point.chunkZ())) return true
        }
        return false
    }

    private fun drawVisibleChunkFill(
        screen: Screen,
        state: MapScreenState,
        region: Region,
        visibleChunks: Set<ChunkKey>,
        now: Long,
        triangleBatch: TriangleBatch,
    ): Boolean {
        val baseAlpha = region.argb ushr 24 and 0xFF
        if (region.estimatedCoveredChunkArea <= MAX_FULL_REGION_CHUNK_CACHE && visibleChunks.size == region.coveredChunks.size) {
            val triangles = fullRegionTriangles(screen, state, region)
            if (triangles.isEmpty()) return false
            val fade = visibleChunks.minOf { fadeTracker.alpha(it, true, now) }
            val color = withAlpha(region.argb, (baseAlpha * region.opacity * fade).toInt().coerceIn(0, 255))
            triangleBatch.add(triangles, color)
            return true
        }
        val worldPolygon = region.vertices.map { WorldPoint(it.x.toDouble(), it.z.toDouble()) }
        var rendered = false
        for (range in visibleChunkRectangles(visibleChunks)) {
            val clipped = clipWorldPolygonToRect(worldPolygon, range.rect())
            if (clipped.size < 3) continue
            val screenPolygon = worldScreenPolygon(screen, state, clipped)
            if (screenPolygon.size < 3) continue
            val fade = range.keys.minOf { fadeTracker.alpha(it, true, now) }
            val color = withAlpha(region.argb, (baseAlpha * region.opacity * fade).toInt().coerceIn(0, 255))
            val triangles = triangulate(screenPolygon)
            if (triangles.isNotEmpty()) {
                triangleBatch.add(triangles, color)
                rendered = true
            }
        }
        return rendered
    }

    private fun fullRegionTriangles(screen: Screen, state: MapScreenState, region: Region): List<ScreenPoint> {
        val cached = triangulationCache[region.id]
            ?.takeIf { it.updatedAt == region.updatedAt && it.vertexCount == region.vertices.size }
            ?: CachedTriangulation(
                region.updatedAt,
                region.vertices.size,
                triangulate(region.vertices.map { ScreenPoint(it.x.toDouble(), it.z.toDouble()) })
                    .map { WorldPoint(it.x, it.y) },
            ).also {
                triangulationCache[region.id] = it
                if (triangulationCache.size > 2048) triangulationCache.remove(triangulationCache.entries.first().key)
            }
        return cached.triangles.map { point ->
            ScreenPoint(
                state.worldToScreenX(screen, point.x).toDouble(),
                state.worldToScreenY(screen, point.z).toDouble(),
            )
        }
    }

    private fun drawRegionInlineBorder(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        state: MapScreenState,
        region: Region,
        detailedFog: Boolean,
    ) {
        if (region.vertices.size < 2) return
        val polygon = screenPolygon(screen, state, region.vertices)
        if (polygon.size >= 2) drawPixelLineLoop(
            screen,
            graphics,
            state,
            region.dimension,
            polygon,
            withAlpha(region.argb, 230),
            detailedFog,
        )
    }

    private fun drawIconAndLabel(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        state: MapScreenState,
        region: Region,
        options: ClientDisplayOptions,
        markerLayout: MarkerCollisionIndex,
        detailedFog: Boolean,
    ) {
        val projectedWidth = abs(
            state.worldToScreenX(screen, region.bounds.maxX.toDouble()) -
                state.worldToScreenX(screen, region.bounds.minX.toDouble()),
        )
        val projectedHeight = abs(
            state.worldToScreenY(screen, region.bounds.maxZ.toDouble()) -
                state.worldToScreenY(screen, region.bounds.minZ.toDouble()),
        )
        if (!RegionRenderPolicy.markerLargeEnough(
                projectedWidth,
                projectedHeight,
                options.minRegionMarkerSizePixels,
            )
        ) return
        val anchor = if (detailedFog) FogClipper.anchorVisibleOrFallback(region, XaeroFogVisibility) else region.effectiveAnchor()
        anchor ?: return
        val x = state.worldToScreenX(screen, anchor.x.toDouble())
        val y = state.worldToScreenY(screen, anchor.z.toDouble())
        if (x !in -64..screen.width + 64 || y !in -64..screen.height + 64) return
        val font = Minecraft.getInstance().font
        val label = if (region.category.isNullOrBlank()) region.displayName() else "${region.displayName()} [${region.category}]"
        val width = font.width(label)
        val showLabel = RegionLabelPolicy.shouldRender(
            options.showRegionNames,
            projectedWidth,
            projectedHeight,
            width,
            font.lineHeight,
        )
        val showIcon = options.showRegionIcons
        if (!showLabel && !showIcon) return
        val markerBounds = MarkerRect(
            if (showLabel) min(x - 6, x - width / 2 - 3) else x - 6,
            y - 16,
            if (showLabel) max(x + 6, x + width / 2 + 3) else x + 6,
            if (showLabel) y + font.lineHeight + 1 else y - 4,
        )
        if (!markerLayout.claim(markerBounds)) return
        if (showIcon) drawIcon(graphics, region.icon, x - 6, y - 16)
        if (showLabel) {
            graphics.fill(x - width / 2 - 3, y - 5, x + width / 2 + 3, y + font.lineHeight + 1, -1728053248)
            graphics.drawText(font, label, x - width / 2, y - 3, -1, false)
        }
    }

    private fun drawPointMarkers(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        state: MapScreenState,
        options: ClientDisplayOptions,
        markerLayout: MarkerCollisionIndex,
    ) {
        val font = Minecraft.getInstance().font
        for (point in ClientPointStore.allInDimension(state.dimension)) {
            if (options.maxRenderDistanceBlocks > 0 &&
                (abs(point.x - state.cameraX) > options.maxRenderDistanceBlocks ||
                    abs(point.z - state.cameraZ) > options.maxRenderDistanceBlocks)
            ) continue
            val x = state.worldToScreenX(screen, point.x.toDouble())
            val y = state.worldToScreenY(screen, point.z.toDouble())
            if (x >= -32 && y >= -32 && x <= screen.width + 32 && y <= screen.height + 32) {
                val label = point.displayLabel()
                val width = font.width(label)
                if (!markerLayout.claim(MarkerRect(x - width / 2 - 3, y - 14, x + width / 2 + 3, y + font.lineHeight + 16))) continue
                val iconBottom = drawPointIcon(graphics, RegionIconRef(RegionIconKind.PREDEFINED, point.iconId), x, y - 14)
                drawPointLabel(graphics, label, x, iconBottom + 2)
            }
        }
    }

    private fun projectedArea(screen: Screen, state: MapScreenState, region: Region): Long {
        val width = abs(
            state.worldToScreenX(screen, region.bounds.maxX.toDouble()) -
                state.worldToScreenX(screen, region.bounds.minX.toDouble()),
        ).toLong()
        val height = abs(
            state.worldToScreenY(screen, region.bounds.maxZ.toDouble()) -
                state.worldToScreenY(screen, region.bounds.minZ.toDouble()),
        ).toLong()
        return width * height
    }

    private fun drawPointLabel(graphics: GuiGraphicsExtractor, label: String, centerX: Int, topY: Int) {
        val font = Minecraft.getInstance().font
        val width = font.width(label)
        graphics.fill(centerX - width / 2 - 3, topY, centerX + width / 2 + 3, topY + font.lineHeight + 4, -1728053248)
        graphics.drawText(font, label, centerX - width / 2, topY + 2, -1, false)
    }

    private fun drawPointIcon(graphics: GuiGraphicsExtractor, ref: RegionIconRef, centerX: Int, topY: Int): Int {
        val icon = ClientIconCache.icon(ref)
        val pixelSize = max(1, 12 / max(icon.width, icon.height))
        drawIconPixels(graphics, icon, centerX - icon.width * pixelSize / 2, topY, pixelSize)
        return topY + icon.height * pixelSize
    }

    private fun drawIcon(graphics: GuiGraphicsExtractor, ref: RegionIconRef, x: Int, y: Int) {
        val icon = ClientIconCache.icon(ref)
        drawIconPixels(graphics, icon, x, y, max(1, 12 / max(icon.width, icon.height)))
    }

    private fun drawIconPixels(graphics: GuiGraphicsExtractor, icon: PixelIcon, x: Int, y: Int, pixelSize: Int) {
        for (py in 0 until icon.height) for (px in 0 until icon.width) {
            val color = icon.pixels[py * icon.width + px]
            if (color ushr 24 != 0) {
                graphics.fill(x + px * pixelSize, y + py * pixelSize, x + (px + 1) * pixelSize, y + (py + 1) * pixelSize, color)
            }
        }
    }

    private fun intersectsScreenWorldBounds(screen: Screen, state: MapScreenState, region: Region): Boolean =
        region.bounds.maxX >= min(state.screenToBlockX(0.0, screen), state.screenToBlockX(screen.width.toDouble(), screen)) - 32 &&
            region.bounds.minX <= max(state.screenToBlockX(0.0, screen), state.screenToBlockX(screen.width.toDouble(), screen)) + 32 &&
            region.bounds.maxZ >= min(state.screenToBlockZ(0.0, screen), state.screenToBlockZ(screen.height.toDouble(), screen)) - 32 &&
            region.bounds.minZ <= max(state.screenToBlockZ(0.0, screen), state.screenToBlockZ(screen.height.toDouble(), screen)) + 32

    private fun screenPolygon(screen: Screen, state: MapScreenState, vertices: List<BlockPoint>): List<ScreenPoint> {
        val result = ArrayList<ScreenPoint>(vertices.size)
        for (point in vertices) {
            val next = ScreenPoint(state.worldToScreenX(screen, point.x.toDouble()).toDouble(), state.worldToScreenY(screen, point.z.toDouble()).toDouble())
            if (result.lastOrNull()?.near(next) != true) result.add(next)
        }
        if (result.size > 1 && result.first().near(result.last())) result.removeAt(result.lastIndex)
        return simplifyScreenPolygon(result)
    }

    private fun worldScreenPolygon(screen: Screen, state: MapScreenState, vertices: List<WorldPoint>): List<ScreenPoint> {
        val result = ArrayList<ScreenPoint>(vertices.size)
        for (point in vertices) {
            val next = ScreenPoint(state.worldToScreenX(screen, point.x).toDouble(), state.worldToScreenY(screen, point.z).toDouble())
            if (result.lastOrNull()?.near(next) != true) result.add(next)
        }
        if (result.size > 1 && result.first().near(result.last())) result.removeAt(result.lastIndex)
        return simplifyScreenPolygon(result)
    }

    private fun simplifyScreenPolygon(source: List<ScreenPoint>): List<ScreenPoint> {
        if (source.size <= 3) return source
        val points = source.toMutableList()
        while (points.size > 3) {
            var bestIndex = -1
            var bestDistance = Double.POSITIVE_INFINITY
            for (index in points.indices) {
                val previous = points[(index - 1 + points.size) % points.size]
                val current = points[index]
                val next = points[(index + 1) % points.size]
                val base = hypot(next.x - previous.x, next.y - previous.y)
                val distance = if (base < 0.001) 0.0 else abs(cross(previous, next, current)) / base
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestIndex = index
                }
            }
            if (bestDistance > 0.35 || bestIndex < 0) break
            points.removeAt(bestIndex)
        }
        return points
    }

    private fun insetPolygon(points: List<ScreenPoint>, inset: Double): List<ScreenPoint> {
        if (points.isEmpty()) return emptyList()
        val centerX = points.sumOf { it.x } / points.size
        val centerY = points.sumOf { it.y } / points.size
        return points.map { point ->
            val dx = centerX - point.x
            val dy = centerY - point.y
            val distance = max(abs(dx), abs(dy))
            if (distance <= 0.0) point else ScreenPoint(point.x + dx * inset / distance, point.y + dy * inset / distance)
        }
    }

    private fun triangulate(points: List<ScreenPoint>): List<ScreenPoint> {
        if (points.size < 3) return emptyList()
        if (points.size == 3) return points
        val indices = points.indices.toMutableList()
        val triangles = ArrayList<ScreenPoint>((points.size - 2) * 3)
        val clockwise = signedArea(points) < 0.0
        var guard = 0
        while (indices.size > 3 && guard++ < points.size * points.size) {
            var clipped = false
            for (cursor in indices.indices) {
                val previousIndex = indices[(cursor - 1 + indices.size) % indices.size]
                val currentIndex = indices[cursor]
                val nextIndex = indices[(cursor + 1) % indices.size]
                val previous = points[previousIndex]
                val current = points[currentIndex]
                val next = points[nextIndex]
                if (!isConvex(previous, current, next, clockwise)) continue
                val contains = indices.any { candidate ->
                    candidate != previousIndex && candidate != currentIndex && candidate != nextIndex &&
                        pointInTriangle(points[candidate], previous, current, next)
                }
                if (!contains) {
                    triangles.add(previous)
                    triangles.add(current)
                    triangles.add(next)
                    indices.removeAt(cursor)
                    clipped = true
                    break
                }
            }
            if (!clipped) break
        }
        if (indices.size == 3) {
            triangles.add(points[indices[0]])
            triangles.add(points[indices[1]])
            triangles.add(points[indices[2]])
        }
        return if (triangles.isNotEmpty()) triangles else triangleFan(points)
    }

    private fun triangleFan(points: List<ScreenPoint>): List<ScreenPoint> {
        val triangles = ArrayList<ScreenPoint>((points.size - 2) * 3)
        val origin = points[0]
        for (i in 1 until points.lastIndex) {
            triangles.add(origin)
            triangles.add(points[i])
            triangles.add(points[i + 1])
        }
        return triangles
    }

    private fun signedArea(points: List<ScreenPoint>): Double {
        var area = 0.0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            area += a.x * b.y - b.x * a.y
        }
        return area / 2.0
    }

    private fun isConvex(a: ScreenPoint, b: ScreenPoint, c: ScreenPoint, clockwise: Boolean): Boolean {
        val cross = cross(a, b, c)
        return if (clockwise) cross < -1.0E-4 else cross > 1.0E-4
    }

    private fun pointInTriangle(point: ScreenPoint, a: ScreenPoint, b: ScreenPoint, c: ScreenPoint): Boolean {
        val c1 = cross(point, a, b)
        val c2 = cross(point, b, c)
        val c3 = cross(point, c, a)
        return c1 >= 0.0 && c2 >= 0.0 && c3 >= 0.0 || c1 <= 0.0 && c2 <= 0.0 && c3 <= 0.0
    }

    private fun cross(a: ScreenPoint, b: ScreenPoint, c: ScreenPoint): Double =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun visibleChunkRectangles(keys: Set<ChunkKey>): List<ChunkRectangle> {
        val ranges = arrayListOf<ChunkRectangle>()
        val latestBySpan = HashMap<Long, ChunkRectangle>()
        val rowKeys = LinkedHashMap<Int, MutableList<ChunkKey>>()
        keys.forEach { rowKeys.getOrPut(it.z) { arrayListOf() }.add(it) }
        for ((z, row) in rowKeys.toSortedMap()) {
            val sorted = row.sortedBy { it.x }
            if (sorted.isEmpty()) continue
            var startX = sorted.first().x
            var endX = startX
            val rangeKeys = arrayListOf<ChunkKey>()
            for (key in sorted) {
                if (rangeKeys.isEmpty()) {
                    startX = key.x
                    endX = key.x
                    rangeKeys.add(key)
                } else if (key.x == endX + 1) {
                    endX = key.x
                    rangeKeys.add(key)
                } else {
                    mergeChunkRange(ranges, latestBySpan, z, startX, endX, rangeKeys)
                    rangeKeys.clear()
                    startX = key.x
                    endX = key.x
                    rangeKeys.add(key)
                }
            }
            if (rangeKeys.isNotEmpty()) mergeChunkRange(ranges, latestBySpan, z, startX, endX, rangeKeys)
        }
        return ranges
    }

    /**
     * Retained with its original name and value type for structural compatibility with 1.0.4.
     * The optimized renderer uses vertically merged [ChunkRectangle] instances instead.
     */
    @Suppress("unused")
    private fun visibleChunkRanges(keys: Set<ChunkKey>): List<ChunkRange> {
        val ranges = arrayListOf<ChunkRange>()
        for ((z, rowKeys) in keys.groupBy { it.z }.toSortedMap()) {
            val sorted = rowKeys.sortedBy { it.x }
            val first = sorted.firstOrNull() ?: continue
            var startX = first.x
            var endX = startX
            val activeKeys = arrayListOf<ChunkKey>()
            for (key in sorted) {
                if (activeKeys.isEmpty()) {
                    startX = key.x
                    endX = key.x
                    activeKeys += key
                } else if (key.x == endX + 1) {
                    endX = key.x
                    activeKeys += key
                } else {
                    ranges += ChunkRange(z, startX, endX, activeKeys.toList())
                    activeKeys.clear()
                    startX = key.x
                    endX = key.x
                    activeKeys += key
                }
            }
            if (activeKeys.isNotEmpty()) ranges += ChunkRange(z, startX, endX, activeKeys.toList())
        }
        return ranges
    }

    private fun mergeChunkRange(
        rectangles: MutableList<ChunkRectangle>,
        latestBySpan: MutableMap<Long, ChunkRectangle>,
        z: Int,
        startX: Int,
        endX: Int,
        keys: List<ChunkKey>,
    ) {
        val spanKey = startX.toLong() shl 32 xor (endX.toLong() and 0xFFFFFFFFL)
        val previous = latestBySpan[spanKey]
        if (previous != null && previous.endZ == z - 1) {
            previous.endZ = z
            previous.keys.addAll(keys)
        } else {
            ChunkRectangle(z, z, startX, endX, keys.toMutableList()).also {
                rectangles += it
                latestBySpan[spanKey] = it
            }
        }
    }

    private fun clipWorldPolygonToRect(points: List<WorldPoint>, rect: WorldRect): List<WorldPoint> =
        clipWorldPolygon(
            clipWorldPolygon(
                clipWorldPolygon(
                    clipWorldPolygon(points, { it.x >= rect.left }, { a, b -> intersectVertical(a, b, rect.left) }),
                    { it.x <= rect.right }, { a, b -> intersectVertical(a, b, rect.right) },
                ),
                { it.z >= rect.top }, { a, b -> intersectHorizontal(a, b, rect.top) },
            ),
            { it.z <= rect.bottom }, { a, b -> intersectHorizontal(a, b, rect.bottom) },
        )

    private fun clipWorldPolygon(
        points: List<WorldPoint>,
        inside: (WorldPoint) -> Boolean,
        intersection: (WorldPoint, WorldPoint) -> WorldPoint,
    ): List<WorldPoint> {
        if (points.isEmpty()) return emptyList()
        val result = ArrayList<WorldPoint>(points.size + 2)
        var previous = points.last()
        var previousInside = inside(previous)
        for (current in points) {
            val currentInside = inside(current)
            if (currentInside) {
                if (!previousInside) result.add(intersection(previous, current))
                result.add(current)
            } else if (previousInside) result.add(intersection(previous, current))
            previous = current
            previousInside = currentInside
        }
        return result
    }

    private fun intersectVertical(a: WorldPoint, b: WorldPoint, x: Double): WorldPoint {
        val dx = b.x - a.x
        return if (abs(dx) < 1.0E-9) WorldPoint(x, a.z) else WorldPoint(x, a.z + (x - a.x) / dx * (b.z - a.z))
    }

    private fun intersectHorizontal(a: WorldPoint, b: WorldPoint, z: Double): WorldPoint {
        val dz = b.z - a.z
        return if (abs(dz) < 1.0E-9) WorldPoint(a.x, z) else WorldPoint(a.x + (z - a.z) / dz * (b.x - a.x), z)
    }

    private fun drawPixelLineLoop(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        state: MapScreenState,
        dimension: String,
        points: List<ScreenPoint>,
        color: Int,
        detailedFog: Boolean,
    ) {
        val drawn = HashSet<Long>(screen.width + screen.height)
        val positiveArea = signedArea(points) > 0.0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val outward = outwardPixelOffset(a, b, positiveArea)
            val line = clipLineToScreen(screen, a, b) ?: continue
            drawPixelLine(screen, graphics, state, dimension, line, color, drawn, outward, detailedFog)
        }
    }

    private fun drawPixelLine(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        state: MapScreenState,
        dimension: String,
        line: ScreenLine,
        color: Int,
        drawn: MutableSet<Long>,
        outward: PixelOffset,
        detailedFog: Boolean,
    ) {
        var x = line.x1
        var y = line.y1
        val dx = abs(line.x2 - line.x1)
        val dy = abs(line.y2 - line.y1)
        val stepX = if (line.x1 < line.x2) 1 else -1
        val stepY = if (line.y1 < line.y2) 1 else -1
        var error = dx - dy
        while (true) {
            if (!detailedFog || isScreenPixelExplored(screen, state, dimension, x, y)) {
                drawStrokePixel(screen, graphics, x, y, color, drawn, outward)
            }
            if (x == line.x2 && y == line.y2) break
            val doubleError = error * 2
            if (doubleError > -dy) { error -= dy; x += stepX }
            if (doubleError < dx) { error += dx; y += stepY }
        }
    }

    private fun drawStrokePixel(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        color: Int,
        drawn: MutableSet<Long>,
        outward: PixelOffset,
    ) {
        for (offsetX in min(0, outward.x)..max(0, outward.x)) {
            for (offsetY in min(0, outward.y)..max(0, outward.y)) {
                drawPixel(screen, graphics, x + offsetX, y + offsetY, color, drawn)
            }
        }
    }

    private fun drawPixel(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        x: Int,
        y: Int,
        color: Int,
        drawn: MutableSet<Long>,
    ) {
        if (x !in 0 until screen.width || y !in 0 until screen.height) return
        val key = x.toLong() shl 32 xor (y.toLong() and 0xFFFFFFFFL)
        if (drawn.add(key)) graphics.fill(x, y, x + 1, y + 1, color)
    }

    private fun outwardPixelOffset(a: ScreenPoint, b: ScreenPoint, positiveArea: Boolean): PixelOffset {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val outwardX = if (positiveArea) dy else -dy
        val outwardY = if (positiveArea) -dx else dx
        val absX = abs(outwardX)
        val absY = abs(outwardY)
        val x = if (absX > absY * 2.0) pixelSign(outwardX) else if (absY > absX * 2.0) 0 else pixelSign(outwardX)
        val y = if (absY > absX * 2.0) pixelSign(outwardY) else if (absX > absY * 2.0) 0 else pixelSign(outwardY)
        return PixelOffset(x, y)
    }

    private fun pixelSign(value: Double): Int = when {
        value > 0.0 -> 1
        value < 0.0 -> -1
        else -> 0
    }

    private fun isScreenPixelExplored(screen: Screen, state: MapScreenState, dimension: String, x: Int, y: Int): Boolean =
        x in 0 until screen.width && y in 0 until screen.height &&
            XaeroFogVisibility.isExplored(
                dimension,
                BlockPoint.floorDiv16(state.screenToBlockX(x + 0.5, screen)),
                BlockPoint.floorDiv16(state.screenToBlockZ(y + 0.5, screen)),
            )

    private fun clipLineToScreen(screen: Screen, start: ScreenPoint, end: ScreenPoint): ScreenLine? {
        val minX = 0.0
        val minY = 0.0
        val maxX = (screen.width - 1).toDouble()
        val maxY = (screen.height - 1).toDouble()
        var x1 = start.x
        var y1 = start.y
        var x2 = end.x
        var y2 = end.y
        var code1 = outCode(x1, y1, minX, minY, maxX, maxY)
        var code2 = outCode(x2, y2, minX, minY, maxX, maxY)
        while ((code1 or code2) != 0) {
            if ((code1 and code2) != 0) return null
            val out = if (code1 != 0) code1 else code2
            val x: Double
            val y: Double
            when {
                out and OUT_TOP != 0 -> {
                    if (y2 == y1) return null
                    x = x1 + (x2 - x1) * (minY - y1) / (y2 - y1); y = minY
                }
                out and OUT_BOTTOM != 0 -> {
                    if (y2 == y1) return null
                    x = x1 + (x2 - x1) * (maxY - y1) / (y2 - y1); y = maxY
                }
                out and OUT_RIGHT != 0 -> {
                    if (x2 == x1) return null
                    y = y1 + (y2 - y1) * (maxX - x1) / (x2 - x1); x = maxX
                }
                else -> {
                    if (x2 == x1) return null
                    y = y1 + (y2 - y1) * (minX - x1) / (x2 - x1); x = minX
                }
            }
            if (out == code1) { x1 = x; y1 = y; code1 = outCode(x1, y1, minX, minY, maxX, maxY) }
            else { x2 = x; y2 = y; code2 = outCode(x2, y2, minX, minY, maxX, maxY) }
        }
        return ScreenLine(x1.roundToInt(), y1.roundToInt(), x2.roundToInt(), y2.roundToInt())
    }

    private fun outCode(x: Double, y: Double, minX: Double, minY: Double, maxX: Double, maxY: Double): Int {
        var code = 0
        if (x < minX) code = code or OUT_LEFT else if (x > maxX) code = code or OUT_RIGHT
        if (y < minY) code = code or OUT_TOP else if (y > maxY) code = code or OUT_BOTTOM
        return code
    }

    private fun withAlpha(argb: Int, alpha: Int): Int = argb and 0xFFFFFF or (alpha.coerceIn(0, 255) shl 24)

    private class TriangleBatch {
        private val entries = ArrayList<ColoredTriangles>()

        fun add(points: List<ScreenPoint>, color: Int) {
            if (points.isNotEmpty()) entries += ColoredTriangles(points, color)
        }

        /**
         * The NeoForge version uploaded the triangles with RenderSystem + Tesselator. 26.x renders the GUI through
         * GuiGraphicsExtractor, which has no raw-triangle entry point, so each triangle is rasterised into
         * one-pixel-high horizontal spans drawn with fill(). Pixel centres are sampled with a half-open rule so
         * triangles that share an edge never blend the same pixel twice.
         *
         * PORT-CHECK / TODO: a custom GuiElementRenderState + RenderPipeline would be faster for very large regions.
         */
        fun draw(graphics: GuiGraphicsExtractor) {
            if (entries.isEmpty()) return
            for (entry in entries) {
                val pts = entry.points
                var i = 0
                while (i + 2 < pts.size) {
                    fillTriangle(graphics, pts[i], pts[i + 1], pts[i + 2], entry.color)
                    i += 3
                }
            }
        }

        private fun fillTriangle(graphics: GuiGraphicsExtractor, a: ScreenPoint, b: ScreenPoint, c: ScreenPoint, color: Int) {
            val minY = kotlin.math.ceil(min(a.y, min(b.y, c.y)) - 0.5).toInt()
            val maxY = kotlin.math.ceil(max(a.y, max(b.y, c.y)) - 0.5).toInt() - 1
            for (y in minY..maxY) {
                val sampleY = y + 0.5
                var left = Double.POSITIVE_INFINITY
                var right = Double.NEGATIVE_INFINITY
                for ((p, q) in listOf(a to b, b to c, c to a)) {
                    val lowY = min(p.y, q.y)
                    val highY = max(p.y, q.y)
                    if (sampleY < lowY || sampleY >= highY) continue
                    val x = p.x + (q.x - p.x) * (sampleY - p.y) / (q.y - p.y)
                    if (x < left) left = x
                    if (x > right) right = x
                }
                if (left > right) continue
                val startX = kotlin.math.ceil(left - 0.5).toInt()
                val endX = kotlin.math.ceil(right - 0.5).toInt()
                if (endX > startX) graphics.fill(startX, y, endX, y + 1, color)
            }
        }
    }

    private data class ChunkRectangle(
        val startZ: Int,
        var endZ: Int,
        val startX: Int,
        val endX: Int,
        val keys: MutableList<ChunkKey>,
    ) {
        fun rect() = WorldRect(startX * 16.0, startZ * 16.0, (endX + 1) * 16.0, (endZ + 1) * 16.0)
    }
    private data class ChunkRange(val z: Int, val startX: Int, val endX: Int, val keys: List<ChunkKey>) {
        fun rect() = WorldRect(startX * 16.0, z * 16.0, (endX + 1) * 16.0, (z + 1) * 16.0)
    }
    private data class PixelOffset(val x: Int, val y: Int)
    private data class ScreenLine(val x1: Int, val y1: Int, val x2: Int, val y2: Int)
    private data class ColoredTriangles(val points: List<ScreenPoint>, val color: Int)
    private data class ScreenPoint(val x: Double, val y: Double) {
        fun near(other: ScreenPoint): Boolean = abs(x - other.x) < 0.5 && abs(y - other.y) < 0.5
    }
    private data class WorldPoint(val x: Double, val z: Double)
    private data class WorldRect(val left: Double, val top: Double, val right: Double, val bottom: Double)
    private data class CachedTriangulation(val updatedAt: Long, val vertexCount: Int, val triangles: List<WorldPoint>)
}
