package com.example.xaeroregions.server

import com.example.xaeroregions.Compat.intOr
import com.example.xaeroregions.Compat.longOr
import com.example.xaeroregions.Compat.putUuid
import com.example.xaeroregions.Compat.stringOr
import com.example.xaeroregions.Compat.uuidOrNull
import com.example.xaeroregions.common.region.PredefinedPointIcons
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.common.region.RegionPointMode
import net.minecraft.nbt.CompoundTag

object RegionPointNbt {
    fun write(point: RegionPointMarker): CompoundTag = CompoundTag().apply {
        putUuid("id", point.id)
        putUuid("owner", point.owner)
        putString("ownerName", point.ownerName)
        putString("dimension", point.dimension)
        putInt("x", point.x)
        putInt("y", point.y)
        putInt("z", point.z)
        putString("mode", point.mode.id)
        putString("iconId", point.iconId)
        putString("label", point.label)
        putLong("createdAt", point.createdAt)
        point.createdBy?.let { putUuid("createdBy", it) }
    }

    fun read(tag: CompoundTag): RegionPointMarker? = runCatching {
        RegionPointMarker(
            id = tag.uuidOrNull("id") ?: return null,
            owner = tag.uuidOrNull("owner") ?: return null,
            ownerName = tag.stringOr("ownerName"),
            dimension = tag.stringOr("dimension"),
            x = tag.intOr("x"), y = tag.intOr("y"), z = tag.intOr("z"),
            mode = RegionPointMode.parse(tag.stringOr("mode")) ?: RegionPointMode.WAIT_COMMAND,
            iconId = PredefinedPointIcons.normalize(tag.stringOr("iconId")) ?: PredefinedPointIcons.DEFAULT,
            label = tag.stringOr("label"),
            createdAt = tag.longOr("createdAt"),
            createdBy = tag.uuidOrNull("createdBy")
        ).sanitized()
    }.getOrNull()
}
