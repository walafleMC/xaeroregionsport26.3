package com.example.xaeroregions.common.region

import java.util.UUID

data class Region(
    val id: UUID,
    val dimension: String,
    val vertices: List<BlockPoint>,
    val argb: Int,
    val opacity: Float,
    val name: String,
    val category: String?,
    val icon: RegionIconRef,
    val anchor: BlockPoint?,
    val createdAt: Long,
    val updatedAt: Long,
    val createdBy: UUID?,
    val updatedBy: UUID?
) {
    val bounds: RegionBounds by lazy { RegionGeometry.bounds(vertices) }
    val estimatedCoveredChunkArea: Long by lazy {
        (bounds.maxChunkX() - bounds.minChunkX() + 1L) * (bounds.maxChunkZ() - bounds.minChunkZ() + 1L)
    }
    val boundaryChunks: Set<Pair<Int, Int>> by lazy { RegionGeometry.edgeChunks(vertices) }
    /** Expensive polygon/chunk coverage is calculated at most once for this immutable region revision. */
    val coveredChunks: Set<Pair<Int, Int>> by lazy { RegionGeometry.chunksForRegion(this) }

    init {
        require(vertices.size >= 3) { "A region must have at least three vertices." }
        require(opacity in 0.0f..1.0f) { "Opacity must be between 0 and 1." }
        require(name.length <= MAX_NAME_LENGTH) { "Region name is too long." }
        require((category?.length ?: 0) <= MAX_CATEGORY_LENGTH) { "Region category is too long." }
    }

    fun displayName(): String = name.ifBlank { "Unnamed Region" }
    fun effectiveAnchor(): BlockPoint = anchor ?: RegionGeometry.centroid(vertices)

    fun withServerMetadata(actor: UUID?, now: Long): Region = copy(
        opacity = opacity.coerceIn(0.0f, 1.0f),
        name = name.trim().ifEmpty { "Unnamed Region" }.take(MAX_NAME_LENGTH),
        category = RegionCategory.normalize(category)?.take(MAX_CATEGORY_LENGTH),
        updatedAt = now,
        updatedBy = actor
    )

    companion object {
        const val MAX_NAME_LENGTH = 64
        const val MAX_CATEGORY_LENGTH = 48
    }
}
