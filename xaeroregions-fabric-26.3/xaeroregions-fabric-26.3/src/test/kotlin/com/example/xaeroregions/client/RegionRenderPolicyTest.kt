package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.RegionBounds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RegionRenderPolicyTest {
    @Test
    fun `far zoom switches to coarse fog rendering`() {
        assertTrue(RegionRenderPolicy.useDetailedFog(scale = 1.0, guiScale = 2.0))
        assertFalse(RegionRenderPolicy.useDetailedFog(scale = 0.1, guiScale = 2.0))
    }

    @Test
    fun `camera distance culls remote regions and clamps chunk query`() {
        assertTrue(RegionRenderPolicy.intersectsCameraDistance(RegionBounds(-10, -10, 10, 10), 0.0, 0.0, 100))
        assertFalse(RegionRenderPolicy.intersectsCameraDistance(RegionBounds(500, 500, 600, 600), 0.0, 0.0, 100))
        assertEquals(
            ChunkBounds(-7, -7, 6, 6),
            RegionRenderPolicy.clampChunkBoundsToDistance(-100, -100, 100, 100, 0.0, 0.0, 100),
        )
    }

    @Test
    fun `tiny projected regions do not receive fixed-size markers`() {
        assertFalse(RegionRenderPolicy.markerLargeEnough(4, 7, 10))
        assertTrue(RegionRenderPolicy.markerLargeEnough(4, 10, 10))
    }
}
