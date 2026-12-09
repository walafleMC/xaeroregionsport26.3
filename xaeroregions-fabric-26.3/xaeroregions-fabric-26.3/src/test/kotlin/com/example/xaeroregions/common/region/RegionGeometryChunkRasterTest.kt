package com.example.xaeroregions.common.region

import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RegionGeometryChunkRasterTest {
    @Test
    fun `chunk-row rasterization covers a simple square exactly`() {
        val region = Region(
            UUID.randomUUID(),
            "minecraft:overworld",
            listOf(BlockPoint(0, 0), BlockPoint(31, 0), BlockPoint(31, 31), BlockPoint(0, 31)),
            0x80FFFFFF.toInt(),
            0.5f,
            "Square",
            null,
            RegionIconRef.DEFAULT,
            null,
            1L,
            1L,
            null,
            null,
        )

        assertEquals(setOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), RegionGeometry.chunksForRegion(region))
    }
}
