package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.RegionPointMarker
import java.util.UUID

object ClientPointStore {
    private val points = linkedMapOf<UUID, RegionPointMarker>()

    fun replaceAll(values: Collection<RegionPointMarker>) {
        points.clear()
        values.forEach { points[it.id] = it }
    }

    fun upsert(point: RegionPointMarker) {
        points[point.id] = point
    }

    fun remove(id: UUID) {
        points.remove(id)
    }

    fun allInDimension(dimension: String): List<RegionPointMarker> =
        points.values.filter { ClientDimensionMatcher.matches(it.dimension, dimension) }
}
