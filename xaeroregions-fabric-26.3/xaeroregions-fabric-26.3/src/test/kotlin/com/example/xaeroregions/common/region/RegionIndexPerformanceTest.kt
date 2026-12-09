package com.example.xaeroregions.common.region

import java.time.Duration
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.Test

class RegionIndexPerformanceTest {
    @Test
    fun `large map region indexing is independent of covered chunk count`() {
        val vertices = (0 until 200).map { index ->
            val angle = index * 2.0 * PI / 200.0
            BlockPoint((cos(angle) * 25_000).roundToInt(), (sin(angle) * 25_000).roundToInt())
        }
        val region = Region(
            UUID.randomUUID(),
            "minecraft:overworld",
            vertices,
            0x8040A0FF.toInt(),
            0.5f,
            "Large region",
            null,
            RegionIconRef.DEFAULT,
            null,
            1L,
            1L,
            null,
            null,
        )

        assertTimeoutPreemptively(Duration.ofMillis(500)) {
            val index = RegionIndex()
            index.upsert(region)
            assertEquals(listOf(region), index.regionsNearChunk("minecraft:overworld", -10, -10, 10, 10))
            assertEquals(listOf(region), index.all())
        }
        assertTimeoutPreemptively(Duration.ofMillis(500)) {
            val localCoverage = RegionGeometry.chunksForRegionWithin(region, -10, -10, 10, 10)
            assertTrue(localCoverage.isNotEmpty())
            assertTrue(localCoverage.all { (x, z) -> x in -10..10 && z in -10..10 })
        }
    }
}
