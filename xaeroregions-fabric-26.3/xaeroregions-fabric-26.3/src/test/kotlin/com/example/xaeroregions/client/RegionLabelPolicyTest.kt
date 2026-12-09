package com.example.xaeroregions.client

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RegionLabelPolicyTest {
    @Test
    fun `disabled labels never render`() {
        assertFalse(RegionLabelPolicy.shouldRender(false, 500, 500, 100, 9))
    }

    @Test
    fun `label renders while it fits projected region`() {
        assertTrue(RegionLabelPolicy.shouldRender(true, 112, 17, 100, 9))
    }

    @Test
    fun `zoomed out region culls an oversized label`() {
        assertFalse(RegionLabelPolicy.shouldRender(true, 111, 50, 100, 9))
        assertFalse(RegionLabelPolicy.shouldRender(true, 500, 16, 100, 9))
    }
}
