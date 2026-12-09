package com.example.xaeroregions.server

import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import com.example.xaeroregions.testPoint
import com.example.xaeroregions.testRegion
import java.util.UUID
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

class RegionSavedDataTest {
    @Test
    fun `saved data round trips regions points visibility and icons`() {
        val iconId = UUID.fromString("70000000-0000-0000-0000-000000000007")
        val region = testRegion(icon = RegionIconRef(RegionIconKind.CUSTOM, iconId.toString()))
        val point = testPoint()
        val player = point.owner
        val data = RegionSavedData()
        data.upsert(region)
        data.upsertPoint(point)
        assertTrue(data.hideRegionFor(player, region.id))
        data.rememberIcon(iconId, "settlement.png")

        val registries = mock(HolderLookup.Provider::class.java)
        val encoded = data.save(CompoundTag(), registries)
        val decoded = RegionSavedData.load(encoded, registries)

        assertEquals(listOf(region), decoded.allRegions())
        assertEquals(listOf(point), decoded.allPointsFor(player))
        assertTrue(decoded.isRegionHiddenFor(player, region.id))
        assertEquals("settlement.png", decoded.customIconName(iconId))
        assertFalse(decoded.allRegionsVisibleTo(player).contains(region))
    }

    @Test
    fun `region and point NBT codecs preserve every field`() {
        val region = testRegion()
        val point = testPoint()
        assertEquals(region, RegionNbt.read(RegionNbt.write(region)))
        assertEquals(point, RegionPointNbt.read(RegionPointNbt.write(point)))
    }
}
