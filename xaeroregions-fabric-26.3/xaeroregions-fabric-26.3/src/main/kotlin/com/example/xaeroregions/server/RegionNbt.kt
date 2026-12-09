package com.example.xaeroregions.server

import com.example.xaeroregions.Compat.boolOr
import com.example.xaeroregions.Compat.compoundAt
import com.example.xaeroregions.Compat.floatOr
import com.example.xaeroregions.Compat.intOr
import com.example.xaeroregions.Compat.listOrEmpty
import com.example.xaeroregions.Compat.longOr
import com.example.xaeroregions.Compat.putUuid
import com.example.xaeroregions.Compat.stringOr
import com.example.xaeroregions.Compat.uuidOrNull
import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag

object RegionNbt {
    fun write(region: Region): CompoundTag = CompoundTag().apply {
        putUuid("id", region.id)
        putString("dimension", region.dimension)
        put("vertices", ListTag().apply {
            region.vertices.forEach { point ->
                add(CompoundTag().apply { putInt("x", point.x); putInt("z", point.z) })
            }
        })
        putInt("argb", region.argb)
        putFloat("opacity", region.opacity)
        putString("name", region.name)
        region.category?.let { putString("category", it) }
        putString("iconKind", region.icon.kind.name)
        putString("iconId", region.icon.id)
        region.anchor?.let {
            putInt("anchorX", it.x)
            putInt("anchorZ", it.z)
            putBoolean("hasAnchor", true)
        }
        putLong("createdAt", region.createdAt)
        putLong("updatedAt", region.updatedAt)
        region.createdBy?.let { putUuid("createdBy", it) }
        region.updatedBy?.let { putUuid("updatedBy", it) }
    }

    fun read(tag: CompoundTag): Region? = runCatching {
        val verticesTag = tag.listOrEmpty("vertices")
        val vertices = (0 until verticesTag.size).map {
            val point = verticesTag.compoundAt(it)
            BlockPoint(point.intOr("x"), point.intOr("z"))
        }
        if (vertices.size < 3) return null
        val iconKind = runCatching { RegionIconKind.valueOf(tag.stringOr("iconKind")) }.getOrDefault(RegionIconKind.PREDEFINED)
        Region(
            id = tag.uuidOrNull("id") ?: return null,
            dimension = tag.stringOr("dimension"),
            vertices = vertices,
            argb = tag.intOr("argb"),
            opacity = tag.floatOr("opacity").coerceIn(0.0f, 1.0f),
            name = tag.stringOr("name"),
            category = tag.stringOr("category").ifBlank { null },
            icon = RegionIconRef(iconKind, tag.stringOr("iconId").ifBlank { RegionIconRef.DEFAULT_ID }),
            anchor = if (tag.boolOr("hasAnchor")) BlockPoint(tag.intOr("anchorX"), tag.intOr("anchorZ")) else null,
            createdAt = tag.longOr("createdAt"),
            updatedAt = tag.longOr("updatedAt"),
            createdBy = tag.uuidOrNull("createdBy"),
            updatedBy = tag.uuidOrNull("updatedBy")
        )
    }.getOrNull()
}
