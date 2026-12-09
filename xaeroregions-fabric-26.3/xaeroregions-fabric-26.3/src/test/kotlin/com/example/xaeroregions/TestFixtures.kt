package com.example.xaeroregions

import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.common.region.RegionPointMode
import java.util.UUID

internal fun testRegion(
    id: UUID = UUID.fromString("10000000-0000-0000-0000-000000000001"),
    name: String = "Test Region",
    icon: RegionIconRef = RegionIconRef(RegionIconKind.PREDEFINED, "town"),
): Region = Region(
    id = id,
    dimension = "minecraft:overworld",
    vertices = listOf(BlockPoint(-17, -2), BlockPoint(33, -2), BlockPoint(33, 48), BlockPoint(-17, 48)),
    argb = 0xA04488CC.toInt(),
    opacity = 0.45f,
    name = name,
    category = "Town",
    icon = icon,
    anchor = BlockPoint(8, 16),
    createdAt = 100L,
    updatedAt = 200L,
    createdBy = UUID.fromString("20000000-0000-0000-0000-000000000002"),
    updatedBy = UUID.fromString("30000000-0000-0000-0000-000000000003"),
)

internal fun testPoint(): RegionPointMarker = RegionPointMarker(
    id = UUID.fromString("40000000-0000-0000-0000-000000000004"),
    owner = UUID.fromString("50000000-0000-0000-0000-000000000005"),
    ownerName = "TestPlayer",
    dimension = "minecraft:overworld",
    x = -17,
    y = 72,
    z = 31,
    mode = RegionPointMode.WAIT_ENTER,
    iconId = "dungeon",
    label = "Meet here",
    createdAt = 300L,
    createdBy = UUID.fromString("60000000-0000-0000-0000-000000000006"),
)
